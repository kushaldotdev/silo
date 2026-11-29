package com.example.silo.service

import com.example.silo.data.local.entity.DownloadEntity
import com.example.silo.data.local.entity.DownloadStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.util.UUID

class DownloadPathResolverTest {

    @Test
    fun deleteOwnedFilesSafely_returnsFalseWithoutThrowingOnInvalidUuid() {
        val tempDir = Files.createTempDirectory("silo-path-test").toFile()
        try {
            val entity = DownloadEntity(
                id = 1L,
                downloadUuid = "uuid-sort-1",
                videoId = "vid-1",
                url = "https://example.com/watch?v=1",
                format = "video",
                quality = "1080p",
                title = "Oldest Upload",
                status = DownloadStatus.FAILED
            )

            assertFalse(DownloadPathResolver.isValidUuid(entity.downloadUuid))
            assertFalse(
                DownloadPathResolver.deleteOwnedFilesSafely(
                    entity = entity,
                    filesDir = tempDir,
                    extensions = listOf("mp4", "webm"),
                    includeOutputs = true
                )
            )
            assertFalse(
                DownloadPathResolver.deleteOwnedFilesSafely(
                    entity = entity,
                    filesDir = tempDir,
                    extensions = listOf("mp4"),
                    includeOutputs = false
                )
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun deleteOwnedFilesSafely_deletesOwnedFilesForValidUuid() {
        val tempDir = Files.createTempDirectory("silo-path-test-valid").toFile()
        try {
            val uuid = UUID.randomUUID().toString()
            val entity = DownloadEntity(
                id = 2L,
                downloadUuid = uuid,
                videoId = "vid-2",
                url = "https://example.com/watch?v=2",
                format = "video",
                quality = "720p",
                title = "Valid Upload",
                status = DownloadStatus.COMPLETED
            )

            val outputDir = DownloadPathResolver.resolveOutputDir(entity, tempDir).apply { mkdirs() }
            val tempVideo = DownloadPathResolver.tempVideoFile(entity, outputDir).apply { writeText("tmp") }
            val finalVideo = DownloadPathResolver.outputFile(entity, outputDir, "mp4").apply { writeText("mp4") }

            assertTrue(tempVideo.exists())
            assertTrue(finalVideo.exists())

            assertTrue(
                DownloadPathResolver.deleteOwnedFilesSafely(
                    entity = entity,
                    filesDir = tempDir,
                    extensions = listOf("mp4"),
                    includeOutputs = true
                )
            )

            assertFalse(tempVideo.exists())
            assertFalse(finalVideo.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
