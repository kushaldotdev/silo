package com.example.medianest.ui.viewmodel

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSpeedResetTest {

    @Test
    fun freshTrack_resetsSpeed() {
        assertTrue(shouldResetSpeedForTrack(previousVideoId = null, newVideoId = "video_1"))
    }

    @Test
    fun differentTrack_resetsSpeed() {
        assertTrue(shouldResetSpeedForTrack(previousVideoId = "video_1", newVideoId = "video_2"))
    }

    @Test
    fun sameTrackReload_preservesSpeed() {
        assertFalse(shouldResetSpeedForTrack(previousVideoId = "video_1", newVideoId = "video_1"))
    }
}
