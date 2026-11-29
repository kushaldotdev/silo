package com.example.silo.data.backup

import android.content.Context
import com.example.silo.data.local.dao.DownloadDao
import com.example.silo.data.local.dao.VideoDao
import com.example.silo.data.local.entity.DownloadEntity
import com.example.silo.data.local.entity.DownloadStatus
import com.example.silo.data.local.entity.VideoEntity
import com.example.silo.data.preferences.DownloadPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

enum class MissingDownloadAction {
    REDOWNLOAD,
    MARK_ONLINE_ONLY,
    SKIP
}

data class RepairResult(
    val filesFound: Int = 0,
    val pathsFixed: Int = 0,
    val pathsCleared: Int = 0,
    val redownloadsQueued: Int = 0,
    val orphansRemoved: Int = 0,
    val errors: List<String> = emptyList(),
    val details: List<String> = emptyList()
)

data class RepairDiagnosis(
    val filesFound: Int = 0,
    val reconnectableVideos: List<Pair<VideoEntity, File>> = emptyList(),
    val missingDownloads: List<DownloadEntity> = emptyList(),
    val missingPathVideos: List<VideoEntity> = emptyList(),
    val missingPathDownloads: List<DownloadEntity> = emptyList(),
    val orphanFiles: List<File> = emptyList(),
    val orphanBytes: Long = 0L,
    val details: List<String> = emptyList()
) {
    val hasIssues: Boolean
        get() = reconnectableVideos.isNotEmpty() ||
            missingDownloads.isNotEmpty() ||
            missingPathVideos.isNotEmpty() ||
            missingPathDownloads.isNotEmpty() ||
            orphanFiles.isNotEmpty()
}

data class RepairSelection(
    val fixMovedPaths: Boolean = true,
    val missingDownloadAction: MissingDownloadAction = MissingDownloadAction.REDOWNLOAD,
    val clearMissingOffline: Boolean = true,
    val removeOrphanFiles: Boolean = false
)

@Singleton
class LibraryRepair @Inject constructor(
    @ApplicationContext private val context: Context,
    private val videoDao: VideoDao,
    private val downloadDao: DownloadDao,
    private val downloadPreferences: DownloadPreferences
) {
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

    suspend fun diagnose(progress: (Float) -> Unit): RepairDiagnosis {
        return withContext(Dispatchers.IO) {
            val details = mutableListOf<String>()
            val distinctDirs = getMediaDirs()

            details.add("Directories Scanned:")
            distinctDirs.forEach { dir ->
                if (dir.exists()) {
                    details.add("  • ${dir.absolutePath}")
                } else {
                    details.add("  • ${dir.absolutePath} (not found on disk)")
                }
            }
            details.add("")

            val mediaFiles = mutableMapOf<String, File>()
            for (dir in distinctDirs) {
                if (dir.exists()) {
                    dir.listFiles()?.forEach { file ->
                        if (file.isFile) {
                            mediaFiles[file.name] = file
                        }
                    }
                }
            }
            progress(0.35f)

            val reconnectable = mutableListOf<Pair<VideoEntity, File>>()
            val stalePathVideos = mutableListOf<VideoEntity>()
            val videos = videoDao.getAllVideos().first()
            for (video in videos) {
                coroutineContext.ensureActive()
                val matchingFile = mediaFiles.entries.find { (name, _) ->
                    name.startsWith("${video.id}_")
                }?.value
                if (matchingFile != null) {
                    if (video.localFilePath != matchingFile.absolutePath) {
                        reconnectable.add(video to matchingFile)
                        details.add("  • Reconnect '${video.title}' -> ${matchingFile.name}")
                    }
                } else if (video.localFilePath.isNotEmpty() && !File(video.localFilePath).exists()) {
                    stalePathVideos.add(video)
                    details.add("  • Missing file for video '${video.title}'")
                }
            }
            progress(0.65f)

            val reconnectableVideoIds = reconnectable.map { it.first.id }.toSet()
            val missingDownloads = mutableListOf<DownloadEntity>()
            val stalePathDownloads = mutableListOf<DownloadEntity>()
            val downloads = downloadDao.getAllDownloads().first()
            for (download in downloads) {
                coroutineContext.ensureActive()
                val fileMissing = download.filePath.isEmpty() || !File(download.filePath).exists()
                val isCompletedOrBackupMissing = download.status == DownloadStatus.COMPLETED ||
                    (download.status == DownloadStatus.FAILED && download.errorMessage == "Media file not found in backup")

                if (isCompletedOrBackupMissing &&
                    download.format != "audio_extracted" &&
                    fileMissing &&
                    download.videoId !in reconnectableVideoIds
                ) {
                    missingDownloads.add(download)
                    details.add("  • Missing download '${download.title}' (can re-download)")
                } else if (download.filePath.isNotEmpty() && !File(download.filePath).exists()) {
                    stalePathDownloads.add(download)
                    details.add("  • Stale download path for '${download.title}'")
                }
            }

            // Exclude videos already covered by missingDownloads from stalePathVideos
            val missingDownloadVideoIds = missingDownloads.map { it.videoId }.toSet()
            val filteredStaleVideos = stalePathVideos.filter { it.id !in missingDownloadVideoIds }

            val registeredPaths = mutableSetOf<String>()
            videos.forEach { video ->
                val reconnected = reconnectable.find { it.first.id == video.id }?.second
                val path = reconnected?.absolutePath ?: video.localFilePath
                if (path.isNotEmpty()) {
                    registeredPaths.add(File(path).absolutePath)
                }
            }
            downloads.forEach { download ->
                if (download.filePath.isNotEmpty()) {
                    registeredPaths.add(File(download.filePath).absolutePath)
                }
            }

            val orphans = mediaFiles.values.filter { file ->
                !file.name.endsWith(".tmp", ignoreCase = true) &&
                    file.absolutePath !in registeredPaths
            }
            val orphanBytes = orphans.sumOf { it.length() }
            orphans.forEach { file ->
                details.add("  • Unlinked file: ${file.name}")
            }
            progress(1.0f)

            RepairDiagnosis(
                filesFound = mediaFiles.size,
                reconnectableVideos = reconnectable,
                missingDownloads = missingDownloads,
                missingPathVideos = filteredStaleVideos,
                missingPathDownloads = stalePathDownloads,
                orphanFiles = orphans,
                orphanBytes = orphanBytes,
                details = details
            )
        }
    }

    suspend fun applyRepair(
        diagnosis: RepairDiagnosis,
        selection: RepairSelection,
        progress: (Float) -> Unit
    ): RepairResult {
        return withContext(Dispatchers.IO) {
            val errors = mutableListOf<String>()
            val details = mutableListOf<String>()
            var pathsFixed = 0
            var pathsCleared = 0
            var redownloadsQueued = 0
            var orphansRemoved = 0

            progress(0.15f)
            if (selection.fixMovedPaths) {
                try {
                    for ((video, file) in diagnosis.reconnectableVideos) {
                        videoDao.update(video.copy(localFilePath = file.absolutePath))
                        pathsFixed++
                        details.add("  • Reconnected '${video.title}' to ${file.name}")
                    }
                } catch (e: Exception) {
                    errors.add("Video reconnect failed: ${e.message}")
                }
            }
            progress(0.45f)

            if (diagnosis.missingDownloads.isNotEmpty()) {
                try {
                    when (selection.missingDownloadAction) {
                        MissingDownloadAction.REDOWNLOAD -> {
                            for (download in diagnosis.missingDownloads) {
                                downloadDao.update(
                                    download.copy(
                                        status = DownloadStatus.QUEUED,
                                        filePath = "",
                                        progress = 0f,
                                        errorMessage = null,
                                        retryCount = 0
                                    )
                                )
                                val video = videoDao.getVideoById(download.videoId)
                                if (video != null && video.localFilePath.isNotEmpty()) {
                                    videoDao.update(video.copy(localFilePath = ""))
                                }
                                redownloadsQueued++
                                details.add("  • Queued re-download for '${download.title}'")
                            }
                        }
                        MissingDownloadAction.MARK_ONLINE_ONLY -> {
                            for (download in diagnosis.missingDownloads) {
                                downloadDao.update(
                                    download.copy(
                                        status = DownloadStatus.CANCELED,
                                        filePath = "",
                                        progress = 0f,
                                        errorMessage = null
                                    )
                                )
                                val video = videoDao.getVideoById(download.videoId)
                                if (video != null && video.localFilePath.isNotEmpty()) {
                                    videoDao.update(video.copy(localFilePath = ""))
                                }
                                pathsCleared++
                                details.add("  • Marked '${download.title}' as online-only")
                            }
                        }
                        MissingDownloadAction.SKIP -> Unit
                    }
                } catch (e: Exception) {
                    errors.add("Missing downloads update failed: ${e.message}")
                }
            }
            progress(0.65f)

            if (selection.clearMissingOffline) {
                try {
                    for (video in diagnosis.missingPathVideos) {
                        videoDao.update(video.copy(localFilePath = ""))
                        pathsCleared++
                        details.add("  • Cleared missing offline link for '${video.title}'")
                    }
                    for (download in diagnosis.missingPathDownloads) {
                        downloadDao.update(download.copy(filePath = ""))
                        details.add("  • Cleared stale download path for '${download.title}'")
                    }
                } catch (e: Exception) {
                    errors.add("Clearing missing links failed: ${e.message}")
                }
            }
            progress(0.85f)

            if (selection.removeOrphanFiles) {
                for (file in diagnosis.orphanFiles) {
                    coroutineContext.ensureActive()
                    try {
                        if (file.exists() && file.delete()) {
                            orphansRemoved++
                            details.add("  • Deleted unlinked file '${file.name}'")
                        }
                    } catch (e: Exception) {
                        errors.add("Failed to delete ${file.name}: ${e.message}")
                    }
                }
            }
            progress(1.0f)

            if (details.isEmpty()) {
                details.add("  • No changes applied.")
            }

            RepairResult(
                filesFound = diagnosis.filesFound,
                pathsFixed = pathsFixed,
                pathsCleared = pathsCleared,
                redownloadsQueued = redownloadsQueued,
                orphansRemoved = orphansRemoved,
                errors = errors,
                details = details
            )
        }
    }

    suspend fun repair(progress: (Float) -> Unit): RepairResult {
        val diagnosis = diagnose { p -> progress(p * 0.5f) }
        return applyRepair(
            diagnosis = diagnosis,
            selection = RepairSelection(
                fixMovedPaths = true,
                missingDownloadAction = MissingDownloadAction.SKIP,
                clearMissingOffline = true,
                removeOrphanFiles = true
            )
        ) { p -> progress(0.5f + p * 0.5f) }
    }
}
