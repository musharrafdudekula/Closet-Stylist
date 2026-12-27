package com.example.notifications

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.notificationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "closet_notifications",
)

enum class NudgeFrequency(val key: String) {
    DAILY("daily"),
    THREE_PER_WEEK("three_per_week");

    companion object {
        fun fromKey(key: String?): NudgeFrequency =
            entries.firstOrNull { it.key == key } ?: DAILY
    }
}

data class NotificationSettings(
    val nudgesEnabled: Boolean = true,
    val frequency: NudgeFrequency = NudgeFrequency.DAILY,
    val smartHour: Int = SmartNudgePlanner.DEFAULT_HOUR,
    val smartMinute: Int = SmartNudgePlanner.DEFAULT_MINUTE,
    val smartActiveWeekdays: Set<Int> = SmartNudgePlanner.DEFAULT_ACTIVE_WEEKDAYS,
    val smartPersonalized: Boolean = false,
    val smartActiveDays: Int = 0,
    val activityBuckets: List<ActivityBucket> = emptyList(),
    val weatherCity: String = "",
    val aiNudgesEnabled: Boolean = true,
    val trendsEnabled: Boolean = true,
    val recentTemplateIds: List<String> = emptyList(),
    val emptyWardrobeNudged: Boolean = false,
    val askedFirstItemPrompt: Boolean = false,
    val askedPostSignUpPrompt: Boolean = false,
    val permissionDenied: Boolean = false,
    val lastSignalIndex: Int = 0,
    val cachedCityKey: String = "",
    val cachedLat: Double = Double.NaN,
    val cachedLon: Double = Double.NaN,
) {
    val hasValidCachedCoords: Boolean
        get() = cachedCityKey.isNotBlank() && !cachedLat.isNaN() && !cachedLon.isNaN()
}

class NotificationSettingsStore(context: Context) {
    private val dataStore = context.applicationContext.notificationDataStore

    private object Keys {
        val NUDGES_ENABLED = booleanPreferencesKey("nudges_enabled")
        val FREQUENCY = stringPreferencesKey("frequency")
        // Legacy manual time keys — read nowhere, cleaned up on write so old manual times are ignored.
        val LEGACY_HOUR = intPreferencesKey("hour")
        val LEGACY_MINUTE = intPreferencesKey("minute")
        val ACTIVITY_LOG = stringPreferencesKey("local_activity_log")
        val SMART_HOUR = intPreferencesKey("smart_nudge_hour")
        val SMART_MINUTE = intPreferencesKey("smart_nudge_minute")
        val SMART_WEEKDAYS = stringPreferencesKey("smart_active_weekdays")
        val SMART_PERSONALIZED = booleanPreferencesKey("smart_is_personalized")
        val SMART_ACTIVE_DAYS = intPreferencesKey("smart_active_days")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val AI_NUDGES_ENABLED = booleanPreferencesKey("ai_nudges_enabled")
        val TRENDS_ENABLED = booleanPreferencesKey("trends_enabled")
        val RECENT_TEMPLATE_IDS = stringPreferencesKey("recent_template_ids")
        val EMPTY_WARDROBE_NUDGED = booleanPreferencesKey("empty_wardrobe_nudged")
        val ASKED_FIRST_ITEM_PROMPT = booleanPreferencesKey("asked_first_item_prompt")
        val ASKED_POST_SIGN_UP_PROMPT = booleanPreferencesKey("asked_post_sign_up_prompt")
        val PERMISSION_DENIED = booleanPreferencesKey("permission_denied")
        val LAST_SIGNAL_INDEX = intPreferencesKey("last_signal_index")
        val CACHED_CITY_KEY = stringPreferencesKey("cached_city_key")
        val CACHED_LAT = doublePreferencesKey("cached_lat")
        val CACHED_LON = doublePreferencesKey("cached_lon")
    }

    val settingsFlow: Flow<NotificationSettings> = dataStore.data.map { prefs ->
        val rawRecent = prefs[Keys.RECENT_TEMPLATE_IDS].orEmpty()
        val recentList = if (rawRecent.isBlank()) {
            emptyList()
        } else {
            rawRecent.split(",").map { it.trim() }.filter { it.isNotEmpty() }.takeLast(MAX_RECENT_TEMPLATES)
        }
        val buckets = SmartNudgePlanner.decodeBuckets(prefs[Keys.ACTIVITY_LOG].orEmpty())
        val fallbackMinutes = SmartNudgePlanner.clampToAllowedMinutes(
            (prefs[Keys.SMART_HOUR] ?: SmartNudgePlanner.DEFAULT_HOUR) * 60 +
                (prefs[Keys.SMART_MINUTE] ?: SmartNudgePlanner.DEFAULT_MINUTE),
        )
        NotificationSettings(
            nudgesEnabled = resolveNudgesEnabled(prefs[Keys.NUDGES_ENABLED]),
            frequency = NudgeFrequency.fromKey(prefs[Keys.FREQUENCY]),
            smartHour = fallbackMinutes / 60,
            smartMinute = fallbackMinutes % 60,
            smartActiveWeekdays = SmartNudgePlanner.decodeWeekdays(prefs[Keys.SMART_WEEKDAYS].orEmpty()),
            smartPersonalized = prefs[Keys.SMART_PERSONALIZED] ?: false,
            smartActiveDays = (prefs[Keys.SMART_ACTIVE_DAYS] ?: 0).coerceAtLeast(0),
            activityBuckets = buckets,
            weatherCity = prefs[Keys.WEATHER_CITY].orEmpty(),
            aiNudgesEnabled = prefs[Keys.AI_NUDGES_ENABLED] ?: true,
            trendsEnabled = prefs[Keys.TRENDS_ENABLED] ?: true,
            recentTemplateIds = recentList,
            emptyWardrobeNudged = prefs[Keys.EMPTY_WARDROBE_NUDGED] ?: false,
            askedFirstItemPrompt = prefs[Keys.ASKED_FIRST_ITEM_PROMPT] ?: false,
            askedPostSignUpPrompt = prefs[Keys.ASKED_POST_SIGN_UP_PROMPT] ?: false,
            permissionDenied = prefs[Keys.PERMISSION_DENIED] ?: false,
            lastSignalIndex = (prefs[Keys.LAST_SIGNAL_INDEX] ?: 0).coerceAtLeast(0),
            cachedCityKey = prefs[Keys.CACHED_CITY_KEY].orEmpty(),
            cachedLat = prefs[Keys.CACHED_LAT] ?: Double.NaN,
            cachedLon = prefs[Keys.CACHED_LON] ?: Double.NaN,
        )
    }

    suspend fun read(): NotificationSettings = settingsFlow.first()

    suspend fun setNudgesEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.NUDGES_ENABLED] = enabled }
    }

    suspend fun setFrequency(frequency: NudgeFrequency) {
        dataStore.edit { it[Keys.FREQUENCY] = frequency.key }
    }

    /**
     * Records a foreground app open on-device only, prunes entries older than 30 days,
     * removes any legacy manual time keys, and updates the cached smart schedule.
     */
    suspend fun recordAppOpen(nowMillis: Long = System.currentTimeMillis()) {
        dataStore.edit { prefs ->
            val current = SmartNudgePlanner.decodeBuckets(prefs[Keys.ACTIVITY_LOG].orEmpty())
            val updated = SmartNudgePlanner.recordForegroundOpen(current, nowMillis)
            val schedule = SmartNudgePlanner.computeSmartSchedule(updated, nowMillis)
            prefs[Keys.ACTIVITY_LOG] = SmartNudgePlanner.encodeBuckets(updated)
            prefs[Keys.SMART_HOUR] = schedule.hour
            prefs[Keys.SMART_MINUTE] = schedule.minute
            prefs[Keys.SMART_WEEKDAYS] = SmartNudgePlanner.encodeWeekdays(schedule.activeWeekdays)
            prefs[Keys.SMART_PERSONALIZED] = schedule.isPersonalized
            prefs[Keys.SMART_ACTIVE_DAYS] = schedule.activeDaysCount
            prefs.remove(Keys.LEGACY_HOUR)
            prefs.remove(Keys.LEGACY_MINUTE)
        }
    }

    /**
     * Prunes >30-day local activity buckets and recomputes today's smart nudge schedule.
     */
    suspend fun recalculateSmartSchedule(nowMillis: Long = System.currentTimeMillis()): NotificationSettings {
        dataStore.edit { prefs ->
            val current = SmartNudgePlanner.decodeBuckets(prefs[Keys.ACTIVITY_LOG].orEmpty())
            val pruned = SmartNudgePlanner.pruneOldBuckets(current, nowMillis)
            val schedule = SmartNudgePlanner.computeSmartSchedule(pruned, nowMillis)
            prefs[Keys.ACTIVITY_LOG] = SmartNudgePlanner.encodeBuckets(pruned)
            prefs[Keys.SMART_HOUR] = schedule.hour
            prefs[Keys.SMART_MINUTE] = schedule.minute
            prefs[Keys.SMART_WEEKDAYS] = SmartNudgePlanner.encodeWeekdays(schedule.activeWeekdays)
            prefs[Keys.SMART_PERSONALIZED] = schedule.isPersonalized
            prefs[Keys.SMART_ACTIVE_DAYS] = schedule.activeDaysCount
            prefs.remove(Keys.LEGACY_HOUR)
            prefs.remove(Keys.LEGACY_MINUTE)
        }
        return read()
    }

    suspend fun setWeatherCity(city: String) {
        val trimmed = city.trim().take(60)
        dataStore.edit {
            val prev = it[Keys.WEATHER_CITY].orEmpty()
            it[Keys.WEATHER_CITY] = trimmed
            if (!prev.equals(trimmed, ignoreCase = true)) {
                it[Keys.CACHED_CITY_KEY] = ""
                it.remove(Keys.CACHED_LAT)
                it.remove(Keys.CACHED_LON)
            }
        }
    }

    suspend fun setAiNudgesEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AI_NUDGES_ENABLED] = enabled }
    }

    suspend fun setTrendsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.TRENDS_ENABLED] = enabled }
    }

    suspend fun recordTemplateId(id: String) {
        if (id.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_TEMPLATE_IDS].orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != id }
            val updated = (current + id).takeLast(MAX_RECENT_TEMPLATES)
            prefs[Keys.RECENT_TEMPLATE_IDS] = updated.joinToString(",")
        }
    }

    suspend fun setEmptyWardrobeNudged(nudged: Boolean) {
        dataStore.edit { it[Keys.EMPTY_WARDROBE_NUDGED] = nudged }
    }

    suspend fun setAskedFirstItemPrompt(asked: Boolean) {
        dataStore.edit { it[Keys.ASKED_FIRST_ITEM_PROMPT] = asked }
    }

    suspend fun setAskedPostSignUpPrompt(asked: Boolean) {
        dataStore.edit { it[Keys.ASKED_POST_SIGN_UP_PROMPT] = asked }
    }

    suspend fun setPermissionDenied(denied: Boolean) {
        dataStore.edit { it[Keys.PERMISSION_DENIED] = denied }
    }

    suspend fun setLastSignalIndex(index: Int) {
        dataStore.edit { it[Keys.LAST_SIGNAL_INDEX] = index.coerceAtLeast(0) }
    }

    suspend fun saveCityCoords(cityKey: String, lat: Double, lon: Double) {
        dataStore.edit {
            it[Keys.CACHED_CITY_KEY] = cityKey.trim().lowercase()
            it[Keys.CACHED_LAT] = lat
            it[Keys.CACHED_LON] = lon
        }
    }

    companion object {
        const val MAX_RECENT_TEMPLATES = 20

        /**
         * New accounts and existing users who never changed this preference default to ON.
         * Users who explicitly turned it OFF keep their saved false value.
         */
        fun resolveNudgesEnabled(storedValue: Boolean?): Boolean = storedValue ?: true

        fun shouldShowPostSignUpNotificationPrompt(
            isAndroid13Plus: Boolean,
            hasPermission: Boolean,
            settings: NotificationSettings,
        ): Boolean =
            isAndroid13Plus &&
                !hasPermission &&
                settings.nudgesEnabled &&
                !settings.askedPostSignUpPrompt &&
                !settings.askedFirstItemPrompt
    }
}
