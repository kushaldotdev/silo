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
import com.example.silo.MainActivity
import com.example.silo.R
import com.example.silo.data.backup.BackupManager
import com.example.silo.data.backup.BackupProgress
import com.example.silo.data.backup.BackupRepository
import com.example.silo.data.backup.ExportOptions
import com.example.silo.data.backup.RestoreRepository
import com.example.silo.data.preferences.DownloadPreferences
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
        const val ACTION_CANCEL = "com.example.silo.BACKUP_CANCEL"

        private const val EXTRA_URI = "extra_uri"
        private const val EXTRA_FILE_PATH = "extra_file_path"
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
                backupManager.forceReset()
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
                val totalZipBytes = queryUriSize(uri)
                val initial = BackupProgress("Restoring", "Opening backup archive...", 0L, totalZipBytes, 0f)
                backupManager.updateProgress(initial)

                contentResolver.openInputStream(uri)?.use { inputStream ->
                    restoreRepository.restoreFromZip(inputStream, restoreMedia, totalZipBytes) { progress ->
                        backupManager.updateProgress(progress)
                        maybeUpdateProgressNotification(progress)
                    }
                } ?: throw IllegalStateException("Could not open backup file")

                backupManager.markSuccess("Restore complete", isExport = false)
                showResultNotification("Restore complete", "Your Silo library has been restored.")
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
            .setDescription("Background progress for exporting and restoring Silo backups")
            .build()
        NotificationManagerCompat.from(this).createNotificationChannel(channel)
    }

    private fun maybeUpdateProgressNotification(progress: BackupProgress) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastNotificationUpdateMs >= MIN_NOTIFICATION_UPDATE_INTERVAL_MS || progress.progress >= 1.0f) {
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
        val dataText = if (progress.totalBytes > 0L) {
            "${formatBytes(progress.bytesProcessed)} / ${formatBytes(progress.totalBytes)} ($percent%)"
        } else {
            "$percent%"
        }

        val title = if (progress.operation == "Restoring") "Restoring Silo Backup" else "Exporting Silo Backup"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(progress.stage)
            .setSubText(dataText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent, progress.totalBytes <= 0L)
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
