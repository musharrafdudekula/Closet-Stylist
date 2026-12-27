package com.example.frost

import android.content.Context
import org.json.JSONArray
import java.util.Calendar
import java.util.Locale

/**
 * Pure-Kotlin calendar day (year, month 1..12, day 1..31) safe across API 24+
 * with zero timezone or desugaring pitfalls.
 */
data class CalendarDay(
    val year: Int,
    val month: Int,
    val day: Int,
) : Comparable<CalendarDay> {
    override fun compareTo(other: CalendarDay): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun plusDays(offset: Int): CalendarDay {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
            add(Calendar.DAY_OF_MONTH, offset)
        }
        return fromCalendar(cal)
    }

    fun minusDays(offset: Int): CalendarDay = plusDays(-offset)

    fun daysUntil(other: CalendarDay): Int {
        val a = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }.timeInMillis
        val b = Calendar.getInstance().apply {
            clear()
            set(other.year, other.month - 1, other.day, 12, 0, 0)
        }.timeInMillis
        return kotlin.math.round((b - a) / 86_400_000.0).toInt()
    }

    fun formatMonthDay(): String {
        val name = MONTH_SHORT.getOrElse(month - 1) { "" }
        return "$name $day"
    }

    companion object {
        private val MONTH_SHORT = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
        )

        fun today(calendar: Calendar = Calendar.getInstance()): CalendarDay = fromCalendar(calendar)

        fun fromCalendar(cal: Calendar): CalendarDay = CalendarDay(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )

        fun parse(iso: String): CalendarDay? {
            val parts = iso.trim().split("-")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            if (m !in 1..12 || d !in 1..31) return null
            return CalendarDay(y, m, d)
        }
    }
}

enum class SeasonType(val displayName: String, val theme: SeasonalSceneTheme) {
    SPRING("Spring", SeasonalSceneTheme.SPRING),
    SUMMER("Summer", SeasonalSceneTheme.SUMMER),
    AUTUMN("Autumn", SeasonalSceneTheme.AUTUMN),
    WINTER("Winter", SeasonalSceneTheme.WINTER),
}

enum class SeasonalSceneTheme(
    val key: String,
    val darkTintArgb: Long,
    val lightTintArgb: Long,
    val rimArgb: Long,
    val usesElevatedLayer: Boolean = false,
) {
    SPRING("spring", 0xBA3F2333, 0xB8FFE6F0, 0xFFFFCFE1),
    SUMMER("summer", 0xBA4A3310, 0xB8FFF0C2, 0xFFFFDF8A),
    AUTUMN("autumn", 0xBA4B2414, 0xB8FFE1C6, 0xFFFFBE82),
    WINTER("winter", 0xC419374F, 0xB8CBE8F9, 0xFFC8ECFF),

    PONGAL("pongal", 0xBE403012, 0xBAFFF3C8, 0xFFFFDC73),
    DIWALI("diwali", 0xC221163A, 0xBC322254, 0xFFFFD066),
    HOLI("holi", 0xBC2E1D3D, 0xB8F9ECFF, 0xFFFF9BD6),
    EID("eid", 0xC4102838, 0xBC183D52, 0xFFEAD99A),
    RAMADAN("ramadan", 0xC2132538, 0xBA1E3750, 0xFFEAD99A),
    ONAM("onam", 0xBC3E3210, 0xBAFFF5D4, 0xFFFFC94A),
    CHRISTMAS("christmas", 0xC419374F, 0xB8D2ECFA, 0xFFFFE6A8),
    NEW_YEAR("new_year", 0xC4141B38, 0xBC232E59, 0xFFFFE082),
    LUNAR_NEW_YEAR("lunar_new_year", 0xC0471417, 0xBA681D22, 0xFFFFD369),
    GANESH_CHATURTHI("ganesh_chaturthi", 0xBE452116, 0xBAFFF0D4, 0xFFFFBC5C),
    NAVRATRI_DUSSEHRA("navratri_dussehra", 0xC0421536, 0xBAFFE6EE, 0xFFFFB74D),
    DURGA_PUJA("durga_puja", 0xC048161E, 0xBAFFECEE, 0xFFFFB8A2),
    BIHU("bihu", 0xBC3E171C, 0xBAFFF2EB, 0xFFFF9C9C),
    UGADI("ugadi", 0xBC243A1C, 0xBAEEFAD9, 0xFFFFD773),
    LOHRI("lohri", 0xC23D1B10, 0xBC542718, 0xFFFFAC55),
    MAKAR_SANKRANTI("makar_sankranti", 0xBA1E3F5E, 0xB8D4EEFF, 0xFFFFE082, usesElevatedLayer = true),
    INDEPENDENCE_DAY("independence_day", 0xBE162F3F, 0xBAF5FAFF, 0xFFFFB74D),
    REPUBLIC_DAY("republic_day", 0xBE162D42, 0xBAF5FAFF, 0xFF8BE0A4),
    HALLOWEEN("halloween", 0xC61E1330, 0xBC2E1D45, 0xFFFF9D3B),
    THANKSGIVING("thanksgiving", 0xC0452312, 0xBAFFE3C2, 0xFFFFC16E),
    ;

    val isFestival: Boolean
        get() = this != SPRING && this != SUMMER && this != AUTUMN && this != WINTER

    companion object {
        fun fromKey(key: String?): SeasonalSceneTheme =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: WINTER
    }
}

data class FestivalEntry(
    val name: String,
    val country: String,
    val regions: List<String>,
    val excludeRegions: List<String>,
    val scene: SeasonalSceneTheme,
    val startDate: CalendarDay,
    val endDate: CalendarDay,
) {
    /** Festivals appear starting 2 days before startDate through endDate inclusive. */
    val windowStartDate: CalendarDay
        get() = startDate.minusDays(LEAD_DAYS)

    val durationDays: Int
        get() = (startDate.daysUntil(endDate) + 1).coerceAtLeast(1)

    val isGlobal: Boolean
        get() = country.equals("GLOBAL", ignoreCase = true)

    val isRegional: Boolean
        get() = regions.isNotEmpty() || excludeRegions.isNotEmpty()

    companion object {
        const val LEAD_DAYS = 2
    }
}

data class UserLocaleInfo(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val countryCode: String = "",
    val region: String = "",
    val hasLocation: Boolean = false,
) {
    val isSouthernHemisphere: Boolean
        get() = latitude != null && !latitude.isNaN() && latitude < 0.0
}

data class ActiveSeasonalState(
    val season: SeasonType,
    val activeFestival: FestivalEntry?,
    val upcomingFestival: FestivalEntry?,
    val activeTheme: SeasonalSceneTheme,
    val subtitle: String,
    val isSouthernHemisphere: Boolean,
)

object SeasonalCalendar {
    private const val UPCOMING_LOOKAHEAD_DAYS = 30
    private const val ASSET_FILE = "festivals.json"

    @Volatile
    private var cachedFestivals: List<FestivalEntry>? = null

    fun loadFestivalsFromAssets(context: Context): List<FestivalEntry> {
        cachedFestivals?.let { return it }
        val loaded = runCatching {
            context.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
        }.map { parseFestivalsJson(it) }.getOrDefault(emptyList())
        cachedFestivals = loaded
        return loaded
    }

    fun parseFestivalsJson(json: String): List<FestivalEntry> {
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val out = ArrayList<FestivalEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            val country = obj.optString("country").trim().uppercase(Locale.US)
            val start = CalendarDay.parse(obj.optString("startDate")) ?: continue
            val end = CalendarDay.parse(obj.optString("endDate")) ?: continue
            if (name.isBlank() || country.isBlank()) continue
            val scene = SeasonalSceneTheme.fromKey(obj.optString("scene"))

            val regions = mutableListOf<String>()
            obj.optJSONArray("regions")?.let { rArr ->
                for (j in 0 until rArr.length()) {
                    val r = rArr.optString(j).trim()
                    if (r.isNotBlank()) regions.add(r)
                }
            }
            val excludeRegions = mutableListOf<String>()
            obj.optJSONArray("excludeRegions")?.let { eArr ->
                for (j in 0 until eArr.length()) {
                    val r = eArr.optString(j).trim()
                    if (r.isNotBlank()) excludeRegions.add(r)
                }
            }
            out.add(
                FestivalEntry(
                    name = name,
                    country = country,
                    regions = regions,
                    excludeRegions = excludeRegions,
                    scene = scene,
                    startDate = start,
                    endDate = if (end >= start) end else start,
                ),
            )
        }
        return out
    }

    fun seasonFor(date: CalendarDay, southernHemisphere: Boolean): SeasonType {
        val north = when (date.month) {
            3, 4, 5 -> SeasonType.SPRING
            6, 7, 8 -> SeasonType.SUMMER
            9, 10, 11 -> SeasonType.AUTUMN
            else -> SeasonType.WINTER
        }
        if (!southernHemisphere) return north
        return when (north) {
            SeasonType.SPRING -> SeasonType.AUTUMN
            SeasonType.SUMMER -> SeasonType.WINTER
            SeasonType.AUTUMN -> SeasonType.SPRING
            SeasonType.WINTER -> SeasonType.SUMMER
        }
    }

    fun normalizeCountryCode(rawCode: String?, rawName: String? = null): String {
        val code = rawCode?.trim()?.uppercase(Locale.US).orEmpty()
        if (code.length == 2) return code
        return when (rawName?.trim()?.lowercase(Locale.US).orEmpty()) {
            "india" -> "IN"
            "united states", "united states of america", "usa" -> "US"
            "canada" -> "CA"
            "malaysia" -> "MY"
            "singapore" -> "SG"
            "united kingdom", "uk" -> "GB"
            "australia" -> "AU"
            "new zealand" -> "NZ"
            else -> Locale.getDefault().country.uppercase(Locale.US)
        }
    }

    fun resolve(
        today: CalendarDay,
        locale: UserLocaleInfo,
        festivals: List<FestivalEntry>,
    ): ActiveSeasonalState {
        val southern = locale.isSouthernHemisphere
        val season = seasonFor(today, southern)
        val effectiveCountry = if (locale.countryCode.isNotBlank()) {
            locale.countryCode.trim().uppercase(Locale.US)
        } else {
            Locale.getDefault().country.uppercase(Locale.US)
        }

        val matching = festivals.mapNotNull { entry ->
            val tier = matchPriorityTier(entry, effectiveCountry, locale.region, locale.hasLocation)
                ?: return@mapNotNull null
            entry to tier
        }

        // Active festivals: today in [startDate - 2, endDate]
        val active = matching
            .filter { (entry, _) -> today >= entry.windowStartDate && today <= entry.endDate }
            .sortedWith(
                compareByDescending<Pair<FestivalEntry, Int>> { it.second }
                    .thenBy { it.first.durationDays }
                    .thenBy { it.first.startDate }
                    .thenBy { it.first.name },
            )
            .firstOrNull()
            ?.first

        // Upcoming festival within 30 days (starting after today)
        val upcoming = matching
            .map { (entry, tier) -> Triple(entry, tier, today.daysUntil(entry.windowStartDate)) }
            .filter { (entry, _, days) -> entry != active && days in 1..UPCOMING_LOOKAHEAD_DAYS }
            .sortedWith(
                compareBy<Triple<FestivalEntry, Int, Int>> { it.third }
                    .thenByDescending { it.second }
                    .thenBy { it.first.durationDays },
            )
            .firstOrNull()
            ?.first

        val theme = active?.scene ?: season.theme
        val subtitle = buildSubtitle(season, active, upcoming)

        return ActiveSeasonalState(
            season = season,
            activeFestival = active,
            upcomingFestival = upcoming,
            activeTheme = theme,
            subtitle = subtitle,
            isSouthernHemisphere = southern,
        )
    }

    private fun buildSubtitle(
        season: SeasonType,
        active: FestivalEntry?,
        upcoming: FestivalEntry?,
    ): String {
        if (active != null) {
            return "Now: ${active.name} · until ${active.endDate.formatMonthDay()}"
        }
        if (upcoming != null) {
            return "Now: ${season.displayName} · ${upcoming.name} from ${upcoming.windowStartDate.formatMonthDay()}"
        }
        return "Now: ${season.displayName}"
    }

    /**
     * Returns priority tier (3 = regional, 2 = national, 1 = global), or null if excluded.
     */
    private fun matchPriorityTier(
        entry: FestivalEntry,
        countryCode: String,
        region: String,
        hasLocation: Boolean,
    ): Int? {
        if (entry.isGlobal) return 1
        if (!entry.country.equals(countryCode, ignoreCase = true)) return null

        // When location permission is denied, show only national (non-regional) festivals
        if (!hasLocation) {
            return if (entry.regions.isEmpty() && entry.excludeRegions.isEmpty()) 2 else null
        }

        val normalizedRegion = region.trim().lowercase(Locale.US)
        if (entry.regions.isNotEmpty()) {
            if (normalizedRegion.isBlank()) return null
            val matched = entry.regions.any { target ->
                val t = target.trim().lowercase(Locale.US)
                normalizedRegion == t || normalizedRegion.contains(t) || t.contains(normalizedRegion)
            }
            return if (matched) 3 else null
        }

        if (entry.excludeRegions.isNotEmpty()) {
            if (normalizedRegion.isBlank()) return 2
            val excluded = entry.excludeRegions.any { target ->
                val t = target.trim().lowercase(Locale.US)
                normalizedRegion == t || normalizedRegion.contains(t) || t.contains(normalizedRegion)
            }
            return if (excluded) null else 2
        }

        return 2
    }

    /** Milliseconds from now until 1 second past next local midnight. */
    fun millisUntilNextMidnight(now: Calendar = Calendar.getInstance()): Long {
        val next = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 1)
            set(Calendar.MILLISECOND, 0)
        }
        return (next.timeInMillis - now.timeInMillis).coerceAtLeast(1_000L)
    }
}
