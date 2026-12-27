package com.example.ui

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.hapticsDataStore: DataStore<Preferences> by preferencesDataStore(name = "haptics_settings")

class HapticsSettingsStore(private val context: Context) {
    private object Keys {
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    }

    val hapticsEnabledFlow: Flow<Boolean> = context.hapticsDataStore.data.map { prefs ->
        prefs[Keys.HAPTICS_ENABLED] ?: true
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.hapticsDataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }
}

enum class HapticEvent {
    TICK,
    SOFT_TICK,
    LOW_TICK,
    TOGGLE_ON,
    TOGGLE_OFF,
    QUICK_RISE,
    CLICK,
    SLOW_RISE,
    CONFIRM,
    REJECT,
    CONTEXT_CLICK,
}

const val MIN_HAPTIC_INTERVAL_MS: Long = 40L

/**
 * Pure gating helper: returns true only when app haptics are enabled,
 * system Touch Feedback is enabled, and at least [MIN_HAPTIC_INTERVAL_MS]
 * has elapsed since the previous haptic fired.
 */
internal fun shouldFireHaptic(
    appEnabled: Boolean,
    systemEnabled: Boolean,
    nowElapsedMs: Long,
    lastFiredElapsedMs: Long,
): Boolean {
    if (!appEnabled || !systemEnabled) return false
    if (lastFiredElapsedMs >= 0L && (nowElapsedMs - lastFiredElapsedMs) < MIN_HAPTIC_INTERVAL_MS) {
        return false
    }
    return true
}

/**
 * Central haptics manager used by every screen and component in Closet Stylist.
 * Prefers VibrationEffect.Composition primitives on Android 11+ when supported,
 * otherwise falls back gracefully to View.performHapticFeedback, and stays silent
 * when the device has no vibration motor or system touch feedback is turned off.
 */
class HapticsManager(
    private val context: Context,
    private val view: View,
    initialEnabled: Boolean = true,
) {
    @Volatile
    var enabled: Boolean = initialEnabled

    @Volatile
    private var lastFiredElapsedMs: Long = -1L

    private val vibrator: Vibrator? by lazy {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    private val hasVibrator: Boolean
        get() = vibrator?.hasVibrator() == true

    fun perform(event: HapticEvent) {
        val now = SystemClock.elapsedRealtime()
        if (!shouldFireHaptic(enabled, isSystemTouchFeedbackEnabled(), now, lastFiredElapsedMs)) {
            return
        }
        val vib = vibrator
        if (vib == null || !hasVibrator) {
            return
        }
        lastFiredElapsedMs = now

        val playedRich = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            tryPlayComposition(vib, event)
        } else {
            false
        }

        if (!playedRich) {
            playViewFallback(event)
        }
    }

    fun tick() = perform(HapticEvent.TICK)
    fun softTick() = perform(HapticEvent.SOFT_TICK)
    fun lowTick() = perform(HapticEvent.LOW_TICK)
    fun toggle(checked: Boolean) = perform(if (checked) HapticEvent.TOGGLE_ON else HapticEvent.TOGGLE_OFF)
    fun quickRise() = perform(HapticEvent.QUICK_RISE)
    fun click() = perform(HapticEvent.CLICK)
    fun slowRise() = perform(HapticEvent.SLOW_RISE)
    fun confirm() = perform(HapticEvent.CONFIRM)
    fun reject() = perform(HapticEvent.REJECT)
    fun contextClick() = perform(HapticEvent.CONTEXT_CLICK)

    private fun isSystemTouchFeedbackEnabled(): Boolean = runCatching {
        Settings.System.getInt(
            context.contentResolver,
            Settings.System.HAPTIC_FEEDBACK_ENABLED,
            1,
        ) != 0
    }.getOrDefault(true)

    private fun tryPlayComposition(vib: Vibrator, event: HapticEvent): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val specs: List<Pair<Int, Float>> = when (event) {
                HapticEvent.TICK -> listOf(
                    VibrationEffect.Composition.PRIMITIVE_TICK to 0.45f,
                )
                HapticEvent.SOFT_TICK -> listOf(
                    VibrationEffect.Composition.PRIMITIVE_TICK to 0.30f,
                )
                HapticEvent.LOW_TICK -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        listOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK to 0.45f)
                    } else {
                        listOf(VibrationEffect.Composition.PRIMITIVE_TICK to 0.32f)
                    }
                }
                HapticEvent.TOGGLE_ON -> listOf(
                    VibrationEffect.Composition.PRIMITIVE_CLICK to 0.55f,
                )
                HapticEvent.TOGGLE_OFF -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        listOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK to 0.40f)
                    } else {
                        listOf(VibrationEffect.Composition.PRIMITIVE_TICK to 0.28f)
                    }
                }
                HapticEvent.QUICK_RISE -> listOf(
                    VibrationEffect.Composition.PRIMITIVE_QUICK_RISE to 0.55f,
                )
                HapticEvent.CLICK -> listOf(
                    VibrationEffect.Composition.PRIMITIVE_CLICK to 0.50f,
                )
                HapticEvent.SLOW_RISE -> listOf(
                    VibrationEffect.Composition.PRIMITIVE_SLOW_RISE to 0.45f,
                )
                HapticEvent.CONFIRM -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        listOf(
                            VibrationEffect.Composition.PRIMITIVE_CLICK to 0.60f,
                            VibrationEffect.Composition.PRIMITIVE_THUD to 0.42f,
                        )
                    } else {
                        listOf(
                            VibrationEffect.Composition.PRIMITIVE_CLICK to 0.55f,
                            VibrationEffect.Composition.PRIMITIVE_TICK to 0.40f,
                        )
                    }
                }
                HapticEvent.REJECT -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        listOf(
                            VibrationEffect.Composition.PRIMITIVE_SPIN to 0.40f,
                            VibrationEffect.Composition.PRIMITIVE_LOW_TICK to 0.50f,
                        )
                    } else {
                        listOf(
                            VibrationEffect.Composition.PRIMITIVE_TICK to 0.45f,
                            VibrationEffect.Composition.PRIMITIVE_TICK to 0.45f,
                        )
                    }
                }
                HapticEvent.CONTEXT_CLICK -> listOf(
                    VibrationEffect.Composition.PRIMITIVE_CLICK to 0.65f,
                )
            }

            val primitiveIds = specs.map { it.first }.distinct().toIntArray()
            if (!vib.areAllPrimitivesSupported(*primitiveIds)) {
                return@runCatching false
            }

            val composition = VibrationEffect.startComposition()
            specs.forEachIndexed { idx, (primitive, scale) ->
                val delayMs = if (idx == 0) 0 else when (event) {
                    HapticEvent.CONFIRM -> 42
                    HapticEvent.REJECT -> 55
                    else -> 36
                }
                composition.addPrimitive(primitive, scale.coerceIn(0f, 1f), delayMs)
            }
            vib.vibrate(composition.compose())
            true
        }.getOrDefault(false)
    }

    private fun playViewFallback(event: HapticEvent) {
        val constant = when (event) {
            HapticEvent.TICK, HapticEvent.SOFT_TICK, HapticEvent.LOW_TICK ->
                HapticFeedbackConstants.CLOCK_TICK
            HapticEvent.TOGGLE_ON ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    HapticFeedbackConstants.TOGGLE_ON
                } else {
                    HapticFeedbackConstants.CLOCK_TICK
                }
            HapticEvent.TOGGLE_OFF ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    HapticFeedbackConstants.TOGGLE_OFF
                } else {
                    HapticFeedbackConstants.CLOCK_TICK
                }
            HapticEvent.QUICK_RISE, HapticEvent.CLICK, HapticEvent.SLOW_RISE, HapticEvent.CONTEXT_CLICK ->
                HapticFeedbackConstants.CONTEXT_CLICK
            HapticEvent.CONFIRM ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.VIRTUAL_KEY
                }
            HapticEvent.REJECT ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.REJECT
                } else {
                    HapticFeedbackConstants.LONG_PRESS
                }
        }
        runCatching {
            view.performHapticFeedback(constant)
        }
    }
}

val LocalHapticsManager = staticCompositionLocalOf<HapticsManager?> { null }

@Composable
fun rememberHapticsManager(enabled: Boolean): HapticsManager {
    val context = LocalContext.current
    val view = LocalView.current
    val manager = remember(context, view) {
        HapticsManager(context.applicationContext, view, initialEnabled = enabled)
    }
    LaunchedEffect(manager, enabled) {
        manager.enabled = enabled
    }
    return manager
}
