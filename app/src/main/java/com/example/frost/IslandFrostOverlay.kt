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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import kotlin.math.min

private const val TAG = "SeasonalScenes"
private const val STATIC_PREVIEW_HOLD_MS = 4_000L

enum class FrostPhase { IDLE, FREEZING, PLAYING, THAWING }

fun isBatterySaverOn(context: Context): Boolean = try {
    val pm = context.getSystemService(PowerManager::class.java)
    pm?.isPowerSaveMode == true
} catch (_: Exception) {
    false
}

/**
 * Controller passed into [IslandFrostOverlay] so tapping a nav tab triggers a quick 400ms fade out,
 * long-pressing the floating island or tapping "Preview" plays the active seasonal scene once,
 * and idle inactivity (3 min) launches the continuous seamless screensaver loop.
 */
class IslandFrostController(
    private val director: FrostDirector = FrostDirector(),
    private val clockMs: () -> Long = { SystemClock.elapsedRealtime() },
) {
    internal var phase by mutableStateOf(FrostPhase.IDLE)
    internal var activePlan by mutableStateOf<ScenePlan?>(null)
    internal var activeTheme by mutableStateOf(SeasonalSceneTheme.WINTER)
    internal var activePlanTheme by mutableStateOf(SeasonalSceneTheme.WINTER)
    internal var nextTheme by mutableStateOf<SeasonalSceneTheme?>(null)
    internal var isStaticFrame by mutableStateOf(false)
    internal var earlyThawRequested by mutableStateOf(false)
    internal var sessionPlayCount by mutableIntStateOf(0)
    internal var manualTriggerTick by mutableIntStateOf(0)
    internal var lastInteractionMs: Long = clockMs()
        private set
    internal var lastInteractionTick by mutableIntStateOf(0)
        private set
    internal var activePlanIsManual: Boolean = false
        private set

    fun updateActiveTheme(theme: SeasonalSceneTheme) {
        activeTheme = theme
    }

    fun recordUserInteraction() {
        lastInteractionMs = clockMs()
        lastInteractionTick++
        if (!activePlanIsManual && phase != FrostPhase.IDLE) {
            if (isStaticFrame) {
                reset()
            } else if (phase == FrostPhase.FREEZING || phase == FrostPhase.PLAYING) {
                earlyThawRequested = true
            }
        }
    }

    fun currentTimeMs(): Long = clockMs()

    fun elapsedSinceLastInteractionMs(): Long = (clockMs() - lastInteractionMs).coerceAtLeast(0L)

    fun triggerEarlyThaw() {
        if (isStaticFrame) {
            reset()
        } else if (phase == FrostPhase.FREEZING || phase == FrostPhase.PLAYING) {
            earlyThawRequested = true
        }
    }

    fun triggerManualMoment() {
        manualTriggerTick++
    }

    /** Alias used by the Profile "Preview" button to play the active seasonal scene once. */
    fun triggerPreview() {
        manualTriggerTick++
    }

    internal fun startNewPlan(
        isManual: Boolean,
        staticMode: Boolean = false,
        themeOverride: SeasonalSceneTheme? = null,
    ): ScenePlan {
        val plan = director.nextPlan()
        activePlan = plan
        activePlanTheme = themeOverride ?: activeTheme
        nextTheme = null
        activePlanIsManual = isManual
        isStaticFrame = staticMode
        earlyThawRequested = false
        phase = if (staticMode) FrostPhase.PLAYING else FrostPhase.FREEZING
        if (!isManual) {
            sessionPlayCount++
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "theme=${activePlanTheme.key} manual=$isManual static=$staticMode seed=${plan.seed}")
        }
        return plan
    }

    internal fun reset() {
        phase = FrostPhase.IDLE
        activePlan = null
        nextTheme = null
        activePlanIsManual = false
        isStaticFrame = false
        earlyThawRequested = false
    }
}

/**
 * Single-Canvas continuous seasonal & festival overlay drawn BEHIND the floating island nav icons.
 * - Frost tint stays around 35% opacity so nav icons stay sharp at 100% opacity and tappable.
 * - No wipe transitions; smooth 400ms fade in on start and 400ms fade out on touch.
 * - Once the screensaver starts after 3 min idle, the frost background stays on continuously
 *   while each scene loops seamlessly (12–20s × 2–3 loops) and crossfades only characters/props
 *   over ~1.5s into the next scene.
 * - Driven strictly by `withFrameNanos`; zero allocations per frame; still frame for reduced motion
 *   or Battery Saver; pauses when app goes to background.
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
    val safePadXPx = with(density) { IslandSceneLoop.SAFE_PADDING_DP.dp.toPx() }
    val safePadYPx = with(density) { IslandSceneLoop.SAFE_PADDING_DP.dp.toPx() }
    val targetSpriteHeightPx = with(density) { IslandSceneLoop.TARGET_SPRITE_HEIGHT_DP.dp.toPx() }

    val totalElapsedSec = remember { mutableFloatStateOf(0f) }
    val sceneElapsedSec = remember { mutableFloatStateOf(0f) }
    val bgAlphaState = remember { mutableFloatStateOf(0f) }
    val crossfadeProgressState = remember { mutableFloatStateOf(0f) }
    var isForeground by remember { mutableStateOf(true) }

    val pillClipPath = remember { Path() }
    val props = remember { PixelSpriteCache.getProps() }
    val currentCast = remember(controller.activePlanTheme) {
        IslandSceneEngine.buildCast(controller.activePlanTheme)
    }
    val incomingTheme = controller.nextTheme
    val incomingCast = remember(incomingTheme) {
        incomingTheme?.let { IslandSceneEngine.buildCast(it) }
    }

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

    // Idle screensaver launcher: starts after 3 min idle and stays active until user interacts
    LaunchedEffect(holidayAnimationsEnabled, isForeground) {
        if (!holidayAnimationsEnabled || !isForeground) {
            if (!controller.activePlanIsManual) {
                controller.reset()
            }
            return@LaunchedEffect
        }

        var lastHandledInteractionTick = controller.lastInteractionTick
        var waitReferenceMs = controller.lastInteractionMs

        while (true) {
            if (controller.lastInteractionTick != lastHandledInteractionTick) {
                lastHandledInteractionTick = controller.lastInteractionTick
                waitReferenceMs = controller.lastInteractionMs
            }

            val elapsed = (controller.currentTimeMs() - waitReferenceMs).coerceAtLeast(0L)
            val remainingMs = (SeasonalFrostConfig.INACTIVITY_TIMEOUT_MS - elapsed).coerceAtLeast(0L)
            if (remainingMs > 0L) {
                delay(remainingMs)
                continue
            }
            if (!isForeground || !holidayAnimationsEnabled) break
            if (controller.lastInteractionTick != lastHandledInteractionTick) continue

            val staticMode = isReducedMotionEnabled(context) || isBatterySaverOn(context)
            if (controller.phase == FrostPhase.IDLE) {
                controller.startNewPlan(isManual = false, staticMode = staticMode)
                while (controller.phase != FrostPhase.IDLE) {
                    delay(250L)
                }
                waitReferenceMs = controller.currentTimeMs()
                lastHandledInteractionTick = controller.lastInteractionTick
            } else {
                delay(400L)
            }
        }
    }

    // Preview / long-press immediate trigger (shows a still frame if reduced motion or Battery Saver is ON)
    LaunchedEffect(controller.manualTriggerTick) {
        if (controller.manualTriggerTick == 0) return@LaunchedEffect
        if (!isForeground) return@LaunchedEffect
        val staticMode = isReducedMotionEnabled(context) || isBatterySaverOn(context)
        val plan = controller.startNewPlan(isManual = true, staticMode = staticMode)
        if (staticMode) {
            val dur = IslandSceneLoop.loopDurationForSeed(plan.seed)
            sceneElapsedSec.floatValue = dur * 0.40f
            totalElapsedSec.floatValue = dur * 0.40f
            bgAlphaState.floatValue = 1f
            crossfadeProgressState.floatValue = 0f
            delay(STATIC_PREVIEW_HOLD_MS)
            if (controller.activePlan === plan && controller.isStaticFrame) {
                controller.reset()
            }
        }
    }

    // Continuous time-driven loop (skipped completely in static mode)
    LaunchedEffect(controller.activePlan, controller.isStaticFrame) {
        val plan = controller.activePlan ?: return@LaunchedEffect
        if (controller.phase == FrostPhase.IDLE) return@LaunchedEffect
        if (controller.isStaticFrame) {
            val dur = IslandSceneLoop.loopDurationForSeed(plan.seed)
            sceneElapsedSec.floatValue = dur * 0.40f
            totalElapsedSec.floatValue = dur * 0.40f
            bgAlphaState.floatValue = 1f
            crossfadeProgressState.floatValue = 0f
            return@LaunchedEffect
        }

        var startNanos = 0L
        var fadeStartSec = 0f
        var sceneStartSec = 0f
        var currentLoopDur = IslandSceneLoop.loopDurationForSeed(plan.seed)
        var currentLoopsTarget = IslandSceneLoop.loopsBeforeSwitch(plan.seed)
        var switchSeed = plan.seed
        var crossfadeActive = false
        var crossfadeStartSec = 0f

        bgAlphaState.floatValue = 0f
        totalElapsedSec.floatValue = 0f
        sceneElapsedSec.floatValue = 0f
        crossfadeProgressState.floatValue = 0f

        while (controller.phase != FrostPhase.IDLE && controller.activePlan === plan) {
            withFrameNanos { nowNanos ->
                if (startNanos == 0L) startNanos = nowNanos
                val elapsed = (nowNanos - startNanos) / 1_000_000_000f
                totalElapsedSec.floatValue = elapsed
                val sElapsed = elapsed - sceneStartSec
                sceneElapsedSec.floatValue = sElapsed

                if (controller.earlyThawRequested &&
                    (controller.phase == FrostPhase.FREEZING || controller.phase == FrostPhase.PLAYING)
                ) {
                    controller.earlyThawRequested = false
                    controller.phase = FrostPhase.THAWING
                    fadeStartSec = elapsed
                    crossfadeActive = false
                }

                when (controller.phase) {
                    FrostPhase.FREEZING -> {
                        val p = ((elapsed - fadeStartSec) / IslandSceneLoop.FADE_IN_OUT_SEC).coerceIn(0f, 1f)
                        bgAlphaState.floatValue = IslandSceneLoop.smoothStep(p)
                        if (p >= 1f) {
                            controller.phase = FrostPhase.PLAYING
                            bgAlphaState.floatValue = 1f
                        }
                    }

                    FrostPhase.PLAYING -> {
                        bgAlphaState.floatValue = 1f
                        if (controller.activePlanIsManual) {
                            // Preview plays 1 seamless loop then gently fades out over 400ms
                            if (sElapsed >= currentLoopDur) {
                                controller.phase = FrostPhase.THAWING
                                fadeStartSec = elapsed
                            }
                        } else {
                            // Continuous screensaver: frost background stays put, scenes repeat 2-3 loops
                            // then crossfade ONLY characters & props over 1.5s into the next scene.
                            val switchAtSec = currentLoopDur * currentLoopsTarget
                            if (!crossfadeActive && sElapsed >= switchAtSec) {
                                crossfadeActive = true
                                crossfadeStartSec = elapsed
                                controller.nextTheme = IslandSceneLoop.nextScreensaverTheme(controller.activePlanTheme)
                            }
                            if (crossfadeActive) {
                                val cfP = ((elapsed - crossfadeStartSec) / IslandSceneLoop.CROSSFADE_DURATION_SEC)
                                    .coerceIn(0f, 1f)
                                crossfadeProgressState.floatValue = IslandSceneLoop.smoothStep(cfP)
                                if (cfP >= 1f) {
                                    controller.activePlanTheme = controller.nextTheme ?: controller.activePlanTheme
                                    controller.nextTheme = null
                                    crossfadeActive = false
                                    crossfadeProgressState.floatValue = 0f
                                    sceneStartSec = elapsed
                                    switchSeed = switchSeed * 6364136223846793005L + 1442695040888963407L
                                    currentLoopDur = IslandSceneLoop.loopDurationForSeed(switchSeed)
                                    currentLoopsTarget = IslandSceneLoop.loopsBeforeSwitch(switchSeed)
                                }
                            }
                        }
                    }

                    FrostPhase.THAWING -> {
                        val p = ((elapsed - fadeStartSec) / IslandSceneLoop.FADE_IN_OUT_SEC).coerceIn(0f, 1f)
                        bgAlphaState.floatValue = 1f - IslandSceneLoop.smoothStep(p)
                        if (p >= 1f) {
                            controller.reset()
                        }
                    }

                    FrostPhase.IDLE -> Unit
                }
            }
        }
    }

    val plan = controller.activePlan
    if (plan == null || controller.phase == FrostPhase.IDLE) return

    val activeTheme = controller.activePlanTheme
    val tintColor = Color(if (isDark) activeTheme.darkTintArgb else activeTheme.lightTintArgb)
    val rimColor = Color(activeTheme.rimArgb)
    val loopDur = remember(plan.seed) { IslandSceneLoop.loopDurationForSeed(plan.seed) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val totalH = size.height
        val islandW = size.width
        val islandTop = (totalH - islandHeightPx).coerceAtLeast(0f)
        val islandH = min(islandHeightPx, totalH)

        val bgFade = bgAlphaState.floatValue.coerceIn(0f, 1f)
        if (bgFade <= 0.005f) return@Canvas

        val cf = crossfadeProgressState.floatValue.coerceIn(0f, 1f)
        val elapsed = totalElapsedSec.floatValue
        val sElapsed = sceneElapsedSec.floatValue
        val phase01 = IslandSceneLoop.loopPhase(sElapsed, loopDur)

        val charScale = IslandSceneLoop.computeIntegerScale(
            targetHeightPx = targetSpriteHeightPx,
            islandHeightPx = islandH,
            safePadYPx = safePadYPx,
            bitmapHeightPx = IslandSceneLoop.CHARACTER_BITMAP_H,
        )

        pillClipPath.reset()
        pillClipPath.addRoundRect(
            RoundRect(
                rect = Rect(0f, islandTop, islandW, islandTop + islandH),
                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
            ),
        )

        clipPath(pillClipPath) {
            // Subtle cool frost veil (~35% opacity) so nav icons on top stay crisp at 100% opacity
            drawRoundRect(
                color = tintColor.copy(alpha = IslandSceneLoop.FROST_TINT_ALPHA * bgFade),
                topLeft = Offset(0f, islandTop),
                size = Size(islandW, islandH),
                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
            )

            // Delicate inner frost rim
            drawRoundRect(
                color = rimColor.copy(alpha = (if (isDark) 0.42f else 0.58f) * bgFade),
                topLeft = Offset(1.5f, islandTop + 1.5f),
                size = Size(islandW - 3f, islandH - 3f),
                cornerRadius = CornerRadius(cornerRadiusPx - 1f, cornerRadiusPx - 1f),
                style = Stroke(width = 2.4f),
            )

            val outgoingAlpha = (1f - cf) * bgFade
            IslandSceneEngine.drawScene(
                scope = this,
                theme = activeTheme,
                cast = currentCast,
                props = props,
                islandTop = islandTop,
                islandW = islandW,
                islandH = islandH,
                phase01 = phase01,
                elapsedSec = elapsed,
                charScale = charScale,
                safePadXPx = safePadXPx,
                safePadYPx = safePadYPx,
                alpha = outgoingAlpha,
            )

            if (incomingTheme != null && incomingCast != null && cf > 0.01f) {
                val incomingAlpha = cf * bgFade
                IslandSceneEngine.drawScene(
                    scope = this,
                    theme = incomingTheme,
                    cast = incomingCast,
                    props = props,
                    islandTop = islandTop,
                    islandW = islandW,
                    islandH = islandH,
                    phase01 = phase01,
                    elapsedSec = elapsed,
                    charScale = charScale,
                    safePadXPx = safePadXPx,
                    safePadYPx = safePadYPx,
                    alpha = incomingAlpha,
                )
            }
        }
    }
}
