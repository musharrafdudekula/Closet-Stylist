package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.EOFException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

private const val TAG = "AiStylistService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val OPTIONAL_STUDIO_MODEL = "gemini-nano-banana-2.1"
private const val OPTIONAL_STUDIO_FALLBACK_MODEL = "gemini-3.1-flash-lite-image"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val CUTOUT_TIMEOUT_MS = 60_000L

val RATE_LIMIT_BACKOFF_MS: List<Long> = listOf(AiUsageHelper.PER_MINUTE_RETRY_DELAY_MS)

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)
private val RATE_LIMIT_PHRASES = listOf(
    "429",
    "rate limit",
    "too many requests",
    "resource_exhausted",
    "resource exhausted",
    "quota",
)
private val NON_TRANSIENT_UNKNOWN_PHRASES = listOf(
    "app check",
    "permission",
    "forbidden",
    "unauthorized",
    "api key",
    "billing",
    "not enabled",
    "invalid argument",
    "invalid request",
)

private const val DETECT_SYSTEM_PROMPT =
    "You catalogue clothing worn by people in personal photos. For every person, list each visible garment, " +
        "footwear and accessory as a separate item with a tight bounding box around only that item. " +
        "Treat a pair of shoes as one item whose box covers both shoes. Ignore clothing that is less than " +
        "about 15% visible, items held by other people, and anything that is not being worn or carried. " +
        "Set match_id only when colour, pattern and type all clearly match an existing wardrobe item; " +
        "when unsure, use null."

class RateLimitExhaustedException(message: String) : Exception(message)

class AiStylistService(
    private val rateLimiter: PerMinuteRateLimiter = PerMinuteRateLimiter(AiUsageHelper.MAX_REQUESTS_PER_MINUTE),
) {

    private val detectionSchema = Schema.obj(
        properties = mapOf(
            "people" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "box_2d" to Schema.array(
                            items = Schema.integer(),
                            description = "Bounding box [ymin, xmin, ymax, xmax] normalized 0-1000.",
                        ),
                    ),
                ),
                description = "All visible people wearing clothes. Empty array if the photo shows only a flat-lay or hanger garment.",
            ),
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "person" to Schema.integer(description = "0-based index into people array."),
                        "box_2d" to Schema.array(
                            items = Schema.integer(),
                            description = "Tight bounding box [ymin, xmin, ymax, xmax] normalized 0-1000.",
                        ),
                        "category" to Schema.enumeration(
                            values = CATEGORIES,
                            description = "Exact clothing category.",
                        ),
                        "subtype" to Schema.enumeration(
                            values = SUBTYPES,
                            description = "Specific garment/accessory subtype.",
                        ),
                        "name" to Schema.string(description = "Max 5 words, colour first, e.g. 'White oxford shirt'."),
                        "colour" to Schema.string(description = "1-2 words."),
                        "pattern" to Schema.enumeration(
                            values = PATTERNS,
                            description = "Fabric pattern.",
                        ),
                        "tags" to Schema.array(
                            items = Schema.string(),
                            description = "2-5 lowercase tags covering formality, fabric, fit.",
                        ),
                        "visibility" to Schema.enumeration(
                            values = listOf("full", "partial"),
                            description = "Whether the item is mostly or partially visible.",
                        ),
                        "match_id" to Schema.string(
                            description = "Exact existing wardrobe item id if clearly the same piece, else empty string.",
                            nullable = true,
                        ),
                    ),
                ),
                description = "All clearly visible garments, footwear, and accessories.",
            ),
        ),
    )

    private val outfitSchema = Schema.obj(
        properties = mapOf(
            "outfits" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "3-6 words."),
                        "item_ids" to Schema.array(
                            items = Schema.string(),
                            description = "Short wardrobe item IDs like i1, i2.",
                        ),
                        "why" to Schema.string(description = "Exactly 2 sentences explaining why it works."),
                        "tip" to Schema.string(description = "One practical styling tip."),
                    ),
                ),
            ),
            "worth_adding" to Schema.obj(
                properties = mapOf(
                    "name" to Schema.string(description = "One piece not in the wardrobe."),
                    "reason" to Schema.string(description = "One sentence explaining why it unlocks more outfits."),
                ),
            ),
        ),
    )

    private fun buildDetectModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(DETECT_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = detectionSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryDetectModel by lazy { buildDetectModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackDetectModel by lazy { buildDetectModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    // Optional paid Blaze-only studio render models (never called unless user opts in via Profile -> Advanced)
    private val optionalStudioModel by lazy {
        Firebase.ai.generativeModel(
            modelName = OPTIONAL_STUDIO_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            },
        )
    }

    private val optionalStudioFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = OPTIONAL_STUDIO_FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            },
        )
    }

    private fun buildStylistModel(
        modelName: String,
        level: ThinkingLevel,
        hasShoes: Boolean,
    ): GenerativeModel {
        val shoesClause = if (hasShoes) ", and always exactly one pair of Shoes" else ""
        val systemInstructionText =
            "You are a personal stylist. Build outfits using ONLY the wardrobe items listed, referenced by their ids. " +
                "Never invent ids. Every outfit must be complete: a Top and a Bottom, or a One-piece / set$shoesClause. " +
                "Add a Layer or Accessories only when they suit the occasion and weather. " +
                "Every outfit must fit the occasion's dress code (e.g. Interview and Office are polished, Gym is activewear, " +
                "Wedding / festive is dressy or ethnic) and, only when provided, the weather " +
                "(light, breathable fabrics and no heavy layers when hot or humid; layers when cool; " +
                "avoid suede, white trousers and delicate shoes in rain). Do not assume weather when none is provided. " +
                "Return the full number of outfits requested whenever the wardrobe allows; return fewer only when another " +
                "suitable complete outfit truly cannot be made. Make the outfits clearly different from each other. " +
                "When the wearer gives their name, address them by exactly that name once in each outfit's why; otherwise use no name. " +
                "title: 3-6 words. why: exactly 2 sentences. tip: one practical styling tip (tuck, roll sleeves, layering order, etc.). " +
                "worth_adding: one piece the wardrobe lacks that would unlock more outfits for this kind of occasion."

        return Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(systemInstructionText) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = outfitSchema
                maxOutputTokens = 6144
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error [${rootCauseLabel(e)}]; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamTextWithUnaryFallback(
        model: GenerativeModel,
        prompt: Content,
    ): String {
        return try {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownException) {
            if (!isRecoverableUnknownException(e)) throw e
            Log.w(TAG, "Stream failed with UnknownException [${rootCauseLabel(e)}]; retrying unary generateContent", e)
            currentCoroutineContext().ensureActive()
            model.generateContent(prompt).text.orEmpty()
        }
    }

    private suspend fun streamTextWithUnaryFallback(
        model: GenerativeModel,
        prompt: String,
    ): String {
        return try {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownException) {
            if (!isRecoverableUnknownException(e)) throw e
            Log.w(TAG, "Stream failed with UnknownException [${rootCauseLabel(e)}]; retrying unary generateContent", e)
            currentCoroutineContext().ensureActive()
            model.generateContent(prompt).text.orEmpty()
        }
    }

    /**
     * Free Gemini vision detection (one call per photo) with structured JSON schema,
     * existing wardrobe matching (`id | name | category | subtype | colour | pattern`),
     * and automatic 5s / 15s / 45s rate-limit backoff.
     */
    suspend fun detectClothesWithBackoff(
        bitmap: Bitmap,
        wardrobe: List<ClothingItem>,
        onRateLimitWait: suspend (delayMs: Long, attempt: Int) -> Unit,
    ): Result<PhotoDetectionResult> = withContext(Dispatchers.IO) {
        val validIds = wardrobe.map { it.id }.toSet()
        val wardrobeLines = if (wardrobe.isEmpty()) {
            "(empty wardrobe)"
        } else {
            wardrobe.take(120).joinToString("\n") { item ->
                "${item.id} | ${item.name} | ${item.category} | ${item.subtype.ifBlank { "other" }} | ${item.colour} | ${item.pattern.ifBlank { "solid" }}"
            }
        }
        val prompt = content {
            image(bitmap)
            text(
                "Detect every person and every clearly visible clothing piece, footwear, and accessory worn or carried. " +
                    "If the photo shows only a garment laid flat or on a hanger with no person, return people: [] and list the garment(s) with person: 0.\n\n" +
                    "Existing wardrobe (format: id | name | category | subtype | colour | pattern):\n$wardrobeLines",
            )
        }

        var lastError: Exception? = null
        for (attempt in 0..RATE_LIMIT_BACKOFF_MS.size) {
            if (!rateLimiter.tryAcquire()) {
                val waitSec = ((rateLimiter.millisUntilNextSlot() + 999L) / 1000L).toInt().coerceAtLeast(1)
                return@withContext Result.failure(PerMinuteRateLimitException(waitSec))
            }
            try {
                val jsonString = runWithFallback(primaryDetectModel, fallbackDetectModel) { model ->
                    streamTextWithUnaryFallback(model, prompt)
                }
                if (jsonString.isBlank()) {
                    return@withContext Result.success(
                        PhotoDetectionResult(outfitTitle = "", people = emptyList(), pieces = emptyList()),
                    )
                }
                return@withContext Result.success(parseDetectionJson(jsonString, validIds))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                // NEVER retry per-day or depleted quota errors before Pacific reset
                if (AiUsageHelper.isDailyQuotaError(e) || isBillingOrCreditExhausted(e)) {
                    val resetTime = AiUsageHelper.formatLocalResetTime()
                    Log.w(TAG, "Shared daily Gemini quota reached; resets at $resetTime", e)
                    return@withContext Result.failure(SharedDailyLimitException(resetTime))
                }
                if (isRateLimitFailure(e) && !isBillingOrCreditExhausted(e)) {
                    if (attempt < RATE_LIMIT_BACKOFF_MS.size) {
                        val waitMs = AiUsageHelper.PER_MINUTE_RETRY_DELAY_MS
                        Log.w(TAG, "Per-minute rate limited; waiting ${waitMs}ms (attempt ${attempt + 1})", e)
                        onRateLimitWait(waitMs, attempt + 1)
                        delay(waitMs)
                        continue
                    } else {
                        return@withContext Result.failure(RateLimitExhaustedException("Try again later"))
                    }
                }
                Log.e(TAG, "Detection failed [${rootCauseLabel(e)}]", e)
                return@withContext Result.failure(
                    IllegalStateException(friendlyAiError(e, "Couldn't read this photo")),
                )
            }
        }
        Result.failure(
            IllegalStateException(friendlyAiError(lastError ?: IllegalStateException(), "Couldn't read this photo")),
        )
    }

    internal fun parseDetectionJson(jsonString: String, validWardrobeIds: Set<String>): PhotoDetectionResult {
        val root = JSONObject(jsonString)
        val peopleArr = root.optJSONArray("people")
        val people = mutableListOf<DetectedPerson>()
        if (peopleArr != null) {
            for (i in 0 until peopleArr.length()) {
                val obj = peopleArr.optJSONObject(i) ?: continue
                val box = parseBox(obj.optJSONArray("box_2d")) ?: continue
                people.add(DetectedPerson(index = i, box2d = box))
            }
        }

        val itemsArr = root.optJSONArray("items")
        val pieces = mutableListOf<DetectedPiece>()
        if (itemsArr != null) {
            for (i in 0 until itemsArr.length().coerceAtMost(24)) {
                val obj = itemsArr.optJSONObject(i) ?: continue
                val personIdx = obj.optInt("person", 0).coerceAtLeast(0)
                val rawCat = obj.optString("category")
                val category = if (rawCat in CATEGORIES) rawCat else "Top"
                val rawSub = obj.optString("subtype").trim().lowercase()
                val subtype = if (rawSub in SUBTYPES) rawSub else "other"
                val name = cleanItemName(obj.optString("name"), fallback = subtype.replaceFirstChar { it.uppercase() })
                val colour = obj.optString("colour").trim().take(30)
                val rawPattern = obj.optString("pattern").trim().lowercase()
                val pattern = if (rawPattern in PATTERNS) rawPattern else "solid"
                val visRaw = obj.optString("visibility").trim().lowercase()
                val visibility = if (visRaw == "partial") "partial" else "full"
                val rawMatch = if (obj.isNull("match_id")) "" else obj.optString("match_id").trim()
                val matchId = rawMatch.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) && it in validWardrobeIds }
                val tagsArr = obj.optJSONArray("tags")
                val rawTags = mutableListOf<String>()
                if (tagsArr != null) {
                    for (t in 0 until tagsArr.length()) rawTags.add(tagsArr.optString(t))
                }
                val box2d = parseBox(obj.optJSONArray("box_2d"))
                pieces.add(
                    DetectedPiece(
                        personIndex = personIdx,
                        name = name,
                        category = category,
                        subtype = subtype,
                        colour = colour,
                        pattern = pattern,
                        tags = cleanTags(rawTags, maxCount = 5),
                        visibility = visibility,
                        matchId = matchId,
                        box2d = box2d,
                    ),
                )
            }
        }
        val title = if (pieces.size == 1) {
            pieces.first().name
        } else {
            pieces.take(2).joinToString(" And ") { it.name }.take(80)
        }
        return PhotoDetectionResult(outfitTitle = title, people = people, pieces = pieces)
    }

    private fun parseBox(arr: org.json.JSONArray?): List<Int>? {
        if (arr == null || arr.length() != 4) return null
        val ymin = arr.optInt(0, 0).coerceIn(0, 1000)
        val xmin = arr.optInt(1, 0).coerceIn(0, 1000)
        val ymax = arr.optInt(2, 1000).coerceIn(0, 1000)
        val xmax = arr.optInt(3, 1000).coerceIn(0, 1000)
        if (ymax <= ymin + 10 || xmax <= xmin + 10) return null
        return listOf(ymin, xmin, ymax, xmax)
    }

    /**
     * OPTIONAL paid Blaze-only studio render. NEVER called automatically or by default flow.
     */
    suspend fun generateOptionalStudioRender(
        sourceBitmap: Bitmap,
        pieceName: String,
        category: String,
        colour: String,
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        val useDarkBackdrop = shouldUseDarkStudioBackdrop(colour, pieceName, category)
        val promptText = buildStudioGarmentPrompt(pieceName, category, colour, useDarkBackdrop)
        val requestContent = content {
            image(sourceBitmap)
            text(promptText)
        }
        try {
            val response = try {
                withTimeout(CUTOUT_TIMEOUT_MS) { optionalStudioModel.generateContent(requestContent) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                withTimeout(CUTOUT_TIMEOUT_MS) { optionalStudioFallbackModel.generateContent(requestContent) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientFailure(e)) throw e
                withTimeout(CUTOUT_TIMEOUT_MS) { optionalStudioFallbackModel.generateContent(requestContent) }
            }
            val rawBitmap = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
                ?: return@withContext Result.failure(IllegalStateException("No studio render was returned."))
            val transparent = ImageUtils.isolateStudioCutoutToTransparent(rawBitmap, expectDarkBackdrop = useDarkBackdrop)
            Result.success(transparent)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Optional studio render failed [${rootCauseLabel(e)}]", e)
            val msg = causeChain(e).mapNotNull { it.message }.joinToString(" ").lowercase()
            val userMsg = when {
                "billing" in msg || "blaze" in msg || "not enabled" in msg || e is QuotaExceededException ->
                    "Studio renders require Firebase Blaze billing enabled."
                "app check" in msg || "403" in msg ->
                    "App Check rejected studio render. Check Firebase setup."
                isNetworkUnreachable(e) ->
                    "Couldn't reach the studio renderer. Check your connection."
                else ->
                    "Couldn't make studio render."
            }
            Result.failure(IllegalStateException(userMsg))
        }
    }

    suspend fun suggestOutfits(
        items: List<ClothingItem>,
        savedLooks: List<SavedLook>,
        occasion: String,
        weather: String?,
        notes: String,
        nickname: String,
        styleNotes: String,
        count: Int,
        requiredItemId: String?,
        avoidLists: List<Pair<String, List<String>>> = emptyList(),
    ): Result<StylistResult> = withContext(Dispatchers.IO) {
        val validItems = items.filter { it.name.isNotBlank() }
        val hasTopAndBottom = validItems.any { it.category == "Top" } && validItems.any { it.category == "Bottom" }
        val hasOnePiece = validItems.any { it.category == "One-piece / set" }
        if (!hasTopAndBottom && !hasOnePiece) {
            return@withContext Result.failure(
                IllegalStateException("Add a top and a bottom, or a one-piece, so I can build an outfit."),
            )
        }

        val idToRealId = mutableMapOf<String, String>()
        val realIdToShort = mutableMapOf<String, String>()
        val wardrobeLines = validItems.mapIndexed { idx, item ->
            val shortId = "i${idx + 1}"
            idToRealId[shortId] = item.id
            realIdToShort[item.id] = shortId
            val tagsPart = if (item.tags.isNotEmpty()) " | ${item.tags.joinToString(", ")}" else ""
            val subPart = if (item.subtype.isNotBlank()) " (${item.subtype})" else ""
            val patPart = if (item.pattern.isNotBlank() && item.pattern != "solid") " · ${item.pattern}" else ""
            "$shortId | ${item.name}$subPart | ${item.category} | ${item.colour}$patPart$tagsPart"
        }.joinToString("\n")

        val hasShoes = validItems.any { it.category == "Shoes" }
        val requiredShort = requiredItemId?.let { realIdToShort[it] }
        val requiredRealItem = requiredItemId?.let { req -> validItems.firstOrNull { it.id == req } }

        val recentSavedLines = savedLooks.take(8).mapNotNull { look ->
            val shortIds = look.itemIds.mapNotNull { realIdToShort[it] }
            if (shortIds.isEmpty()) null
            else "- \"${look.title}\" (${shortIds.joinToString(", ")})"
        }

        val userPrompt = buildString {
            appendLine("Wearer name: ${nickname.ifBlank { "(not given — do not use a name)" }}")
            if (styleNotes.isNotBlank()) appendLine("Persistent style notes: $styleNotes")
            appendLine("Occasion: $occasion")
            if (!weather.isNullOrBlank()) appendLine("Weather: $weather")
            if (notes.isNotBlank()) appendLine("Extra notes for today: $notes")
            appendLine("Return exactly $count outfit(s) whenever the wardrobe allows.")
            if (requiredShort != null && requiredRealItem != null) {
                appendLine("REQUIRED PIECE: Every outfit MUST include $requiredShort (${requiredRealItem.name}).")
            }
            if (avoidLists.isNotEmpty()) {
                appendLine("Avoid repeating these already-shown outfits:")
                avoidLists.forEach { (title, ids) ->
                    val shorts = ids.mapNotNull { realIdToShort[it] }
                    appendLine("- \"$title\" (${shorts.joinToString(", ")})")
                }
            }
            if (recentSavedLines.isNotEmpty()) {
                appendLine("Recently saved looks (prefer fresh combinations):")
                recentSavedLines.forEach { appendLine(it) }
            }
            appendLine()
            appendLine("Wardrobe:")
            appendLine(wardrobeLines)
        }

        val primary = buildStylistModel(PRIMARY_MODEL, ThinkingLevel.LOW, hasShoes)
        val fallback = buildStylistModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, hasShoes)

        if (!rateLimiter.tryAcquire()) {
            val waitSec = ((rateLimiter.millisUntilNextSlot() + 999L) / 1000L).toInt().coerceAtLeast(1)
            return@withContext Result.failure(PerMinuteRateLimitException(waitSec))
        }

        try {
            val jsonString = runWithFallback(primary, fallback) { model ->
                streamTextWithUnaryFallback(model, userPrompt)
            }
            if (jsonString.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("The stylist couldn't finish that. Please try again."),
                )
            }
            val root = JSONObject(jsonString)
            val outfitsArr = root.optJSONArray("outfits")
            val validOutfits = mutableListOf<GeneratedOutfit>()
            val seenKeys = mutableSetOf<String>()

            if (outfitsArr != null) {
                for (i in 0 until outfitsArr.length()) {
                    val obj = outfitsArr.optJSONObject(i) ?: continue
                    val rawIds = obj.optJSONArray("item_ids") ?: continue
                    val mappedIds = mutableListOf<String>()
                    for (j in 0 until rawIds.length()) {
                        val realId = idToRealId[rawIds.optString(j).trim()]
                        if (realId != null && realId !in mappedIds) mappedIds.add(realId)
                    }
                    if (requiredItemId != null && requiredItemId !in mappedIds) continue
                    if (mappedIds.size < 2) continue
                    val key = outfitKey(mappedIds)
                    if (!seenKeys.add(key)) continue
                    val title = obj.optString("title").trim().take(100).ifBlank { "Styled look" }
                    val why = obj.optString("why").trim().take(1000)
                    val tip = obj.optString("tip").trim().take(500)
                    validOutfits.add(GeneratedOutfit(title = title, itemIds = mappedIds.take(12), why = why, tip = tip))
                    if (validOutfits.size >= count) break
                }
            }

            if (validOutfits.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("The stylist couldn't build a valid outfit from those pieces. Try again."),
                )
            }

            val worthObj = root.optJSONObject("worth_adding")
            val worthAdding = worthObj?.let {
                val wn = it.optString("name").trim()
                val wr = it.optString("reason").trim()
                if (wn.isNotBlank() && wr.isNotBlank()) WorthAdding(wn, wr) else null
            }

            Result.success(StylistResult(outfits = validOutfits, worthAdding = worthAdding))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (AiUsageHelper.isDailyQuotaError(e) || isBillingOrCreditExhausted(e)) {
                val resetTime = AiUsageHelper.formatLocalResetTime()
                Log.w(TAG, "Shared daily Gemini quota reached during styling; resets at $resetTime", e)
                return@withContext Result.failure(SharedDailyLimitException(resetTime))
            }
            Log.e(TAG, "Outfit suggestion failed [${rootCauseLabel(e)}]", e)
            Result.failure(
                IllegalStateException(friendlyAiError(e, "The stylist couldn't finish that. Please try again.")),
            )
        }
    }

    private val nudgeSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short punchy notification title, strictly 40 characters or fewer."),
            "body" to Schema.string(description = "Witty one-line notification body, strictly 110 characters or fewer."),
        ),
    )

    private fun buildNudgeModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "You write witty, relatable one-line wardrobe push notifications. " +
                        "Return JSON matching the schema with title <= 40 chars and body <= 110 chars.",
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = nudgeSchema
                maxOutputTokens = 256
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    /**
     * Optional AI-written style nudge line. Does NOT consume the user's daily styling limit
     * or PerMinuteRateLimiter. Returns failure cleanly so the caller falls back to NudgePhraseBank.
     */
    suspend fun generateNudgeLine(
        signalSummary: String,
        toneRules: String,
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val prompt = "$signalSummary\n$toneRules\nReturn ONLY JSON: {\"title\":\"...\",\"body\":\"...\"}"
        val primary = buildNudgeModel(PRIMARY_MODEL, ThinkingLevel.LOW)
        val fallback = buildNudgeModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
        try {
            val raw = withTimeout(10_000L) {
                try {
                    primary.generateContent(prompt).text.orEmpty()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!isTransientFailure(e)) throw e
                    fallback.generateContent(prompt).text.orEmpty()
                }
            }
            if (raw.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Empty nudge response"))
            }
            val obj = JSONObject(raw)
            val title = obj.optString("title").trim()
            val body = obj.optString("body").trim()
            if (title.isEmpty() || body.isEmpty() || title.length > 40 || body.length > 110) {
                return@withContext Result.failure(IllegalStateException("Nudge text out of length bounds"))
            }
            Result.success(title to body)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AI nudge generation skipped [${rootCauseLabel(e)}]")
            Result.failure(e)
        }
    }
}

internal fun causeChain(e: Throwable, maxDepth: Int = 8): List<Throwable> {
    val result = mutableListOf<Throwable>()
    var current: Throwable? = e
    var depth = 0
    while (current != null && depth < maxDepth && current !in result) {
        result.add(current)
        current = current.cause
        depth++
    }
    return result
}

internal fun rootCauseLabel(e: Throwable): String {
    val deepest = causeChain(e).last()
    val msg = deepest.message?.trim()?.take(160).orEmpty()
    return if (msg.isNotEmpty()) "${deepest::class.java.simpleName}: $msg" else deepest::class.java.simpleName
}

private fun isNetworkUnreachable(e: Throwable): Boolean {
    val chain = causeChain(e)
    return chain.any { it is UnknownHostException || it is ConnectException || it is NoRouteToHostException } ||
        chain.any {
            val m = it.message.orEmpty().lowercase()
            "unable to resolve host" in m || "no internet" in m || "network is unreachable" in m
        }
}

private fun isNonRetryableCause(chain: List<Throwable>): Boolean =
    chain.any { t ->
        val m = t.message.orEmpty().lowercase()
        NON_TRANSIENT_HTTP_REGEX.containsMatchIn(m) ||
            NON_TRANSIENT_UNKNOWN_PHRASES.any { it in m }
    }

internal fun isBillingOrCreditExhausted(e: Throwable): Boolean {
    if (e !is QuotaExceededException) return false
    val msg = causeChain(e).mapNotNull { it.message }.joinToString(" ").lowercase()
    return "billing" in msg || "credit" in msg || "prepayment" in msg || "spending cap" in msg
}

internal fun isRateLimitFailure(e: Throwable): Boolean {
    if (e is QuotaExceededException) return true
    val chain = causeChain(e)
    return chain.any { t ->
        val m = t.message.orEmpty().lowercase()
        RATE_LIMIT_PHRASES.any { it in m }
    }
}

internal fun isRecoverableUnknownException(e: Throwable): Boolean {
    if (e !is UnknownException) return false
    val chain = causeChain(e)
    if (isNetworkUnreachable(e) || isNonRetryableCause(chain)) return false
    if (chain.any { it is SocketTimeoutException || it is EOFException || it is IOException }) return true
    val combined = chain.mapNotNull { it.message }.joinToString(" ").lowercase()
    return TRANSIENT_HTTP_REGEX.containsMatchIn(combined) ||
        TRANSIENT_PHRASES.any { it in combined } ||
        "timeout" in combined ||
        "timed out" in combined ||
        "reset" in combined ||
        "broken pipe" in combined ||
        "unexpected end of stream" in combined ||
        "closed" in combined
}

internal fun isTransientFailure(e: Throwable): Boolean {
    if (AiUsageHelper.isDailyQuotaError(e)) return false
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
        val msg = e.message.orEmpty().lowercase()
        if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
        return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
            TRANSIENT_PHRASES.any { it in msg }
    }
    return isRecoverableUnknownException(e)
}

internal fun friendlyAiError(e: Throwable, defaultMsg: String): String {
    val chain = causeChain(e)
    val msg = chain.mapNotNull { it.message }.joinToString(" ").lowercase()
    return when {
        AiUsageHelper.isDailyQuotaError(e) ->
            "Today's free AI limit is used up for everyone. It resets at ${AiUsageHelper.formatLocalResetTime()}."
        isBillingOrCreditExhausted(e) ->
            "Today's free AI limit is used up. It resets at ${AiUsageHelper.formatLocalResetTime()}."
        isRateLimitFailure(e) ->
            "AI rate limit reached right now. Please wait a moment and try again."
        e is TimeoutCancellationException || chain.any { it is RequestTimeoutException || it is SocketTimeoutException } ->
            "The stylist took too long to respond. Please try again."
        isNetworkUnreachable(e) || chain.any { it is SSLException } ->
            "Couldn't reach the stylist. Check your internet connection and try again."
        "app check" in msg || "403" in msg ->
            "AI verification failed (App Check). Please check Firebase setup."
        e is UnknownException -> {
            val detail = chain.drop(1)
                .firstOrNull { !it.message.isNullOrBlank() }
                ?.localizedMessage
                ?.trim()
                ?.take(120)
            if (!detail.isNullOrBlank()) "$defaultMsg ($detail)" else defaultMsg
        }
        else -> defaultMsg
    }
}

private val LIGHT_COLOUR_TOKENS = listOf(
    "white", "cream", "ivory", "off-white", "off white", "beige", "ecru", "bone",
    "pearl", "silver", "platinum", "alabaster", "snow", "chalk", "linen", "oat",
    "light grey", "light gray", "pale", "pastel", "clear", "transparent", "stone",
)

private val LIGHT_ACCESSORY_KEYWORDS = listOf(
    "glasses", "eyeglasses", "sunglasses", "spectacles", "chain", "necklace", "pendant", "beanie",
)

internal fun shouldUseDarkStudioBackdrop(colour: String, pieceName: String, category: String): Boolean {
    val col = colour.lowercase()
    val name = pieceName.lowercase()
    if (LIGHT_COLOUR_TOKENS.any { it in col || it in name }) return true
    if (category == "Accessory" && LIGHT_ACCESSORY_KEYWORDS.any { it in name }) return true
    return false
}

internal fun buildStudioGarmentPrompt(
    pieceName: String,
    category: String,
    colour: String,
    useDarkBackdrop: Boolean,
): String {
    val colourHint = if (colour.isNotBlank()) "$colour " else ""
    val nameLower = pieceName.lowercase()
    val poseDirection = when (category) {
        "Top", "Layer" ->
            "Render as a crisp, perfectly symmetrical front-facing invisible 3D ghost-mannequin studio catalog product shot. " +
                "Both sleeves hang neatly and evenly with subtle natural 3D volume as if worn on an invisible torso."
        "Bottom" ->
            "Render as a crisp, perfectly symmetrical front-facing invisible 3D ghost-mannequin studio catalog product shot. " +
                "Both legs stand straight and parallel vertically with subtle natural 3D volume, waistband level and centered."
        "One-piece / set" ->
            "Render as a crisp, perfectly symmetrical front-facing invisible 3D ghost-mannequin studio catalog product shot " +
                "with subtle natural 3D torso volume and balanced drape."
        "Shoes" ->
            "Render as a clean matched pair of shoes angled slightly in a polished 3/4 studio e-commerce product shot."
        "Accessory" -> when {
            "glass" in nameLower || "shades" in nameLower || "spectacle" in nameLower ->
                "Render front-facing and perfectly symmetrical as a clean eyewear studio catalog shot."
            "chain" in nameLower || "necklace" in nameLower || "pendant" in nameLower ->
                "Render centered vertically forming a clean smooth oval loop as a minimalist jewelry studio product shot."
            else ->
                "Render centered and crisp as a clean 3D e-commerce studio product shot."
        }
        else ->
            "Render centered as a crisp front-facing 3D ghost-mannequin studio catalog product shot."
    }
    val backdropDesc = if (useDarkBackdrop) {
        "Place the garment alone on a pure, completely solid, flat uniform #232326 dark charcoal background " +
            "with zero gradient, zero vignette, zero texture, and zero cast shadow."
    } else {
        "Place the garment alone on a pure, completely solid, flat uniform #FFFFFF pure white background " +
            "with zero gradient, zero vignette, zero texture, and zero cast shadow."
    }
    return "RECREATE ONLY the $colourHint$pieceName ($category) shown in the reference photo as a brand-new " +
        "photorealistic virtual-wardrobe catalog render — NOT a rough photo crop. " +
        "$poseDirection " +
        "Faithfully preserve exact color, fabric weave, pattern, collar style, buttons, and trim details. " +
        "Completely remove any person, skin, hangers, scenery, or shadows. " +
        "$backdropDesc " +
        "Center the item with generous even margin on all four sides."
}
