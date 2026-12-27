package com.example

import com.example.detection.ShapeDetector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectionThresholdTest {

    @Test
    fun lowLuminanceFlagsTooDark() {
        assertTrue(ShapeDetector.isTooDark(0.05f))
        assertTrue(ShapeDetector.isTooDark(0.14f))
        assertFalse(ShapeDetector.isTooDark(0.15f))
        assertFalse(ShapeDetector.isTooDark(0.5f))
    }
}
