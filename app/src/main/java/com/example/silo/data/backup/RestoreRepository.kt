package com.example.silo.data.backup

import android.content.Context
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
import java.io.IOException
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

    internal var runInTransaction: suspend (suspend () -> Unit) -> Unit = { block ->
        database.withTransaction {
            database.clearAllTables()
            block()
        }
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
        restoreBackupFromZip(
            filesDir = context.filesDir,
            customFolder = downloadPreferences.downloadFolder.first(),
            json = json,
            videoDao = videoDao,
            downloadDao = downloadDao,
            historyDao = historyDao,
            folderDao = folderDao,
            videoFolderDao = videoFolderDao,
            playlistDao = playlistDao,
            subscriptionDao = subscriptionDao,
            linkHistoryDao = linkHistoryDao,
            runInTransaction = runInTransaction,
            onApplyPreferences = { prefs ->
                prefs.downloads["max_concurrent"]?.toIntOrNull()?.let {
                    downloadPreferences.setMaxConcurrentDownloads(it)
                }
                prefs.playback["playback_speed"]?.toFloatOrNull()?.let {
                    playbackPreferences.setPlaybackSpeed(it)
                }
            },
            inputStream = inputStream,
            restoreMedia = restoreMedia,
            totalZipBytes = totalZipBytes,
            onProgress = onProgress
        )
    }
}

private const val RESTORE_IO_BUFFER_SIZE = 256 * 1024
private const val RESTORE_PROGRESS_THROTTLE_MS = 120L

internal suspend fun restoreBackupFromZip(
    filesDir: File,
    customFolder: String,
    json: Json,
    videoDao: VideoDao,
    downloadDao: DownloadDao,
    historyDao: HistoryDao,
    folderDao: FolderDao,
    videoFolderDao: VideoFolderDao,
    playlistDao: PlaylistDao,
    subscriptionDao: SubscriptionDao,
    linkHistoryDao: LinkHistoryDao,
    runInTransaction: suspend (suspend () -> Unit) -> Unit,
    onApplyPreferences: suspend (BackupPreferences) -> Unit,
    inputStream: InputStream,
    restoreMedia: Boolean,
    totalZipBytes: Long,
    onProgress: (BackupProgress) -> Unit
) {
    withContext(Dispatchers.IO) {
        var databaseJson: String? = null
        var preferencesJson: String? = null

        val videoDir = mediaSubdir(filesDir, customFolder, "video").also { it.mkdirs() }
        val audioDir = mediaSubdir(filesDir, customFolder, "audio").also { it.mkdirs() }
        val fallbackVideoDir = File(filesDir, "Silo/video")
        val fallbackAudioDir = File(filesDir, "Silo/audio")
        val restoredMediaFiles = mutableMapOf<String, File>()

        val countingStream = CountingInputStream(BufferedInputStream(inputStream, RESTORE_IO_BUFFER_SIZE))
        val effectiveTotal = totalZipBytes.coerceAtLeast(0L)
        var lastEmitMs = 0L

        fun emitZipProgress(stage: String, force: Boolean = false) {
            val now = System.nanoTime() / 1_000_000L
            if (force || now - lastEmitMs >= RESTORE_PROGRESS_THROTTLE_MS) {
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
        val buffer = ByteArray(RESTORE_IO_BUFFER_SIZE)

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
                            val rawName = entry.name.removePrefix("media/")
                            if (rawName.contains("..")) {
                                throw SecurityException("Zip Slip detected: entry path is outside destination directory")
                            }
                            val name = File(rawName).name
                            if (name.isEmpty()) {
                                zip.closeEntry()
                                entry = zip.nextEntry
                                continue
                            }
                            val isAudio = when {
                                rawName.startsWith("audio/") -> true
                                rawName.startsWith("video/") -> false
                                else -> isAudioFileName(name)
                            }
                            val target = if (isAudio) audioDir else videoDir
                            val fallbackTarget = if (isAudio) fallbackAudioDir else fallbackVideoDir
                            val stageLabel = "Extracting: $name"
                            emitZipProgress(stageLabel, force = true)
                            val (writtenFile, fos) = openRestoreOutputStream(target, fallbackTarget, name)
                            try {
                                fos.use { out ->
                                    var read = zip.read(buffer)
                                    while (read != -1) {
                                        coroutineContext.ensureActive()
                                        out.write(buffer, 0, read)
                                        emitZipProgress(stageLabel)
                                        read = zip.read(buffer)
                                    }
                                }
                            } catch (t: Throwable) {
                                writtenFile.delete()
                                throw t
                            }
                            restoredMediaFiles[name] = writtenFile
                            restoredMediaFiles[rawName] = writtenFile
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

            val sessionCountsByVideoId = data.watchSessions.groupingBy { it.videoId }.eachCount()

            runInTransaction {
                val restoredVideosById = mutableMapOf<String, VideoEntity>()
                for (video in data.videos) {
                    val entity = video.toEntity(
                        filesDir = filesDir,
                        customFolder = customFolder,
                        derivedWatchCount = sessionCountsByVideoId[video.id] ?: 0,
                        restoredMediaFiles = restoredMediaFiles
                    )
                    videoDao.insert(entity)
                    restoredVideosById[entity.id] = entity
                }
                for (download in data.downloads) {
                    var entity = download.toEntity(filesDir, customFolder, restoredMediaFiles)
                    if (entity.filePath.isEmpty() && download.format != "audio_extracted") {
                        val videoPath = restoredVideosById[download.videoId]?.localFilePath.orEmpty()
                        if (videoPath.isNotEmpty() && File(videoPath).exists()) {
                            val originalStatus = try {
                                DownloadStatus.valueOf(download.status)
                            } catch (_: Exception) {
                                DownloadStatus.COMPLETED
                            }
                            entity = entity.copy(
                                filePath = videoPath,
                                status = originalStatus,
                                errorMessage = if (originalStatus == DownloadStatus.COMPLETED) null else download.errorMessage
                            )
                        }
                    }
                    val existingVideo = restoredVideosById[download.videoId]
                    if (existingVideo == null) {
                        val fallbackVideo = VideoEntity(
                            id = download.videoId,
                            title = download.title.ifEmpty { "Downloaded Video" },
                            channelName = "",
                            thumbnailUrl = download.thumbnailUrl,
                            localFilePath = entity.filePath,
                            addedAt = download.downloadedAt,
                            lastPlayedAt = download.lastPlayedAt,
                            downloadedAt = download.downloadedAt,
                            watchCount = sessionCountsByVideoId[download.videoId] ?: 0,
                            mediaType = if (download.format.contains("audio")) "AUDIO" else "VIDEO"
                        )
                        videoDao.insert(fallbackVideo)
                        restoredVideosById[fallbackVideo.id] = fallbackVideo
                    } else if (existingVideo.localFilePath.isEmpty() &&
                        entity.filePath.isNotEmpty() &&
                        entity.status == DownloadStatus.COMPLETED &&
                        download.format != "audio_extracted"
                    ) {
                        val updatedVideo = existingVideo.copy(localFilePath = entity.filePath)
                        videoDao.insert(updatedVideo)
                        restoredVideosById[updatedVideo.id] = updatedVideo
                    }
                    downloadDao.insert(entity)
                }

                if (meta.includeHistory) {
                    for (hist in data.history) {
                        if (hist.videoId !in restoredVideosById) {
                            val fallback = VideoEntity(
                                id = hist.videoId,
                                title = "Video",
                                channelName = "",
                                addedAt = hist.playedAt,
                                lastPlayedAt = hist.playedAt,
                                watchCount = sessionCountsByVideoId[hist.videoId] ?: 0
                            )
                            videoDao.insert(fallback)
                            restoredVideosById[fallback.id] = fallback
                        }
                        historyDao.upsert(hist.toEntity())
                    }
                    for (session in data.watchSessions) {
                        if (session.videoId !in restoredVideosById) {
                            val fallback = VideoEntity(
                                id = session.videoId,
                                title = "Video",
                                channelName = "",
                                addedAt = session.watchedAt,
                                lastPlayedAt = session.watchedAt,
                                watchCount = sessionCountsByVideoId[session.videoId] ?: 1
                            )
                            videoDao.insert(fallback)
                            restoredVideosById[fallback.id] = fallback
                        }
                        historyDao.insertWatchSession(session.toEntity())
                    }
                } else {
                    for (hist in existingHistory) historyDao.upsert(hist)
                    for (session in existingSessions) historyDao.insertWatchSession(session)
                }

                if (meta.includeFoldersAndPlaylists) {
                    val restoredFolderIds = data.folders.map { it.id }.toSet()
                    for (folder in data.folders) folderDao.insert(folder.toEntity())
                    for (join in data.videoFolderJoins) {
                        if (join.videoId in restoredVideosById && join.folderId in restoredFolderIds) {
                            videoFolderDao.addVideoToFolder(join.toEntity())
                        }
                    }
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
                    onApplyPreferences(prefs)
                } catch (_: Exception) { }
            } else if (decodedBackupData != null) {
                try {
                    onApplyPreferences(decodedBackupData.preferences)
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

private fun isAudioFileName(fileName: String): Boolean {
    val lower = fileName.lowercase()
    return lower.contains("_audio") ||
        lower.contains("kbps") ||
        lower.endsWith(".m4a") ||
        lower.endsWith(".mp3") ||
        lower.endsWith(".opus") ||
        lower.endsWith(".ogg") ||
        lower.endsWith(".aac") ||
        lower.endsWith(".flac") ||
        lower.endsWith(".wav")
}

private fun extractFileName(path: String): String {
    if (path.isEmpty()) return ""
    return path.substringAfterLast('/').substringAfterLast('\\')
}

private fun mediaSubdir(filesDir: File, customFolder: String, subfolder: String): File {
    return if (customFolder.isNotEmpty()) {
        File(File(customFolder), subfolder)
    } else {
        File(filesDir, "Silo/$subfolder")
    }
}

private fun splitFileName(fileName: String): Pair<String, String> {
    val dot = fileName.lastIndexOf('.')
    return if (dot > 0) {
        fileName.substring(0, dot) to fileName.substring(dot)
    } else {
        fileName to ""
    }
}

private fun tryOpenCandidateStream(dir: File, candidateName: String): Pair<File, BufferedOutputStream>? {
    val file = File(dir, candidateName)
    if (!file.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
        throw SecurityException("Zip Slip detected: entry path is outside destination directory")
    }
    return try {
        dir.mkdirs()
        file to BufferedOutputStream(file.outputStream(), RESTORE_IO_BUFFER_SIZE)
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }
}

internal fun openRestoreOutputStream(
    targetDir: File,
    fallbackDir: File,
    fileName: String
): Pair<File, BufferedOutputStream> {
    tryOpenCandidateStream(targetDir, fileName)?.let { return it }

    // On Android 11+ Scoped Storage after uninstall + fresh install, existing files in
    // shared Downloads/Silo are owned by the previous UID and throw EACCES on overwrite.
    // Writing a non-conflicting sibling keeps media in the configured folder when possible,
    // and falls back to app-private storage if the shared directory itself is not writable.
    val (stem, ext) = splitFileName(fileName)
    for (index in 1..20) {
        tryOpenCandidateStream(targetDir, "$stem ($index)$ext")?.let { return it }
    }

    if (fallbackDir.canonicalPath != targetDir.canonicalPath) {
        tryOpenCandidateStream(fallbackDir, fileName)?.let { return it }
        for (index in 1..20) {
            tryOpenCandidateStream(fallbackDir, "$stem ($index)$ext")?.let { return it }
        }
    }

    val finalFile = File(targetDir, fileName)
    targetDir.mkdirs()
    return finalFile to BufferedOutputStream(finalFile.outputStream(), RESTORE_IO_BUFFER_SIZE)
}

private fun resolveMediaPath(
    filesDir: File,
    fileName: String,
    customFolder: String,
    format: String? = null,
    videoId: String? = null,
    restoredMediaFiles: Map<String, File> = emptyMap()
): String {
    if (fileName.isNotEmpty()) {
        restoredMediaFiles[fileName]
            ?.takeIf { it.exists() && it.canRead() }
            ?.let { return it.absolutePath }
    }

    val isAudio = (fileName.isNotEmpty() && isAudioFileName(fileName)) ||
        format == "audio" ||
        format == "audio_extracted"
    val primarySubfolder = if (isAudio) "audio" else "video"
    val secondarySubfolder = if (isAudio) "video" else "audio"
    val primaryDir = mediaSubdir(filesDir, customFolder, primarySubfolder)
    val secondaryDir = mediaSubdir(filesDir, customFolder, secondarySubfolder)
    val fallbackPrimaryDir = File(filesDir, "Silo/$primarySubfolder")
    val fallbackSecondaryDir = File(filesDir, "Silo/$secondarySubfolder")

    if (fileName.isNotEmpty()) {
        for (dir in listOf(primaryDir, secondaryDir, fallbackPrimaryDir, fallbackSecondaryDir)) {
            val candidate = File(dir, fileName)
            if (candidate.exists() && candidate.canRead()) return candidate.absolutePath
        }
    }

    if (!videoId.isNullOrEmpty() && format != "audio_extracted") {
        val prefix = "${videoId}_"
        val matched = listOf(primaryDir, secondaryDir, fallbackPrimaryDir, fallbackSecondaryDir)
            .firstNotNullOfOrNull { dir ->
                dir.listFiles()?.firstOrNull { it.isFile && it.canRead() && it.name.startsWith(prefix) }
            }
        if (matched != null) return matched.absolutePath
    }

    return if (fileName.isNotEmpty()) {
        File(primaryDir, fileName).absolutePath
    } else {
        ""
    }
}

private fun BackupVideo.toEntity(
    filesDir: File,
    customFolder: String,
    derivedWatchCount: Int = 0,
    restoredMediaFiles: Map<String, File> = emptyMap()
): VideoEntity {
    val resolvedPath = resolveMediaPath(
        filesDir = filesDir,
        fileName = extractFileName(localFilePath),
        customFolder = customFolder,
        format = if (mediaType.equals("AUDIO", ignoreCase = true)) "audio" else null,
        videoId = id,
        restoredMediaFiles = restoredMediaFiles
    )
    val exists = resolvedPath.isNotEmpty() && File(resolvedPath).let { it.exists() && it.canRead() }
    return VideoEntity(
        id = id, title = title, channelName = channelName, channelId = channelId,
        durationSeconds = durationSeconds, thumbnailUrl = thumbnailUrl,
        description = description, uploadDate = uploadDate,
        localFilePath = if (exists) resolvedPath else "",
        favorite = favorite, addedAt = addedAt,
        lastPlayedAt = lastPlayedAt, downloadedAt = downloadedAt, syncVersion = syncVersion,
        watchCount = maxOf(watchCount, derivedWatchCount),
        mediaType = mediaType
    )
}

private fun BackupDownload.toEntity(
    filesDir: File,
    customFolder: String,
    restoredMediaFiles: Map<String, File> = emptyMap()
): DownloadEntity {
    val resolvedPath = resolveMediaPath(
        filesDir = filesDir,
        fileName = extractFileName(filePath),
        customFolder = customFolder,
        format = format,
        videoId = videoId,
        restoredMediaFiles = restoredMediaFiles
    )
    val exists = resolvedPath.isNotEmpty() && File(resolvedPath).let { it.exists() && it.canRead() }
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
