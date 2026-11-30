package com.example.silo.data.backup

import android.content.Context
import com.example.silo.data.local.dao.DownloadDao
import com.example.silo.data.local.dao.FolderDao
import com.example.silo.data.local.dao.HistoryDao
import com.example.silo.data.local.dao.LinkHistoryDao
import com.example.silo.data.local.dao.PlaylistDao
import com.example.silo.data.local.dao.SubscriptionDao
import com.example.silo.data.local.dao.VideoDao
import com.example.silo.data.local.dao.VideoFolderDao
import com.example.silo.data.local.entity.DownloadEntity
import com.example.silo.data.local.entity.FolderEntity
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
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedOutputStream
import java.io.File
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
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

    private suspend fun getMediaDirs(): List<File> {
        val customFolder = downloadPreferences.downloadFolder.first()
        val dirs = mutableListOf<File>()

        if (customFolder.isNotEmpty()) {
            dirs.add(File(File(customFolder), "video"))
            dirs.add(File(File(customFolder), "audio"))
        } else {
            dirs.add(File(context.filesDir, "Silo/video"))
            dirs.add(File(context.filesDir, "Silo/audio"))
        }

        return dirs.distinct()
    }

    private suspend fun collectMediaFiles(): List<File> {
        return getMediaDirs().flatMap { dir ->
            if (dir.exists()) {
                dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp", ignoreCase = true) } ?: emptyList()
            } else {
                emptyList()
            }
        }.distinctBy { it.name }
    }

    suspend fun getBackupSizes(): Pair<Long, Long> {
        return withContext(Dispatchers.IO) {
            val dbFile = context.getDatabasePath("silo.db")
            val dbSize = if (dbFile.exists()) dbFile.length() else 100_000L
            val mediaSize = collectMediaFiles().sumOf { it.length() }
            Pair(dbSize, dbSize + mediaSize)
        }
    }

    suspend fun getBackupPreviewInfo(): BackupPreviewInfo {
        return withContext(Dispatchers.IO) {
            val videos = videoDao.getAllVideos().first()
            val downloads = downloadDao.getAllDownloads().first()
            val history = historyDao.getAllHistory().first()
            val folders = folderDao.getAllFolders().first()
            val playlists = playlistDao.getAllPlaylists().first()
            val subscriptions = subscriptionDao.getAllSubscriptions().first()
            val linkHistory = linkHistoryDao.getAllLinkHistory().first()
            val mediaFiles = collectMediaFiles()
            val dbFile = context.getDatabasePath("silo.db")
            val dbSize = if (dbFile.exists()) dbFile.length() else 100_000L

            BackupPreviewInfo(
                videoCount = videos.size,
                downloadCount = downloads.size,
                mediaFileCount = mediaFiles.size,
                mediaSizeBytes = mediaFiles.sumOf { it.length() },
                historyCount = history.size,
                folderCount = folders.size,
                playlistCount = playlists.size,
                subscriptionCount = subscriptions.size,
                linkHistoryCount = linkHistory.size,
                estimatedMetadataBytes = dbSize
            )
        }
    }

    suspend fun exportToZip(outputStream: OutputStream, includeMedia: Boolean, progress: (Float) -> Unit) {
        exportToZip(
            outputStream = outputStream,
            options = ExportOptions(includeMedia = includeMedia)
        ) { bp ->
            progress(bp.progress)
        }
    }

    suspend fun exportToZip(
        outputStream: OutputStream,
        options: ExportOptions,
        onProgress: (BackupProgress) -> Unit
    ) {
        exportBackupToZip(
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
            maxConcurrentDownloads = downloadPreferences.maxConcurrentDownloads.first(),
            playbackSpeed = playbackPreferences.playbackSpeed.first(),
            outputStream = outputStream,
            options = options,
            onProgress = onProgress
        )
    }
}

private const val BACKUP_IO_BUFFER_SIZE = 256 * 1024
private const val BACKUP_PROGRESS_THROTTLE_MS = 120L

private fun collectMediaFilesFromDirs(filesDir: File, customFolder: String): List<File> {
    val dirs = if (customFolder.isNotEmpty()) {
        listOf(File(File(customFolder), "video"), File(File(customFolder), "audio"))
    } else {
        listOf(File(filesDir, "Silo/video"), File(filesDir, "Silo/audio"))
    }.distinct()
    return dirs.flatMap { dir ->
        if (dir.exists()) {
            dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp", ignoreCase = true) } ?: emptyList()
        } else {
            emptyList()
        }
    }.distinctBy { it.name }
}

internal suspend fun exportBackupToZip(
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
    maxConcurrentDownloads: Int,
    playbackSpeed: Float,
    outputStream: OutputStream,
    options: ExportOptions,
    onProgress: (BackupProgress) -> Unit
) {
    withContext(Dispatchers.IO) {
        onProgress(
            BackupProgress(
                operation = "Exporting",
                stage = "Reading library records...",
                bytesProcessed = 0L,
                totalBytes = 0L,
                progress = 0f
            )
        )
        coroutineContext.ensureActive()

        // Mandatory: core video library & download list (so missing files can be re-downloaded)
        val videos = videoDao.getAllVideos().first()
        val downloads = downloadDao.getAllDownloads().first()

        // Optional toggleable sections
        val history = if (options.includeHistory) historyDao.getAllHistory().first() else emptyList()
        val watchSessions = if (options.includeHistory) historyDao.getAllWatchSessions() else emptyList()
        val folders = if (options.includeFoldersAndPlaylists) folderDao.getAllFolders().first() else emptyList()
        val joins = if (options.includeFoldersAndPlaylists) videoFolderDao.getAllJoins() else emptyList()
        val playlists = if (options.includeFoldersAndPlaylists) playlistDao.getAllPlaylists().first() else emptyList()
        val subscriptions = if (options.includeSubscriptions) subscriptionDao.getAllSubscriptions().first() else emptyList()
        val linkHistory = if (options.includePreferencesAndLinks) linkHistoryDao.getAllLinkHistory().first() else emptyList()

        val preferences = if (options.includePreferencesAndLinks) {
            BackupPreferences(
                downloads = mapOf("max_concurrent" to maxConcurrentDownloads.toString()),
                playback = mapOf("playback_speed" to playbackSpeed.toString())
            )
        } else {
            BackupPreferences()
        }

        coroutineContext.ensureActive()
        onProgress(
            BackupProgress(
                operation = "Exporting",
                stage = "Scanning media files...",
                bytesProcessed = 0L,
                totalBytes = 0L,
                progress = 0f
            )
        )

        val mediaFiles = if (options.includeMedia) collectMediaFilesFromDirs(filesDir, customFolder) else emptyList()
        val totalMediaBytes = mediaFiles.sumOf { it.length() }

        val backupData = BackupData(
            metadata = BackupMetadata(
                videoCount = videos.size,
                downloadCount = downloads.size,
                mediaFileCount = mediaFiles.size,
                totalMediaBytes = totalMediaBytes,
                includeHistory = options.includeHistory,
                includeFoldersAndPlaylists = options.includeFoldersAndPlaylists,
                includeSubscriptions = options.includeSubscriptions,
                includePreferencesAndLinks = options.includePreferencesAndLinks
            ),
            videos = videos.map { it.toBackup() },
            downloads = downloads.map { it.toBackup() },
            history = history.map { it.toBackup() },
            folders = folders.map { it.toBackup() },
            playlists = playlists.map { it.toBackup() },
            subscriptions = subscriptions.map { it.toBackup() },
            videoFolderJoins = joins.map { it.toBackup() },
            watchSessions = watchSessions.map { it.toBackup() },
            linkHistory = linkHistory.map { it.toBackup() },
            preferences = preferences
        )

        val dbJsonBytes = json.encodeToString(backupData).toByteArray(Charsets.UTF_8)
        val prefJsonBytes = json.encodeToString(preferences).toByteArray(Charsets.UTF_8)

        val totalBytes = (dbJsonBytes.size.toLong() + prefJsonBytes.size.toLong() + totalMediaBytes).coerceAtLeast(1L)
        var bytesProcessed = 0L
        var lastEmitMs = 0L

        fun emitProgress(stage: String, force: Boolean = false) {
            val now = System.nanoTime() / 1_000_000L
            if (force || now - lastEmitMs >= BACKUP_PROGRESS_THROTTLE_MS) {
                lastEmitMs = now
                val fraction = (bytesProcessed.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
                onProgress(
                    BackupProgress(
                        operation = "Exporting",
                        stage = stage,
                        bytesProcessed = bytesProcessed.coerceAtMost(totalBytes),
                        totalBytes = totalBytes,
                        progress = fraction
                    )
                )
            }
        }

        ZipOutputStream(BufferedOutputStream(outputStream, BACKUP_IO_BUFFER_SIZE)).use { zos ->
            // Compress JSON metadata normally
            zos.setLevel(Deflater.DEFAULT_COMPRESSION)
            emitProgress("Writing database metadata...", force = true)
            zos.putNextEntry(ZipEntry("database.json"))
            zos.write(dbJsonBytes)
            zos.closeEntry()
            bytesProcessed += dbJsonBytes.size
            emitProgress("Writing preferences...", force = true)

            zos.putNextEntry(ZipEntry("preferences.json"))
            zos.write(prefJsonBytes)
            zos.closeEntry()
            bytesProcessed += prefJsonBytes.size
            emitProgress("Metadata packaged", force = true)

            if (options.includeMedia && mediaFiles.isNotEmpty()) {
                // Media files (MP4/M4A/WEBM/OPUS) are already compressed; skip DEFLATE CPU overhead
                zos.setLevel(Deflater.NO_COMPRESSION)
                val buffer = ByteArray(BACKUP_IO_BUFFER_SIZE)
                for ((index, file) in mediaFiles.withIndex()) {
                    coroutineContext.ensureActive()
                    val stageLabel = "Packaging (${index + 1}/${mediaFiles.size}): ${file.name}"
                    emitProgress(stageLabel, force = true)
                    zos.putNextEntry(ZipEntry("media/${file.name}"))
                    file.inputStream().use { fis ->
                        var read = fis.read(buffer)
                        while (read != -1) {
                            coroutineContext.ensureActive()
                            zos.write(buffer, 0, read)
                            bytesProcessed += read
                            emitProgress(stageLabel)
                            read = fis.read(buffer)
                        }
                    }
                    zos.closeEntry()
                }
            }

            bytesProcessed = totalBytes
            emitProgress("Finalizing archive...", force = true)
        }
    }
}

private fun VideoEntity.toBackup() = BackupVideo(
    id = id, title = title, channelName = channelName, channelId = channelId,
    durationSeconds = durationSeconds, thumbnailUrl = thumbnailUrl,
    description = description, uploadDate = uploadDate,
    localFilePath = localFilePath?.let { File(it).name } ?: "", favorite = favorite, addedAt = addedAt,
    lastPlayedAt = lastPlayedAt, downloadedAt = downloadedAt, syncVersion = syncVersion,
    watchCount = watchCount, mediaType = mediaType
)

private fun DownloadEntity.toBackup() = BackupDownload(
    id = id, videoId = videoId, url = url, format = format, quality = quality,
    title = title, thumbnailUrl = thumbnailUrl, filePath = filePath?.let { File(it).name } ?: "",
    fileSizeBytes = fileSizeBytes, downloadedAt = downloadedAt,
    lastPlayedAt = lastPlayedAt, status = status.name, progress = progress,
    errorMessage = errorMessage, retryCount = retryCount,
    videoUrl = videoUrl, updatedAt = updatedAt, syncVersion = syncVersion
)

private fun com.example.silo.data.local.entity.HistoryEntity.toBackup() = BackupHistory(
    videoId = videoId, positionMillis = positionMillis, playedAt = playedAt,
    totalWatchTimeMillis = totalWatchTimeMillis, syncVersion = syncVersion
)

private fun com.example.silo.data.local.entity.WatchSessionEntity.toBackup() = BackupWatchSession(
    videoId = videoId, watchedAt = watchedAt
)

private fun FolderEntity.toBackup() = BackupFolder(
    id = id, name = name, parentId = parentId, createdAt = createdAt, updatedAt = updatedAt
)

private fun VideoFolderJoin.toBackup() = BackupVideoFolderJoin(
    videoId = videoId, folderId = folderId, addedAt = addedAt
)

private fun PlaylistEntity.toBackup() = BackupPlaylist(
    id = id, name = name, description = description, thumbnailUrl = thumbnailUrl,
    youtubePlaylistId = youtubePlaylistId, uploaderName = uploaderName,
    videoCount = videoCount, createdAt = createdAt, updatedAt = updatedAt
)

private fun SubscriptionEntity.toBackup() = BackupSubscription(
    id = id, sourceType = sourceType, sourceId = sourceId, name = name,
    thumbnailUrl = thumbnailUrl, uploaderName = uploaderName,
    autoDownload = autoDownload, audioOnly = audioOnly,
    lastCheckedAt = lastCheckedAt, createdAt = createdAt, updatedAt = updatedAt
)

private fun com.example.silo.data.local.entity.LinkHistoryEntity.toBackup() = BackupLinkHistory(
    url = url, title = title, extractedAt = extractedAt, linkType = linkType
)
