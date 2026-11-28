package com.example.medianest.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedSelectionHighlightTest {

    @Test
    fun isSpeedSelected_exactMatch_returnsTrue() {
        assertTrue(isSpeedSelected(1.0f, 1.0f))
        assertTrue(isSpeedSelected(0.25f, 0.25f))
        assertTrue(isSpeedSelected(1.25f, 1.25f))
        assertTrue(isSpeedSelected(2.0f, 2.0f))
    }

    @Test
    fun isSpeedSelected_withinFloatTolerance_returnsTrue() {
        assertTrue(isSpeedSelected(1.0f, 1.005f))
        assertTrue(isSpeedSelected(1.5f, 1.495f))
        assertTrue(isSpeedSelected(0.75f, 0.759f))
    }

    @Test
    fun isSpeedSelected_outsideToleranceOrDifferentSpeed_returnsFalse() {
        assertFalse(isSpeedSelected(1.0f, 1.25f))
        assertFalse(isSpeedSelected(0.25f, 0.5f))
        assertFalse(isSpeedSelected(1.0f, 1.015f))
        assertFalse(isSpeedSelected(1.5f, 1.48f))
    }
}
