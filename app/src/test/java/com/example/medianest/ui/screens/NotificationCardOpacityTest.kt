package com.example.medianest.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationCardOpacityTest {

    @Test
    fun notificationCardAlpha_unreadIsOpaque() {
        assertEquals(1f, notificationCardAlpha(isRead = false), 0f)
    }

    @Test
    fun notificationCardAlpha_readIsHalfOpacity() {
        assertEquals(0.5f, notificationCardAlpha(isRead = true), 0f)
    }
}
