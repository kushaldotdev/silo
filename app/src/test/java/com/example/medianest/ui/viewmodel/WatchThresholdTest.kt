package com.example.medianest.ui.viewmodel

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchThresholdTest {

    @Test
    fun longVideo_marksWatchedAtTwoMinutesRemaining() {
        val sixtyMinutesMs = 60L * 60L * 1000L
        val fiftyEightMinutesMs = 58L * 60L * 1000L

        assertFalse(isWatchThresholdReached(fiftyEightMinutesMs - 1L, sixtyMinutesMs))
        assertTrue(isWatchThresholdReached(fiftyEightMinutesMs, sixtyMinutesMs))
        assertTrue(isWatchThresholdReached(sixtyMinutesMs, sixtyMinutesMs))
    }

    @Test
    fun tenMinuteBoundary_marksWatchedAtEightMinutes() {
        val tenMinutesMs = 10L * 60L * 1000L
        val eightMinutesMs = 8L * 60L * 1000L

        assertFalse(isWatchThresholdReached(eightMinutesMs - 1L, tenMinutesMs))
        assertTrue(isWatchThresholdReached(eightMinutesMs, tenMinutesMs))
    }

    @Test
    fun shortVideo_requiresEightyPercent() {
        val ninetySecondsMs = 90L * 1000L
        val thirtySecondsMs = 30L * 1000L
        val seventyTwoSecondsMs = 72L * 1000L

        assertFalse(isWatchThresholdReached(0L, ninetySecondsMs))
        assertFalse(isWatchThresholdReached(thirtySecondsMs, ninetySecondsMs))
        assertFalse(isWatchThresholdReached(seventyTwoSecondsMs - 1L, ninetySecondsMs))
        assertTrue(isWatchThresholdReached(seventyTwoSecondsMs, ninetySecondsMs))
        assertTrue(isWatchThresholdReached(ninetySecondsMs, ninetySecondsMs))
    }

    @Test
    fun invalidDurationOrPosition_returnsFalse() {
        assertFalse(isWatchThresholdReached(0L, 0L))
        assertFalse(isWatchThresholdReached(1000L, -1L))
        assertFalse(isWatchThresholdReached(-1L, 60_000L))
    }
}
