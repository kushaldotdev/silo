package com.example.medianest.worker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BulkDownloadPolicyTest {

    @Test
    fun checkBulkStorage_sufficientWhenUsableExceedsTotal() {
        val result = BulkDownloadPolicy.checkBulkStorage(
            totalSizeBytes = 500L * 1024L * 1024L,
            usableSpaceBytes = 1024L * 1024L * 1024L
        )
        assertTrue(result.isSufficient)
        assertNull(result.cause)
    }

    @Test
    fun checkBulkStorage_insufficientWhenUsableEqualsTotal() {
        val size = 500L * 1024L * 1024L
        val result = BulkDownloadPolicy.checkBulkStorage(
            totalSizeBytes = size,
            usableSpaceBytes = size
        )
        assertFalse(result.isSufficient)
        assertTrue(result.cause!!.startsWith("Insufficient storage space"))
        assertTrue(result.cause!!.contains("need 500.0 MB"))
        assertTrue(result.cause!!.contains("500.0 MB available"))
    }

    @Test
    fun checkBulkStorage_insufficientWhenUsableLessThanTotal() {
        val result = BulkDownloadPolicy.checkBulkStorage(
            totalSizeBytes = 2L * 1024L * 1024L * 1024L,
            usableSpaceBytes = 512L * 1024L * 1024L
        )
        assertFalse(result.isSufficient)
        assertEquals(
            "Insufficient storage space (need 2.00 GB, 512.0 MB available)",
            result.cause
        )
    }

    @Test
    fun checkBulkStorage_insufficientWhenUsableIsZeroEvenIfTotalUnknown() {
        val result = BulkDownloadPolicy.checkBulkStorage(
            totalSizeBytes = 0L,
            usableSpaceBytes = 0L
        )
        assertFalse(result.isSufficient)
        assertEquals("Insufficient storage space (0 B available)", result.cause)
    }

    @Test
    fun checkBulkStorage_sufficientWhenTotalUnknownAndUsablePositive() {
        val result = BulkDownloadPolicy.checkBulkStorage(
            totalSizeBytes = 0L,
            usableSpaceBytes = 100L * 1024L * 1024L
        )
        assertTrue(result.isSufficient)
        assertNull(result.cause)
    }

    @Test
    fun checkFileStorage_usesKnownSizeAndUnknownMinimumThreshold() {
        val unknownOk = BulkDownloadPolicy.checkFileStorage(
            requiredBytes = 0L,
            usableSpaceBytes = BulkDownloadPolicy.MIN_UNKNOWN_FILE_SPACE_BYTES
        )
        assertTrue(unknownOk.isSufficient)

        val unknownLow = BulkDownloadPolicy.checkFileStorage(
            requiredBytes = 0L,
            usableSpaceBytes = BulkDownloadPolicy.MIN_UNKNOWN_FILE_SPACE_BYTES - 1L
        )
        assertFalse(unknownLow.isSufficient)
        assertTrue(unknownLow.cause!!.startsWith("Insufficient storage space"))

        val knownLow = BulkDownloadPolicy.checkFileStorage(
            requiredBytes = 50L * 1024L * 1024L,
            usableSpaceBytes = 40L * 1024L * 1024L
        )
        assertFalse(knownLow.isSufficient)
        assertEquals(
            "Insufficient storage space (need 50.0 MB, 40.0 MB available)",
            knownLow.cause
        )
    }

    @Test
    fun noDownloadableCause_reflectsReasonAccurately() {
        assertEquals(
            "All selected videos are already downloaded or queued",
            BulkDownloadPolicy.noDownloadableCause(
                totalVideos = 5,
                alreadyPresentCount = 5,
                unavailableCount = 0,
                failedCount = 0
            )
        )
        assertEquals(
            "All selected videos are already downloaded or unavailable",
            BulkDownloadPolicy.noDownloadableCause(
                totalVideos = 5,
                alreadyPresentCount = 3,
                unavailableCount = 2,
                failedCount = 0
            )
        )
        assertEquals(
            "Failed to fetch metadata for all selected videos",
            BulkDownloadPolicy.noDownloadableCause(
                totalVideos = 4,
                alreadyPresentCount = 0,
                unavailableCount = 0,
                failedCount = 4
            )
        )
        assertEquals(
            "No downloadable videos available in requested quality",
            BulkDownloadPolicy.noDownloadableCause(
                totalVideos = 3,
                alreadyPresentCount = 0,
                unavailableCount = 3,
                failedCount = 0
            )
        )
        assertEquals(
            "No downloadable videos found",
            BulkDownloadPolicy.noDownloadableCause(
                totalVideos = 3,
                alreadyPresentCount = 0,
                unavailableCount = 1,
                failedCount = 2
            )
        )
    }

    @Test
    fun isDiskFullError_detectsEnospcAndCauseChains() {
        assertTrue(BulkDownloadPolicy.isDiskFullError(IOException("write failed: ENOSPC (No space left on device)")))
        assertTrue(BulkDownloadPolicy.isDiskFullError(RuntimeException("outer", IOException("No space left on device"))))
        assertTrue(BulkDownloadPolicy.isDiskFullError(IOException("Insufficient storage space (need 10.0 MB, 1.0 MB available)")))
        assertFalse(BulkDownloadPolicy.isDiskFullError(IOException("Connection reset by peer")))
        assertFalse(BulkDownloadPolicy.isDiskFullError(null))
    }
}
