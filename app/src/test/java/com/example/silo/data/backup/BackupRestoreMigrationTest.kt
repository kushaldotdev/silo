package com.example.silo.data.backup

import com.example.silo.data.local.dao.DownloadDao
import com.example.silo.data.local.dao.FolderDao
import com.example.silo.data.local.dao.HistoryDao
import com.example.silo.data.local.dao.LinkHistoryDao
import com.example.silo.data.local.dao.PlaylistDao
import com.example.silo.data.local.dao.SubscriptionDao
import com.example.silo.data.local.dao.VideoDao
import com.example.silo.data.local.dao.VideoFolderDao
import com.example.silo.data.local.entity.DownloadEntity
import com.example.silo.data.local.entity.DownloadStatus
import com.example.silo.data.local.entity.FolderEntity
import com.example.silo.data.local.entity.HistoryEntity
import com.example.silo.data.local.entity.LinkHistoryEntity
import com.example.silo.data.local.entity.MostViewedVideo
import com.example.silo.data.local.entity.PlaylistEntity
import com.example.silo.data.local.entity.SubscriptionEntity
import com.example.silo.data.local.entity.VideoEntity
import com.example.silo.data.local.entity.VideoFolderJoin
import com.example.silo.data.local.entity.WatchSessionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupRestoreMigrationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun siloExportImportRoundTrip_preservesWatchCountDownloadsAndAllTables() = runBlocking {
        val sourceFilesDir = Files.createTempDirectory("silo-export-src").toFile()
        val destFilesDir = Files.createTempDirectory("silo-restore-dst").toFile()
        try {
            val videoDir = File(sourceFilesDir, "Silo/video").apply { mkdirs() }
            val audioDir = File(sourceFilesDir, "Silo/audio").apply { mkdirs() }

            val videoFile = File(videoDir, "v1_1080p.mp4").apply { writeText("video-bytes") }
            val audioFile = File(audioDir, "My Song - a1b2c3d4 - best.m4a").apply { writeText("audio-bytes") }

            val sourceDb = FakeBackupDatabase().apply {
                videos["v1"] = VideoEntity(
                    id = "v1",
                    title = "Watched Video",
                    channelName = "Channel One",
                    localFilePath = videoFile.absolutePath,
                    favorite = true,
                    addedAt = 1000L,
                    lastPlayedAt = 2000L,
                    downloadedAt = 1500L,
                    watchCount = 3,
                    mediaType = "VIDEO"
                )
                videos["v2"] = VideoEntity(
                    id = "v2",
                    title = "My Song",
                    channelName = "Audio Channel",
                    localFilePath = audioFile.absolutePath,
                    addedAt = 1100L,
                    downloadedAt = 1600L,
                    watchCount = 0,
                    mediaType = "AUDIO"
                )
                downloads[1L] = DownloadEntity(
                    id = 1L,
                    videoId = "v1",
                    url = "https://example.com/v1",
                    format = "video",
                    quality = "1080p",
                    title = "Watched Video",
                    filePath = videoFile.absolutePath,
                    fileSizeBytes = videoFile.length(),
                    downloadedAt = 1500L,
                    status = DownloadStatus.COMPLETED,
                    progress = 1f
                )
                downloads[2L] = DownloadEntity(
                    id = 2L,
                    videoId = "v2",
                    url = "https://example.com/v2",
                    format = "audio",
                    quality = "best",
                    title = "My Song",
                    filePath = audioFile.absolutePath,
                    fileSizeBytes = audioFile.length(),
                    downloadedAt = 1600L,
                    status = DownloadStatus.COMPLETED,
                    progress = 1f
                )
                history["v1"] = HistoryEntity(
                    videoId = "v1",
                    positionMillis = 45_000L,
                    playedAt = 2000L,
                    totalWatchTimeMillis = 120_000L
                )
                watchSessions.add(WatchSessionEntity(id = 1L, videoId = "v1", watchedAt = 1900L))
                watchSessions.add(WatchSessionEntity(id = 2L, videoId = "v1", watchedAt = 2000L))
                folders[10L] = FolderEntity(id = 10L, name = "Favorites", createdAt = 500L, updatedAt = 500L)
                joins.add(VideoFolderJoin(videoId = "v1", folderId = 10L, addedAt = 600L))
                playlists[20L] = PlaylistEntity(id = 20L, name = "Roadtrip", createdAt = 700L, updatedAt = 700L)
                subscriptions[30L] = SubscriptionEntity(
                    id = 30L,
                    sourceType = "CHANNEL",
                    sourceId = "ch-1",
                    name = "Channel One",
                    createdAt = 800L,
                    updatedAt = 800L
                )
                linkHistory["https://example.com/v1"] = LinkHistoryEntity(
                    url = "https://example.com/v1",
                    title = "Watched Video",
                    extractedAt = 900L
                )
            }

            val zipBytes = ByteArrayOutputStream().use { baos ->
                exportBackupToZip(
                    filesDir = sourceFilesDir,
                    customFolder = "",
                    json = json,
                    videoDao = sourceDb.videoDao,
                    downloadDao = sourceDb.downloadDao,
                    historyDao = sourceDb.historyDao,
                    folderDao = sourceDb.folderDao,
                    videoFolderDao = sourceDb.videoFolderDao,
                    playlistDao = sourceDb.playlistDao,
                    subscriptionDao = sourceDb.subscriptionDao,
                    linkHistoryDao = sourceDb.linkHistoryDao,
                    maxConcurrentDownloads = 4,
                    playbackSpeed = 1.5f,
                    outputStream = baos,
                    options = ExportOptions(),
                    onProgress = {}
                )
                baos.toByteArray()
            }

            val targetDb = FakeBackupDatabase()
            var restoredMaxConcurrent: Int? = null
            var restoredSpeed: Float? = null

            restoreBackupFromZip(
                filesDir = destFilesDir,
                customFolder = "",
                json = json,
                videoDao = targetDb.videoDao,
                downloadDao = targetDb.downloadDao,
                historyDao = targetDb.historyDao,
                folderDao = targetDb.folderDao,
                videoFolderDao = targetDb.videoFolderDao,
                playlistDao = targetDb.playlistDao,
                subscriptionDao = targetDb.subscriptionDao,
                linkHistoryDao = targetDb.linkHistoryDao,
                runInTransaction = { block ->
                    targetDb.clearAll()
                    block()
                },
                onApplyPreferences = { prefs ->
                    restoredMaxConcurrent = prefs.downloads["max_concurrent"]?.toIntOrNull()
                    restoredSpeed = prefs.playback["playback_speed"]?.toFloatOrNull()
                },
                inputStream = ByteArrayInputStream(zipBytes),
                restoreMedia = true,
                totalZipBytes = zipBytes.size.toLong(),
                onProgress = {}
            )

            assertEquals(3, targetDb.videos["v1"]?.watchCount)
            assertEquals(0, targetDb.videos["v2"]?.watchCount)
            assertTrue(File(targetDb.videos["v1"]!!.localFilePath).exists())
            assertTrue(File(targetDb.videos["v2"]!!.localFilePath).exists())

            assertEquals(2, targetDb.downloads.size)
            assertEquals(DownloadStatus.COMPLETED, targetDb.downloads[1L]?.status)
            assertEquals(DownloadStatus.COMPLETED, targetDb.downloads[2L]?.status)
            assertTrue(File(targetDb.downloads[1L]!!.filePath).exists())
            assertTrue(File(targetDb.downloads[2L]!!.filePath).exists())

            assertEquals(1, targetDb.history.size)
            assertEquals(2, targetDb.watchSessions.size)
            assertEquals(1, targetDb.folders.size)
            assertEquals(1, targetDb.joins.size)
            assertEquals(1, targetDb.playlists.size)
            assertEquals(1, targetDb.subscriptions.size)
            assertEquals(1, targetDb.linkHistory.size)
            assertEquals(4, restoredMaxConcurrent)
            assertEquals(1.5f, restoredSpeed)
        } finally {
            sourceFilesDir.deleteRecursively()
            destFilesDir.deleteRecursively()
        }
    }

    @Test
    fun mediaNestLegacyZipImport_restoresWatchedTabAndDownloadsWithMediaFiles() = runBlocking {
        val destFilesDir = Files.createTempDirectory("silo-medianest-import").toFile()
        try {
            // Simulate a MediaNest-era database.json:
            // - No "watchCount" field in videos
            // - Old MediaNest/ file paths
            // - Audio download without "_audio" or "kbps" in filename
            // - Download whose videoId is missing from videos[] (FK safety)
            // - Download with empty filePath matched by "${videoId}_" prefix
            val legacyDatabaseJson = """
                {
                  "metadata": {
                    "appVersion": "1.0",
                    "schemaVersion": 8,
                    "exportedAt": 1700000000000,
                    "videoCount": 2,
                    "downloadCount": 4,
                    "mediaFileCount": 4,
                    "includeHistory": true,
                    "includeFoldersAndPlaylists": true,
                    "includeSubscriptions": true,
                    "includePreferencesAndLinks": true
                  },
                  "videos": [
                    {
                      "id": "vid1",
                      "title": "MediaNest Video",
                      "channelName": "Legacy Channel",
                      "localFilePath": "/data/user/0/com.example.medianest/files/MediaNest/video/vid1_1080p.mp4",
                      "addedAt": 1000,
                      "lastPlayedAt": 5000,
                      "downloadedAt": 2000
                    },
                    {
                      "id": "vid2",
                      "title": "MediaNest Audio",
                      "channelName": "Legacy Audio",
                      "localFilePath": "/data/user/0/com.example.medianest/files/MediaNest/audio/Track - abcd1234 - best.m4a",
                      "addedAt": 1200,
                      "downloadedAt": 2200,
                      "mediaType": "AUDIO"
                    }
                  ],
                  "downloads": [
                    {
                      "id": 1,
                      "videoId": "vid1",
                      "url": "https://example.com/vid1",
                      "format": "video",
                      "quality": "1080p",
                      "title": "MediaNest Video",
                      "filePath": "/data/user/0/com.example.medianest/files/MediaNest/video/vid1_1080p.mp4",
                      "fileSizeBytes": 11,
                      "downloadedAt": 2000,
                      "status": "COMPLETED",
                      "progress": 1.0
                    },
                    {
                      "id": 2,
                      "videoId": "vid2",
                      "url": "https://example.com/vid2",
                      "format": "audio",
                      "quality": "best",
                      "title": "MediaNest Audio",
                      "filePath": "/data/user/0/com.example.medianest/files/MediaNest/audio/Track - abcd1234 - best.m4a",
                      "fileSizeBytes": 11,
                      "downloadedAt": 2200,
                      "status": "COMPLETED",
                      "progress": 1.0
                    },
                    {
                      "id": 3,
                      "videoId": "vid_orphan_dl",
                      "url": "https://example.com/orphan",
                      "format": "video",
                      "quality": "720p",
                      "title": "Orphan Download",
                      "filePath": "/data/user/0/com.example.medianest/files/MediaNest/video/orphan_720p.mp4",
                      "fileSizeBytes": 13,
                      "downloadedAt": 2400,
                      "status": "COMPLETED",
                      "progress": 1.0
                    },
                    {
                      "id": 4,
                      "videoId": "vid_prefix",
                      "url": "https://example.com/prefix",
                      "format": "video",
                      "quality": "480p",
                      "title": "Empty FilePath Download",
                      "filePath": "",
                      "fileSizeBytes": 13,
                      "downloadedAt": 2500,
                      "status": "COMPLETED",
                      "progress": 1.0
                    }
                  ],
                  "history": [
                    { "videoId": "vid1", "positionMillis": 30000, "playedAt": 5000, "totalWatchTimeMillis": 90000 }
                  ],
                  "watchSessions": [
                    { "videoId": "vid1", "watchedAt": 4000 },
                    { "videoId": "vid1", "watchedAt": 5000 }
                  ],
                  "folders": [
                    { "id": 1, "name": "Imported Folder", "createdAt": 1000, "updatedAt": 1000 }
                  ],
                  "videoFolderJoins": [
                    { "videoId": "vid1", "folderId": 1, "addedAt": 1500 }
                  ],
                  "playlists": [
                    { "id": 1, "name": "Imported Playlist", "createdAt": 1000, "updatedAt": 1000 }
                  ],
                  "subscriptions": [
                    { "id": 1, "sourceType": "CHANNEL", "sourceId": "ch1", "name": "Legacy Channel", "createdAt": 1000, "updatedAt": 1000 }
                  ]
                }
            """.trimIndent()

            val zipBytes = ByteArrayOutputStream().use { baos ->
                ZipOutputStream(baos).use { zos ->
                    zos.putNextEntry(ZipEntry("database.json"))
                    zos.write(legacyDatabaseJson.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("media/vid1_1080p.mp4"))
                    zos.write("video-1080p".toByteArray())
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("media/Track - abcd1234 - best.m4a"))
                    zos.write("audio-track".toByteArray())
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("media/orphan_720p.mp4"))
                    zos.write("orphan-video!".toByteArray())
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("media/vid_prefix_480p.mp4"))
                    zos.write("prefix-video!".toByteArray())
                    zos.closeEntry()
                }
                baos.toByteArray()
            }

            val targetDb = FakeBackupDatabase()
            restoreBackupFromZip(
                filesDir = destFilesDir,
                customFolder = "",
                json = json,
                videoDao = targetDb.videoDao,
                downloadDao = targetDb.downloadDao,
                historyDao = targetDb.historyDao,
                folderDao = targetDb.folderDao,
                videoFolderDao = targetDb.videoFolderDao,
                playlistDao = targetDb.playlistDao,
                subscriptionDao = targetDb.subscriptionDao,
                linkHistoryDao = targetDb.linkHistoryDao,
                runInTransaction = { block ->
                    targetDb.clearAll()
                    block()
                },
                onApplyPreferences = {},
                inputStream = ByteArrayInputStream(zipBytes),
                restoreMedia = true,
                totalZipBytes = zipBytes.size.toLong(),
                onProgress = {}
            )

            // 1. Watched sub-tab: vid1 has watchCount == 2 derived from watchSessions; vid2 has 0
            assertEquals(2, targetDb.videos["vid1"]?.watchCount)
            assertEquals(0, targetDb.videos["vid2"]?.watchCount)

            // 2. Downloads tab: all 4 downloads restored as COMPLETED with valid existing filePaths
            assertEquals(4, targetDb.downloads.size)
            for (id in 1L..4L) {
                val dl = targetDb.downloads[id]
                assertNotNull("Download $id should be restored", dl)
                assertEquals(DownloadStatus.COMPLETED, dl!!.status)
                assertTrue("Download $id filePath should exist: ${dl.filePath}", dl.filePath.isNotEmpty() && File(dl.filePath).exists())
            }

            // Fallback VideoEntity created for orphan download so FK is satisfied
            assertNotNull(targetDb.videos["vid_orphan_dl"])
            assertNotNull(targetDb.videos["vid_prefix"])

            // Other sections restored
            assertEquals(1, targetDb.history.size)
            assertEquals(2, targetDb.watchSessions.size)
            assertEquals(1, targetDb.folders.size)
            assertEquals(1, targetDb.joins.size)
            assertEquals(1, targetDb.playlists.size)
            assertEquals(1, targetDb.subscriptions.size)
        } finally {
            destFilesDir.deleteRecursively()
        }
    }

    @Test
    fun `openRestoreOutputStream writes sibling when target file is read-only`() {
        val root = createTempDir("silo_eacces_test")
        val targetDir = File(root, "custom/video").apply { mkdirs() }
        val fallbackDir = File(root, "files/Silo/video")
        val lockedFile = File(targetDir, "Hermes.mp4").apply {
            writeBytes(byteArrayOf(9, 9))
            setReadOnly()
        }

        val (writtenFile, stream) = openRestoreOutputStream(targetDir, fallbackDir, "Hermes.mp4")
        stream.use { it.write(byteArrayOf(1, 2, 3, 4)) }

        assertTrue(writtenFile.exists())
        assertEquals("Hermes (1).mp4", writtenFile.name)
        assertEquals(targetDir.canonicalPath, writtenFile.parentFile?.canonicalPath)
        assertEquals(listOf<Byte>(9, 9), lockedFile.readBytes().toList())
        assertEquals(listOf<Byte>(1, 2, 3, 4), writtenFile.readBytes().toList())

        lockedFile.setWritable(true)
        root.deleteRecursively()
    }

    @Test
    fun `openRestoreOutputStream falls back to internal dir when target dir is read-only`() {
        val root = createTempDir("silo_eacces_dir_test")
        val targetDir = File(root, "custom/video").apply {
            mkdirs()
            setReadOnly()
        }
        val fallbackDir = File(root, "files/Silo/video")

        val (writtenFile, stream) = openRestoreOutputStream(targetDir, fallbackDir, "Hermes.mp4")
        stream.use { it.write(byteArrayOf(5, 6, 7)) }

        assertTrue(writtenFile.exists())
        assertEquals("Hermes.mp4", writtenFile.name)
        assertEquals(fallbackDir.canonicalPath, writtenFile.parentFile?.canonicalPath)
        assertEquals(listOf<Byte>(5, 6, 7), writtenFile.readBytes().toList())

        targetDir.setWritable(true)
        root.deleteRecursively()
    }

    private class FakeBackupDatabase {
        val videos = linkedMapOf<String, VideoEntity>()
        val downloads = linkedMapOf<Long, DownloadEntity>()
        val history = linkedMapOf<String, HistoryEntity>()
        val watchSessions = mutableListOf<WatchSessionEntity>()
        val folders = linkedMapOf<Long, FolderEntity>()
        val joins = mutableListOf<VideoFolderJoin>()
        val playlists = linkedMapOf<Long, PlaylistEntity>()
        val subscriptions = linkedMapOf<Long, SubscriptionEntity>()
        val linkHistory = linkedMapOf<String, LinkHistoryEntity>()

        fun clearAll() {
            videos.clear()
            downloads.clear()
            history.clear()
            watchSessions.clear()
            folders.clear()
            joins.clear()
            playlists.clear()
            subscriptions.clear()
            linkHistory.clear()
        }

        val videoDao: VideoDao = object : VideoDao {
            override fun getAllVideos(): Flow<List<VideoEntity>> = flowOf(videos.values.toList())
            override suspend fun getVideoById(videoId: String): VideoEntity? = videos[videoId]
            override fun getVideoByIdFlow(videoId: String): Flow<VideoEntity?> = flowOf(videos[videoId])
            override suspend fun insert(video: VideoEntity) {
                videos[video.id] = video
            }
            override suspend fun insertAll(videos: List<VideoEntity>) = videos.forEach { insert(it) }
            override suspend fun update(video: VideoEntity) {
                videos[video.id] = video
            }
            override fun searchHistoryVideos(query: String): Flow<List<VideoEntity>> = flowOf(emptyList())
            override fun getFavoriteVideos(): Flow<List<VideoEntity>> = flowOf(emptyList())
            override fun getFavoriteVideosPaged(limit: Int): Flow<List<VideoEntity>> = flowOf(emptyList())
            override fun getWatchHistoryVideos(): Flow<List<VideoEntity>> = flowOf(emptyList())
            override fun getWatchHistoryVideosPaged(limit: Int): Flow<List<VideoEntity>> = flowOf(emptyList())
            override suspend fun setFavorite(videoId: String, favorite: Boolean) {}
            override suspend fun delete(video: VideoEntity) { videos.remove(video.id) }
            override suspend fun deleteById(videoId: String) { videos.remove(videoId) }
            override suspend fun getVideosSince(since: Long): List<VideoEntity> = emptyList()
            override suspend fun clearAllLastPlayed() {}
            override suspend fun updateLastPlayedAt(videoId: String, lastPlayedAt: Long) {}
            override suspend fun deleteOrphanHistoryVideos() {}
            override suspend fun getTotalVideoCount(): Int = videos.size
            override suspend fun getDownloadedVideoCount(): Int = 0
            override suspend fun getVideosByChannel(channelId: String): List<VideoEntity> = emptyList()
            override suspend fun incrementWatchCount(videoId: String) {}
            override suspend fun setWatchCount(videoId: String, watchCount: Int) {}
            override fun getWatchedVideos(): Flow<List<VideoEntity>> = flowOf(videos.values.filter { it.watchCount > 0 })
            override fun getWatchedVideosPaged(limit: Int): Flow<List<VideoEntity>> = flowOf(emptyList())
            override suspend fun getWatchedVideosCount(): Int = videos.values.count { it.watchCount > 0 }
            override suspend fun getTotalWatchCountSum(): Int = videos.values.sumOf { it.watchCount }
            override suspend fun getAllVideosList(): List<VideoEntity> = videos.values.toList()
            override suspend fun getFavoriteCount(): Int = 0
            override suspend fun deleteSearchedOrphans() {}
        }

        val downloadDao: DownloadDao = object : DownloadDao {
            override fun getAllDownloads(): Flow<List<DownloadEntity>> = flowOf(downloads.values.toList())
            override suspend fun getDownloadByVideoId(videoId: String): DownloadEntity? = downloads.values.firstOrNull { it.videoId == videoId }
            override fun getDownloadsForVideoFlow(videoId: String): Flow<List<DownloadEntity>> = flowOf(emptyList())
            override suspend fun getDownloadById(id: Long): DownloadEntity? = downloads[id]
            override suspend fun getDownloadByUuid(downloadUuid: String): DownloadEntity? = null
            override suspend fun getDownload(videoId: String, format: String, quality: String): DownloadEntity? = null
            override fun getDownloadsByStatus(status: DownloadStatus): Flow<List<DownloadEntity>> = flowOf(emptyList())
            override fun getActiveDownloads(): Flow<List<DownloadEntity>> = flowOf(emptyList())
            override suspend fun getActiveDownloadCount(): Int = 0
            override suspend fun insert(download: DownloadEntity): Long {
                // Enforce ForeignKey(VideoEntity.id) + OnConflictStrategy.IGNORE behavior
                if (download.videoId !in videos) return -1L
                val id = if (download.id != 0L) download.id else (downloads.keys.maxOrNull() ?: 0L) + 1L
                if (id in downloads) return -1L
                downloads[id] = download.copy(id = id)
                return id
            }
            override suspend fun update(download: DownloadEntity) { downloads[download.id] = download }
            override suspend fun delete(download: DownloadEntity) { downloads.remove(download.id) }
            override suspend fun updateStatus(id: Long, status: DownloadStatus, progress: Float, updatedAt: Long) {}
            override suspend fun updateStatusOnly(id: Long, status: DownloadStatus, updatedAt: Long) {}
            override suspend fun markFailed(id: Long, status: DownloadStatus, errorMessage: String, retryCount: Int, updatedAt: Long) {}
            override suspend fun markCanceled(id: Long, errorMessage: String, updatedAt: Long) {}
            override suspend fun markCompleted(id: Long, fileSize: Long, filePath: String, downloadedAt: Long, updatedAt: Long) {}
            override suspend fun updateProgressAndMessage(id: Long, progress: Float, errorMessage: String?, updatedAt: Long) {}
            override suspend fun updateFileSize(id: Long, size: Long, updatedAt: Long) {}
            override suspend fun updateRetryCount(id: Long, retryCount: Int, updatedAt: Long) {}
            override suspend fun updateUrl(id: Long, url: String, updatedAt: Long) {}
            override suspend fun getCompletedDownloadsForVideo(videoId: String): List<DownloadEntity> = emptyList()
            override suspend fun getAudioExtraction(videoId: String): DownloadEntity? = null
            override suspend fun getAllDownloadsOnce(): List<DownloadEntity> = downloads.values.toList()
            override suspend fun getDownloadsSince(since: Long): List<DownloadEntity> = emptyList()
            override suspend fun resetStaleDownloads(updatedAt: Long) {}
            override suspend fun cancelStaleExtractions(updatedAt: Long) {}
        }

        val historyDao: HistoryDao = object : HistoryDao {
            override fun getAllHistory(): Flow<List<HistoryEntity>> = flowOf(history.values.toList())
            override fun getHistoryPaged(limit: Int): Flow<List<HistoryEntity>> = flowOf(emptyList())
            override suspend fun getAllHistoryOnce(): List<HistoryEntity> = history.values.toList()
            override suspend fun getLatestPlayback(videoId: String): HistoryEntity? = history[videoId]
            override suspend fun upsert(history: HistoryEntity) {
                require(history.videoId in videos) { "FOREIGN KEY constraint failed for history ${history.videoId}" }
                this@FakeBackupDatabase.history[history.videoId] = history
            }
            override suspend fun deleteOldEntries(beforeTimestamp: Long) {}
            override suspend fun clearAllHistory() { history.clear() }
            override suspend fun clearAllWatchSessions() { watchSessions.clear() }
            override suspend fun getTotalWatchTime(): Long? = null
            override suspend fun getMostViewedVideo(): MostViewedVideo? = null
            override suspend fun getHistorySince(since: Long): List<HistoryEntity> = emptyList()
            override suspend fun insertWatchSession(session: WatchSessionEntity) {
                require(session.videoId in videos) { "FOREIGN KEY constraint failed for session ${session.videoId}" }
                watchSessions.add(session)
            }
            override suspend fun getAllWatchSessions(): List<WatchSessionEntity> = watchSessions.toList()
            override fun getWatchSessions(videoId: String): Flow<List<WatchSessionEntity>> = flowOf(emptyList())
            override suspend fun getWatchSessionCount(videoId: String): Int = watchSessions.count { it.videoId == videoId }
            override suspend fun resetPlaybackPositionForVideo(videoId: String) {}
        }

        val folderDao: FolderDao = object : FolderDao {
            override fun getRootFolders(): Flow<List<FolderEntity>> = flowOf(emptyList())
            override fun getChildFolders(parentId: Long): Flow<List<FolderEntity>> = flowOf(emptyList())
            override suspend fun getFolderById(id: Long): FolderEntity? = folders[id]
            override fun getAllFolders(): Flow<List<FolderEntity>> = flowOf(folders.values.toList())
            override suspend fun getAllFoldersOnce(): List<FolderEntity> = folders.values.toList()
            override suspend fun insert(folder: FolderEntity): Long {
                folders[folder.id] = folder
                return folder.id
            }
            override suspend fun update(folder: FolderEntity) {}
            override suspend fun delete(folder: FolderEntity) {}
            override suspend fun rename(id: Long, name: String, updatedAt: Long) {}
            override suspend fun deleteById(folderId: Long) {}
            override suspend fun getFoldersSince(since: Long): List<FolderEntity> = emptyList()
            override fun searchAllFolders(query: String): Flow<List<FolderEntity>> = flowOf(emptyList())
            override fun searchChildFolders(parentId: Long, query: String): Flow<List<FolderEntity>> = flowOf(emptyList())
        }

        val videoFolderDao: VideoFolderDao = object : VideoFolderDao {
            override fun getVideosInFolder(folderId: Long): Flow<List<VideoEntity>> = flowOf(emptyList())
            override fun getVideosInFolderPaged(folderId: Long, limit: Int): Flow<List<VideoEntity>> = flowOf(emptyList())
            override suspend fun getVideoCountInFolder(folderId: Long): Int = 0
            override suspend fun addVideoToFolder(join: VideoFolderJoin) {
                require(join.videoId in videos && join.folderId in folders) { "FOREIGN KEY constraint failed for join" }
                joins.add(join)
            }
            override suspend fun insert(join: VideoFolderJoin) = addVideoToFolder(join)
            override suspend fun removeVideoFromFolder(videoId: String, folderId: Long) {}
            override suspend fun getFolderIdsForVideo(videoId: String): List<Long> = emptyList()
            override fun getFoldersForVideo(videoId: String): Flow<List<FolderEntity>> = flowOf(emptyList())
            override suspend fun getAllJoins(): List<VideoFolderJoin> = joins.toList()
            override suspend fun getJoinsSince(since: Long): List<VideoFolderJoin> = emptyList()
            override fun searchVideosInAnyFolder(query: String): Flow<List<VideoEntity>> = flowOf(emptyList())
            override fun searchVideosInFolder(folderId: Long, query: String): Flow<List<VideoEntity>> = flowOf(emptyList())
            override fun getAllJoinsFlow(): Flow<List<VideoFolderJoin>> = flowOf(joins.toList())
        }

        val playlistDao: PlaylistDao = object : PlaylistDao {
            override fun getAllPlaylists(): Flow<List<PlaylistEntity>> = flowOf(playlists.values.toList())
            override suspend fun getAllPlaylistsOnce(): List<PlaylistEntity> = playlists.values.toList()
            override suspend fun getPlaylistById(playlistId: Long): PlaylistEntity? = playlists[playlistId]
            override suspend fun getByYoutubePlaylistId(youtubePlaylistId: String): PlaylistEntity? = null
            override suspend fun insert(playlist: PlaylistEntity): Long {
                playlists[playlist.id] = playlist
                return playlist.id
            }
            override suspend fun update(playlist: PlaylistEntity) {}
            override suspend fun delete(playlist: PlaylistEntity) {}
            override suspend fun getPlaylistsSince(since: Long): List<PlaylistEntity> = emptyList()
        }

        val subscriptionDao: SubscriptionDao = object : SubscriptionDao {
            override fun getAllSubscriptions(): Flow<List<SubscriptionEntity>> = flowOf(subscriptions.values.toList())
            override suspend fun getAllSubscriptionsOnce(): List<SubscriptionEntity> = subscriptions.values.toList()
            override suspend fun getById(id: Long): SubscriptionEntity? = subscriptions[id]
            override suspend fun getBySource(sourceType: String, sourceId: String): SubscriptionEntity? = null
            override fun getByType(sourceType: String): Flow<List<SubscriptionEntity>> = flowOf(emptyList())
            override suspend fun insert(subscription: SubscriptionEntity): Long {
                subscriptions[subscription.id] = subscription
                return subscription.id
            }
            override suspend fun update(subscription: SubscriptionEntity) {}
            override suspend fun delete(subscription: SubscriptionEntity) {}
            override suspend fun updateLastChecked(id: Long, timestamp: Long) {}
            override suspend fun updateAutoDownload(id: Long, autoDownload: Boolean, audioOnly: Boolean) {}
            override suspend fun deleteBySourceId(sourceId: String) {}
            override suspend fun getSubscriptionsSince(since: Long): List<SubscriptionEntity> = emptyList()
        }

        val linkHistoryDao: LinkHistoryDao = object : LinkHistoryDao {
            override fun getAllLinkHistory(): Flow<List<LinkHistoryEntity>> = flowOf(linkHistory.values.toList())
            override suspend fun getAllLinkHistoryOnce(): List<LinkHistoryEntity> = linkHistory.values.toList()
            override suspend fun getTotalCount(): Int = linkHistory.size
            override fun getLinkHistoryPaged(limit: Int): Flow<List<LinkHistoryEntity>> = flowOf(emptyList())
            override suspend fun insert(linkHistory: LinkHistoryEntity) {
                this@FakeBackupDatabase.linkHistory[linkHistory.url] = linkHistory
            }
            override suspend fun pruneOldEntries() {}
            override suspend fun deleteOlderThan(cutoffTimestamp: Long) {}
            override suspend fun deleteByUrl(url: String) {}
            override suspend fun clearAll() { linkHistory.clear() }
        }
    }
}
