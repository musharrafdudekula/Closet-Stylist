package com.example.notifications

import java.util.Calendar
import kotlin.random.Random

enum class NudgeSignalType {
    IGNORED_PIECE,
    FAVORITE_LOOK,
    WEATHER,
    DAY_OF_WEEK,
    CLOSET_STATS,
}

data class NudgeTemplate(
    val id: String,
    val type: NudgeSignalType,
    val title: String,
    val body: String,
)

data class NudgeCopy(
    val templateId: String,
    val title: String,
    val body: String,
)

object NudgePhraseBank {
    const val MAX_TITLE_LENGTH = 40
    const val MAX_BODY_LENGTH = 110
    const val EMPTY_WARDROBE_ID = "empty_wardrobe_1"

    val emptyWardrobeNudge = NudgeCopy(
        templateId = EMPTY_WARDROBE_ID,
        title = "Your closet is quiet",
        body = "Snap one outfit photo and I'll start pulling crisp looks for your day.",
    )

    val templates: List<NudgeTemplate> = listOf(
        // ─── IGNORED_PIECE (14) ────────────────────────────────────────────────
        NudgeTemplate("ign_01", NudgeSignalType.IGNORED_PIECE, "Plot twist: your closet called", "{item} has been untouched for {days} days. Even the hanger is bored."),
        NudgeTemplate("ign_02", NudgeSignalType.IGNORED_PIECE, "Missing in action", "It's been {days} days since {item} saw sunlight. Give it a comeback arc."),
        NudgeTemplate("ign_03", NudgeSignalType.IGNORED_PIECE, "Gentle guilt trip", "{item} watched you pick everything else for {days} days straight."),
        NudgeTemplate("ign_04", NudgeSignalType.IGNORED_PIECE, "Low-key neglect alert", "{item} is starting to feel like a showroom piece. Day {days}."),
        NudgeTemplate("ign_05", NudgeSignalType.IGNORED_PIECE, "Main character waiting", "{item} is sitting right there, {days} days unworn, ready for an exit."),
        NudgeTemplate("ign_06", NudgeSignalType.IGNORED_PIECE, "Not paying rent", "{item} has chilled in your closet for {days} days. Put it to work today."),
        NudgeTemplate("ign_07", NudgeSignalType.IGNORED_PIECE, "Remember this gem?", "You bought {item} on purpose. {days} days later, it wants one chance."),
        NudgeTemplate("ign_08", NudgeSignalType.IGNORED_PIECE, "Closet dust report", "{item}: {days} days on bench duty. Sub it into today's lineup."),
        NudgeTemplate("ign_09", NudgeSignalType.IGNORED_PIECE, "Silent protest happening", "{item} filed a complaint after {days} days off-duty. Tap for a look."),
        NudgeTemplate("ign_10", NudgeSignalType.IGNORED_PIECE, "Underrated pick today", "Zero repeats needed—{item} has been resting for {days} days."),
        NudgeTemplate("ign_11", NudgeSignalType.IGNORED_PIECE, "Quick rescue mission", "{item} is giving forgotten-tab energy at {days} days. Let's style it."),
        NudgeTemplate("ign_12", NudgeSignalType.IGNORED_PIECE, "Break the rotation", "Same 4 outfits again? {item} has been waiting {days} days to tag in."),
        NudgeTemplate("ign_13", NudgeSignalType.IGNORED_PIECE, "One-tap redemption", "Let's build something fresh around {item} after {days} quiet days."),
        NudgeTemplate("ign_14", NudgeSignalType.IGNORED_PIECE, "Still iconic, btw", "{item} didn't survive the checkout cart to rest {days} days. Wear it."),

        // ─── FAVORITE_LOOK (12) ────────────────────────────────────────────────
        NudgeTemplate("fav_01", NudgeSignalType.FAVORITE_LOOK, "Bring back a classic", "Remember \"{look}\"? Still an easy win whenever you want zero stress."),
        NudgeTemplate("fav_02", NudgeSignalType.FAVORITE_LOOK, "Zero brainpower option", "\"{look}\" is sitting in your favorites, ready to carry the whole day."),
        NudgeTemplate("fav_03", NudgeSignalType.FAVORITE_LOOK, "Crowd favorite alert", "You starred \"{look}\" for a reason. Might be a replay kind of day."),
        NudgeTemplate("fav_04", NudgeSignalType.FAVORITE_LOOK, "No-scroll morning?", "Skip the overthinking. \"{look}\" already passed the vibe check."),
        NudgeTemplate("fav_05", NudgeSignalType.FAVORITE_LOOK, "Run it back", "\"{look}\" deserves an encore. Or tap to remix it slightly."),
        NudgeTemplate("fav_06", NudgeSignalType.FAVORITE_LOOK, "Trusted backup unlocked", "If today feels chaotic, \"{look}\" has your back in ten seconds flat."),
        NudgeTemplate("fav_07", NudgeSignalType.FAVORITE_LOOK, "Peak you energy", "\"{look}\" is still one of your sharpest combos. Ready for round two?"),
        NudgeTemplate("fav_08", NudgeSignalType.FAVORITE_LOOK, "Certified banger", "Pulling \"{look}\" out of the archive—zero effort, full main-character."),
        NudgeTemplate("fav_09", NudgeSignalType.FAVORITE_LOOK, "Saved you 12 minutes", "\"{look}\" is literally waiting. Swap shoes if you're feeling wild."),
        NudgeTemplate("fav_10", NudgeSignalType.FAVORITE_LOOK, "A quick reminder", "Past you nailed \"{look}\". Present you can just take the credit."),
        NudgeTemplate("fav_11", NudgeSignalType.FAVORITE_LOOK, "Encore pending", "\"{look}\" didn't get starred just to sit pretty. Bring it outside."),
        NudgeTemplate("fav_12", NudgeSignalType.FAVORITE_LOOK, "Effortless repeat", "Outfit repeats are smart, not lazy—especially \"{look}\"."),

        // ─── WEATHER (14) ──────────────────────────────────────────────────────
        NudgeTemplate("wx_01", NudgeSignalType.WEATHER, "Weather just chimed in", "{temp}°C in {city} today. Breathable layers beat regretting life at noon."),
        NudgeTemplate("wx_02", NudgeSignalType.WEATHER, "Forecast check: {temp}°C", "Looks like {temp}°C in {city}. Dress smart before the sun locks in."),
        NudgeTemplate("wx_03", NudgeSignalType.WEATHER, "Rain radar says maybe", "{rain}% rain chance in {city}. Skip delicate suede today, thank me later."),
        NudgeTemplate("wx_04", NudgeSignalType.WEATHER, "Umbrella-optional gamble", "{rain}% chance of showers in {city}. Dark bottoms are your safe bet."),
        NudgeTemplate("wx_05", NudgeSignalType.WEATHER, "Heatwave lite today", "It's hitting {temp}°C in {city}. Light fabrics, zero heavy layering."),
        NudgeTemplate("wx_06", NudgeSignalType.WEATHER, "Chai weather alert", "A crisp {temp}°C in {city}. Perfect excuse to pull out a clean layer."),
        NudgeTemplate("wx_07", NudgeSignalType.WEATHER, "AC vs outside battle", "{temp}°C in {city} means freezing indoors, melting outside. Layer smart."),
        NudgeTemplate("wx_08", NudgeSignalType.WEATHER, "Skip the white trousers", "{rain}% rain odds in {city} today. Auto-splash chaos is undefeated."),
        NudgeTemplate("wx_09", NudgeSignalType.WEATHER, "Breezy fit window", "{temp}°C in {city} is honestly prime outfit weather. Don't waste it."),
        NudgeTemplate("wx_10", NudgeSignalType.WEATHER, "Humidity check pending", "{temp}°C in {city}—cotton and linen are carrying the entire team today."),
        NudgeTemplate("wx_11", NudgeSignalType.WEATHER, "Quick sky report", "{city}: {temp}°C, {rain}% rain. Tap and I'll match pieces to the forecast."),
        NudgeTemplate("wx_12", NudgeSignalType.WEATHER, "Dress for the commute", "{temp}°C in {city} today. Comfortable shoes will save your mood."),
        NudgeTemplate("wx_13", NudgeSignalType.WEATHER, "Monsoon plot armor", "{rain}% rain chance in {city}. Easy-dry hem and sturdy shoes FTW."),
        NudgeTemplate("wx_14", NudgeSignalType.WEATHER, "Nice day to flex", "{temp}°C and manageable in {city}. Put together something crisp."),

        // ─── DAY_OF_WEEK (14) ──────────────────────────────────────────────────
        NudgeTemplate("day_01", NudgeSignalType.DAY_OF_WEEK, "Happy {day} reset", "New week, same closet, way better combinations. Tap for 3 ideas."),
        NudgeTemplate("day_02", NudgeSignalType.DAY_OF_WEEK, "{day} fit check", "Let's beat the 'nothing to wear' staring contest before coffee kicks in."),
        NudgeTemplate("day_03", NudgeSignalType.DAY_OF_WEEK, "{day} wardrobe energy", "Midweek drag is real—one sharp outfit fixes at least 40% of it."),
        NudgeTemplate("day_04", NudgeSignalType.DAY_OF_WEEK, "Already {day}?", "Quick pick ready so you can spend morning time actually breathing."),
        NudgeTemplate("day_05", NudgeSignalType.DAY_OF_WEEK, "{day} plans sorted?", "Work, errands, or spontaneous chai—I've got a fit mapped out."),
        NudgeTemplate("day_06", NudgeSignalType.DAY_OF_WEEK, "Peak {day} vibe", "Dress like your calendar has fun plans even if it's just Slack."),
        NudgeTemplate("day_07", NudgeSignalType.DAY_OF_WEEK, "Don't phone in {day}", "Five seconds to pick a look that feels intentional, not accidental."),
        NudgeTemplate("day_08", NudgeSignalType.DAY_OF_WEEK, "Weekend loading...", "It's {day}. Time to mix one smart casual piece into the rotation."),
        NudgeTemplate("day_09", NudgeSignalType.DAY_OF_WEEK, "Slow {day} styling", "Low effort, high payoff—that's the entire agenda for today's outfit."),
        NudgeTemplate("day_10", NudgeSignalType.DAY_OF_WEEK, "{day} called", "It asked for something cleaner than yesterday's backup tee."),
        NudgeTemplate("day_11", NudgeSignalType.DAY_OF_WEEK, "Morning shortcut", "No closet floor pile today. Tap once and get your {day} fit."),
        NudgeTemplate("day_12", NudgeSignalType.DAY_OF_WEEK, "Small {day} upgrade", "Tuck the shirt or swap the shoes. Instant +10 styling points."),
        NudgeTemplate("day_13", NudgeSignalType.DAY_OF_WEEK, "Fresh {day} combo", "You own more good combos than you think. Let's prove it today."),
        NudgeTemplate("day_14", NudgeSignalType.DAY_OF_WEEK, "{day} main quest", "Step 1: coffee. Step 2: steal a sharp combo from your closet."),

        // ─── CLOSET_STATS (12) ─────────────────────────────────────────────────
        NudgeTemplate("stat_01", NudgeSignalType.CLOSET_STATS, "{count} pieces, endless math", "You have {count} items in here. Yet somehow the chair still wins?"),
        NudgeTemplate("stat_02", NudgeSignalType.CLOSET_STATS, "Closet check-in", "{count} pieces and {looks} saved looks. Let's unlock a fresh combo today."),
        NudgeTemplate("stat_03", NudgeSignalType.CLOSET_STATS, "Quick closet stat", "You've got {count} pieces ready to remix. Zero online shopping needed."),
        NudgeTemplate("stat_04", NudgeSignalType.CLOSET_STATS, "Top-heavy wardrobe?", "{topCount} {topCategory} items and counting. Time to put them on rotation."),
        NudgeTemplate("stat_05", NudgeSignalType.CLOSET_STATS, "Use what you own", "{count} garments logged—let's build something that feels brand new."),
        NudgeTemplate("stat_06", NudgeSignalType.CLOSET_STATS, "Saved look flex", "You've curated {looks} looks so far. Ready to make it one more?"),
        NudgeTemplate("stat_07", NudgeSignalType.CLOSET_STATS, "No cart needed today", "Before opening a shopping app, check your {count} logged pieces."),
        NudgeTemplate("stat_08", NudgeSignalType.CLOSET_STATS, "Underrated collection", "{count} pieces is basically a mini boutique. Pick today's rack."),
        NudgeTemplate("stat_09", NudgeSignalType.CLOSET_STATS, "Category spotlight", "Your {topCategory} stack ({topCount} pieces) wants more airtime today."),
        NudgeTemplate("stat_10", NudgeSignalType.CLOSET_STATS, "Closet math time", "{count} pieces can make way more than the 3 outfits you repeat."),
        NudgeTemplate("stat_11", NudgeSignalType.CLOSET_STATS, "Remix o'clock", "With {looks} saved looks and {count} pieces, today's fit is easy."),
        NudgeTemplate("stat_12", NudgeSignalType.CLOSET_STATS, "Your closet is stacked", "{count} pieces archived. Let's pull a combo you haven't tried yet."),
    )

    fun fillTemplate(text: String, vars: Map<String, String>): String {
        var result = text
        for ((key, value) in vars) {
            result = result.replace("{$key}", value)
        }
        return result.replace(Regex("\\s+"), " ").trim()
    }

    fun enforceLimits(title: String, body: String): Pair<String, String> {
        val cleanTitle = truncateClean(title, MAX_TITLE_LENGTH)
        val cleanBody = truncateClean(body, MAX_BODY_LENGTH)
        return cleanTitle to cleanBody
    }

    private fun truncateClean(raw: String, maxLen: Int): String {
        val normalized = raw.replace(Regex("\\s+"), " ").trim()
        if (normalized.length <= maxLen) return normalized
        if (maxLen <= 1) return normalized.take(maxLen)
        val sliced = normalized.take(maxLen - 1)
        val lastSpace = sliced.lastIndexOf(' ')
        val base = if (lastSpace >= maxLen / 2) sliced.substring(0, lastSpace) else sliced
        return base.trimEnd(',', '.', ';', ':', '—', '-', ' ') + "…"
    }

    fun pickTemplate(
        type: NudgeSignalType,
        recentIds: List<String>,
        random: Random = Random.Default,
    ): NudgeTemplate {
        val recentSet = recentIds.takeLast(NotificationSettingsStore.MAX_RECENT_TEMPLATES).toSet()
        val matching = templates.filter { it.type == type }
        val freshMatching = matching.filter { it.id !in recentSet }
        if (freshMatching.isNotEmpty()) {
            return freshMatching[random.nextInt(freshMatching.size)]
        }
        // If all templates in this signal were recently used, pick any unused template across bank.
        val freshAny = templates.filter { it.id !in recentSet }
        if (freshAny.isNotEmpty()) {
            return freshAny[random.nextInt(freshAny.size)]
        }
        return matching[random.nextInt(matching.size)]
    }

    fun buildCopy(
        type: NudgeSignalType,
        vars: Map<String, String>,
        recentIds: List<String>,
        random: Random = Random.Default,
    ): NudgeCopy {
        val template = pickTemplate(type, recentIds, random)
        val rawTitle = fillTemplate(template.title, vars)
        val rawBody = fillTemplate(template.body, vars)
        val (title, body) = enforceLimits(rawTitle, rawBody)
        return NudgeCopy(templateId = template.id, title = title, body = body)
    }

    fun isQuietHours(hourOfDay: Int): Boolean {
        val h = hourOfDay.coerceIn(0, 23)
        return h >= 22 || h < 8
    }

    fun shouldRunOnDay(frequency: NudgeFrequency, calendarDayOfWeek: Int): Boolean {
        return when (frequency) {
            NudgeFrequency.DAILY -> true
            NudgeFrequency.THREE_PER_WEEK ->
                calendarDayOfWeek == Calendar.MONDAY ||
                    calendarDayOfWeek == Calendar.WEDNESDAY ||
                    calendarDayOfWeek == Calendar.FRIDAY
        }
    }

    fun computeInitialDelayMillis(
        nowMillis: Long,
        targetHour: Int,
        targetMinute: Int,
        calendar: Calendar = Calendar.getInstance(),
    ): Long {
        calendar.timeInMillis = nowMillis
        calendar.set(Calendar.HOUR_OF_DAY, targetHour.coerceIn(0, 23))
        calendar.set(Calendar.MINUTE, targetMinute.coerceIn(0, 59))
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        if (calendar.timeInMillis <= nowMillis) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }
        return (calendar.timeInMillis - nowMillis).coerceAtLeast(60_000L)
    }
}
