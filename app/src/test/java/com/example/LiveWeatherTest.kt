package com.example

import com.example.weather.LiveWeatherClient
import com.example.weather.WeatherIconKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiveWeatherTest {

    @Test
    fun mapWeatherCode_coversCommonWmoConditions() {
        assertEquals("Clear", LiveWeatherClient.mapWeatherCode(0).label)
        assertEquals(WeatherIconKind.CLEAR, LiveWeatherClient.mapWeatherCode(0).icon)
        assertEquals("Partly cloudy", LiveWeatherClient.mapWeatherCode(2).label)
        assertEquals("Cloudy", LiveWeatherClient.mapWeatherCode(3).label)
        assertEquals("Foggy", LiveWeatherClient.mapWeatherCode(45).label)
        assertEquals("Drizzle", LiveWeatherClient.mapWeatherCode(53).label)
        assertEquals("Rain", LiveWeatherClient.mapWeatherCode(63).label)
        assertEquals("Snow", LiveWeatherClient.mapWeatherCode(73).label)
        assertEquals("Showers", LiveWeatherClient.mapWeatherCode(81).label)
        assertEquals("Thunderstorm", LiveWeatherClient.mapWeatherCode(95).label)
    }

    @Test
    fun isCacheFresh_uses30MinuteWindow() {
        val now = 10_000_000L
        assertTrue(LiveWeatherClient.isCacheFresh(now - 5 * 60 * 1000L, now))
        assertTrue(LiveWeatherClient.isCacheFresh(now - 30 * 60 * 1000L, now))
        assertFalse(LiveWeatherClient.isCacheFresh(now - 31 * 60 * 1000L, now))
        assertFalse(LiveWeatherClient.isCacheFresh(0L, now))
    }

    @Test
    fun parseCitySearchJson_returnsRegionAndCountry() {
        val json = """
            {
              "results": [
                {
                  "name": "Hyderabad",
                  "admin1": "Telangana",
                  "country": "India",
                  "latitude": 17.385,
                  "longitude": 78.4867
                }
              ]
            }
        """.trimIndent()
        val results = LiveWeatherClient.parseCitySearchJson(json)
        assertEquals(1, results.size)
        assertEquals("Hyderabad, Telangana, India", results[0].displayLabel)
        assertEquals(17.385, results[0].latitude, 0.0001)
    }

    @Test
    fun parseAndFormatForecast_todayAndFutureDays() {
        val json = """
            {
              "current": {
                "temperature_2m": 31.2,
                "apparent_temperature": 35.8,
                "relative_humidity_2m": 78,
                "precipitation": 0.0,
                "weather_code": 2,
                "wind_speed_10m": 14.4
              },
              "daily": {
                "time": ["2026-12-26", "2026-12-27"],
                "weather_code": [61, 0],
                "temperature_2m_max": [33.0, 30.0],
                "temperature_2m_min": [25.0, 22.0],
                "precipitation_probability_max": [60, 10],
                "uv_index_max": [8.5, 7.0]
              }
            }
        """.trimIndent()

        val forecast = LiveWeatherClient.parseForecastJson(
            json = json,
            cityName = "Chennai",
            latitude = 13.0827,
            longitude = 80.2707,
            fetchedAtMs = 123456L,
        )
        assertNotNull(forecast)
        forecast!!

        val todaySummary = LiveWeatherClient.formatDisplaySummary(forecast, 0)
        assertEquals("Chennai · 31°C, feels 36°C · Humid, 60% rain", todaySummary)

        val todayPrompt = LiveWeatherClient.formatStylistPrompt(forecast, 0)
        assertTrue(todayPrompt.contains("City: Chennai"))
        assertTrue(todayPrompt.contains("Temp: 31°C"))
        assertTrue(todayPrompt.contains("Feels like: 36°C"))
        assertTrue(todayPrompt.contains("Humidity: 78%"))
        assertTrue(todayPrompt.contains("Rain chance: 60%"))
        assertTrue(todayPrompt.contains("UV index max: 8.5"))
        assertTrue(todayPrompt.contains("Wind: 14 km/h"))

        val tomorrowSummary = LiveWeatherClient.formatDisplaySummary(forecast, 1)
        assertTrue(tomorrowSummary.contains("Chennai"))
        assertTrue(tomorrowSummary.contains("22–30°C"))
        assertTrue(tomorrowSummary.contains("Clear"))
        assertTrue(tomorrowSummary.contains("10% rain"))
    }
}
