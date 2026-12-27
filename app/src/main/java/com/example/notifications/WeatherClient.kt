package com.example.notifications

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

data class WeatherSnapshot(
    val city: String,
    val tempMaxC: Int,
    val rainChancePct: Int,
)

object WeatherClient {
    private const val TAG = "WeatherClient"
    private const val CONNECT_TIMEOUT_MS = 6_000
    private const val READ_TIMEOUT_MS = 6_000

    suspend fun fetchTodayWeatherForLocation(
        cityName: String,
        lat: Double,
        lon: Double,
    ): WeatherSnapshot? = withContext(Dispatchers.IO) {
        if (lat.isNaN() || lon.isNaN()) return@withContext null
        val displayCity = cityName.trim().ifBlank { "your area" }
        fetchForecast(displayCity, lat, lon)
    }

    suspend fun fetchTodayWeather(
        settingsStore: NotificationSettingsStore,
        settings: NotificationSettings,
    ): WeatherSnapshot? = withContext(Dispatchers.IO) {
        val city = settings.weatherCity.trim()
        if (city.isEmpty()) return@withContext null

        val cityKey = city.lowercase()
        val coords = if (settings.hasValidCachedCoords && settings.cachedCityKey == cityKey) {
            settings.cachedLat to settings.cachedLon
        } else {
            val resolved = geocodeCity(city) ?: return@withContext null
            settingsStore.saveCityCoords(cityKey, resolved.first, resolved.second)
            resolved
        }

        fetchForecast(city, coords.first, coords.second)
    }

    private fun geocodeCity(city: String): Pair<Double, Double>? {
        return try {
            val encoded = URLEncoder.encode(city, "UTF-8")
            val url = URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&format=json")
            val body = httpGet(url) ?: return null
            val results = JSONObject(body).optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            val first = results.optJSONObject(0) ?: return null
            val lat = first.optDouble("latitude", Double.NaN)
            val lon = first.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) null else lat to lon
        } catch (e: Exception) {
            Log.w(TAG, "Geocoding failed for city: ${e.message}")
            null
        }
    }

    private fun fetchForecast(city: String, lat: Double, lon: Double): WeatherSnapshot? {
        return try {
            val url = URL(
                "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$lat&longitude=$lon" +
                    "&daily=temperature_2m_max,precipitation_probability_max" +
                    "&forecast_days=1&timezone=auto",
            )
            val body = httpGet(url) ?: return null
            val daily = JSONObject(body).optJSONObject("daily") ?: return null
            val temps = daily.optJSONArray("temperature_2m_max") ?: return null
            val rains = daily.optJSONArray("precipitation_probability_max")
            if (temps.length() == 0) return null
            val tempMax = temps.optDouble(0, Double.NaN)
            if (tempMax.isNaN()) return null
            val rainPct = if (rains != null && rains.length() > 0 && !rains.isNull(0)) {
                rains.optDouble(0, 0.0).roundToInt().coerceIn(0, 100)
            } else {
                0
            }
            WeatherSnapshot(
                city = city,
                tempMaxC = tempMax.roundToInt(),
                rainChancePct = rainPct,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Forecast fetch failed: ${e.message}")
            null
        }
    }

    private fun httpGet(url: URL): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            conn?.disconnect()
        }
    }
}
