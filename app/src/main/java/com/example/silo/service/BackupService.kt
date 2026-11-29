package com.example.silo.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.room.withTransaction
import com.example.silo.MainActivity
import com.example.silo.R
import com.example.silo.data.backup.BackupManager
import com.example.silo.data.backup.BackupProgress
import com.example.silo.data.backup.BackupRepository
import com.example.silo.data.backup.ExportImportState
import com.example.silo.data.backup.ExportOptions
import com.example.silo.data.backup.ImportInspectionState
import com.example.silo.data.backup.LibraryRepair
import com.example.silo.data.backup.LibraryRepairUiState
import com.example.silo.data.backup.MigrationState
import com.example.silo.data.backup.MissingDownloadAction
import com.example.silo.data.backup.OrphanFile
import com.example.silo.data.backup.RepairSelection
import com.example.silo.data.backup.RestoreRepository
import com.example.silo.data.local.AppDatabase
import com.example.silo.data.local.entity.DownloadStatus
import com.example.silo.data.preferences.DownloadPreferences
import com.example.silo.data.repository.DownloadRepository
import com.example.silo.data.repository.VideoRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class BackupService : Service() {

    companion object {
        const val CHANNEL_ID = "backup_restore"
        const val NOTIFICATION_ID = 1002
        const val NOTIFICATION_ID_RESULT = 1003

        const val ACTION_EXPORT_SAF = "com.example.silo.BACKUP_EXPORT_SAF"
        const val ACTION_EXPORT_LOCAL = "com.example.silo.BACKUP_EXPORT_LOCAL"
        const val ACTION_RESTORE_SAF = "com.example.silo.BACKUP_RESTORE_SAF"
        const val ACTION_RESTORE_LOCAL = "com.example.silo.BACKUP_RESTORE_LOCAL"
        const val ACTION_INSPECT_IMPORT = "com.example.silo.BACKUP_INSPECT_IMPORT"
        const val ACTION_MIGRATE_DOWNLOADS = "com.example.silo.BACKUP_MIGRATE_DOWNLOADS"
        const val ACTION_REPAIR_CHECK = "com.example.silo.BACKUP_REPAIR_CHECK"
        const val ACTION_REPAIR_APPLY = "com.example.silo.BACKUP_REPAIR_APPLY"
        const val ACTION_REPAIR_LEGACY = "com.example.silo.BACKUP_REPAIR_LEGACY"
        const val ACTION_SCAN_ORPHANS = "com.example.silo.BACKUP_SCAN_ORPHANS"
        const val ACTION_DELETE_ALL_ORPHANS = "com.example.silo.BACKUP_DELETE_ALL_ORPHANS"
        const val ACTION_CANCEL = "com.example.silo.BACKUP_CANCEL"

        private const val EXTRA_URI = "extra_uri"
        private const val EXTRA_FILE_PATH = "extra_file_path"
        private const val EXTRA_NEW_PATH = "extra_new_path"
        private const val EXTRA_INCLUDE_MEDIA = "extra_include_media"
        private const val EXTRA_INCLUDE_HISTORY = "extra_include_history"
        private const val EXTRA_INCLUDE_FOLDERS_PLAYLISTS = "extra_include_folders_playlists"
        private const val EXTRA_INCLUDE_SUBSCRIPTIONS = "extra_include_subscriptions"
        private const val EXTRA_INCLUDE_PREFS_LINKS = "extra_include_prefs_links"
        private const val EXTRA_RESTORE_MEDIA = "extra_restore_media"

        private const val MIN_NOTIFICATION_UPDATE_INTERVAL_MS = 400L

        fun startExportSaf(context: Context, uri: Uri, options: ExportOptions) {
            val intent = Intent(context, BackupService::class.java).apply {
                action = ACTION_EXPORT_SAF
                putExtra(EXTRA_URI, uri.toString())
                putExtra(EXTRA_INCLUDE_MEDIA, options.includeMedia)
                putExtra(EXTRA_INCLUDE_HISTORY, options.includeHistory)
                putExtra(EXTRA_INCLUDE_FOLDERS_PLAYLISTS, options.includeFoldersAndPlaylists)
                putExtra(EXTRA_INCLUDE_SUBSCRIPTIONS, options.includeSubscriptions)
                putExtra(EXTRA_INCLUDE_PREFS_LINKS, options.includePreferencesAndLinks)
            }
            context.startForegroundService(intent)
        }

        fun startExportLocal(context: Context, options: ExportOptions) {
            val intent = Intent(context, BackupService::class.java).apply {
                action = ACTION_EXPORT_LOCAL
                putExtra(EXTRA_INCLUDE_MEDIA, options.includeMedia)
                putExtra(EXTRA_INCLUDE_HISTORY, options.includeHistory)
                putExtra(EXTRA_INCLUDE_FOLDERS_PLAYLISTS, options.includeFoldersAndPlaylists)
                putExtra(EXTRA_INCLUDE_SUBSCRIPTIONS, options.includeSubscriptions)
                putExtra(EXTRA_INCLUDE_PREFS_LINKS, options.includePreferencesAndLinks)
            }
            context.startForegroundService(intent)
        }

        fun startRestoreSaf(context: Context, uri: Uri, restoreMedia: Boolean) {
            val intent = Intent(context, BackupService::class.java).apply {
                action = ACTION_RESTORE_SAF
                putExtra(EXTRA_URI, uri.toString())
                putExtra(EXTRA_RESTORE_MEDIA, restoreMedia)
            }
            context.startForegroundService(intent)
        }

        fun startRestoreLocal(context: Context, filePath: String, restoreMedia: Boolean) {
            val intent = Intent(context, BackupService::class.java).apply {
                action = ACTION_RESTORE_LOCAL
                putExtra(EXTRA_FILE_PATH, filePath)
                putExtra(EXTRA_RESTORE_MEDIA, restoreMedia)
            }
            context.startForegroundService(intent)
        }

        fun startInspectImport(context: Context, uri: Uri) {
            val intent = Intent(context, BackupService::class.java).apply {
                action = ACTION_INSPECT_IMPORT
                putExtra(EXTRA_URI, uri.toString())
            }
            context.startForegroundService(intent)
        }

        fun startDownloadFolderMigration(context: Context, newPath: String) {
            val intent = Intent(context, BackupService::class.java).apply {
                action = ACTION_MIGRATE_DOWNLOADS
                putExtra(EXTRA_NEW_PATH, newPath)
            }
            context.startForegroundService(intent)
        }

        fun startRepairCheck(context: Context) {
            val intent = Intent(context, BackupService::class.java).apply {
                action = ACTION_REPAIR_CHECK
            }
            context.startForegroundService(intent)
        }

        fun startRepairApply(context: Context) {
            val intent = Intent(context, BackupService::class.java).apply {
                action = ACTION_REPAIR_APPLY
            }
            context.startForegroundService(intent)
        }

        fun startRepairLegacy(context: Context) {
            val intent = Intent(context, BackupService::class.java).apply {
                action = ACTION_REPAIR_LEGACY
            }
            context.startForegroundService(intent)
        }

        fun startScanOrphans(context: Context) {
            val intent = Intent(context, BackupService::class.java).apply {
                action = ACTION_SCAN_ORPHANS
            }
            context.startForegroundService(intent)
        }

        fun startDeleteAllOrphans(context: Context) {
            val intent = Intent(context, BackupService::class.java).apply {
                action = ACTION_DELETE_ALL_ORPHANS
            }
            context.startForegroundService(intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, BackupService::class.java).apply {
                action = ACTION_CANCEL
            }
            context.startService(intent)
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val kb = bytes / 1024.0
            val mb = kb / 1024.0
            val gb = mb / 1024.0
            return when {
                gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
                mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
                kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
                else -> "$bytes B"
            }
        }
    }

    @Inject lateinit var backupRepository: BackupRepository
    @Inject lateinit var restoreRepository: RestoreRepository
    @Inject lateinit var downloadPreferences: DownloadPreferences
    @Inject lateinit var backupManager: BackupManager
    @Inject lateinit var libraryRepair: LibraryRepair
    @Inject lateinit var downloadRepository: DownloadRepository
    @Inject lateinit var videoRepository: VideoRepository
    @Inject lateinit var database: AppDatabase

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null
    private var lastNotificationUpdateMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                activeJob?.cancel()
                backupManager.forceResetActiveStates()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_EXPORT_SAF -> {
                val uriStr = intent.getStringExtra(EXTRA_URI)
                if (uriStr == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val uri = Uri.parse(uriStr)
                val options = extractExportOptions(intent)
                startForeground(
                    NOTIFICATION_ID,
                    buildProgressNotification(
                        BackupProgress("Exporting", "Starting export...", 0L, 0L, 0f)
                    )
                )
                launchExportSaf(uri, options)
            }
            ACTION_EXPORT_LOCAL -> {
                val options = extractExportOptions(intent)
                startForeground(
                    NOTIFICATION_ID,
                    buildProgressNotification(
                        BackupProgress("Exporting", "Starting local backup...", 0L, 0L, 0f)
                    )
                )
                launchExportLocal(options)
            }
            ACTION_RESTORE_SAF -> {
                val uriStr = intent.getStringExtra(EXTRA_URI)
                if (uriStr == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val uri = Uri.parse(uriStr)
                val restoreMedia = intent.getBooleanExtra(EXTRA_RESTORE_MEDIA, false)
                startForeground(
                    NOTIFICATION_ID,
                    buildProgressNotification(
                        BackupProgress("Restoring", "Starting restore...", 0L, 0L, 0f)
                    )
                )
                launchRestoreSaf(uri, restoreMedia)
            }
            ACTION_RESTORE_LOCAL -> {
                val path = intent.getStringExtra(EXTRA_FILE_PATH)
                if (path.isNullOrEmpty()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val restoreMedia = intent.getBooleanExtra(EXTRA_RESTORE_MEDIA, false)
                startForeground(
                    NOTIFICATION_ID,
                    buildProgressNotification(
                        BackupProgress("Restoring", "Starting restore...", 0L, 0L, 0f)
                    )
                )
                launchRestoreLocal(path, restoreMedia)
            }
            ACTION_INSPECT_IMPORT -> {
                val uriStr = intent.getStringExtra(EXTRA_URI)
                if (uriStr == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val uri = Uri.parse(uriStr)
                startForeground(
                    NOTIFICATION_ID,
                    buildProgressNotification(
                        BackupProgress("Inspecting", "Checking backup archive...", 0L, 0L, 0f)
                    )
                )
                launchInspectImport(uri)
            }
            ACTION_MIGRATE_DOWNLOADS -> {
                val newPath = intent.getStringExtra(EXTRA_NEW_PATH)
                if (newPath.isNullOrEmpty()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForeground(
                    NOTIFICATION_ID,
                    buildProgressNotification(
                        BackupProgress("Migrating", "Preparing file migration...", 0L, 0L, 0f)
                    )
                )
                launchMigrateDownloads(newPath)
            }
            ACTION_REPAIR_CHECK -> {
                startForeground(
                    NOTIFICATION_ID,
                    buildProgressNotification(
                        BackupProgress("Checking", "Scanning library and storage...", 0L, 0L, 0f)
                    )
                )
                launchRepairCheck()
            }
            ACTION_REPAIR_APPLY -> {
                startForeground(
                    NOTIFICATION_ID,
                    buildProgressNotification(
                        BackupProgress("Repairing", "Applying selected fixes...", 0L, 0L, 0f)
                    )
                )
                launchRepairApply()
            }
            ACTION_REPAIR_LEGACY -> {
                startForeground(
                    NOTIFICATION_ID,
                    buildProgressNotification(
                        BackupProgress("Repairing", "Scanning and repairing library...", 0L, 0L, 0f)
                    )
                )
                launchRepairLegacy()
            }
            ACTION_SCAN_ORPHANS -> {
                startForeground(
                    NOTIFICATION_ID,
                    buildProgressNotification(
                        BackupProgress("Scanning", "Scanning for unlinked files...", 0L, 0L, 0f)
                    )
                )
                launchScanOrphans()
            }
            ACTION_DELETE_ALL_ORPHANS -> {
                startForeground(
                    NOTIFICATION_ID,
                    buildProgressNotification(
                        BackupProgress("Deleting", "Removing unlinked files...", 0L, 0L, 0f)
                    )
                )
                launchDeleteAllOrphans()
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun extractExportOptions(intent: Intent): ExportOptions {
        return ExportOptions(
            includeMedia = intent.getBooleanExtra(EXTRA_INCLUDE_MEDIA, true),
            includeHistory = intent.getBooleanExtra(EXTRA_INCLUDE_HISTORY, true),
            includeFoldersAndPlaylists = intent.getBooleanExtra(EXTRA_INCLUDE_FOLDERS_PLAYLISTS, true),
            includeSubscriptions = intent.getBooleanExtra(EXTRA_INCLUDE_SUBSCRIPTIONS, true),
            includePreferencesAndLinks = intent.getBooleanExtra(EXTRA_INCLUDE_PREFS_LINKS, true)
        )
    }

    private fun launchExportSaf(uri: Uri, options: ExportOptions) {
        if (activeJob?.isActive == true) return
        activeJob = serviceScope.launch {
            try {
                val initial = BackupProgress("Exporting", "Preparing export...", 0L, 0L, 0f)
                backupManager.updateProgress(initial)
                contentResolver.openOutputStream(uri)?.use { out ->
                    backupRepository.exportToZip(out, options) { progress ->
                        backupManager.updateProgress(progress)
                        maybeUpdateProgressNotification(progress)
                    }
                } ?: throw IllegalStateException("Could not open destination file")

                backupManager.markSuccess("Export complete", isExport = true)
                showResultNotification("Export complete", "Your Silo backup was saved successfully.")
            } catch (_: CancellationException) {
                backupManager.forceReset()
            } catch (e: Exception) {
                val msg = "Export failed: ${e.message ?: "Unknown error"}"
                backupManager.markError(msg, isExport = true)
                showResultNotification("Export failed", e.message ?: "Unknown error")
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun launchExportLocal(options: ExportOptions) {
        if (activeJob?.isActive == true) return
        activeJob = serviceScope.launch {
            var tempFile: File? = null
            try {
                val path = downloadPreferences.downloadFolder.first()
                if (path.isEmpty()) {
                    throw IllegalStateException("Download folder is not set")
                }
                val backupDir = File(path, "backup")
                if (!backupDir.exists() && !backupDir.mkdirs()) {
                    throw IllegalStateException("Could not create backup directory")
                }
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val prefix = if (options.includeMedia) "backup_full_" else "backup_metadata_"
                val backupFile = File(backupDir, "${prefix}${timestamp}.zip")
                tempFile = backupFile

                val initial = BackupProgress("Exporting", "Preparing local backup...", 0L, 0L, 0f)
                backupManager.updateProgress(initial)

                backupFile.outputStream().use { fos ->
                    backupRepository.exportToZip(fos, options) { progress ->
                        backupManager.updateProgress(progress)
                        maybeUpdateProgressNotification(progress)
                    }
                }
                tempFile = null

                // Prune files to keep only up to 3 files
                val files = backupDir.listFiles { file ->
                    file.isFile && file.name.startsWith("backup_") && file.name.endsWith(".zip")
                }
                if (files != null && files.size > 3) {
                    val sortedFiles = files.sortedBy { it.lastModified() }
                    for (i in 0 until (sortedFiles.size - 3)) {
                        sortedFiles[i].delete()
                    }
                }

                backupManager.notifyLocalBackupsChanged()
                backupManager.markSuccess("Export complete", isExport = true)
                showResultNotification("Local backup complete", "Saved ${backupFile.name}")
            } catch (_: CancellationException) {
                tempFile?.delete()
                backupManager.forceReset()
            } catch (e: Exception) {
                tempFile?.delete()
                val msg = "Export failed: ${e.message ?: "Unknown error"}"
                backupManager.markError(msg, isExport = true)
                showResultNotification("Export failed", e.message ?: "Unknown error")
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun launchRestoreSaf(uri: Uri, restoreMedia: Boolean) {
        if (activeJob?.isActive == true) return
        activeJob = serviceScope.launch {
            try {
                performRestoreSaf(uri, restoreMedia)
            } catch (_: CancellationException) {
                backupManager.forceReset()
            } catch (e: Exception) {
                val msg = "Restore failed: ${e.message ?: "Unknown error"}"
                backupManager.markError(msg, isExport = false)
                showResultNotification("Restore failed", e.message ?: "Unknown error")
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private suspend fun performRestoreSaf(uri: Uri, restoreMedia: Boolean) {
        val totalZipBytes = queryUriSize(uri)
        val initial = BackupProgress("Restoring", "Opening backup archive...", 0L, totalZipBytes, 0f)
        backupManager.updateProgress(initial)
        maybeUpdateProgressNotification(initial, force = true)

        contentResolver.openInputStream(uri)?.use { inputStream ->
            restoreRepository.restoreFromZip(inputStream, restoreMedia, totalZipBytes) { progress ->
                backupManager.updateProgress(progress)
                maybeUpdateProgressNotification(progress)
            }
        } ?: throw IllegalStateException("Could not open backup file")

        backupManager.notifyBackupPreviewChanged()
        backupManager.markSuccess("Restore complete", isExport = false)
        showResultNotification("Restore complete", "Your Silo library has been restored.")
    }

    private fun launchRestoreLocal(filePath: String, restoreMedia: Boolean) {
        if (activeJob?.isActive == true) return
        activeJob = serviceScope.launch {
            try {
                val file = File(filePath)
                if (!file.exists()) throw IllegalStateException("Backup file does not exist")
                val totalZipBytes = file.length()
                val initial = BackupProgress("Restoring", "Opening ${file.name}...", 0L, totalZipBytes, 0f)
                backupManager.updateProgress(initial)

                file.inputStream().use { fis ->
                    restoreRepository.restoreFromZip(fis, restoreMedia, totalZipBytes) { progress ->
                        backupManager.updateProgress(progress)
                        maybeUpdateProgressNotification(progress)
                    }
                }

                backupManager.notifyBackupPreviewChanged()
                backupManager.markSuccess("Restore complete", isExport = false)
                showResultNotification("Restore complete", "Restored from ${file.name}")
            } catch (_: CancellationException) {
                backupManager.forceReset()
            } catch (e: Exception) {
                val msg = "Restore failed: ${e.message ?: "Unknown error"}"
                backupManager.markError(msg, isExport = false)
                showResultNotification("Restore failed", e.message ?: "Unknown error")
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun launchInspectImport(uri: Uri) {
        if (activeJob?.isActive == true) return
        activeJob = serviceScope.launch {
            try {
                backupManager.updateImportInspection(ImportInspectionState.Inspecting)
                val totalBytes = queryUriSize(uri)
                val progress = BackupProgress("Inspecting", "Checking backup archive...", 0L, totalBytes, 0f)
                maybeUpdateProgressNotification(progress, force = true)

                val preview = contentResolver.openInputStream(uri)?.use { inputStream ->
                    restoreRepository.inspectZip(inputStream, totalBytes)
                } ?: throw IllegalStateException("Could not open backup file")

                if (preview.hasMedia || preview.existingLibrary.hasAnyData) {
                    backupManager.updateImportInspection(ImportInspectionState.NeedsConfirmation(uri, preview))
                    showResultNotification("Backup inspection complete", "Tap to review and confirm restore.")
                } else {
                    backupManager.updateImportInspection(ImportInspectionState.Idle)
                    performRestoreSaf(uri, restoreMedia = false)
                }
            } catch (_: CancellationException) {
                backupManager.forceResetActiveStates()
            } catch (e: Exception) {
                val msg = "Inspection failed: ${e.message ?: "Unknown error"}"
                backupManager.updateImportInspection(ImportInspectionState.Error(msg))
                backupManager.markError(msg, isExport = false)
                showResultNotification("Backup inspection failed", e.message ?: "Unknown error")
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun launchMigrateDownloads(newPath: String) {
        if (activeJob?.isActive == true) return
        activeJob = serviceScope.launch {
            var movedCount = 0
            try {
                backupManager.updateMigrationState(MigrationState.InProgress("Preparing", 0, 0, 0f))
                val oldPath = downloadPreferences.downloadFolder.first()
                if (oldPath == newPath) {
                    backupManager.updateMigrationState(MigrationState.Success(0))
                    showResultNotification("Download folder updated", "Location is already set to this folder.")
                    return@launch
                }

                val activeDownload = downloadRepository.getAllDownloadsOnce().firstOrNull {
                    it.status == DownloadStatus.QUEUED ||
                        it.status == DownloadStatus.DOWNLOADING ||
                        it.status == DownloadStatus.PAUSED
                }
                if (activeDownload != null) {
                    val msg = "Pause, cancel, or finish all downloads before changing the download folder."
                    backupManager.updateMigrationState(MigrationState.Error(msg))
                    showResultNotification("Migration blocked", msg)
                    return@launch
                }

                val allDownloads = downloadRepository.getAllDownloadsOnce()
                val downloadsToMove = allDownloads.filter { download ->
                    download.status == DownloadStatus.COMPLETED &&
                        download.filePath.isNotEmpty() &&
                        download.filePath.startsWith(oldPath) &&
                        File(download.filePath).exists()
                }

                val total = downloadsToMove.size
                if (total == 0) {
                    downloadPreferences.setDownloadFolder(newPath)
                    backupManager.updateMigrationState(MigrationState.Success(0))
                    showResultNotification("Download location updated", "No existing files needed moving.")
                    return@launch
                }

                for (download in downloadsToMove) {
                    coroutineContext.ensureActive()

                    val fraction = movedCount.toFloat() / total
                    backupManager.updateMigrationState(
                        MigrationState.InProgress(
                            currentFile = download.title,
                            movedCount = movedCount,
                            totalCount = total,
                            progress = fraction
                        )
                    )
                    maybeUpdateProgressNotification(
                        BackupProgress(
                            operation = "Migrating",
                            stage = "Moving ${download.title}",
                            bytesProcessed = movedCount.toLong(),
                            totalBytes = total.toLong(),
                            progress = fraction
                        )
                    )

                    val oldFile = File(download.filePath)
                    val subfolder = if (
                        download.format == "audio" ||
                        download.format == "audio_extracted" ||
                        oldFile.parentFile?.name == "audio"
                    ) "audio" else "video"
                    val newDir = File(newPath, subfolder)
                    newDir.mkdirs()

                    val newFile = File(newDir, oldFile.name)

                    try {
                        oldFile.copyTo(newFile, overwrite = true)

                        if (newFile.exists() && newFile.length() == oldFile.length()) {
                            database.withTransaction {
                                downloadRepository.update(
                                    download.copy(filePath = newFile.absolutePath, outputRoot = newPath)
                                )
                                val video = videoRepository.getVideoById(download.videoId)
                                if (video != null && video.localFilePath == oldFile.absolutePath) {
                                    videoRepository.updateVideo(video.copy(localFilePath = newFile.absolutePath))
                                }
                            }
                            oldFile.delete()
                            movedCount++
                        } else {
                            throw IllegalStateException("Copy verification failed: file size mismatch")
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        throw IllegalStateException("Failed to move '${download.title}': ${e.message}")
                    }
                }

                downloadPreferences.setDownloadFolder(newPath)
                backupManager.updateMigrationState(MigrationState.Success(total))
                showResultNotification("Download folder migrated", "Moved $total file(s) to the new folder.")
            } catch (_: CancellationException) {
                if (movedCount > 0) {
                    backupManager.updateMigrationState(MigrationState.Success(movedCount))
                    showResultNotification("Migration canceled", "Moved $movedCount file(s) before cancellation.")
                } else {
                    backupManager.updateMigrationState(MigrationState.Idle)
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Migration failed"
                backupManager.updateMigrationState(MigrationState.Error(msg))
                showResultNotification("Migration failed", msg)
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun launchRepairCheck() {
        if (activeJob?.isActive == true) return
        activeJob = serviceScope.launch {
            try {
                backupManager.updateRepairUiState(LibraryRepairUiState.Checking(0f))
                val diagnosis = libraryRepair.diagnose { progress ->
                    backupManager.updateRepairUiState(LibraryRepairUiState.Checking(progress))
                    maybeUpdateProgressNotification(
                        BackupProgress("Checking", "Scanning library and storage...", 0L, 0L, progress)
                    )
                }
                backupManager.updateRepairUiState(
                    LibraryRepairUiState.Review(
                        diagnosis = diagnosis,
                        selection = RepairSelection(
                            fixMovedPaths = diagnosis.reconnectableVideos.isNotEmpty(),
                            missingDownloadAction = if (diagnosis.missingDownloads.isNotEmpty()) {
                                MissingDownloadAction.REDOWNLOAD
                            } else {
                                MissingDownloadAction.SKIP
                            },
                            clearMissingOffline = diagnosis.missingPathVideos.isNotEmpty() || diagnosis.missingPathDownloads.isNotEmpty(),
                            removeOrphanFiles = false
                        )
                    )
                )
                val summary = if (diagnosis.hasIssues) {
                    "Issues found — tap to review and apply fixes."
                } else {
                    "Scanned ${diagnosis.filesFound} file(s) — no issues found."
                }
                showResultNotification("Library health check complete", summary)
            } catch (_: CancellationException) {
                backupManager.forceResetActiveStates()
            } catch (e: Exception) {
                val msg = "Check failed: ${e.message ?: "Unknown error"}"
                backupManager.updateRepairUiState(LibraryRepairUiState.Error(msg))
                showResultNotification("Library health check failed", e.message ?: "Unknown error")
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun launchRepairApply() {
        if (activeJob?.isActive == true) return
        val review = backupManager.repairUiState.value as? LibraryRepairUiState.Review
        if (review == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        activeJob = serviceScope.launch {
            try {
                backupManager.updateRepairUiState(LibraryRepairUiState.Applying(0f))
                val result = libraryRepair.applyRepair(review.diagnosis, review.selection) { progress ->
                    backupManager.updateRepairUiState(LibraryRepairUiState.Applying(progress))
                    maybeUpdateProgressNotification(
                        BackupProgress("Repairing", "Applying selected fixes...", 0L, 0L, progress)
                    )
                }
                if (result.redownloadsQueued > 0) {
                    val intent = Intent(this@BackupService, DownloadService::class.java)
                    startForegroundService(intent)
                }
                backupManager.updateRepairUiState(LibraryRepairUiState.Done(result))
                backupManager.notifyBackupPreviewChanged()
                showResultNotification(
                    "Library repair complete",
                    "Reconnected ${result.pathsFixed}, queued ${result.redownloadsQueued} re-download(s), removed ${result.orphansRemoved} leftover file(s)."
                )
            } catch (_: CancellationException) {
                backupManager.forceResetActiveStates()
            } catch (e: Exception) {
                val msg = "Repair failed: ${e.message ?: "Unknown error"}"
                backupManager.updateRepairUiState(LibraryRepairUiState.Error(msg))
                showResultNotification("Library repair failed", e.message ?: "Unknown error")
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun launchRepairLegacy() {
        if (activeJob?.isActive == true) return
        activeJob = serviceScope.launch {
            try {
                backupManager.updateExportImportState(ExportImportState.InProgress("Repairing", 0f))
                val result = libraryRepair.repair { progress ->
                    backupManager.updateExportImportState(ExportImportState.InProgress("Repairing", progress))
                    maybeUpdateProgressNotification(
                        BackupProgress("Repairing", "Scanning and repairing library...", 0L, 0L, progress)
                    )
                }
                backupManager.updateExportImportState(
                    ExportImportState.Success(
                        "Repair: ${result.filesFound} files, ${result.pathsFixed} paths fixed, ${result.orphansRemoved} orphans removed",
                        details = result.details
                    )
                )
                backupManager.notifyBackupPreviewChanged()
                showResultNotification(
                    "Library repair complete",
                    "${result.pathsFixed} paths fixed, ${result.orphansRemoved} orphans removed."
                )
            } catch (_: CancellationException) {
                backupManager.forceResetActiveStates()
            } catch (e: Exception) {
                val msg = "Repair failed: ${e.message ?: "Unknown error"}"
                backupManager.updateExportImportState(ExportImportState.Error(msg))
                showResultNotification("Library repair failed", e.message ?: "Unknown error")
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun launchScanOrphans() {
        if (activeJob?.isActive == true) return
        activeJob = serviceScope.launch {
            try {
                backupManager.setScanningOrphans(true)
                val customFolder = downloadPreferences.downloadFolder.first()
                val dirs = mutableListOf<File>()
                if (customFolder.isNotEmpty()) {
                    dirs.add(File(File(customFolder), "video"))
                    dirs.add(File(File(customFolder), "audio"))
                } else {
                    dirs.add(File(filesDir, "Silo/video"))
                    dirs.add(File(filesDir, "Silo/audio"))
                }

                val mediaFiles = mutableListOf<File>()
                dirs.distinct().forEach { dir ->
                    coroutineContext.ensureActive()
                    if (dir.exists()) {
                        dir.listFiles()?.forEach { file ->
                            if (file.isFile && !file.name.endsWith(".tmp", ignoreCase = true)) {
                                mediaFiles.add(file)
                            }
                        }
                    }
                }

                val registeredPaths = mutableSetOf<String>()
                try {
                    videoRepository.getAllVideos().first().forEach { video ->
                        if (video.localFilePath.isNotEmpty()) {
                            registeredPaths.add(File(video.localFilePath).absolutePath)
                        }
                    }
                } catch (_: Exception) { }

                try {
                    downloadRepository.getAllDownloadsOnce().forEach { download ->
                        if (download.filePath.isNotEmpty()) {
                            registeredPaths.add(File(download.filePath).absolutePath)
                        }
                    }
                } catch (_: Exception) { }

                val orphans = mediaFiles.filter { file ->
                    file.absolutePath !in registeredPaths
                }.map { file ->
                    OrphanFile(
                        name = file.name,
                        absolutePath = file.absolutePath,
                        sizeBytes = file.length(),
                        isAudio = file.parentFile?.name == "audio"
                    )
                }

                backupManager.updateOrphanFiles(orphans)
                showResultNotification(
                    "Broken file scan complete",
                    if (orphans.isEmpty()) "No unlinked files found." else "Found ${orphans.size} unlinked file(s)."
                )
            } catch (_: CancellationException) {
                backupManager.forceResetActiveStates()
            } catch (e: Exception) {
                android.util.Log.e("BackupService", "Failed to scan orphan files", e)
                showResultNotification("Broken file scan failed", e.message ?: "Unknown error")
            } finally {
                backupManager.setScanningOrphans(false)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun launchDeleteAllOrphans() {
        if (activeJob?.isActive == true) return
        activeJob = serviceScope.launch {
            val targets = backupManager.orphanFiles.value
            val total = targets.size
            if (total == 0) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }
            var deletedCount = 0
            try {
                for (orphan in targets) {
                    coroutineContext.ensureActive()
                    val fraction = deletedCount.toFloat() / total
                    maybeUpdateProgressNotification(
                        BackupProgress(
                            operation = "Deleting",
                            stage = "Deleting ${orphan.name}",
                            bytesProcessed = deletedCount.toLong(),
                            totalBytes = total.toLong(),
                            progress = fraction
                        )
                    )
                    val file = File(orphan.absolutePath)
                    if (!file.exists() || file.delete()) {
                        deletedCount++
                        backupManager.removeOrphanFile(orphan)
                    }
                }
                backupManager.notifyBackupPreviewChanged()
                showResultNotification("Broken files deleted", "Removed $deletedCount unlinked file(s).")
            } catch (_: CancellationException) {
                if (deletedCount > 0) {
                    showResultNotification("Deletion canceled", "Removed $deletedCount of $total file(s).")
                }
            } catch (e: Exception) {
                android.util.Log.e("BackupService", "Failed to delete all orphan files", e)
                showResultNotification("Failed to delete broken files", e.message ?: "Unknown error")
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun queryUriSize(uri: Uri): Long {
        return try {
            contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else 0L
                } else 0L
            } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun ensureChannel() {
        val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
            .setName("Backup & Restore")
            .setDescription("Background progress for backup, restore, migration, and library repair")
            .build()
        NotificationManagerCompat.from(this).createNotificationChannel(channel)
    }

    private fun maybeUpdateProgressNotification(progress: BackupProgress, force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (force || now - lastNotificationUpdateMs >= MIN_NOTIFICATION_UPDATE_INTERVAL_MS || progress.progress >= 1.0f) {
            lastNotificationUpdateMs = now
            try {
                NotificationManagerCompat.from(this)
                    .notify(NOTIFICATION_ID, buildProgressNotification(progress))
            } catch (_: SecurityException) { }
        }
    }

    private fun buildProgressNotification(progress: BackupProgress): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BackupService::class.java).apply { action = ACTION_CANCEL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val percent = (progress.progress * 100).toInt().coerceIn(0, 100)
        val isCountBased = progress.operation == "Migrating" || progress.operation == "Deleting"
        val isIndeterminate = progress.totalBytes <= 0L && progress.progress <= 0f
        val dataText = when {
            isCountBased && progress.totalBytes > 0L -> "${progress.bytesProcessed} / ${progress.totalBytes} files ($percent%)"
            progress.totalBytes > 0L -> "${formatBytes(progress.bytesProcessed)} / ${formatBytes(progress.totalBytes)} ($percent%)"
            progress.progress > 0f -> "$percent%"
            else -> null
        }

        val title = when (progress.operation) {
            "Restoring" -> "Restoring Silo Backup"
            "Exporting" -> "Exporting Silo Backup"
            "Inspecting" -> "Inspecting Silo Backup"
            "Migrating" -> "Moving Downloaded Files"
            "Checking" -> "Checking Library Health"
            "Repairing" -> "Repairing Library"
            "Scanning" -> "Scanning Broken Files"
            "Deleting" -> "Deleting Broken Files"
            else -> "Silo Maintenance"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(progress.stage)
            .apply { if (dataText != null) setSubText(dataText) }
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent, isIndeterminate)
            .setContentIntent(contentIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelIntent)
            .build()
    }

    private fun showResultNotification(title: String, message: String) {
        val contentIntent = PendingIntent.getActivity(
            this,
            2,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID_RESULT, notification)
        } catch (_: SecurityException) { }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
