package com.example

import com.example.ui.MIN_HAPTIC_INTERVAL_MS
import com.example.ui.shouldFireHaptic
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HapticsGatingTest {

    @Test
    fun firstHapticFiresWhenBothTogglesEnabled() {
        assertTrue(
            shouldFireHaptic(
                appEnabled = true,
                systemEnabled = true,
                nowElapsedMs = 100L,
                lastFiredElapsedMs = -1L,
            ),
        )
    }

    @Test
    fun skippedWhenAppToggleIsOff() {
        assertFalse(
            shouldFireHaptic(
                appEnabled = false,
                systemEnabled = true,
                nowElapsedMs = 500L,
                lastFiredElapsedMs = 0L,
            ),
        )
    }

    @Test
    fun skippedWhenSystemTouchFeedbackIsOff() {
        assertFalse(
            shouldFireHaptic(
                appEnabled = true,
                systemEnabled = false,
                nowElapsedMs = 500L,
                lastFiredElapsedMs = 0L,
            ),
        )
    }

    @Test
    fun debouncedInsideMinimumInterval() {
        assertFalse(
            shouldFireHaptic(
                appEnabled = true,
                systemEnabled = true,
                nowElapsedMs = 100L + MIN_HAPTIC_INTERVAL_MS - 1L,
                lastFiredElapsedMs = 100L,
            ),
        )
    }

    @Test
    fun allowedAtOrAfterMinimumInterval() {
        assertTrue(
            shouldFireHaptic(
                appEnabled = true,
                systemEnabled = true,
                nowElapsedMs = 100L + MIN_HAPTIC_INTERVAL_MS,
                lastFiredElapsedMs = 100L,
            ),
        )
    }
}
