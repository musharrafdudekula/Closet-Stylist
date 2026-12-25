package com.example.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Turns an on-device cutout into a clean "ghost mannequin" product image using the free
 * Cloudflare Workers AI allowance (through [RenderClient]). The cutout is only used as the
 * model's reference image; the saved item image is always the mannequin render.
 */
object MannequinRenderer {

    private const val REFERENCE_SIZE = 504 // Cloudflare requires inputs smaller than 512x512
    private const val GREY = 0xFF808080.toInt()

    private val DARK_BACKDROP_SUBTYPES = setOf("eyewear", "sunglasses", "chain", "bracelet", "ring")
    private val LIGHT_COLOUR_WORDS = listOf(
        "white", "cream", "ivory", "off-white", "off white", "beige", "silver", "light", "pastel", "nude",
    )
    private val JEWELLERY_SUBTYPES = setOf("watch", "chain", "bracelet", "ring")

    fun usesDarkBackdrop(lightness: Float, subtype: String, colour: String): Boolean {
        val s = subtype.lowercase(Locale.ROOT)
        val c = colour.lowercase(Locale.ROOT)
        return lightness > 0.72f || s in DARK_BACKDROP_SUBTYPES || LIGHT_COLOUR_WORDS.any { it in c }
    }

    fun buildPrompt(
        name: String,
        category: String,
        subtype: String,
        colour: String,
        pattern: String,
        tags: List<String>,
        darkBackdrop: Boolean,
    ): String {
        val s = subtype.lowercase(Locale.ROOT)
        val details = buildList {
            if (colour.isNotBlank()) add(colour.trim())
            if (pattern.isNotBlank() && pattern != "solid") add(pattern.trim())
            if (s.isNotBlank() && s != "other") add(s)
            addAll(tags.take(5))
        }.joinToString(", ")
        val description = if (details.isBlank()) name.trim() else "${name.trim()} ($details)"
        val backdrop = if (darkBackdrop) "charcoal #1F1F22" else "light grey #EDEDED"
        val isGarment = category in setOf("Top", "Bottom", "Layer", "One-piece / set")

        val subject = if (isGarment) {
            "Professional e-commerce ghost mannequin product photo of exactly this garment: $description. " +
                "Front view, perfectly symmetrical, natural 3D shape as if worn by an invisible mannequin, " +
                "no person, no body parts, no hanger."
        } else {
            "Professional e-commerce product photo of exactly this item: $description. " +
                "No person, no body parts, no hands."
        }
        val view = when {
            category == "Shoes" -> " Show the pair from a clean side angle."
            s == "eyewear" || s == "sunglasses" -> " Front view, temples folded open."
            s in JEWELLERY_SUBTYPES -> " Flat lay, top-down."
            s == "bag" || s == "backpack" -> " Front view, standing upright."
            s == "cap" || s == "hat" -> " Three-quarter front view."
            else -> ""
        }
        return subject + view +
            " Keep the exact colour, pattern, logos and details from the reference image." +
            " Plain flat $backdrop background, soft even studio lighting, sharp focus, centred, whole item visible."
    }

    /** Renders from a finished on-device cutout. */
    suspend fun render(
        cutout: CutoutResult,
        name: String,
        category: String,
        subtype: String,
        colour: String,
        pattern: String,
        tags: List<String>,
    ): Result<CutoutResult> = render(cutout.cutoutBitmap, cutout.lightness, name, category, subtype, colour, pattern, tags)

    /** Renders from any transparent (or plain) image of the piece, e.g. an existing item image. */
    suspend fun render(
        source: Bitmap,
        lightness: Float,
        name: String,
        category: String,
        subtype: String,
        colour: String,
        pattern: String,
        tags: List<String>,
    ): Result<CutoutResult> = withContext(Dispatchers.Default) {
        try {
            val dark = usesDarkBackdrop(lightness, subtype, colour)
            val reference = composeOnGrey(source)
            val prompt = buildPrompt(name, category, subtype, colour, pattern, tags, dark)

            val rawRes = RenderClient.render(reference, prompt)
            val raw = rawRes.getOrNull()
                ?: return@withContext Result.failure(
                    rawRes.exceptionOrNull() ?: IllegalStateException("Couldn't make the mannequin view."),
                )

            val isolated = ImageUtils.isolateStudioCutoutToTransparent(raw, expectDarkBackdrop = dark)
            val canvas600 = toSquare600(isolated)
            val thumb300 = Bitmap.createScaledBitmap(canvas600, 300, 300, true)

            val pixels = IntArray(600 * 600)
            canvas600.getPixels(pixels, 0, 600, 0, 0, 600, 600)
            val newLightness = CutoutMaskMath.computeAverageLightness(pixels)

            val cutoutUrl = ImageUtils.compressWebpDataUrl(canvas600, 120 * 1024, 85)
            val thumbUrl = ImageUtils.compressWebpDataUrl(thumb300, 25 * 1024, 80)

            Result.success(
                CutoutResult(
                    cutoutBitmap = canvas600,
                    thumbBitmap = thumb300,
                    cutoutDataUrl = cutoutUrl,
                    thumbDataUrl = thumbUrl,
                    lightness = newLightness,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Couldn't make the mannequin view."))
        }
    }

    /** Friendly message for the review card / toasts. */
    fun errorMessage(err: Throwable): String = when (err) {
        is RenderLimitException -> {
            val time = formatLocalTime(err.resetAtIso)
            if (err.code == "USER_DAILY_LIMIT") {
                "You've used today's mannequin views. More after $time."
            } else {
                "Today's free mannequin views are used up. More after $time."
            }
        }
        else -> err.message?.takeIf { it.isNotBlank() } ?: "Couldn't make the mannequin view."
    }

    private fun formatLocalTime(iso: String?): String {
        if (iso.isNullOrBlank()) return "the daily reset"
        val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'")
        for (p in patterns) {
            try {
                val parser = SimpleDateFormat(p, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                val date = parser.parse(iso) ?: continue
                return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return "the daily reset"
    }

    private fun composeOnGrey(source: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(REFERENCE_SIZE, REFERENCE_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(GREY)
        val p = CutoutMaskMath.centeredSquarePlacement(source.width, source.height, REFERENCE_SIZE, 0.04f)
        canvas.drawBitmap(
            source,
            null,
            Rect(p[0], p[1], p[2], p[3]),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
        )
        return out
    }

    private fun toSquare600(src: Bitmap): Bitmap {
        if (src.width == 600 && src.height == 600) return src
        val out = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
        out.eraseColor(Color.TRANSPARENT)
        val p = CutoutMaskMath.centeredSquarePlacement(src.width, src.height, 600, 0.10f)
        Canvas(out).drawBitmap(
            src,
            null,
            Rect(p[0], p[1], p[2], p[3]),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
        )
        return out
    }
}
