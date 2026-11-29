package com.example.silo.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.silo.data.backup.BackupJobState
import com.example.silo.data.backup.BackupManager
import com.example.silo.data.backup.BackupPreviewInfo
import com.example.silo.data.backup.BackupRepository
import com.example.silo.data.backup.ExistingLibrarySummary
import com.example.silo.data.backup.ExportImportState
import com.example.silo.data.backup.ExportOptions
import com.example.silo.data.backup.ImportInspectionState
import com.example.silo.data.backup.LibraryRepairUiState
import com.example.silo.data.backup.MigrationState
import com.example.silo.data.backup.OrphanFile
import com.example.silo.data.backup.RepairSelection
import com.example.silo.data.backup.RestoreRepository
import com.example.silo.data.local.entity.DownloadStatus
import com.example.silo.data.preferences.DevicePreferences
import com.example.silo.data.preferences.DownloadPreferences
import com.example.silo.data.preferences.UpdatePreferences
import com.example.silo.data.repository.DownloadRepository
import com.example.silo.data.repository.VideoRepository
import com.example.silo.data.sync.SyncManager
import com.example.silo.data.sync.SyncRepository
import com.example.silo.data.sync.SyncState
import com.example.silo.service.BackupService
import com.example.silo.updates.UpdateManager
import com.example.silo.updates.UpdateState
import com.example.silo.worker.WorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.io.File
import javax.inject.Inject

@Serializable
data class LocalBackupInfo(
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val absolutePath: String
)

@HiltViewModel
class ExportImportViewModel @Inject constructor(
    private val backupRepository: BackupRepository,
    private val restoreRepository: RestoreRepository,
    private val backupManager: BackupManager,
    private val devicePreferences: DevicePreferences,
    private val downloadPreferences: DownloadPreferences,
    private val syncRepository: SyncRepository,
    private val syncManager: SyncManager,
    private val updateManager: UpdateManager,
    private val updatePreferences: UpdatePreferences,
    private val downloadRepository: DownloadRepository,
    private val videoRepository: VideoRepository,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    val state: StateFlow<ExportImportState> = backupManager.exportImportState

    val backupJobState: StateFlow<BackupJobState> = backupManager.state

    private val _exportOptions = MutableStateFlow(ExportOptions())
    val exportOptions: StateFlow<ExportOptions> = _exportOptions

    private val _backupPreview = MutableStateFlow<BackupPreviewInfo?>(null)
    val backupPreview: StateFlow<BackupPreviewInfo?> = _backupPreview

    private val _existingLibrary = MutableStateFlow(ExistingLibrarySummary())
    val existingLibrary: StateFlow<ExistingLibrarySummary> = _existingLibrary

    val importInspection: StateFlow<ImportInspectionState> = backupManager.importInspection

    val repairUiState: StateFlow<LibraryRepairUiState> = backupManager.repairUiState

    val updateState: StateFlow<UpdateState> = updateManager.updateState

    val autoCheckIntervalHours = updatePreferences.autoCheckIntervalHours
        .stateIn(viewModelScope, SharingStarted.Eagerly, UpdatePreferences.DEFAULT_AUTO_CHECK_INTERVAL_HOURS)

    val hasPendingDownload: StateFlow<Boolean> = updatePreferences.downloadUrl
        .map { it.isNotBlank() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val syncState: StateFlow<SyncState> = syncManager.state
    val syncLog = syncManager.log
    val serverUrl = devicePreferences.serverUrl.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val apiKey = devicePreferences.apiKey.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val deviceId = devicePreferences.deviceId.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val lastSyncAt = devicePreferences.lastSyncAt.stateIn(viewModelScope, SharingStarted.Eagerly, 0L)
    val syncIntervalHours = devicePreferences.syncIntervalHours.stateIn(viewModelScope, SharingStarted.Eagerly, 6)

    val downloadFolder = downloadPreferences.downloadFolder.stateIn(viewModelScope, SharingStarted.Eagerly, "")

    private val _localBackups = MutableStateFlow<List<LocalBackupInfo>>(emptyList())
    val localBackups: StateFlow<List<LocalBackupInfo>> = _localBackups

    val orphanFiles: StateFlow<List<OrphanFile>> = backupManager.orphanFiles

    val isScanningOrphans: StateFlow<Boolean> = backupManager.isScanningOrphans

    val autoBackupIntervalHours = downloadPreferences.autoBackupIntervalHours.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val nextBackupTime: Flow<Long?> = combine(
        WorkManager.getInstance(appContext).getWorkInfosForUniqueWorkFlow("auto_backup"),
        localBackups,
        autoBackupIntervalHours,
        downloadPreferences.autoBackupScheduledAt
    ) { workInfos, backups, interval, scheduledAt ->
        if (interval <= 0) return@combine null

        val info = workInfos.firstOrNull()
        val wmNextTime = if (info != null && info.state != WorkInfo.State.CANCELLED) {
            info.nextScheduleTimeMillis
        } else {
            0L
        }

        if (wmNextTime > 0 && wmNextTime < Long.MAX_VALUE) {
            wmNextTime
        } else {
            val lastBackup = backups.firstOrNull()
            if (lastBackup != null) {
                lastBackup.lastModified + (interval.toLong() * 60 * 60 * 1000)
            } else if (scheduledAt > 0) {
                scheduledAt + (interval.toLong() * 60 * 60 * 1000)
            } else {
                System.currentTimeMillis() + (interval.toLong() * 60 * 60 * 1000)
            }
        }
    }.flowOn(Dispatchers.IO)

    val missingDownloadsCount: StateFlow<Int> = downloadRepository.getAllDownloads()
        .map { list ->
            list.count { download ->
                download.status == DownloadStatus.COMPLETED &&
                (download.filePath.isEmpty() || !File(download.filePath).exists())
            }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    init {
        viewModelScope.launch {
            downloadFolder.collect {
                loadLocalBackups()
            }
        }
        viewModelScope.launch {
            backupManager.localBackupsVersion.collect {
                loadLocalBackups()
            }
        }
        viewModelScope.launch {
            backupManager.backupPreviewVersion.collect {
                refreshBackupPreview()
            }
        }
        refreshBackupPreview()
    }

    fun refreshBackupPreview() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _backupPreview.value = backupRepository.getBackupPreviewInfo()
                _existingLibrary.value = restoreRepository.getExistingLibrarySummary()
            } catch (_: Exception) { }
        }
    }

    fun setExportIncludeMedia(include: Boolean) {
        _exportOptions.value = _exportOptions.value.copy(includeMedia = include)
    }

    fun setExportIncludeHistory(include: Boolean) {
        _exportOptions.value = _exportOptions.value.copy(includeHistory = include)
    }

    fun setExportIncludeFoldersAndPlaylists(include: Boolean) {
        _exportOptions.value = _exportOptions.value.copy(includeFoldersAndPlaylists = include)
    }

    fun setExportIncludeSubscriptions(include: Boolean) {
        _exportOptions.value = _exportOptions.value.copy(includeSubscriptions = include)
    }

    fun setExportIncludePreferencesAndLinks(include: Boolean) {
        _exportOptions.value = _exportOptions.value.copy(includePreferencesAndLinks = include)
    }

    val migrationState: StateFlow<MigrationState> = backupManager.migrationState

    fun cancelMigration() {
        BackupService.cancel(appContext)
    }

    fun resetMigrationState() {
        backupManager.resetMigrationState()
    }

    fun startDownloadFolderMigration(newPath: String) {
        BackupService.startDownloadFolderMigration(appContext, newPath)
    }

    fun setServerUrl(url: String) { viewModelScope.launch { devicePreferences.setServerUrl(url) } }
    fun setApiKey(key: String) { viewModelScope.launch { devicePreferences.setApiKey(key) } }
    fun setDownloadFolder(path: String) { viewModelScope.launch { downloadPreferences.setDownloadFolder(path) } }

    fun clearSyncLog() { syncManager.clearLog() }

    fun setSyncIntervalHours(hours: Int) {
        viewModelScope.launch {
            devicePreferences.setSyncIntervalHours(hours)
            WorkScheduler.updateSyncInterval(appContext, hours.toLong())
        }
    }

    fun registerDevice(serverUrl: String) {
        viewModelScope.launch {
            val result = syncRepository.register(serverUrl)
            result.onSuccess { response ->
                devicePreferences.setDeviceId(response.deviceId)
                devicePreferences.setApiKey(response.apiKey)
                val interval = devicePreferences.syncIntervalHours.first()
                WorkScheduler.scheduleSync(appContext, interval.toLong())
            }
        }
    }

    fun triggerSync() { viewModelScope.launch { syncManager.sync() } }
    fun resetSyncState() { syncManager.resetState() }

    fun resetImportInspection() {
        backupManager.resetImportInspection()
    }

    suspend fun getBackupSizes(): Pair<Long, Long> {
        return backupRepository.getBackupSizes()
    }

    fun formatSize(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(java.util.Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(java.util.Locale.US, "%.2f MB", mb)
            kb >= 1.0 -> String.format(java.util.Locale.US, "%.2f KB", kb)
            else -> "$bytes Bytes"
        }
    }

    fun exportToFile(uri: Uri) {
        BackupService.startExportSaf(appContext, uri, _exportOptions.value)
    }

    fun cancelBackupJob() {
        BackupService.cancel(appContext)
    }

    fun resetBackupJobState() {
        backupManager.reset()
        refreshBackupPreview()
    }

    fun inspectImportFile(uri: Uri) {
        BackupService.startInspectImport(appContext, uri)
    }

    fun restoreFromFile(uri: Uri, restoreMedia: Boolean) {
        BackupService.startRestoreSaf(appContext, uri, restoreMedia)
    }

    fun checkLibraryHealth() {
        BackupService.startRepairCheck(appContext)
    }

    fun updateRepairSelection(selection: RepairSelection) {
        backupManager.updateRepairSelection(selection)
    }

    fun deleteSingleRepairOrphan(filePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = File(filePath)
                if (file.exists()) {
                    file.delete()
                }
                backupManager.removeSingleRepairOrphan(filePath)
            } catch (_: Exception) { }
        }
    }

    fun applySelectedRepairs() {
        BackupService.startRepairApply(appContext)
    }

    fun resetRepairFlow() {
        backupManager.resetRepairFlow()
    }

    fun repairLibrary() {
        BackupService.startRepairLegacy(appContext)
    }

    fun scanOrphanFiles() {
        BackupService.startScanOrphans(appContext)
    }

    fun deleteOrphanFile(orphan: OrphanFile) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = File(orphan.absolutePath)
                if (file.exists()) {
                    file.delete()
                }
                backupManager.removeOrphanFile(orphan)
            } catch (e: Exception) {
                android.util.Log.e("ExportImportViewModel", "Failed to delete orphan file", e)
            }
        }
    }

    fun deleteAllOrphans() {
        BackupService.startDeleteAllOrphans(appContext)
    }

    fun formatOrphanSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
        return String.format(java.util.Locale.US, "%.1f %s", bytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
    }

    fun resetState() {
        backupManager.resetExportImportState()
    }

    fun checkForUpdates() = viewModelScope.launch {
        updateManager.checkForUpdates()
    }

    fun downloadAndInstallUpdate(downloadUrl: String) = viewModelScope.launch {
        updateManager.downloadAndInstallUpdate(downloadUrl)
    }

    fun installUpdate() = viewModelScope.launch {
        updateManager.installApk()
    }

    fun retryUpdateDownload() = viewModelScope.launch {
        updateManager.retryDownload()
    }

    fun cancelUpdateDownload() = viewModelScope.launch {
        updateManager.cancel()
    }

    fun resetUpdateState() = viewModelScope.launch {
        updateManager.reset()
    }

    fun setAutoCheckIntervalHours(hours: Int) {
        viewModelScope.launch {
            updatePreferences.setAutoCheckIntervalHours(hours)
            WorkScheduler.updateUpdateCheckInterval(appContext, hours.toLong())
        }
    }

    fun loadLocalBackups() {
        viewModelScope.launch(Dispatchers.IO) {
            val path = downloadFolder.value
            if (path.isEmpty()) {
                _localBackups.value = emptyList()
                return@launch
            }
            val backupDir = File(path, "backup")
            if (!backupDir.exists() || !backupDir.isDirectory) {
                _localBackups.value = emptyList()
                return@launch
            }
            val files = backupDir.listFiles { file ->
                file.isFile && file.name.startsWith("backup_") && file.name.endsWith(".zip")
            }
            if (files == null) {
                _localBackups.value = emptyList()
                return@launch
            }
            _localBackups.value = files.map { file ->
                LocalBackupInfo(
                    name = file.name,
                    sizeBytes = file.length(),
                    lastModified = file.lastModified(),
                    absolutePath = file.absolutePath
                )
            }.sortedByDescending { it.lastModified }
        }
    }

    fun setAutoBackupIntervalHours(hours: Int) {
        viewModelScope.launch {
            downloadPreferences.setAutoBackupIntervalHours(hours)
            WorkScheduler.updateAutoBackupInterval(appContext, hours.toLong())
        }
    }

    fun createLocalBackup() {
        BackupService.startExportLocal(appContext, _exportOptions.value)
    }

    fun restoreFromLocalBackup(backup: LocalBackupInfo, restoreMedia: Boolean) {
        BackupService.startRestoreLocal(appContext, backup.absolutePath, restoreMedia)
    }

    fun deleteLocalBackup(backup: LocalBackupInfo) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = File(backup.absolutePath)
                if (file.exists()) {
                    file.delete()
                }
                loadLocalBackups()
            } catch (_: Exception) {}
        }
    }

    fun redownloadMissingFiles() {
        backupManager.updateExportImportState(ExportImportState.InProgress("Queueing downloads", 0f))
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val allDownloads = downloadRepository.getAllDownloadsOnce()
                var queuedCount = 0
                for (download in allDownloads) {
                    val isCompleted = download.status == DownloadStatus.COMPLETED
                    val isFailedBackup = download.status == DownloadStatus.FAILED && download.errorMessage == "Media file not found in backup"
                    if ((isCompleted || isFailedBackup) && download.format != "audio_extracted") {
                        val file = if (download.filePath.isNotEmpty()) File(download.filePath) else null
                        if (file == null || !file.exists()) {
                            val reset = download.copy(
                                status = DownloadStatus.QUEUED,
                                filePath = "",
                                progress = 0f,
                                errorMessage = null,
                                retryCount = 0
                            )
                            downloadRepository.update(reset)

                            val video = videoRepository.getVideoById(download.videoId)
                            if (video != null) {
                                videoRepository.updateVideo(video.copy(localFilePath = ""))
                            }
                            queuedCount++
                        }
                    }
                }
                if (queuedCount > 0) {
                    val intent = Intent(appContext, com.example.silo.service.DownloadService::class.java)
                    appContext.startForegroundService(intent)
                    backupManager.updateExportImportState(ExportImportState.Success("Queued $queuedCount missing files for re-download"))
                } else {
                    backupManager.updateExportImportState(ExportImportState.Success("No missing files found to download"))
                }
            } catch (e: Exception) {
                backupManager.updateExportImportState(ExportImportState.Error("Failed to queue re-downloads: ${e.message}"))
            }
        }
    }
}
