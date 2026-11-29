package com.example.silo.ui.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class UiUtilsSortTest {

    @Test
    fun parseUploadDate_anchorsRelativeStringsToAddedAt() {
        val anchorMillis = 1_700_000_000_000L
        val twoWeeksMs = 14L * 24 * 60 * 60 * 1000L
        val parsed = UiUtils.parseUploadDate("2 weeks ago", anchorMillis = anchorMillis)
        assertNotNull(parsed)
        assertEquals(anchorMillis - twoWeeksMs, parsed!!.time)
    }

    @Test
    fun parseUploadDate_handlesIsoAndBlank() {
        assertNull(UiUtils.parseUploadDate(null))
        assertNull(UiUtils.parseUploadDate("   "))
        val iso = UiUtils.parseUploadDate("2024-05-01T10:00:00Z")
        assertNotNull(iso)
    }

    @Test
    fun formatCardDate_optionAShowsWatchedOnlyWhenPreferredAndPresent() {
        val twoHoursAgo = System.currentTimeMillis() - 2L * 60 * 60 * 1000L
        val watchedText = UiUtils.formatCardDate(
            uploadDate = "2020-01-01",
            lastWatchedAt = twoHoursAgo,
            preferLastWatched = true
        )
        assertNotNull(watchedText)
        assertTrue(watchedText!!.startsWith("Watched "))

        val fallbackText = UiUtils.formatCardDate(
            uploadDate = "2020-01-01",
            lastWatchedAt = null,
            preferLastWatched = true
        )
        assertNotNull(fallbackText)
        assertTrue(!fallbackText!!.startsWith("Watched "))

        val publishedText = UiUtils.formatCardDate(
            uploadDate = "2020-01-01",
            lastWatchedAt = twoHoursAgo,
            preferLastWatched = false
        )
        assertNotNull(publishedText)
        assertTrue(!publishedText!!.startsWith("Watched "))
    }

    @Test
    fun nullsLastComparator_keepsNullsLastInBothDirections() {
        data class Item(val id: String, val ts: Long?)
        val items = listOf(Item("a", null), Item("b", 200L), Item("c", 100L), Item("d", null))

        val asc = items.sortedWith(UiUtils.nullsLastComparator(ascending = true) { it.ts })
        assertEquals(listOf("c", "b", "a", "d"), asc.map { it.id })

        val desc = items.sortedWith(UiUtils.nullsLastComparator(ascending = false) { it.ts })
        assertEquals(listOf("b", "c", "a", "d"), desc.map { it.id })
    }
}
