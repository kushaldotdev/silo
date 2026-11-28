package com.example.medianest.worker

import java.util.Locale

data class StorageCheckResult(
    val isSufficient: Boolean,
    val cause: String? = null
)

/**
 * Pure policy helpers for bulk download storage checks and cancellation causes.
 */
object BulkDownloadPolicy {
    const val MIN_UNKNOWN_FILE_SPACE_BYTES = 10L * 1024L * 1024L

    fun checkBulkStorage(totalSizeBytes: Long, usableSpaceBytes: Long): StorageCheckResult {
        if ((totalSizeBytes > 0L && usableSpaceBytes <= totalSizeBytes) || usableSpaceBytes <= 0L) {
            val cause = if (totalSizeBytes > 0L) {
                "Insufficient storage space (need ${formatBytes(totalSizeBytes)}, ${formatBytes(usableSpaceBytes)} available)"
            } else {
                "Insufficient storage space (${formatBytes(usableSpaceBytes)} available)"
            }
            return StorageCheckResult(isSufficient = false, cause = cause)
        }
        return StorageCheckResult(isSufficient = true)
    }

    fun checkFileStorage(
        requiredBytes: Long,
        usableSpaceBytes: Long,
        minUnknownThresholdBytes: Long = MIN_UNKNOWN_FILE_SPACE_BYTES
    ): StorageCheckResult {
        if (usableSpaceBytes <= 0L) {
            return StorageCheckResult(
                isSufficient = false,
                cause = "Insufficient storage space (${formatBytes(usableSpaceBytes)} available)"
            )
        }
        if (requiredBytes > 0L && usableSpaceBytes <= requiredBytes) {
            return StorageCheckResult(
                isSufficient = false,
                cause = "Insufficient storage space (need ${formatBytes(requiredBytes)}, ${formatBytes(usableSpaceBytes)} available)"
            )
        }
        if (requiredBytes <= 0L && usableSpaceBytes < minUnknownThresholdBytes) {
            return StorageCheckResult(
                isSufficient = false,
                cause = "Insufficient storage space (${formatBytes(usableSpaceBytes)} available)"
            )
        }
        return StorageCheckResult(isSufficient = true)
    }

    fun noDownloadableCause(
        totalVideos: Int,
        alreadyPresentCount: Int,
        unavailableCount: Int,
        failedCount: Int
    ): String {
        return when {
            alreadyPresentCount > 0 && unavailableCount == 0 && failedCount == 0 ->
                "All selected videos are already downloaded or queued"
            alreadyPresentCount > 0 ->
                "All selected videos are already downloaded or unavailable"
            totalVideos > 0 && failedCount == totalVideos ->
                "Failed to fetch metadata for all selected videos"
            unavailableCount > 0 && failedCount == 0 ->
                "No downloadable videos available in requested quality"
            else ->
                "No downloadable videos found"
        }
    }

    fun isDiskFullError(throwable: Throwable?): Boolean {
        var current = throwable
        var depth = 0
        while (current != null && depth < 5) {
            val msg = current.message
            if (!msg.isNullOrBlank() && (
                    msg.contains("ENOSPC", ignoreCase = true) ||
                        msg.contains("No space left", ignoreCase = true) ||
                        msg.contains("Insufficient storage space", ignoreCase = true)
                    )
            ) {
                return true
            }
            current = current.cause
            depth++
        }
        return false
    }

    fun formatBytes(bytes: Long): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        if (safeBytes < 1024L) return "$safeBytes B"
        val kb = safeBytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }
}
