package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.frost.CalendarDay
import com.example.frost.SeasonType
import com.example.frost.SeasonalCalendar
import com.example.frost.SeasonalSceneTheme
import com.example.frost.UserLocaleInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SeasonalCalendarTest {

    private fun loadRealFestivals() =
        SeasonalCalendar.loadFestivalsFromAssets(ApplicationProvider.getApplicationContext<Context>())

    @Test
    fun bundledCalendar_containsRequiredFestivalsFor2027To2029() {
        val festivals = loadRealFestivals()
        assertTrue("Expected bundled festivals JSON to load", festivals.isNotEmpty())

        val requiredNames = listOf(
            "Diwali", "Holi", "Eid al-Fitr", "Eid al-Adha", "Christmas", "New Year",
            "Ganesh Chaturthi", "Navratri & Dussehra", "Independence Day", "Republic Day",
            "Pongal", "Onam", "Durga Puja", "Bihu", "Ugadi", "Lohri", "Makar Sankranti",
            "Lunar New Year", "Ramadan", "Hari Raya", "Deepavali", "Halloween", "Thanksgiving",
        )
        for (year in 2027..2029) {
            val yearNames = festivals.filter { it.startDate.year == year }.map { it.name }.toSet()
            for (name in requiredNames) {
                assertTrue("Missing $name for year $year", name in yearNames)
            }
        }
    }

    @Test
    fun seasonFor_flipsBetweenNorthernAndSouthernHemispheres() {
        val dec = CalendarDay(2027, 12, 10)
        val mar = CalendarDay(2027, 3, 20)
        val jul = CalendarDay(2027, 7, 15)
        val oct = CalendarDay(2027, 10, 10)

        assertEquals(SeasonType.WINTER, SeasonalCalendar.seasonFor(dec, southernHemisphere = false))
        assertEquals(SeasonType.SPRING, SeasonalCalendar.seasonFor(mar, southernHemisphere = false))
        assertEquals(SeasonType.SUMMER, SeasonalCalendar.seasonFor(jul, southernHemisphere = false))
        assertEquals(SeasonType.AUTUMN, SeasonalCalendar.seasonFor(oct, southernHemisphere = false))

        assertEquals(SeasonType.SUMMER, SeasonalCalendar.seasonFor(dec, southernHemisphere = true))
        assertEquals(SeasonType.AUTUMN, SeasonalCalendar.seasonFor(mar, southernHemisphere = true))
        assertEquals(SeasonType.WINTER, SeasonalCalendar.seasonFor(jul, southernHemisphere = true))
        assertEquals(SeasonType.SPRING, SeasonalCalendar.seasonFor(oct, southernHemisphere = true))

        // Unknown location defaults to northern hemisphere
        val state = SeasonalCalendar.resolve(
            today = CalendarDay(2027, 12, 10),
            locale = UserLocaleInfo(latitude = null, countryCode = "AU", hasLocation = false),
            festivals = loadRealFestivals(),
        )
        assertEquals(SeasonType.WINTER, state.season)
        assertEquals(SeasonalSceneTheme.WINTER, state.activeTheme)
    }

    @Test
    fun festivalLeadWindow_andRegionalPriority_workAccurately() {
        val festivals = loadRealFestivals()
        val tamilNadu = UserLocaleInfo(13.08, 80.27, "IN", "Tamil Nadu", hasLocation = true)
        val maharashtra = UserLocaleInfo(19.07, 72.87, "IN", "Maharashtra", hasLocation = true)
        val westBengal = UserLocaleInfo(22.57, 88.36, "IN", "West Bengal", hasLocation = true)

        // Jan 11, 2027: Pongal starts Jan 14 -> window starts Jan 12 (1 day away)
        val beforePongal = SeasonalCalendar.resolve(CalendarDay(2027, 1, 11), tamilNadu, festivals)
        assertNull(beforePongal.activeFestival)
        assertEquals("Pongal", beforePongal.upcomingFestival?.name)
        assertEquals("Now: Winter · Pongal from Jan 12", beforePongal.subtitle)

        // Jan 12, 2027: Pongal window active in Tamil Nadu
        val onPongalWindow = SeasonalCalendar.resolve(CalendarDay(2027, 1, 12), tamilNadu, festivals)
        assertEquals("Pongal", onPongalWindow.activeFestival?.name)
        assertEquals(SeasonalSceneTheme.PONGAL, onPongalWindow.activeTheme)

        // Jan 14, 2027: Maharashtra gets Makar Sankranti (excluded for TN, Punjab, Assam)
        val mhSankranti = SeasonalCalendar.resolve(CalendarDay(2027, 1, 14), maharashtra, festivals)
        assertEquals("Makar Sankranti", mhSankranti.activeFestival?.name)
        assertEquals(SeasonalSceneTheme.MAKAR_SANKRANTI, mhSankranti.activeTheme)

        // Oct 6, 2027: Durga Puja (WB regional) overrides Navratri & Dussehra (IN national)
        val wbDurga = SeasonalCalendar.resolve(CalendarDay(2027, 10, 6), westBengal, festivals)
        assertEquals("Durga Puja", wbDurga.activeFestival?.name)
        assertEquals(SeasonalSceneTheme.DURGA_PUJA, wbDurga.activeTheme)

        val mhNavratri = SeasonalCalendar.resolve(CalendarDay(2027, 10, 6), maharashtra, festivals)
        assertEquals("Navratri & Dussehra", mhNavratri.activeFestival?.name)

        // Mar 8, 2027: Eid al-Fitr (IN national) overrides Ramadan (global)
        val eidOverride = SeasonalCalendar.resolve(CalendarDay(2027, 3, 8), maharashtra, festivals)
        assertEquals("Eid al-Fitr", eidOverride.activeFestival?.name)
        assertEquals(SeasonalSceneTheme.EID, eidOverride.activeTheme)
    }

    @Test
    fun deniedLocation_showsOnlyNationalAndGlobalFestivals() {
        val festivals = loadRealFestivals()
        val indiaNoLocation = UserLocaleInfo(
            latitude = null,
            longitude = null,
            countryCode = "IN",
            region = "Tamil Nadu",
            hasLocation = false,
        )
        // Jan 14, 2027: Pongal & Makar Sankranti both skipped without location
        val state = SeasonalCalendar.resolve(CalendarDay(2027, 1, 14), indiaNoLocation, festivals)
        assertNull(state.activeFestival)
        assertEquals(SeasonalSceneTheme.WINTER, state.activeTheme)

        // Aug 14, 2027: Independence Day (national IN) still shows
        val indDay = SeasonalCalendar.resolve(CalendarDay(2027, 8, 14), indiaNoLocation, festivals)
        assertNotNull(indDay.activeFestival)
        assertEquals("Independence Day", indDay.activeFestival?.name)
    }

    @Test
    fun millisUntilNextMidnight_isWithinOneDay() {
        val now = Calendar.getInstance().apply { set(2027, 5, 10, 23, 59, 0) }
        val ms = SeasonalCalendar.millisUntilNextMidnight(now)
        assertTrue("Expected > 0 ms until midnight, got $ms", ms in 1L..86_405_000L)
    }
}
