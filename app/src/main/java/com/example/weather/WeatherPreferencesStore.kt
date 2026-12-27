package com.example.weather

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.weatherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "closet_weather",
)

data class StoredDeviceLocation(
    val latitude: Double = Double.NaN,
    val longitude: Double = Double.NaN,
    val countryCode: String = "",
    val region: String = "",
) {
    val hasCoordinates: Boolean
        get() = !latitude.isNaN() && !longitude.isNaN()
}

data class StoredWeatherState(
    val selection: WeatherSelection = WeatherSelection(),
    val cachedForecast: WeatherForecast? = null,
    val deviceLocation: StoredDeviceLocation = StoredDeviceLocation(),
)

class WeatherPreferencesStore(context: Context) {
    private val dataStore = context.applicationContext.weatherDataStore

    private object Keys {
        val MODE = stringPreferencesKey("weather_mode")
        val CITY_NAME = stringPreferencesKey("weather_city_name")
        val REGION = stringPreferencesKey("weather_region")
        val COUNTRY = stringPreferencesKey("weather_country")
        val LATITUDE = doublePreferencesKey("weather_latitude")
        val LONGITUDE = doublePreferencesKey("weather_longitude")
        val DATE_OFFSET = intPreferencesKey("weather_date_offset")
        val MANUAL_TEXT = stringPreferencesKey("weather_manual_text")
        val ASKED_LOCATION = booleanPreferencesKey("asked_location_permission")

        val CACHE_JSON = stringPreferencesKey("cache_forecast_json")
        val CACHE_CITY = stringPreferencesKey("cache_forecast_city")
        val CACHE_LAT = doublePreferencesKey("cache_forecast_lat")
        val CACHE_LON = doublePreferencesKey("cache_forecast_lon")
        val CACHE_FETCHED_AT = longPreferencesKey("cache_forecast_fetched_at")

        val DEVICE_LAT = doublePreferencesKey("device_latitude")
        val DEVICE_LON = doublePreferencesKey("device_longitude")
        val DEVICE_COUNTRY_CODE = stringPreferencesKey("device_country_code")
        val DEVICE_REGION = stringPreferencesKey("device_region")
    }

    val stateFlow: Flow<StoredWeatherState> = dataStore.data.map { prefs ->
        val selection = WeatherSelection(
            mode = WeatherMode.fromKey(prefs[Keys.MODE]),
            cityName = prefs[Keys.CITY_NAME].orEmpty(),
            region = prefs[Keys.REGION].orEmpty(),
            country = prefs[Keys.COUNTRY].orEmpty(),
            latitude = prefs[Keys.LATITUDE] ?: Double.NaN,
            longitude = prefs[Keys.LONGITUDE] ?: Double.NaN,
            dateOffsetDays = (prefs[Keys.DATE_OFFSET] ?: 0).coerceIn(0, LiveWeatherClient.MAX_FORECAST_DAY_OFFSET),
            manualText = prefs[Keys.MANUAL_TEXT].orEmpty(),
            askedLocationPermission = prefs[Keys.ASKED_LOCATION] ?: false,
        )

        val cacheJson = prefs[Keys.CACHE_JSON].orEmpty()
        val cacheCity = prefs[Keys.CACHE_CITY].orEmpty()
        val cacheLat = prefs[Keys.CACHE_LAT] ?: Double.NaN
        val cacheLon = prefs[Keys.CACHE_LON] ?: Double.NaN
        val cacheAt = prefs[Keys.CACHE_FETCHED_AT] ?: 0L
        val cachedForecast = if (cacheJson.isNotBlank() && !cacheLat.isNaN() && !cacheLon.isNaN() && cacheAt > 0L) {
            LiveWeatherClient.parseForecastJson(
                json = cacheJson,
                cityName = cacheCity,
                latitude = cacheLat,
                longitude = cacheLon,
                fetchedAtMs = cacheAt,
            )
        } else {
            null
        }

        val deviceLocation = StoredDeviceLocation(
            latitude = prefs[Keys.DEVICE_LAT] ?: Double.NaN,
            longitude = prefs[Keys.DEVICE_LON] ?: Double.NaN,
            countryCode = prefs[Keys.DEVICE_COUNTRY_CODE].orEmpty(),
            region = prefs[Keys.DEVICE_REGION].orEmpty(),
        )

        StoredWeatherState(
            selection = selection,
            cachedForecast = cachedForecast,
            deviceLocation = deviceLocation,
        )
    }

    suspend fun read(): StoredWeatherState = stateFlow.first()

    suspend fun setAskedLocationPermission(asked: Boolean) {
        dataStore.edit { it[Keys.ASKED_LOCATION] = asked }
    }

    suspend fun selectAutoMode(dateOffsetDays: Int = 0) {
        dataStore.edit {
            it[Keys.MODE] = WeatherMode.AUTO.key
            it[Keys.DATE_OFFSET] = dateOffsetDays.coerceIn(0, LiveWeatherClient.MAX_FORECAST_DAY_OFFSET)
        }
    }

    suspend fun selectCustomCity(city: CitySearchResult, dateOffsetDays: Int) {
        dataStore.edit {
            it[Keys.MODE] = WeatherMode.CUSTOM_CITY.key
            it[Keys.CITY_NAME] = city.name
            it[Keys.REGION] = city.region
            it[Keys.COUNTRY] = city.country
            it[Keys.LATITUDE] = city.latitude
            it[Keys.LONGITUDE] = city.longitude
            it[Keys.DATE_OFFSET] = dateOffsetDays.coerceIn(0, LiveWeatherClient.MAX_FORECAST_DAY_OFFSET)
        }
    }

    suspend fun setDateOffset(offsetDays: Int) {
        dataStore.edit {
            it[Keys.DATE_OFFSET] = offsetDays.coerceIn(0, LiveWeatherClient.MAX_FORECAST_DAY_OFFSET)
        }
    }

    suspend fun setManualWeather(text: String) {
        dataStore.edit {
            it[Keys.MODE] = WeatherMode.MANUAL.key
            it[Keys.MANUAL_TEXT] = text.trim().take(120)
        }
    }

    suspend fun saveCachedForecast(forecast: WeatherForecast) {
        if (forecast.rawJson.isBlank()) return
        dataStore.edit {
            it[Keys.CACHE_JSON] = forecast.rawJson
            it[Keys.CACHE_CITY] = forecast.cityName
            it[Keys.CACHE_LAT] = forecast.latitude
            it[Keys.CACHE_LON] = forecast.longitude
            it[Keys.CACHE_FETCHED_AT] = forecast.fetchedAtMs
        }
    }

    suspend fun saveDeviceLocation(
        latitude: Double,
        longitude: Double,
        countryCode: String,
        region: String,
    ) {
        dataStore.edit {
            it[Keys.DEVICE_LAT] = latitude
            it[Keys.DEVICE_LON] = longitude
            it[Keys.DEVICE_COUNTRY_CODE] = countryCode.trim().uppercase()
            it[Keys.DEVICE_REGION] = region.trim()
        }
    }
}
