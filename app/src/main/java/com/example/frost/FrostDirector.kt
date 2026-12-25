package com.example.frost

import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Seasonal theme configuration so additional holidays (e.g. Diwali, Monsoon)
 * can be added later with their own date ranges, palettes, and scene lists.
 */
data class SeasonConfig(
    val id: String,
    val startMonth: Int, // 1..12
    val startDay: Int,   // 1..31
    val endMonth: Int,   // 1..12
    val endDay: Int,     // 1..31
    val iceTintDarkArgb: Long,
    val iceTintLightArgb: Long,
    val frostRimArgb: Long,
    val festivePaletteArgb: List<Long>,
    val scenes: List<HolidaySceneType>,
) {
    fun isDateInSeason(month1Based: Int, dayOfMonth: Int): Boolean {
        val startKey = startMonth * 100 + startDay
        val endKey = endMonth * 100 + endDay
        val curKey = month1Based * 100 + dayOfMonth
        return if (startKey <= endKey) {
            curKey in startKey..endKey
        } else {
            // Wraps across New Year (e.g. Dec 15 – Jan 6)
            curKey >= startKey || curKey <= endKey
        }
    }
}

object SeasonalFrostConfig {
    val WINTER_HOLIDAY = SeasonConfig(
        id = "winter_holiday",
        startMonth = 12,
        startDay = 15,
        endMonth = 1,
        endDay = 6,
        iceTintDarkArgb = 0xC419374F,
        iceTintLightArgb = 0xB8CBE8F9,
        frostRimArgb = 0xFFC8ECFF,
        festivePaletteArgb = listOf(
            0xFFD63B4B, // Festive red
            0xFFF2E8D5, // Warm cream
            0xFF2B6E4E, // Forest green
            0xFF243B63, // Deep navy
            0xFFDCA63A, // Mustard gold
            0xFF2B8C94, // Winter teal
        ),
        scenes = HolidaySceneType.entries,
    )

    fun isCurrentlyInSeason(calendar: Calendar = Calendar.getInstance()): Boolean {
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        return WINTER_HOLIDAY.isDateInSeason(month, day)
    }

    const val INACTIVITY_TIMEOUT_MS: Long = 3 * 60_000L
    const val MIN_INTERVAL_MS: Long = 3 * 60_000L
    const val MAX_INTERVAL_MS: Long = 7 * 60_000L
    const val MAX_MOMENTS_PER_SESSION: Int = 6
    /** Pause between back-to-back screensaver scenes while the user stays idle. */
    const val SCREENSAVER_GAP_MS: Long = 1_200L
    const val EARLY_THAW_DURATION_SEC: Float = 0.40f
}

enum class HolidaySceneType {
    ICE_RUNWAY,
    SKATERS,
    SCARF_IN_WIND,
    SNOWMAN_STYLIST,
    GIFT_DELIVERY,
    KITE_DAY,
    SNOWBALL_FIGHT,
    CAMPFIRE_COCOA,   // Extra #1: Cozy campfire with steaming cocoa mugs
    CAROLERS_LANTERN, // Extra #2: Tiny lantern carolers with floating musical notes
}

enum class FrostDirection { LEFT_TO_RIGHT, RIGHT_TO_LEFT }

enum class FrostEdge { LEFT, RIGHT, TOP, BOTTOM, PUFF_SPAWN }

enum class FrostExit { LEFT, RIGHT, TOP, BOTTOM, FADE }

enum class FrostPathKind { STRAIGHT, BEZIER_CURVE, WAVE }

enum class FrostCorner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

enum class HatStyle { BEANIE, CAP, EARMUFFS, NONE }

enum class RunwayPose { SPIN, HAND_ON_HIP }

data class CharacterPlan(
    val id: Int,
    val laneY: Float,             // normalized 0.34f..0.76f inside the island safe area
    val entry: FrostEdge,
    val exit: FrostExit,
    val pathKind: FrostPathKind,
    val controlY1: Float,         // normalized 0.28f..0.80f
    val controlY2: Float,
    val waveAmplitude: Float,     // normalized 0.02f..0.11f
    val waveCycles: Float,
    val speedFactor: Float,       // 0.72f..1.35f
    val startDelaySec: Float,     // 0.0f..1.5f
    val posePointT: Float,        // 0.32f..0.68f
    val poseType: RunwayPose,
    val outfitColorArgb: Long,
    val hatStyle: HatStyle,
    val hatColorArgb: Long,
    val scarfColorArgb: Long,
    val skinToneArgb: Long,
    val hairColorArgb: Long,
    val groupSide: Int,           // 0 = left, 1 = right
    val wobbleSpin: Boolean,
    val puffSpawnX: Float,        // normalized 0.16f..0.84f if entry == PUFF_SPAWN
)

data class FrostCrackSegment(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
)

data class ScenePlan(
    val seed: Long,
    val sceneType: HolidaySceneType,
    val direction: FrostDirection,
    val freezeCorner: FrostCorner,
    val thawEdge: FrostExit,
    val freezeDurationSec: Float,
    val sceneDurationSec: Float,
    val thawDurationSec: Float,
    val characters: List<CharacterPlan>,
    val cracks: List<FrostCrackSegment>,
    val targetT: Float,           // scarf catch / gift drop / snowman finish timing
    val accentColorArgb: Long,
    val secondaryColorArgb: Long,
) {
    val totalDurationSec: Float
        get() = freezeDurationSec + sceneDurationSec + thawDurationSec
}

private val SKIN_TONES = longArrayOf(0xFFF6DBC4, 0xFFEBC09C, 0xFFD29B72, 0xFFB07850)
private val HAIR_COLORS = longArrayOf(0xFF231D1A, 0xFF4A3123, 0xFF7A4B2B, 0xFF1A1E28)

/**
 * Generates a unique, non-repeating random [ScenePlan] on every frost moment.
 * Pure Kotlin (no Android/Compose dependencies) so it can be unit tested directly on the JVM.
 */
class FrostDirector(
    private val season: SeasonConfig = SeasonalFrostConfig.WINTER_HOLIDAY,
    private val seedProvider: () -> Long = { System.nanoTime() xor Random.nextLong() },
) {
    private var lastSceneType: HolidaySceneType? = null
    private val sceneCounts = mutableMapOf<HolidaySceneType, Int>()

    fun nextPlan(explicitSeed: Long? = null): ScenePlan {
        val seed = explicitSeed ?: seedProvider()
        val rng = Random(seed)

        val sceneType = pickNextScene(rng)
        lastSceneType = sceneType
        sceneCounts[sceneType] = (sceneCounts[sceneType] ?: 0) + 1

        val direction = if (rng.nextBoolean()) FrostDirection.LEFT_TO_RIGHT else FrostDirection.RIGHT_TO_LEFT
        val freezeCorner = FrostCorner.entries[rng.nextInt(FrostCorner.entries.size)]
        val thawEdge = FrostExit.entries.filter { it != FrostExit.FADE }.let { it[rng.nextInt(it.size)] }

        val freezeDuration = 1.1f + rng.nextFloat() * 0.25f // ~1.2s
        val sceneDuration = 8.0f + rng.nextFloat() * 6.0f   // 8..14s
        val thawDuration = 0.9f + rng.nextFloat() * 0.2f    // ~1.0s

        val charCount = characterCountFor(sceneType, rng)
        val palette = season.festivePaletteArgb

        val characters = List(charCount) { idx ->
            val entry = pickEntry(sceneType, direction, idx, rng)
            val exit = pickExit(entry, rng)
            val pathKind = when (sceneType) {
                HolidaySceneType.SKATERS -> if (rng.nextFloat() < 0.7f) FrostPathKind.BEZIER_CURVE else FrostPathKind.WAVE
                HolidaySceneType.SCARF_IN_WIND -> FrostPathKind.WAVE
                HolidaySceneType.ICE_RUNWAY -> if (rng.nextFloat() < 0.75f) FrostPathKind.STRAIGHT else FrostPathKind.BEZIER_CURVE
                else -> FrostPathKind.entries[rng.nextInt(FrostPathKind.entries.size)]
            }

            val laneY = 0.40f + rng.nextFloat() * 0.34f
            val outfit = palette[rng.nextInt(palette.size)]
            val hatStyle = HatStyle.entries[rng.nextInt(HatStyle.entries.size)]
            val hatColor = palette.filter { it != outfit }.let { it[rng.nextInt(it.size)] }
            val scarfColor = palette.filter { it != outfit }.let { it[rng.nextInt(it.size)] }
            val skin = SKIN_TONES[rng.nextInt(SKIN_TONES.size)]
            val hair = HAIR_COLORS[rng.nextInt(HAIR_COLORS.size)]

            val groupSide = if (sceneType == HolidaySceneType.SNOWBALL_FIGHT) {
                idx % 2
            } else if (direction == FrostDirection.LEFT_TO_RIGHT) 0 else 1

            CharacterPlan(
                id = idx,
                laneY = laneY,
                entry = entry,
                exit = exit,
                pathKind = pathKind,
                controlY1 = 0.32f + rng.nextFloat() * 0.44f,
                controlY2 = 0.32f + rng.nextFloat() * 0.44f,
                waveAmplitude = 0.025f + rng.nextFloat() * 0.085f,
                waveCycles = 1.0f + rng.nextFloat() * 2.2f,
                speedFactor = 0.76f + rng.nextFloat() * 0.56f,
                startDelaySec = if (idx == 0) rng.nextFloat() * 0.45f else rng.nextFloat() * 1.5f,
                posePointT = 0.34f + rng.nextFloat() * 0.34f,
                poseType = if (rng.nextBoolean()) RunwayPose.SPIN else RunwayPose.HAND_ON_HIP,
                outfitColorArgb = outfit,
                hatStyle = hatStyle,
                hatColorArgb = hatColor,
                scarfColorArgb = scarfColor,
                skinToneArgb = skin,
                hairColorArgb = hair,
                groupSide = groupSide,
                wobbleSpin = rng.nextFloat() < 0.45f,
                puffSpawnX = 0.16f + rng.nextFloat() * 0.68f,
            )
        }

        val accentColor = palette[rng.nextInt(palette.size)]
        val secondaryColor = palette.filter { it != accentColor }.let { it[rng.nextInt(it.size)] }
        val cracks = generateCracks(rng)

        return ScenePlan(
            seed = seed,
            sceneType = sceneType,
            direction = direction,
            freezeCorner = freezeCorner,
            thawEdge = thawEdge,
            freezeDurationSec = freezeDuration,
            sceneDurationSec = sceneDuration,
            thawDurationSec = thawDuration,
            characters = characters,
            cracks = cracks,
            targetT = 0.42f + rng.nextFloat() * 0.24f,
            accentColorArgb = accentColor,
            secondaryColorArgb = secondaryColor,
        )
    }

    private fun pickNextScene(rng: Random): HolidaySceneType {
        val all = season.scenes
        val candidates = all.filter { it != lastSceneType }
        val hasUnseen = all.any { (sceneCounts[it] ?: 0) == 0 }
        val pool = if (hasUnseen) {
            // Guarantee every scene is played at least once before any hits 3 occurrences
            val underTwo = candidates.filter { (sceneCounts[it] ?: 0) < 2 }
            val unseen = candidates.filter { (sceneCounts[it] ?: 0) == 0 }
            when {
                unseen.isNotEmpty() && rng.nextFloat() < 0.72f -> unseen
                underTwo.isNotEmpty() -> underTwo
                else -> candidates
            }
        } else {
            val minCount = candidates.minOfOrNull { sceneCounts[it] ?: 0 } ?: 0
            val balanced = candidates.filter { (sceneCounts[it] ?: 0) <= minCount + 1 }
            balanced.ifEmpty { candidates }
        }
        return pool[rng.nextInt(pool.size)]
    }

    private fun characterCountFor(type: HolidaySceneType, rng: Random): Int = when (type) {
        HolidaySceneType.ICE_RUNWAY -> 2 + rng.nextInt(3)       // 2..4
        HolidaySceneType.SKATERS -> 2 + rng.nextInt(4)          // 2..5
        HolidaySceneType.SCARF_IN_WIND -> 1
        HolidaySceneType.SNOWMAN_STYLIST -> 1
        HolidaySceneType.GIFT_DELIVERY -> 1
        HolidaySceneType.KITE_DAY -> 1 + rng.nextInt(2)         // 1..2
        HolidaySceneType.SNOWBALL_FIGHT -> 4 + rng.nextInt(3)   // 4..6 (2-3 per side)
        HolidaySceneType.CAMPFIRE_COCOA -> 2 + rng.nextInt(2)   // 2..3
        HolidaySceneType.CAROLERS_LANTERN -> 2 + rng.nextInt(3) // 2..4
    }

    private fun pickEntry(
        sceneType: HolidaySceneType,
        direction: FrostDirection,
        idx: Int,
        rng: Random,
    ): FrostEdge {
        if (sceneType == HolidaySceneType.SNOWBALL_FIGHT) {
            return if (idx % 2 == 0) FrostEdge.LEFT else FrostEdge.RIGHT
        }
        val roll = rng.nextFloat()
        return when {
            roll < 0.34f -> if (direction == FrostDirection.LEFT_TO_RIGHT) FrostEdge.LEFT else FrostEdge.RIGHT
            roll < 0.56f -> FrostEdge.entries[rng.nextInt(FrostEdge.entries.size)]
            roll < 0.72f -> FrostEdge.TOP
            roll < 0.86f -> FrostEdge.BOTTOM
            else -> FrostEdge.PUFF_SPAWN
        }
    }

    private fun pickExit(entry: FrostEdge, rng: Random): FrostExit {
        val options = FrostExit.entries.filter { exit ->
            when (entry) {
                FrostEdge.LEFT -> exit != FrostExit.LEFT
                FrostEdge.RIGHT -> exit != FrostExit.RIGHT
                FrostEdge.TOP -> exit != FrostExit.TOP
                FrostEdge.BOTTOM -> exit != FrostExit.BOTTOM
                FrostEdge.PUFF_SPAWN -> true
            }
        }
        return options[rng.nextInt(options.size)]
    }

    private fun generateCracks(rng: Random): List<FrostCrackSegment> {
        val segs = mutableListOf<FrostCrackSegment>()
        val crackCount = 4 + rng.nextInt(4) // 4..7 hairline cracks
        repeat(crackCount) {
            var x = rng.nextFloat()
            var y = when (rng.nextInt(4)) {
                0 -> 0f
                1 -> 1f
                else -> rng.nextFloat()
            }
            val segments = 3 + rng.nextInt(3)
            val baseAngle = rng.nextFloat() * 2f * PI.toFloat()
            repeat(segments) {
                val len = 0.045f + rng.nextFloat() * 0.07f
                val angle = baseAngle + (rng.nextFloat() - 0.5f) * 0.9f
                val nx = (x + kotlin.math.cos(angle) * len).coerceIn(0f, 1f)
                val ny = (y + kotlin.math.sin(angle) * len * 1.9f).coerceIn(0f, 1f)
                segs.add(FrostCrackSegment(x, y, nx, ny))
                x = nx
                y = ny
            }
        }
        return segs
    }

    fun nextIntervalMs(rng: Random = Random.Default): Long {
        val span = SeasonalFrostConfig.MAX_INTERVAL_MS - SeasonalFrostConfig.MIN_INTERVAL_MS
        return SeasonalFrostConfig.MIN_INTERVAL_MS + (rng.nextDouble() * span).toLong()
    }

    companion object {
        fun describePlan(plan: ScenePlan): String {
            val entries = plan.characters.joinToString(",") { it.entry.name.lowercase() }
            return "FrostDirector: scene=${plan.sceneType.name}, dir=${plan.direction.name}, " +
                "entry=[$entries], count=${plan.characters.size}, dur=${"%.1f".format(plan.sceneDurationSec)}s, " +
                "seed=${plan.seed}"
        }

        /**
         * Evaluates normalized (x, y) position in [0..1] along a character's planned path.
         */
        fun samplePath(
            t: Float,
            startX: Float,
            startY: Float,
            endX: Float,
            endY: Float,
            plan: CharacterPlan,
        ): Pair<Float, Float> {
            val u = t.coerceIn(0f, 1f)
            return when (plan.pathKind) {
                FrostPathKind.STRAIGHT -> {
                    val x = startX + (endX - startX) * u
                    val y = startY + (endY - startY) * u
                    x to y
                }
                FrostPathKind.BEZIER_CURVE -> {
                    val inv = 1f - u
                    val cx1 = startX + (endX - startX) * 0.33f
                    val cx2 = startX + (endX - startX) * 0.67f
                    val cy1 = plan.controlY1
                    val cy2 = plan.controlY2
                    val x = inv * inv * inv * startX +
                        3f * inv * inv * u * cx1 +
                        3f * inv * u * u * cx2 +
                        u * u * u * endX
                    val y = inv * inv * inv * startY +
                        3f * inv * inv * u * cy1 +
                        3f * inv * u * u * cy2 +
                        u * u * u * endY
                    x to y
                }
                FrostPathKind.WAVE -> {
                    val x = startX + (endX - startX) * u
                    val baseY = startY + (endY - startY) * u
                    val wave = sin(u * plan.waveCycles * 2f * PI).toFloat() * plan.waveAmplitude
                    x to (baseY + wave).coerceIn(0.28f, 0.80f)
                }
            }
        }
    }
}
