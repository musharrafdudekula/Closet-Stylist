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
    val nudgesEnabled: Boolean = false,
    val frequency: NudgeFrequency = NudgeFrequency.DAILY,
    val hour: Int = 8,
    val minute: Int = 30,
    val weatherCity: String = "",
    val aiNudgesEnabled: Boolean = true,
    val trendsEnabled: Boolean = true,
    val recentTemplateIds: List<String> = emptyList(),
    val emptyWardrobeNudged: Boolean = false,
    val askedFirstItemPrompt: Boolean = false,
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
        val HOUR = intPreferencesKey("hour")
        val MINUTE = intPreferencesKey("minute")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val AI_NUDGES_ENABLED = booleanPreferencesKey("ai_nudges_enabled")
        val TRENDS_ENABLED = booleanPreferencesKey("trends_enabled")
        val RECENT_TEMPLATE_IDS = stringPreferencesKey("recent_template_ids")
        val EMPTY_WARDROBE_NUDGED = booleanPreferencesKey("empty_wardrobe_nudged")
        val ASKED_FIRST_ITEM_PROMPT = booleanPreferencesKey("asked_first_item_prompt")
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
        NotificationSettings(
            nudgesEnabled = prefs[Keys.NUDGES_ENABLED] ?: false,
            frequency = NudgeFrequency.fromKey(prefs[Keys.FREQUENCY]),
            hour = (prefs[Keys.HOUR] ?: 8).coerceIn(0, 23),
            minute = (prefs[Keys.MINUTE] ?: 30).coerceIn(0, 59),
            weatherCity = prefs[Keys.WEATHER_CITY].orEmpty(),
            aiNudgesEnabled = prefs[Keys.AI_NUDGES_ENABLED] ?: true,
            trendsEnabled = prefs[Keys.TRENDS_ENABLED] ?: true,
            recentTemplateIds = recentList,
            emptyWardrobeNudged = prefs[Keys.EMPTY_WARDROBE_NUDGED] ?: false,
            askedFirstItemPrompt = prefs[Keys.ASKED_FIRST_ITEM_PROMPT] ?: false,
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

    suspend fun setTime(hour: Int, minute: Int) {
        dataStore.edit {
            it[Keys.HOUR] = hour.coerceIn(0, 23)
            it[Keys.MINUTE] = minute.coerceIn(0, 59)
        }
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
    }
}
