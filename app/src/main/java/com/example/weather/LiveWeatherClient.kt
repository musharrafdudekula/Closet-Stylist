package com.example.weather

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

enum class WeatherMode(val key: String) {
    AUTO("auto"),
    CUSTOM_CITY("custom_city"),
    MANUAL("manual");

    companion object {
        fun fromKey(key: String?): WeatherMode =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

enum class WeatherIconKind {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    DRIZZLE,
    RAIN,
    SNOW,
    THUNDERSTORM,
}

data class WeatherCondition(
    val label: String,
    val icon: WeatherIconKind,
)

data class CitySearchResult(
    val name: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
) {
    val displayLabel: String
        get() = listOf(name, region, country)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(", ")
}

data class CurrentWeather(
    val tempC: Double,
    val feelsLikeC: Double,
    val humidityPct: Int,
    val precipitationMm: Double,
    val weatherCode: Int,
    val windSpeedKmh: Double,
)

data class DailyForecast(
    val dateIso: String,
    val weatherCode: Int,
    val tempMaxC: Double,
    val tempMinC: Double,
    val precipitationProbabilityMaxPct: Int,
    val uvIndexMax: Double,
)

data class WeatherForecast(
    val cityName: String,
    val latitude: Double,
    val longitude: Double,
    val current: CurrentWeather,
    val daily: List<DailyForecast>,
    val fetchedAtMs: Long,
    val rawJson: String = "",
)

data class WeatherSelection(
    val mode: WeatherMode = WeatherMode.AUTO,
    val cityName: String = "",
    val region: String = "",
    val country: String = "",
    val latitude: Double = Double.NaN,
    val longitude: Double = Double.NaN,
    val dateOffsetDays: Int = 0,
    val manualText: String = "",
    val askedLocationPermission: Boolean = false,
) {
    val isCustom: Boolean
        get() = mode != WeatherMode.AUTO || dateOffsetDays > 0

    val hasCoords: Boolean
        get() = !latitude.isNaN() && !longitude.isNaN()
}

data class WeatherUiState(
    val selection: WeatherSelection = WeatherSelection(),
    val forecast: WeatherForecast? = null,
    val isLoading: Boolean = false,
    val isFromCache: Boolean = false,
    val isOffline: Boolean = false,
    val errorMessage: String? = null,
    val locationPermissionGranted: Boolean = false,
    val citySuggestions: List<CitySearchResult> = emptyList(),
    val citySearchLoading: Boolean = false,
    val citySearchError: String? = null,
) {
    val badgeLabel: String
        get() = if (selection.isCustom) "Custom" else "Auto"

    val summaryText: String?
        get() = when (selection.mode) {
            WeatherMode.MANUAL -> selection.manualText.trim().ifBlank { null }
            WeatherMode.AUTO, WeatherMode.CUSTOM_CITY -> forecast?.let {
                LiveWeatherClient.formatDisplaySummary(it, selection.dateOffsetDays)
            }
        }

    val stylistPromptText: String?
        get() = when (selection.mode) {
            WeatherMode.MANUAL -> selection.manualText.trim().ifBlank { null }
            WeatherMode.AUTO, WeatherMode.CUSTOM_CITY -> forecast?.let {
                LiveWeatherClient.formatStylistPrompt(it, selection.dateOffsetDays)
            }
        }

    val shortConditionLabel: String?
        get() = when (selection.mode) {
            WeatherMode.MANUAL -> selection.manualText.trim().ifBlank { null }
            WeatherMode.AUTO, WeatherMode.CUSTOM_CITY -> forecast?.let {
                val day = it.daily.getOrNull(selection.dateOffsetDays.coerceIn(0, (it.daily.size - 1).coerceAtLeast(0)))
                val code = if (selection.dateOffsetDays == 0) it.current.weatherCode else (day?.weatherCode ?: it.current.weatherCode)
                LiveWeatherClient.mapWeatherCode(code).label
            }
        }

    val activeIcon: WeatherIconKind?
        get() = when (selection.mode) {
            WeatherMode.MANUAL -> null
            WeatherMode.AUTO, WeatherMode.CUSTOM_CITY -> forecast?.let {
                val day = it.daily.getOrNull(selection.dateOffsetDays.coerceIn(0, (it.daily.size - 1).coerceAtLeast(0)))
                val code = if (selection.dateOffsetDays == 0) it.current.weatherCode else (day?.weatherCode ?: it.current.weatherCode)
                LiveWeatherClient.mapWeatherCode(code).icon
            }
        }
}

object LiveWeatherClient {
    private const val TAG = "LiveWeatherClient"
    private const val CONNECT_TIMEOUT_MS = 7_000
    private const val READ_TIMEOUT_MS = 7_000
    const val OPEN_METEO_URL = "https://open-meteo.com/"
    const val CACHE_TTL_MS = 30L * 60L * 1000L // 30 minutes
    const val MAX_FORECAST_DAY_OFFSET = 15

    fun isCacheFresh(fetchedAtMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (fetchedAtMs <= 0L) return false
        val age = nowMs - fetchedAtMs
        return age in 0L..CACHE_TTL_MS
    }

    fun mapWeatherCode(code: Int): WeatherCondition = when (code) {
        0 -> WeatherCondition("Clear", WeatherIconKind.CLEAR)
        1, 2 -> WeatherCondition("Partly cloudy", WeatherIconKind.PARTLY_CLOUDY)
        3 -> WeatherCondition("Cloudy", WeatherIconKind.CLOUDY)
        45, 48 -> WeatherCondition("Foggy", WeatherIconKind.FOG)
        51, 53, 55, 56, 57 -> WeatherCondition("Drizzle", WeatherIconKind.DRIZZLE)
        61, 63, 65, 66, 67 -> WeatherCondition("Rain", WeatherIconKind.RAIN)
        71, 73, 75, 77, 85, 86 -> WeatherCondition("Snow", WeatherIconKind.SNOW)
        80, 81, 82 -> WeatherCondition("Showers", WeatherIconKind.RAIN)
        95, 96, 99 -> WeatherCondition("Thunderstorm", WeatherIconKind.THUNDERSTORM)
        else -> WeatherCondition("Cloudy", WeatherIconKind.CLOUDY)
    }

    fun formatDisplaySummary(
        forecast: WeatherForecast,
        dateOffsetDays: Int,
    ): String {
        val safeCity = forecast.cityName.ifBlank { "Local" }
        val day = forecast.daily.getOrNull(dateOffsetDays.coerceIn(0, (forecast.daily.size - 1).coerceAtLeast(0)))

        return if (dateOffsetDays <= 0) {
            val cur = forecast.current
            val cond = mapWeatherCode(cur.weatherCode).label
            val rainPct = day?.precipitationProbabilityMaxPct ?: 0
            val descriptor = if (cur.humidityPct >= 70 && cond in setOf("Clear", "Partly cloudy", "Cloudy")) {
                "Humid"
            } else {
                cond
            }
            val rainPart = if (rainPct > 0 || cur.precipitationMm > 0.0) ", $rainPct% rain" else ""
            "$safeCity · ${cur.tempC.roundToInt()}°C, feels ${cur.feelsLikeC.roundToInt()}°C · $descriptor$rainPart"
        } else if (day != null) {
            val cond = mapWeatherCode(day.weatherCode).label
            val dayLabel = formatShortDate(day.dateIso)
            val rainPart = if (day.precipitationProbabilityMaxPct > 0) ", ${day.precipitationProbabilityMaxPct}% rain" else ""
            "$safeCity · $dayLabel · ${day.tempMinC.roundToInt()}–${day.tempMaxC.roundToInt()}°C · $cond$rainPart"
        } else {
            "$safeCity · ${forecast.current.tempC.roundToInt()}°C"
        }
    }

    fun formatStylistPrompt(
        forecast: WeatherForecast,
        dateOffsetDays: Int,
    ): String {
        val safeCity = forecast.cityName.ifBlank { "Local" }
        val safeOffset = dateOffsetDays.coerceIn(0, (forecast.daily.size - 1).coerceAtLeast(0))
        val day = forecast.daily.getOrNull(safeOffset)
        val cur = forecast.current

        return buildString {
            append("City: $safeCity")
            if (day != null) {
                val dateNote = if (safeOffset == 0) "${day.dateIso} (today)" else day.dateIso
                append(", Date: $dateNote")
            }
            if (safeOffset == 0) {
                val cond = mapWeatherCode(cur.weatherCode).label
                append(", Condition: $cond")
                append(", Temp: ${cur.tempC.roundToInt()}°C")
                append(", Feels like: ${cur.feelsLikeC.roundToInt()}°C")
                append(", Humidity: ${cur.humidityPct}%")
                append(", Wind: ${cur.windSpeedKmh.roundToInt()} km/h")
                if (day != null) {
                    append(", High/Low: ${day.tempMaxC.roundToInt()}°C/${day.tempMinC.roundToInt()}°C")
                    append(", Rain chance: ${day.precipitationProbabilityMaxPct}%")
                    append(", UV index max: ${formatUv(day.uvIndexMax)}")
                } else if (cur.precipitationMm > 0.0) {
                    append(", Precipitation: ${cur.precipitationMm} mm")
                }
            } else if (day != null) {
                val cond = mapWeatherCode(day.weatherCode).label
                append(", Forecast condition: $cond")
                append(", Temp range: ${day.tempMinC.roundToInt()}°C to ${day.tempMaxC.roundToInt()}°C")
                append(", Rain chance: ${day.precipitationProbabilityMaxPct}%")
                append(", UV index max: ${formatUv(day.uvIndexMax)}")
            }
        }
    }

    private fun formatUv(uv: Double): String {
        val rounded = (uv * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }

    fun formatShortDate(dateIso: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = parser.parse(dateIso) ?: return dateIso
            SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(parsed)
        } catch (_: Exception) {
            dateIso
        }
    }

    suspend fun searchCities(query: String): Result<List<CitySearchResult>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext Result.success(emptyList())
        try {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=5&language=en")
            val body = httpGet(url)
            Result.success(parseCitySearchJson(body))
        } catch (e: Exception) {
            Log.w(TAG, "City search failed: ${e.message}")
            Result.failure(Exception("Couldn't search cities right now. Check your connection and try again."))
        }
    }

    suspend fun fetchForecast(
        cityName: String,
        latitude: Double,
        longitude: Double,
        nowMs: Long = System.currentTimeMillis(),
    ): Result<WeatherForecast> = withContext(Dispatchers.IO) {
        try {
            val url = URL(
                "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$latitude&longitude=$longitude&timezone=auto" +
                    "&current=temperature_2m,apparent_temperature,relative_humidity_2m,precipitation,weather_code,wind_speed_10m" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,uv_index_max" +
                    "&forecast_days=16",
            )
            val body = httpGet(url)
            val parsed = parseForecastJson(
                json = body,
                cityName = cityName,
                latitude = latitude,
                longitude = longitude,
                fetchedAtMs = nowMs,
            )
            if (parsed != null) {
                Result.success(parsed)
            } else {
                Result.failure(Exception("Couldn't read the weather forecast. Please try again."))
            }
        } catch (e: Exception) {
            Log.w(TAG, "Forecast fetch failed: ${e.message}")
            Result.failure(Exception("Couldn't load live weather. Check your connection and retry."))
        }
    }

    fun parseCitySearchJson(json: String): List<CitySearchResult> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("results") ?: return emptyList()
        val list = mutableListOf<CitySearchResult>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").trim()
            val lat = obj.optDouble("latitude", Double.NaN)
            val lon = obj.optDouble("longitude", Double.NaN)
            if (name.isBlank() || lat.isNaN() || lon.isNaN()) continue
            list.add(
                CitySearchResult(
                    name = name,
                    region = obj.optString("admin1", "").trim(),
                    country = obj.optString("country", "").trim(),
                    latitude = lat,
                    longitude = lon,
                ),
            )
        }
        return list
    }

    fun parseForecastJson(
        json: String,
        cityName: String,
        latitude: Double,
        longitude: Double,
        fetchedAtMs: Long,
    ): WeatherForecast? {
        return try {
            val root = JSONObject(json)
            val curObj = root.optJSONObject("current") ?: return null
            val current = CurrentWeather(
                tempC = curObj.optDouble("temperature_2m", Double.NaN).takeIf { !it.isNaN() } ?: return null,
                feelsLikeC = curObj.optDouble("apparent_temperature", Double.NaN)
                    .takeIf { !it.isNaN() } ?: curObj.optDouble("temperature_2m", 0.0),
                humidityPct = curObj.optDouble("relative_humidity_2m", 0.0).roundToInt().coerceIn(0, 100),
                precipitationMm = curObj.optDouble("precipitation", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                weatherCode = curObj.optInt("weather_code", 0),
                windSpeedKmh = curObj.optDouble("wind_speed_10m", 0.0).takeIf { !it.isNaN() } ?: 0.0,
            )

            val dailyList = mutableListOf<DailyForecast>()
            val dailyObj = root.optJSONObject("daily")
            if (dailyObj != null) {
                val dates = dailyObj.optJSONArray("time")
                val codes = dailyObj.optJSONArray("weather_code")
                val maxTemps = dailyObj.optJSONArray("temperature_2m_max")
                val minTemps = dailyObj.optJSONArray("temperature_2m_min")
                val rainProbs = dailyObj.optJSONArray("precipitation_probability_max")
                val uvIndexes = dailyObj.optJSONArray("uv_index_max")
                val count = dates?.length() ?: 0
                for (i in 0 until count) {
                    val dateIso = dates?.optString(i, "").orEmpty()
                    if (dateIso.isBlank()) continue
                    val maxT = if (maxTemps != null && !maxTemps.isNull(i)) maxTemps.optDouble(i, current.tempC) else current.tempC
                    val minT = if (minTemps != null && !minTemps.isNull(i)) minTemps.optDouble(i, current.tempC) else current.tempC
                    val code = if (codes != null && !codes.isNull(i)) codes.optInt(i, current.weatherCode) else current.weatherCode
                    val rain = if (rainProbs != null && !rainProbs.isNull(i)) {
                        rainProbs.optDouble(i, 0.0).roundToInt().coerceIn(0, 100)
                    } else 0
                    val uv = if (uvIndexes != null && !uvIndexes.isNull(i)) {
                        uvIndexes.optDouble(i, 0.0).takeIf { !it.isNaN() } ?: 0.0
                    } else 0.0
                    dailyList.add(
                        DailyForecast(
                            dateIso = dateIso,
                            weatherCode = code,
                            tempMaxC = maxT,
                            tempMinC = minT,
                            precipitationProbabilityMaxPct = rain,
                            uvIndexMax = uv,
                        ),
                    )
                }
            }

            WeatherForecast(
                cityName = cityName,
                latitude = latitude,
                longitude = longitude,
                current = current,
                daily = dailyList,
                fetchedAtMs = fetchedAtMs,
                rawJson = json,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse forecast JSON: ${e.message}")
            null
        }
    }

    private fun httpGet(url: URL): String {
        var conn: HttpURLConnection? = null
        try {
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                return conn.inputStream.bufferedReader().use { it.readText() }
            }
            throw IllegalStateException("Weather server returned HTTP $code")
        } finally {
            conn?.disconnect()
        }
    }
}
