package com.example.silo.data.backup

import android.content.Context
import android.os.SystemClock
import androidx.room.withTransaction
import com.example.silo.data.local.AppDatabase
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
import com.example.silo.data.local.entity.PlaylistEntity
import com.example.silo.data.local.entity.SubscriptionEntity
import com.example.silo.data.local.entity.VideoEntity
import com.example.silo.data.local.entity.VideoFolderJoin
import com.example.silo.data.preferences.DownloadPreferences
import com.example.silo.data.preferences.PlaybackPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

private class CountingInputStream(input: InputStream) : FilterInputStream(input) {
    @Volatile
    var bytesRead: Long = 0L
        private set

    override fun read(): Int {
        val b = super.read()
        if (b != -1) bytesRead++
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val count = super.read(b, off, len)
        if (count > 0) bytesRead += count
        return count
    }
}

@Singleton
class RestoreRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
    private val database: AppDatabase,
    private val videoDao: VideoDao,
    private val downloadDao: DownloadDao,
    private val historyDao: HistoryDao,
    private val folderDao: FolderDao,
    private val videoFolderDao: VideoFolderDao,
    private val playlistDao: PlaylistDao,
    private val subscriptionDao: SubscriptionDao,
    private val linkHistoryDao: LinkHistoryDao,
    private val downloadPreferences: DownloadPreferences,
    private val playbackPreferences: PlaybackPreferences
) {
    companion object {
        private const val IO_BUFFER_SIZE = 256 * 1024
        private const val PROGRESS_THROTTLE_MS = 120L
    }

    suspend fun getExistingLibrarySummary(): ExistingLibrarySummary {
        return withContext(Dispatchers.IO) {
            ExistingLibrarySummary(
                videoCount = videoDao.getAllVideos().first().size,
                downloadCount = downloadDao.getAllDownloads().first().size,
                folderCount = folderDao.getAllFolders().first().size,
                playlistCount = playlistDao.getAllPlaylists().first().size,
                subscriptionCount = subscriptionDao.getAllSubscriptions().first().size,
                historyCount = historyDao.getAllHistory().first().size
            )
        }
    }

    suspend fun inspectZip(inputStream: InputStream, totalZipBytes: Long): ImportPreviewInfo {
        return withContext(Dispatchers.IO) {
            var hasMedia = false
            var mediaFileCount = 0
            var metadata: BackupMetadata? = null

            ZipInputStream(BufferedInputStream(inputStream, IO_BUFFER_SIZE)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    coroutineContext.ensureActive()
                    when {
                        entry.name == "database.json" -> {
                            val dbJson = zip.readBytes().toString(Charsets.UTF_8)
                            try {
                                metadata = json.decodeFromString<BackupData>(dbJson).metadata
                            } catch (_: Exception) { }
                        }
                        entry.name.startsWith("media/") && !entry.isDirectory -> {
                            hasMedia = true
                            mediaFileCount++
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            val existing = getExistingLibrarySummary()
            ImportPreviewInfo(
                hasMedia = hasMedia,
                mediaFileCount = mediaFileCount,
                totalZipBytes = totalZipBytes,
                metadata = metadata,
                existingLibrary = existing
            )
        }
    }

    suspend fun restoreFromZip(inputStream: InputStream, restoreMedia: Boolean, progress: (Float) -> Unit) {
        restoreFromZip(inputStream, restoreMedia, totalZipBytes = 0L) { bp ->
            progress(bp.progress)
        }
    }

    suspend fun restoreFromZip(
        inputStream: InputStream,
        restoreMedia: Boolean,
        totalZipBytes: Long,
        onProgress: (BackupProgress) -> Unit
    ) {
        withContext(Dispatchers.IO) {
            var databaseJson: String? = null
            var preferencesJson: String? = null

            val customFolder = downloadPreferences.downloadFolder.first()
            val videoDir = if (customFolder.isNotEmpty()) {
                File(File(customFolder), "video")
            } else {
                File(context.filesDir, "Silo/video")
            }.also { it.mkdirs() }

            val audioDir = if (customFolder.isNotEmpty()) {
                File(File(customFolder), "audio")
            } else {
                File(context.filesDir, "Silo/audio")
            }.also { it.mkdirs() }

            val countingStream = CountingInputStream(BufferedInputStream(inputStream, IO_BUFFER_SIZE))
            val effectiveTotal = totalZipBytes.coerceAtLeast(0L)
            var lastEmitMs = 0L

            fun emitZipProgress(stage: String, force: Boolean = false) {
                val now = SystemClock.elapsedRealtime()
                if (force || now - lastEmitMs >= PROGRESS_THROTTLE_MS) {
                    lastEmitMs = now
                    val bytesRead = countingStream.bytesRead
                    val fraction = if (effectiveTotal > 0L) {
                        ((bytesRead.toDouble() / effectiveTotal.toDouble()) * 0.85).toFloat().coerceIn(0f, 0.85f)
                    } else {
                        0.1f
                    }
                    onProgress(
                        BackupProgress(
                            operation = "Restoring",
                            stage = stage,
                            bytesProcessed = bytesRead,
                            totalBytes = effectiveTotal,
                            progress = fraction
                        )
                    )
                }
            }

            emitZipProgress("Reading backup archive...", force = true)
            val buffer = ByteArray(IO_BUFFER_SIZE)

            ZipInputStream(countingStream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    coroutineContext.ensureActive()
                    when {
                        entry.name == "database.json" -> {
                            emitZipProgress("Reading database records...", force = true)
                            databaseJson = zip.readBytes().toString(Charsets.UTF_8)
                        }
                        entry.name == "preferences.json" -> {
                            emitZipProgress("Reading preferences...", force = true)
                            preferencesJson = zip.readBytes().toString(Charsets.UTF_8)
                        }
                        entry.name.startsWith("media/") && !entry.isDirectory -> {
                            if (restoreMedia) {
                                val name = entry.name.removePrefix("media/")
                                val target = if (name.contains("_audio") || name.contains("kbps")) audioDir else videoDir
                                val file = File(target, name)
                                if (!file.canonicalPath.startsWith(target.canonicalPath + File.separator)) {
                                    throw SecurityException("Zip Slip detected: entry path is outside destination directory")
                                }
                                val stageLabel = "Extracting: $name"
                                emitZipProgress(stageLabel, force = true)
                                BufferedOutputStream(file.outputStream(), IO_BUFFER_SIZE).use { fos ->
                                    var read = zip.read(buffer)
                                    while (read != -1) {
                                        coroutineContext.ensureActive()
                                        fos.write(buffer, 0, read)
                                        emitZipProgress(stageLabel)
                                        read = zip.read(buffer)
                                    }
                                }
                            } else {
                                // Skip reading media entry
                                emitZipProgress("Skipping media: ${entry.name.removePrefix("media/")}")
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            val finalReadBytes = if (effectiveTotal > 0L) effectiveTotal else countingStream.bytesRead
            onProgress(
                BackupProgress(
                    operation = "Restoring",
                    stage = "Restoring database records...",
                    bytesProcessed = finalReadBytes,
                    totalBytes = finalReadBytes,
                    progress = 0.85f
                )
            )

            var decodedBackupData: BackupData? = null
            if (databaseJson != null) {
                val data = json.decodeFromString<BackupData>(databaseJson!!)
                decodedBackupData = data

                // Preserve sections not included in a partial backup
                val meta = data.metadata
                val existingHistory = if (!meta.includeHistory) historyDao.getAllHistory().first() else emptyList()
                val existingSessions = if (!meta.includeHistory) historyDao.getAllWatchSessions() else emptyList()
                val existingFolders = if (!meta.includeFoldersAndPlaylists) folderDao.getAllFolders().first() else emptyList()
                val existingJoins = if (!meta.includeFoldersAndPlaylists) videoFolderDao.getAllJoins() else emptyList()
                val existingPlaylists = if (!meta.includeFoldersAndPlaylists) playlistDao.getAllPlaylists().first() else emptyList()
                val existingSubscriptions = if (!meta.includeSubscriptions) subscriptionDao.getAllSubscriptions().first() else emptyList()
                val existingLinkHistory = if (!meta.includePreferencesAndLinks) linkHistoryDao.getAllLinkHistory().first() else emptyList()

                database.withTransaction {
                    database.clearAllTables()

                    for (video in data.videos) {
                        videoDao.insert(video.toEntity(customFolder))
                    }
                    for (download in data.downloads) {
                        downloadDao.insert(download.toEntity(customFolder))
                    }

                    if (meta.includeHistory) {
                        for (hist in data.history) historyDao.upsert(hist.toEntity())
                        for (session in data.watchSessions) historyDao.insertWatchSession(session.toEntity())
                    } else {
                        for (hist in existingHistory) historyDao.upsert(hist)
                        for (session in existingSessions) historyDao.insertWatchSession(session)
                    }

                    if (meta.includeFoldersAndPlaylists) {
                        for (folder in data.folders) folderDao.insert(folder.toEntity())
                        for (join in data.videoFolderJoins) videoFolderDao.addVideoToFolder(join.toEntity())
                        for (playlist in data.playlists) playlistDao.insert(playlist.toEntity())
                    } else {
                        for (folder in existingFolders) folderDao.insert(folder)
                        for (join in existingJoins) videoFolderDao.addVideoToFolder(join)
                        for (playlist in existingPlaylists) playlistDao.insert(playlist)
                    }

                    if (meta.includeSubscriptions) {
                        for (sub in data.subscriptions) subscriptionDao.insert(sub.toEntity())
                    } else {
                        for (sub in existingSubscriptions) subscriptionDao.insert(sub)
                    }

                    if (meta.includePreferencesAndLinks) {
                        for (lh in data.linkHistory) linkHistoryDao.insert(lh.toEntity())
                    } else {
                        for (lh in existingLinkHistory) linkHistoryDao.insert(lh)
                    }
                }
            }

            onProgress(
                BackupProgress(
                    operation = "Restoring",
                    stage = "Restoring preferences...",
                    bytesProcessed = finalReadBytes,
                    totalBytes = finalReadBytes,
                    progress = 0.95f
                )
            )

            // Restore preferences if included
            val shouldRestorePrefs = decodedBackupData?.metadata?.includePreferencesAndLinks ?: true
            if (shouldRestorePrefs) {
                if (preferencesJson != null) {
                    try {
                        val prefs = json.decodeFromString<BackupPreferences>(preferencesJson!!)
                        prefs.downloads["max_concurrent"]?.toIntOrNull()?.let {
                            downloadPreferences.setMaxConcurrentDownloads(it)
                        }
                        prefs.playback["playback_speed"]?.toFloatOrNull()?.let {
                            playbackPreferences.setPlaybackSpeed(it)
                        }
                    } catch (_: Exception) { }
                } else if (decodedBackupData != null) {
                    try {
                        decodedBackupData.preferences.downloads["max_concurrent"]?.toIntOrNull()?.let {
                            downloadPreferences.setMaxConcurrentDownloads(it)
                        }
                        decodedBackupData.preferences.playback["playback_speed"]?.toFloatOrNull()?.let {
                            playbackPreferences.setPlaybackSpeed(it)
                        }
                    } catch (_: Exception) { }
                }
            }

            onProgress(
                BackupProgress(
                    operation = "Restoring",
                    stage = "Restore complete",
                    bytesProcessed = finalReadBytes,
                    totalBytes = finalReadBytes,
                    progress = 1.0f
                )
            )
        }
    }

    private fun resolveMediaPath(fileName: String, customFolder: String, format: String? = null): String {
        if (fileName.isEmpty()) return ""
        val subfolder = if (fileName.contains("_audio") || fileName.contains("kbps") || format == "audio" || format == "audio_extracted") "audio" else "video"
        return if (customFolder.isNotEmpty()) {
            File(File(customFolder), "$subfolder/$fileName").absolutePath
        } else {
            File(context.filesDir, "Silo/$subfolder/$fileName").absolutePath
        }
    }

    private fun BackupVideo.toEntity(customFolder: String): VideoEntity {
        val resolvedPath = if (localFilePath.isNotEmpty()) {
            val filename = File(localFilePath).name
            resolveMediaPath(filename, customFolder)
        } else ""
        val exists = resolvedPath.isNotEmpty() && File(resolvedPath).exists()
        return VideoEntity(
            id = id, title = title, channelName = channelName, channelId = channelId,
            durationSeconds = durationSeconds, thumbnailUrl = thumbnailUrl,
            description = description, uploadDate = uploadDate,
            localFilePath = if (exists) resolvedPath else "",
            favorite = favorite, addedAt = addedAt,
            lastPlayedAt = lastPlayedAt, downloadedAt = downloadedAt, syncVersion = syncVersion,
            mediaType = mediaType
        )
    }

    private fun BackupDownload.toEntity(customFolder: String): DownloadEntity {
        val resolvedPath = if (filePath.isNotEmpty()) {
            val filename = File(filePath).name
            resolveMediaPath(filename, customFolder, format)
        } else ""
        val exists = resolvedPath.isNotEmpty() && File(resolvedPath).exists()
        val originalStatus = try { DownloadStatus.valueOf(status) } catch (_: Exception) { DownloadStatus.COMPLETED }
        val finalStatus = if (originalStatus == DownloadStatus.COMPLETED && !exists) {
            DownloadStatus.FAILED
        } else {
            originalStatus
        }
        val finalErrorMessage = if (originalStatus == DownloadStatus.COMPLETED && !exists) {
            "Media file not found in backup"
        } else {
            errorMessage
        }
        return DownloadEntity(
            id = id, videoId = videoId, url = url, format = format, quality = quality,
            title = title, thumbnailUrl = thumbnailUrl,
            filePath = if (exists) resolvedPath else "",
            fileSizeBytes = fileSizeBytes, downloadedAt = downloadedAt,
            lastPlayedAt = lastPlayedAt,
            status = finalStatus,
            progress = progress, errorMessage = finalErrorMessage, retryCount = retryCount,
            videoUrl = videoUrl, updatedAt = if (updatedAt > 0) updatedAt else System.currentTimeMillis(),
            syncVersion = syncVersion,
            downloadUuid = java.util.UUID.randomUUID().toString(),
            outputRoot = customFolder
        )
    }

    private fun BackupHistory.toEntity() = HistoryEntity(
        videoId = videoId, positionMillis = positionMillis, playedAt = playedAt,
        totalWatchTimeMillis = totalWatchTimeMillis, syncVersion = syncVersion
    )

    private fun BackupWatchSession.toEntity() = com.example.silo.data.local.entity.WatchSessionEntity(
        videoId = videoId, watchedAt = watchedAt
    )

    private fun BackupFolder.toEntity() = FolderEntity(
        id = id, name = name, parentId = parentId, createdAt = createdAt, updatedAt = updatedAt
    )

    private fun BackupVideoFolderJoin.toEntity() = VideoFolderJoin(
        videoId = videoId, folderId = folderId, addedAt = addedAt
    )

    private fun BackupPlaylist.toEntity() = PlaylistEntity(
        id = id, name = name, description = description, thumbnailUrl = thumbnailUrl,
        youtubePlaylistId = youtubePlaylistId, uploaderName = uploaderName,
        videoCount = videoCount, createdAt = createdAt, updatedAt = updatedAt
    )

    private fun BackupSubscription.toEntity() = SubscriptionEntity(
        id = id, sourceType = sourceType, sourceId = sourceId, name = name,
        thumbnailUrl = thumbnailUrl, uploaderName = uploaderName,
        autoDownload = autoDownload, audioOnly = audioOnly,
        lastCheckedAt = lastCheckedAt, createdAt = createdAt, updatedAt = updatedAt
    )

    private fun BackupLinkHistory.toEntity() = LinkHistoryEntity(
        url = url, title = title, extractedAt = extractedAt, linkType = linkType
    )
}
