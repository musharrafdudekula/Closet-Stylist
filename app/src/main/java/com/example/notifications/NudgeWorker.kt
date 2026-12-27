package com.example.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.AiStylistService
import com.example.data.ClothingItem
import com.example.data.SavedLook
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class NudgeWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    private val settingsStore = NotificationSettingsStore(appContext)

    override suspend fun doWork(): Result {
        val isTest = inputData.getBoolean(NudgeScheduler.KEY_IS_TEST, false)
        val user = Firebase.auth.currentUser ?: return Result.success()
        val settings = if (isTest) {
            settingsStore.read()
        } else {
            settingsStore.recalculateSmartSchedule()
        }

        // Book the next nudge before doing anything else, whatever this run decides.
        if (!isTest) NudgeScheduler.scheduleNextFromWorker(applicationContext, settings)

        if (!isTest) {
            if (!settings.nudgesEnabled) return Result.success()
            val nowCal = Calendar.getInstance()
            if (NudgePhraseBank.isQuietHours(nowCal.get(Calendar.HOUR_OF_DAY))) {
                return Result.success()
            }
            if (!NudgePhraseBank.shouldRunOnDay(
                    frequency = settings.frequency,
                    calendarDayOfWeek = nowCal.get(Calendar.DAY_OF_WEEK),
                    activeWeekdays = settings.smartActiveWeekdays,
                )
            ) {
                return Result.success()
            }
        }

        if (!NotificationChannels.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        NotificationChannels.ensureChannels(applicationContext)

        val (items, looks) = readCachedCloset(user.uid)

        // Empty wardrobe: send one friendly nudge, then stay quiet until items exist.
        if (items.isEmpty()) {
            if (!isTest && settings.emptyWardrobeNudged) return Result.success()
            val copy = NudgePhraseBank.emptyWardrobeNudge
            if (!isTest) settingsStore.setEmptyWardrobeNudged(true)
            postNudgeNotification(
                title = copy.title,
                body = copy.body,
                targetType = NotificationChannels.TARGET_TODAY,
                targetId = null,
            )
            return Result.success()
        } else if (settings.emptyWardrobeNudged) {
            settingsStore.setEmptyWardrobeNudged(false)
        }

        val chosen = pickSignal(
            items = items,
            looks = looks,
            settings = settings,
        ) ?: return Result.success()

        settingsStore.setLastSignalIndex((chosen.signalIndex + 1) % NudgeSignalType.entries.size)

        var title: String? = null
        var body: String? = null
        var usedTemplateId: String? = null

        if (settings.aiNudgesEnabled) {
            val aiResult = runCatching {
                AiStylistService().generateNudgeLine(
                    signalSummary = chosen.aiSummary,
                    toneRules = TONE_RULES,
                )
            }.getOrNull()

            aiResult?.getOrNull()?.let { (aiTitle, aiBody) ->
                title = aiTitle
                body = aiBody
            }
        }

        if (title.isNullOrBlank() || body.isNullOrBlank()) {
            val copy = NudgePhraseBank.buildCopy(
                type = chosen.type,
                vars = chosen.templateVars,
                recentIds = settings.recentTemplateIds,
                random = Random.Default,
            )
            title = copy.title
            body = copy.body
            usedTemplateId = copy.templateId
        }

        if (!usedTemplateId.isNullOrBlank()) {
            settingsStore.recordTemplateId(usedTemplateId)
        }

        postNudgeNotification(
            title = title,
            body = body,
            targetType = chosen.targetType,
            targetId = chosen.targetId,
        )

        return Result.success()
    }

    private suspend fun readCachedCloset(uid: String): Pair<List<ClothingItem>, List<SavedLook>> {
        return try {
            val dbId = applicationContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)

            val itemsSnap = db.collection("users")
                .document(uid)
                .collection("items")
                .get(Source.CACHE)
                .await()

            val looksSnap = db.collection("users")
                .document(uid)
                .collection("looks")
                .get(Source.CACHE)
                .await()

            val items = itemsSnap.documents.mapNotNull { doc ->
                val name = doc.getString("name").orEmpty().trim()
                if (name.isBlank()) return@mapNotNull null
                ClothingItem(
                    id = doc.id,
                    name = name,
                    category = doc.getString("category").orEmpty().ifBlank { "Top" },
                    colour = doc.getString("colour").orEmpty(),
                    createdAt = doc.getTimestamp("createdAt"),
                    updatedAt = doc.getTimestamp("updatedAt"),
                )
            }

            val looks = looksSnap.documents.mapNotNull { doc ->
                val title = doc.getString("title").orEmpty().trim()
                if (title.isBlank()) return@mapNotNull null
                val rawIds = doc.get("itemIds") as? List<*>
                val itemIds = rawIds?.mapNotNull { it as? String }.orEmpty()
                SavedLook(
                    id = doc.id,
                    title = title,
                    occasion = doc.getString("occasion").orEmpty(),
                    itemIds = itemIds,
                    favorite = doc.getBoolean("favorite") ?: false,
                    favoritedAt = doc.getTimestamp("favoritedAt"),
                    createdAt = doc.getTimestamp("createdAt"),
                    updatedAt = doc.getTimestamp("updatedAt"),
                )
            }

            items to looks
        } catch (e: Exception) {
            Log.w(TAG, "Offline cache read skipped: ${e.message}")
            emptyList<ClothingItem>() to emptyList()
        }
    }

    private data class ChosenSignal(
        val signalIndex: Int,
        val type: NudgeSignalType,
        val templateVars: Map<String, String>,
        val aiSummary: String,
        val targetType: String,
        val targetId: String?,
    )

    private suspend fun pickSignal(
        items: List<ClothingItem>,
        looks: List<SavedLook>,
        settings: NotificationSettings,
    ): ChosenSignal? {
        val nowMs = System.currentTimeMillis()
        val signals = NudgeSignalType.entries
        val startIdx = settings.lastSignalIndex % signals.size

        for (offset in signals.indices) {
            val idx = (startIdx + offset) % signals.size
            val candidate = when (signals[idx]) {
                NudgeSignalType.IGNORED_PIECE -> buildIgnoredPieceSignal(idx, items, looks, nowMs)
                NudgeSignalType.FAVORITE_LOOK -> buildFavoriteLookSignal(idx, looks)
                NudgeSignalType.WEATHER -> buildWeatherSignal(idx, settings)
                NudgeSignalType.DAY_OF_WEEK -> buildDayOfWeekSignal(idx)
                NudgeSignalType.CLOSET_STATS -> buildClosetStatsSignal(idx, items, looks)
            }
            if (candidate != null) return candidate
        }
        return buildDayOfWeekSignal(NudgeSignalType.DAY_OF_WEEK.ordinal)
    }

    private fun buildIgnoredPieceSignal(
        idx: Int,
        items: List<ClothingItem>,
        looks: List<SavedLook>,
        nowMs: Long,
    ): ChosenSignal? {
        val latestLookByItem = mutableMapOf<String, Long>()
        for (look in looks) {
            val lookTs = maxOf(
                look.createdAt?.toDate()?.time ?: 0L,
                look.favoritedAt?.toDate()?.time ?: 0L,
                look.updatedAt?.toDate()?.time ?: 0L,
            )
            for (itemId in look.itemIds) {
                val prev = latestLookByItem[itemId] ?: 0L
                if (lookTs > prev) latestLookByItem[itemId] = lookTs
            }
        }

        val thresholdMs = TimeUnit.DAYS.toMillis(IGNORED_DAYS_THRESHOLD)
        val ignored = items.mapNotNull { item ->
            val lastUsed = maxOf(
                item.createdAt?.toDate()?.time ?: 0L,
                item.updatedAt?.toDate()?.time ?: 0L,
                latestLookByItem[item.id] ?: 0L,
            )
            if (lastUsed <= 0L) return@mapNotNull null
            val ageMs = nowMs - lastUsed
            if (ageMs >= thresholdMs) item to TimeUnit.MILLISECONDS.toDays(ageMs).toInt() else null
        }.maxByOrNull { it.second } ?: return null

        val (item, days) = ignored
        val shortName = item.name.take(26)
        return ChosenSignal(
            signalIndex = idx,
            type = NudgeSignalType.IGNORED_PIECE,
            templateVars = mapOf("item" to shortName, "days" to days.toString()),
            aiSummary = "Signal: Ignored wardrobe piece. Piece: \"$shortName\" (${item.category}). Not used for $days days.",
            targetType = NotificationChannels.TARGET_ITEM,
            targetId = item.id,
        )
    }

    private fun buildFavoriteLookSignal(idx: Int, looks: List<SavedLook>): ChosenSignal? {
        val favorites = looks.filter { it.favorite }
        val pool = if (favorites.isNotEmpty()) favorites else looks
        if (pool.isEmpty()) return null
        val picked = pool[Random.nextInt(pool.size)]
        val shortLook = picked.title.take(28)
        return ChosenSignal(
            signalIndex = idx,
            type = NudgeSignalType.FAVORITE_LOOK,
            templateVars = mapOf("look" to shortLook),
            aiSummary = "Signal: Remind user of a favorite saved outfit named \"$shortLook\".",
            targetType = NotificationChannels.TARGET_LOOK,
            targetId = picked.id,
        )
    }

    private suspend fun buildWeatherSignal(idx: Int, settings: NotificationSettings): ChosenSignal? {
        val weatherState = runCatching {
            com.example.weather.WeatherPreferencesStore(applicationContext).read()
        }.getOrNull()
        val snapshot = resolveWeatherSnapshot(weatherState) ?: return null
        val city = snapshot.city.take(20)
        return ChosenSignal(
            signalIndex = idx,
            type = NudgeSignalType.WEATHER,
            templateVars = mapOf(
                "city" to city,
                "temp" to snapshot.tempMaxC.toString(),
                "rain" to snapshot.rainChancePct.toString(),
            ),
            aiSummary = "Signal: Today's weather in $city is max ${snapshot.tempMaxC}°C with ${snapshot.rainChancePct}% rain chance.",
            targetType = NotificationChannels.TARGET_TODAY,
            targetId = null,
        )
    }

    private suspend fun resolveWeatherSnapshot(
        stored: com.example.weather.StoredWeatherState?,
    ): WeatherSnapshot? {
        if (stored == null) return null
        val selection = stored.selection
        val coords = when {
            selection.mode == com.example.weather.WeatherMode.CUSTOM_CITY &&
                !selection.latitude.isNaN() && !selection.longitude.isNaN() -> {
                Triple(selection.cityName, selection.latitude, selection.longitude)
            }
            stored.deviceLocation.hasCoordinates -> {
                val city = stored.cachedForecast?.cityName?.ifBlank { "your area" } ?: "your area"
                Triple(city, stored.deviceLocation.latitude, stored.deviceLocation.longitude)
            }
            stored.cachedForecast != null &&
                !stored.cachedForecast.latitude.isNaN() && !stored.cachedForecast.longitude.isNaN() -> {
                Triple(
                    stored.cachedForecast.cityName,
                    stored.cachedForecast.latitude,
                    stored.cachedForecast.longitude,
                )
            }
            else -> null
        } ?: return null

        val live = WeatherClient.fetchTodayWeatherForLocation(coords.first, coords.second, coords.third)
        if (live != null) return live

        // Fallback to cached Today forecast if offline
        val cachedToday = stored.cachedForecast?.daily?.firstOrNull() ?: return null
        return WeatherSnapshot(
            city = stored.cachedForecast.cityName.ifBlank { coords.first.ifBlank { "your area" } },
            tempMaxC = kotlin.math.round(cachedToday.tempMaxC).toInt(),
            rainChancePct = cachedToday.precipitationProbabilityMaxPct,
        )
    }

    private fun buildDayOfWeekSignal(idx: Int): ChosenSignal {
        val dayName = SimpleDateFormat("EEEE", Locale.getDefault()).format(Calendar.getInstance().time)
        return ChosenSignal(
            signalIndex = idx,
            type = NudgeSignalType.DAY_OF_WEEK,
            templateVars = mapOf("day" to dayName),
            aiSummary = "Signal: Morning outfit vibe check for $dayName.",
            targetType = NotificationChannels.TARGET_TODAY,
            targetId = null,
        )
    }

    private fun buildClosetStatsSignal(
        idx: Int,
        items: List<ClothingItem>,
        looks: List<SavedLook>,
    ): ChosenSignal {
        val topEntry = items.groupingBy { it.category }.eachCount().maxByOrNull { it.value }
        val topCategory = topEntry?.key?.lowercase() ?: "top"
        val topCount = topEntry?.value ?: items.size
        return ChosenSignal(
            signalIndex = idx,
            type = NudgeSignalType.CLOSET_STATS,
            templateVars = mapOf(
                "count" to items.size.toString(),
                "looks" to looks.size.toString(),
                "topCategory" to topCategory,
                "topCount" to topCount.toString(),
            ),
            aiSummary = "Signal: Closet stats. User owns ${items.size} items, ${looks.size} saved looks, mostly $topCategory ($topCount pieces).",
            targetType = NotificationChannels.TARGET_TODAY,
            targetId = null,
        )
    }

    private fun postNudgeNotification(
        title: String,
        body: String,
        targetType: String,
        targetId: String?,
    ) {
        val (safeTitle, safeBody) = NudgePhraseBank.enforceLimits(title, body)
        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationChannels.EXTRA_TARGET_TYPE, targetType)
            when (targetType) {
                NotificationChannels.TARGET_ITEM -> putExtra(NotificationChannels.EXTRA_ITEM_ID, targetId)
                NotificationChannels.TARGET_LOOK -> putExtra(NotificationChannels.EXTRA_LOOK_ID, targetId)
            }
        }
        val openPending = PendingIntent.getActivity(
            applicationContext,
            NotificationChannels.NUDGE_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val styleMeIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationChannels.EXTRA_TARGET_TYPE, NotificationChannels.TARGET_TODAY)
        }
        val styleMePending = PendingIntent.getActivity(
            applicationContext,
            NotificationChannels.NUDGE_NOTIFICATION_ID + 1,
            styleMeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notTodayIntent = Intent(applicationContext, NudgeDismissReceiver::class.java).apply {
            action = NotificationChannels.ACTION_NOT_TODAY
            putExtra(NotificationChannels.EXTRA_NOTIFICATION_ID, NotificationChannels.NUDGE_NOTIFICATION_ID)
        }
        val notTodayPending = PendingIntent.getBroadcast(
            applicationContext,
            NotificationChannels.NUDGE_NOTIFICATION_ID + 2,
            notTodayIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val accent = ContextCompat.getColor(applicationContext, R.color.notification_accent)
        val notification = NotificationCompat.Builder(applicationContext, NotificationChannels.CHANNEL_NUDGES)
            .setSmallIcon(R.drawable.ic_stat_closet)
            .setColor(accent)
            .setContentTitle(safeTitle)
            .setContentText(safeBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "Style me", styleMePending)
            .addAction(0, "Not today", notTodayPending)
            .build()

        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager?.notify(NotificationChannels.NUDGE_NOTIFICATION_ID, notification)
    }

    companion object {
        private const val TAG = "NudgeWorker"
        private const val IGNORED_DAYS_THRESHOLD = 21L
        private const val TONE_RULES =
            "Tone: dry, witty, warm, relatable Indian Gen Z/millennial wardrobe humor. " +
                "Max 1 emoji total. Never mention body shape, weight, profanity, politics, or religion. " +
                "Title must be <= 40 characters. Body must be <= 110 characters."
    }
}
