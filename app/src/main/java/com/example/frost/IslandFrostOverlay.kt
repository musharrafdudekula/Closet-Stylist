package com.example.frost

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.ui.components.isReducedMotionEnabled
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.min

private const val TAG = "FrostDirector"

enum class FrostPhase { IDLE, FREEZING, PLAYING, THAWING }

fun isBatterySaverOn(context: Context): Boolean = try {
    val pm = context.getSystemService(PowerManager::class.java)
    pm?.isPowerSaveMode == true
} catch (_: Exception) {
    false
}

/**
 * Controller passed into [IslandFrostOverlay] so tapping a nav tab can trigger an early thaw
 * (~400 ms) and long-pressing the floating island can trigger a random scene immediately.
 */
class IslandFrostController(
    private val director: FrostDirector = FrostDirector(),
    private val clockMs: () -> Long = { SystemClock.elapsedRealtime() },
) {
    internal var phase by mutableStateOf(FrostPhase.IDLE)
    internal var activePlan by mutableStateOf<ScenePlan?>(null)
    internal var earlyThawRequested by mutableStateOf(false)
    internal var sessionPlayCount by mutableIntStateOf(0)
    internal var manualTriggerTick by mutableIntStateOf(0)
    internal var lastInteractionMs: Long = clockMs()
        private set
    internal var lastInteractionTick by mutableIntStateOf(0)
        private set
    internal var activePlanIsManual: Boolean = false
        private set

    fun recordUserInteraction() {
        lastInteractionMs = clockMs()
        lastInteractionTick++
        if (!activePlanIsManual && (phase == FrostPhase.FREEZING || phase == FrostPhase.PLAYING)) {
            earlyThawRequested = true
        }
    }

    fun currentTimeMs(): Long = clockMs()

    fun elapsedSinceLastInteractionMs(): Long = (clockMs() - lastInteractionMs).coerceAtLeast(0L)

    fun triggerEarlyThaw() {
        if (phase == FrostPhase.FREEZING || phase == FrostPhase.PLAYING) {
            earlyThawRequested = true
        }
    }

    fun triggerManualMoment() {
        manualTriggerTick++
    }

    internal fun startNewPlan(isManual: Boolean): ScenePlan {
        val plan = director.nextPlan()
        activePlan = plan
        activePlanIsManual = isManual
        earlyThawRequested = false
        phase = FrostPhase.FREEZING
        if (!isManual) {
            sessionPlayCount++
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, FrostDirector.describePlan(plan))
        }
        return plan
    }

    internal fun reset() {
        phase = FrostPhase.IDLE
        activePlan = null
        activePlanIsManual = false
        earlyThawRequested = false
    }

    internal fun nextIntervalMs(): Long = director.nextIntervalMs()
}

/**
 * Single-Canvas seasonal holiday frost overlay drawn directly over the floating island bar.
 * - Zero click handling (all taps pass straight through to nav buttons).
 * - Driven by `withFrameNanos` only while a scene is active; completely idle otherwise.
 * - Pauses and resets when the app enters the background.
 * - Extends vertically above the island pill so kites & music notes can soar cleanly above it.
 */
@Composable
fun IslandFrostOverlay(
    controller: IslandFrostController,
    holidayAnimationsEnabled: Boolean,
    islandHeight: Dp,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current

    val cornerRadiusPx = with(density) { 30.dp.toPx() }
    val islandHeightPx = with(density) { islandHeight.toPx() }
    val spriteHeightPx = with(density) { 17.dp.toPx() }

    val frameTimeSec = remember { mutableFloatStateOf(0f) }
    val phaseElapsedSec = remember { mutableFloatStateOf(0f) }
    var thawDurationSec by remember { mutableFloatStateOf(1.0f) }
    var isForeground by remember { mutableStateOf(true) }

    // Pre-allocated Path reused across every frame (zero allocations inside Canvas draw)
    val pillClipPath = remember { Path() }
    val props = remember { PixelSpriteCache.getProps() }
    val activeSprites = remember(controller.activePlan) {
        controller.activePlan?.characters?.map { PixelSpriteCache.getCharacter(it) }.orEmpty()
    }

    // Pause & reset immediately on background; reset inactivity timer on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isForeground = true
                    controller.recordUserInteraction()
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isForeground = false
                    controller.reset()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Automatic seasonal screensaver (Dec 15 – Jan 6): starts after 3 min of inactivity and runs until the next touch
    LaunchedEffect(holidayAnimationsEnabled, isForeground) {
        if (!holidayAnimationsEnabled || !isForeground) {
            controller.reset()
            return@LaunchedEffect
        }
        if (!SeasonalFrostConfig.isCurrentlyInSeason()) return@LaunchedEffect
        if (isReducedMotionEnabled(context) || isBatterySaverOn(context)) return@LaunchedEffect

        var lastHandledInteractionTick = controller.lastInteractionTick
        var waitReferenceMs = controller.lastInteractionMs
        var nextWaitMs = SeasonalFrostConfig.INACTIVITY_TIMEOUT_MS

        // Screensaver: once idle, scenes keep playing back to back until the user touches the screen
        while (true) {
            if (controller.lastInteractionTick != lastHandledInteractionTick) {
                lastHandledInteractionTick = controller.lastInteractionTick
                waitReferenceMs = controller.lastInteractionMs
                nextWaitMs = SeasonalFrostConfig.INACTIVITY_TIMEOUT_MS
            }

            val elapsed = (controller.currentTimeMs() - waitReferenceMs).coerceAtLeast(0L)
            val remainingMs = (nextWaitMs - elapsed).coerceAtLeast(0L)
            if (remainingMs > 0L) {
                delay(remainingMs)
                continue
            }
            if (!isForeground || !holidayAnimationsEnabled) break
            if (isReducedMotionEnabled(context) || isBatterySaverOn(context)) break
            if (controller.lastInteractionTick != lastHandledInteractionTick) continue

            if (controller.phase == FrostPhase.IDLE) {
                controller.startNewPlan(isManual = false)
                while (controller.phase != FrostPhase.IDLE) {
                    delay(250L)
                }
                // Still idle: start the next scene after a short pause. Any touch resets the wait to 3 min
                waitReferenceMs = controller.currentTimeMs()
                nextWaitMs = SeasonalFrostConfig.SCREENSAVER_GAP_MS
            } else {
                delay(500L)
            }
        }
    }

    // Long-press immediate trigger (for testing & fun; still respects reduced motion / battery saver)
    LaunchedEffect(controller.manualTriggerTick) {
        if (controller.manualTriggerTick == 0) return@LaunchedEffect
        if (!isForeground) return@LaunchedEffect
        if (isReducedMotionEnabled(context) || isBatterySaverOn(context)) return@LaunchedEffect
        controller.startNewPlan(isManual = true)
    }

    // Frame-accurate loop driven strictly by withFrameNanos ONLY while active
    LaunchedEffect(controller.activePlan) {
        val plan = controller.activePlan ?: return@LaunchedEffect
        if (controller.phase == FrostPhase.IDLE) return@LaunchedEffect

        var startNanos = 0L
        var phaseStartSec = 0f
        thawDurationSec = plan.thawDurationSec
        frameTimeSec.floatValue = 0f
        phaseElapsedSec.floatValue = 0f

        while (controller.phase != FrostPhase.IDLE && controller.activePlan === plan) {
            withFrameNanos { nowNanos ->
                if (startNanos == 0L) startNanos = nowNanos
                val elapsed = (nowNanos - startNanos) / 1_000_000_000f
                frameTimeSec.floatValue = elapsed
                val pElapsed = elapsed - phaseStartSec
                phaseElapsedSec.floatValue = pElapsed

                if (controller.earlyThawRequested &&
                    (controller.phase == FrostPhase.FREEZING || controller.phase == FrostPhase.PLAYING)
                ) {
                    controller.earlyThawRequested = false
                    controller.phase = FrostPhase.THAWING
                    thawDurationSec = SeasonalFrostConfig.EARLY_THAW_DURATION_SEC
                    phaseStartSec = elapsed
                    phaseElapsedSec.floatValue = 0f
                } else {
                    when (controller.phase) {
                        FrostPhase.FREEZING -> if (pElapsed >= plan.freezeDurationSec) {
                            controller.phase = FrostPhase.PLAYING
                            phaseStartSec = elapsed
                            phaseElapsedSec.floatValue = 0f
                        }
                        FrostPhase.PLAYING -> if (pElapsed >= plan.sceneDurationSec) {
                            controller.phase = FrostPhase.THAWING
                            thawDurationSec = plan.thawDurationSec
                            phaseStartSec = elapsed
                            phaseElapsedSec.floatValue = 0f
                        }
                        FrostPhase.THAWING -> if (pElapsed >= thawDurationSec) {
                            controller.reset()
                        }
                        FrostPhase.IDLE -> Unit
                    }
                }
            }
        }
    }

    val plan = controller.activePlan
    if (plan == null || controller.phase == FrostPhase.IDLE) return

    val iceColor = Color(
        if (isDark) SeasonalFrostConfig.WINTER_HOLIDAY.iceTintDarkArgb
        else SeasonalFrostConfig.WINTER_HOLIDAY.iceTintLightArgb,
    )
    val rimColor = Color(SeasonalFrostConfig.WINTER_HOLIDAY.frostRimArgb)

    Canvas(modifier = modifier.fillMaxSize()) {
        val totalH = size.height
        val islandW = size.width
        val islandTop = (totalH - islandHeightPx).coerceAtLeast(0f)
        val islandH = min(islandHeightPx, totalH)

        // Read state floats inside DrawScope so only draw invalidates (zero recomposition!)
        val pElapsed = phaseElapsedSec.floatValue
        val totalElapsed = frameTimeSec.floatValue
        val currentPhase = controller.phase

        val freezeProgress = when (currentPhase) {
            FrostPhase.FREEZING -> (pElapsed / plan.freezeDurationSec).coerceIn(0f, 1f)
            FrostPhase.PLAYING -> 1f
            FrostPhase.THAWING -> (1f - pElapsed / thawDurationSec).coerceIn(0f, 1f)
            FrostPhase.IDLE -> 0f
        }
        val thawShift = if (currentPhase == FrostPhase.THAWING) {
            (pElapsed / thawDurationSec).coerceIn(0f, 1f)
        } else {
            0f
        }

        // Reuse pre-allocated rounded pill path
        pillClipPath.reset()
        pillClipPath.addRoundRect(
            RoundRect(
                rect = Rect(0f, islandTop, islandW, islandTop + islandH),
                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
            ),
        )

        val originCorner = when (plan.freezeCorner) {
            FrostCorner.TOP_LEFT -> Offset(0f, islandTop)
            FrostCorner.TOP_RIGHT -> Offset(islandW, islandTop)
            FrostCorner.BOTTOM_LEFT -> Offset(0f, islandTop + islandH)
            FrostCorner.BOTTOM_RIGHT -> Offset(islandW, islandTop + islandH)
        }
        val maxDiag = hypot(islandW.toDouble(), islandH.toDouble()).toFloat() * 1.12f

        clipPath(pillClipPath) {
            // Subtle ice layer spreading from random corner or shrinking toward thaw edge
            val iceAlpha = if (currentPhase == FrostPhase.THAWING) freezeProgress * 0.92f else 0.92f
            val frostRectTop = if (plan.thawEdge == FrostExit.BOTTOM) islandTop + thawShift * islandH * 0.4f else islandTop
            val frostRectLeft = if (plan.thawEdge == FrostExit.RIGHT) thawShift * islandW * 0.25f else 0f

            if (currentPhase == FrostPhase.FREEZING) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            iceColor.copy(alpha = 0.80f),
                            iceColor.copy(alpha = 0.52f),
                            rimColor.copy(alpha = 0.36f),
                        ),
                        center = originCorner,
                        radius = (maxDiag * freezeProgress).coerceAtLeast(1f),
                    ),
                    radius = (maxDiag * freezeProgress).coerceAtLeast(1f),
                    center = originCorner,
                )
            } else {
                drawRoundRect(
                    color = iceColor.copy(alpha = iceAlpha * 0.68f),
                    topLeft = Offset(frostRectLeft, frostRectTop),
                    size = Size(islandW * (1f - thawShift * 0.25f), islandH * (1f - thawShift * 0.25f)),
                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                )
            }

            // Soft inner frosty rim glow on the border
            drawRoundRect(
                color = rimColor.copy(alpha = (if (isDark) 0.55f else 0.78f) * freezeProgress),
                topLeft = Offset(1.5f, islandTop + 1.5f),
                size = Size(islandW - 3f, islandH - 3f),
                cornerRadius = CornerRadius(cornerRadiusPx - 1f, cornerRadiusPx - 1f),
                style = Stroke(width = 3f),
            )

            // Randomized hairline cracks from seed
            val crackColor = (if (isDark) Color(0xFFE3F5FF) else Color.White).copy(alpha = 0.38f * freezeProgress)
            for (seg in plan.cracks) {
                drawLine(
                    color = crackColor,
                    start = Offset(seg.x1 * islandW, islandTop + seg.y1 * islandH),
                    end = Offset(seg.x2 * islandW, islandTop + seg.y2 * islandH),
                    strokeWidth = 1.1f,
                    cap = StrokeCap.Round,
                )
            }

            // Non-kite scenes draw inside the rounded pill clip
            if (currentPhase == FrostPhase.PLAYING && plan.sceneType != HolidaySceneType.KITE_DAY) {
                FrostSceneDrawers.drawScene(
                    scope = this,
                    plan = plan,
                    sprites = activeSprites,
                    props = props,
                    islandLeft = 0f,
                    islandTop = islandTop,
                    islandW = islandW,
                    islandH = islandH,
                    sceneElapsed = pElapsed,
                    isDark = isDark,
                    spriteH = spriteHeightPx,
                )
            }
        }

        // Kite scene draws above the pill clip so kite strings & kites visibly soar above the island
        if (currentPhase == FrostPhase.PLAYING && plan.sceneType == HolidaySceneType.KITE_DAY) {
            FrostSceneDrawers.drawScene(
                scope = this,
                plan = plan,
                sprites = activeSprites,
                props = props,
                islandLeft = 0f,
                islandTop = islandTop,
                islandW = islandW,
                islandH = islandH,
                sceneElapsed = pElapsed,
                isDark = isDark,
                spriteH = spriteHeightPx,
            )
        }

        // Tiny subtle frost sparkle while freezing/thawing
        if (currentPhase == FrostPhase.FREEZING && freezeProgress > 0.25f) {
            val sx = islandW * (0.25f + 0.5f * ((plan.seed and 0xFFL) / 255f))
            val sy = islandTop + islandH * 0.35f
            val r = 2.5f + 2f * ((totalElapsed * 6f) % 1f)
            drawCircle(rimColor.copy(alpha = 0.45f * (1f - freezeProgress)), r, Offset(sx, sy))
        }
    }
}
