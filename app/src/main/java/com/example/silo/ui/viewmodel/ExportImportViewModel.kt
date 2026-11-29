package com.example.silo.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.silo.data.backup.BackupJobState
import com.example.silo.data.backup.BackupManager
import com.example.silo.data.backup.BackupPreviewInfo
import com.example.silo.data.backup.BackupRepository
import com.example.silo.data.backup.ExistingLibrarySummary
import com.example.silo.data.backup.ExportOptions
import com.example.silo.data.backup.ImportPreviewInfo
import com.example.silo.data.backup.LibraryRepair
import com.example.silo.data.backup.MissingDownloadAction
import com.example.silo.data.backup.RepairDiagnosis
import com.example.silo.data.backup.RepairResult
import com.example.silo.data.backup.RepairSelection
import com.example.silo.data.backup.RestoreRepository
import com.example.silo.service.BackupService
import com.example.silo.data.preferences.DevicePreferences
import com.example.silo.data.sync.SyncManager
import com.example.silo.data.sync.SyncRepository
import com.example.silo.data.sync.SyncState
import com.example.silo.data.preferences.DownloadPreferences
import com.example.silo.data.preferences.UpdatePreferences
import com.example.silo.updates.UpdateManager
import com.example.silo.updates.UpdateState
import com.example.silo.worker.WorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.io.OutputStream
import javax.inject.Inject
import androidx.work.WorkInfo
import androidx.work.WorkManager
import android.content.Intent
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.room.withTransaction
import com.example.silo.data.local.AppDatabase
import com.example.silo.data.local.entity.DownloadStatus
import com.example.silo.data.repository.DownloadRepository
import com.example.silo.data.repository.VideoRepository
import kotlinx.serialization.Serializable

sealed class ExportImportState {
    data object Idle : ExportImportState()
    data class InProgress(val operation: String, val progress: Float = 0f) : ExportImportState()
    data class Success(val message: String, val details: List<String> = emptyList()) : ExportImportState()
    data class Error(val message: String) : ExportImportState()
}

sealed class ImportInspectionState {
    data object Idle : ImportInspectionState()
    data class NeedsConfirmation(val uri: Uri, val preview: ImportPreviewInfo) : ImportInspectionState()
}

sealed class MigrationState {
    data object Idle : MigrationState()
    data class InProgress(val currentFile: String, val movedCount: Int, val totalCount: Int, val progress: Float) : MigrationState()
    data class Success(val movedCount: Int) : MigrationState()
    data class Error(val message: String) : MigrationState()
}

sealed class LibraryRepairUiState {
    data object Idle : LibraryRepairUiState()
    data class Checking(val progress: Float) : LibraryRepairUiState()
    data class Review(val diagnosis: RepairDiagnosis, val selection: RepairSelection) : LibraryRepairUiState()
    data class Applying(val progress: Float) : LibraryRepairUiState()
    data class Done(val result: RepairResult) : LibraryRepairUiState()
    data class Error(val message: String) : LibraryRepairUiState()
}

@Serializable
data class LocalBackupInfo(
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val absolutePath: String
)

data class OrphanFile(
    val name: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val isAudio: Boolean
)

@HiltViewModel
class ExportImportViewModel @Inject constructor(
    private val backupRepository: BackupRepository,
    private val restoreRepository: RestoreRepository,
    private val backupManager: BackupManager,
    private val libraryRepair: LibraryRepair,
    private val devicePreferences: DevicePreferences,
    private val downloadPreferences: DownloadPreferences,
    private val syncRepository: SyncRepository,
    private val syncManager: SyncManager,
    private val updateManager: UpdateManager,
    private val updatePreferences: UpdatePreferences,
    private val downloadRepository: DownloadRepository,
    private val videoRepository: VideoRepository,
    private val database: AppDatabase,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val _state = MutableStateFlow<ExportImportState>(ExportImportState.Idle)
    val state: StateFlow<ExportImportState> = _state

    val backupJobState: StateFlow<BackupJobState> = backupManager.state

    private val _exportOptions = MutableStateFlow(ExportOptions())
    val exportOptions: StateFlow<ExportOptions> = _exportOptions

    private val _backupPreview = MutableStateFlow<BackupPreviewInfo?>(null)
    val backupPreview: StateFlow<BackupPreviewInfo?> = _backupPreview

    private val _existingLibrary = MutableStateFlow(ExistingLibrarySummary())
    val existingLibrary: StateFlow<ExistingLibrarySummary> = _existingLibrary

    private val _importInspection = MutableStateFlow<ImportInspectionState>(ImportInspectionState.Idle)
    val importInspection: StateFlow<ImportInspectionState> = _importInspection

    private val _repairUiState = MutableStateFlow<LibraryRepairUiState>(LibraryRepairUiState.Idle)
    val repairUiState: StateFlow<LibraryRepairUiState> = _repairUiState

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

    private val _orphanFiles = MutableStateFlow<List<OrphanFile>>(emptyList())
    val orphanFiles: StateFlow<List<OrphanFile>> = _orphanFiles

    private val _isScanningOrphans = MutableStateFlow(false)
    val isScanningOrphans: StateFlow<Boolean> = _isScanningOrphans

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

    private val _migrationState = MutableStateFlow<MigrationState>(MigrationState.Idle)
    val migrationState: StateFlow<MigrationState> = _migrationState

    var isMigrationCanceled = false
        private set

    fun cancelMigration() {
        isMigrationCanceled = true
    }

    fun resetMigrationState() {
        _migrationState.value = MigrationState.Idle
        isMigrationCanceled = false
    }

    fun startDownloadFolderMigration(newPath: String) {
        isMigrationCanceled = false
        _migrationState.value = MigrationState.InProgress("Preparing", 0, 0, 0f)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val oldPath = downloadFolder.value
                if (oldPath == newPath) {
                    _migrationState.value = MigrationState.Success(0)
                    return@launch
                }

                val activeDownload = downloadRepository.getAllDownloadsOnce().firstOrNull {
                    it.status == DownloadStatus.QUEUED ||
                        it.status == DownloadStatus.DOWNLOADING ||
                        it.status == DownloadStatus.PAUSED
                }
                if (activeDownload != null) {
                    _migrationState.value = MigrationState.Error(
                        "Pause, cancel, or finish all downloads before changing the download folder."
                    )
                    return@launch
                }

                // Query all completed downloads
                val allDownloads = downloadRepository.getAllDownloadsOnce()
                val downloadsToMove = allDownloads.filter { download ->
                    download.status == DownloadStatus.COMPLETED &&
                    download.filePath.isNotEmpty() &&
                    download.filePath.startsWith(oldPath) &&
                    java.io.File(download.filePath).exists()
                }

                val total = downloadsToMove.size
                if (total == 0) {
                    downloadPreferences.setDownloadFolder(newPath)
                    _migrationState.value = MigrationState.Success(0)
                    return@launch
                }

                var movedCount = 0
                for (download in downloadsToMove) {
                    if (isMigrationCanceled) {
                        break
                    }

                    _migrationState.value = MigrationState.InProgress(
                        currentFile = download.title,
                        movedCount = movedCount,
                        totalCount = total,
                        progress = movedCount.toFloat() / total
                    )

                    val oldFile = java.io.File(download.filePath)
                    val subfolder = if (download.format == "audio" || download.format == "audio_extracted" || oldFile.parentFile?.name == "audio") "audio" else "video"
                    val newDir = java.io.File(newPath, subfolder)
                    newDir.mkdirs()
                    
                    val newFile = java.io.File(newDir, oldFile.name)

                    try {
                        // Copy file safely
                        oldFile.copyTo(newFile, overwrite = true)
                        
                        // Verify file size matches
                        if (newFile.exists() && newFile.length() == oldFile.length()) {
                            // Update DB inside transaction
                            database.withTransaction {
                                // 1. Update DownloadEntity
                                downloadRepository.update(
                                    download.copy(filePath = newFile.absolutePath, outputRoot = newPath)
                                )
                                
                                // 2. Update VideoEntity if localFilePath matches
                                val video = videoRepository.getVideoById(download.videoId)
                                if (video != null && video.localFilePath == oldFile.absolutePath) {
                                    videoRepository.updateVideo(video.copy(localFilePath = newFile.absolutePath))
                                }
                            }
                            // Delete old file only after DB update succeeds
                            oldFile.delete()
                            movedCount++
                        } else {
                            throw Exception("Copy verification failed: file size mismatch")
                        }
                    } catch (e: Exception) {
                        throw Exception("Failed to move '${download.title}': ${e.message}")
                    }
                }

                if (isMigrationCanceled) {
                    _migrationState.value = MigrationState.Success(movedCount)
                } else {
                    downloadPreferences.setDownloadFolder(newPath)
                    _migrationState.value = MigrationState.Success(total)
                }
            } catch (e: Exception) {
                _migrationState.value = MigrationState.Error(e.message ?: "Migration failed")
            }
        }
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
        _importInspection.value = ImportInspectionState.Idle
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
        _state.value = ExportImportState.InProgress("Checking backup file", 0f)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val totalBytes = try {
                    appContext.contentResolver.query(
                        uri,
                        arrayOf(android.provider.OpenableColumns.SIZE),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                            if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else 0L
                        } else 0L
                    } ?: 0L
                } catch (_: Exception) {
                    0L
                }

                val preview = appContext.contentResolver.openInputStream(uri)?.use { inputStream ->
                    restoreRepository.inspectZip(inputStream, totalBytes)
                } ?: throw Exception("Could not open backup file")

                _state.value = ExportImportState.Idle
                if (preview.hasMedia || preview.existingLibrary.hasAnyData) {
                    _importInspection.value = ImportInspectionState.NeedsConfirmation(uri, preview)
                } else {
                    restoreFromFile(uri, restoreMedia = false)
                }
            } catch (e: Exception) {
                _state.value = ExportImportState.Error("Inspection failed: ${e.message}")
            }
        }
    }

    fun restoreFromFile(uri: Uri, restoreMedia: Boolean) {
        BackupService.startRestoreSaf(appContext, uri, restoreMedia)
    }

    fun checkLibraryHealth() {
        _repairUiState.value = LibraryRepairUiState.Checking(0f)
        viewModelScope.launch {
            try {
                val diagnosis = libraryRepair.diagnose { progress ->
                    _repairUiState.value = LibraryRepairUiState.Checking(progress)
                }
                _repairUiState.value = LibraryRepairUiState.Review(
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
            } catch (e: Exception) {
                _repairUiState.value = LibraryRepairUiState.Error("Check failed: ${e.message}")
            }
        }
    }

    fun updateRepairSelection(selection: RepairSelection) {
        val current = _repairUiState.value as? LibraryRepairUiState.Review ?: return
        _repairUiState.value = current.copy(selection = selection)
    }

    fun deleteSingleRepairOrphan(filePath: String) {
        val current = _repairUiState.value as? LibraryRepairUiState.Review ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = File(filePath)
                if (file.exists()) {
                    file.delete()
                }
                val remaining = current.diagnosis.orphanFiles.filter { it.absolutePath != filePath }
                val updatedDiagnosis = current.diagnosis.copy(
                    orphanFiles = remaining,
                    orphanBytes = remaining.sumOf { it.length() }
                )
                _repairUiState.value = current.copy(diagnosis = updatedDiagnosis)
            } catch (_: Exception) { }
        }
    }

    fun applySelectedRepairs() {
        val current = _repairUiState.value as? LibraryRepairUiState.Review ?: return
        _repairUiState.value = LibraryRepairUiState.Applying(0f)
        viewModelScope.launch {
            try {
                val result = libraryRepair.applyRepair(current.diagnosis, current.selection) { progress ->
                    _repairUiState.value = LibraryRepairUiState.Applying(progress)
                }
                if (result.redownloadsQueued > 0) {
                    val intent = Intent(appContext, com.example.silo.service.DownloadService::class.java)
                    appContext.startForegroundService(intent)
                }
                _repairUiState.value = LibraryRepairUiState.Done(result)
                refreshBackupPreview()
            } catch (e: Exception) {
                _repairUiState.value = LibraryRepairUiState.Error("Repair failed: ${e.message}")
            }
        }
    }

    fun resetRepairFlow() {
        _repairUiState.value = LibraryRepairUiState.Idle
    }

    fun repairLibrary() {
        _state.value = ExportImportState.InProgress("Repairing", 0f)
        viewModelScope.launch {
            try {
                val result = libraryRepair.repair { progress ->
                    _state.value = ExportImportState.InProgress("Repairing", progress)
                }
                _state.value = ExportImportState.Success(
                    "Repair: ${result.filesFound} files, ${result.pathsFixed} paths fixed, ${result.orphansRemoved} orphans removed",
                    details = result.details
                )
            } catch (e: Exception) {
                _state.value = ExportImportState.Error("Repair failed: ${e.message}")
            }
        }
    }

    fun scanOrphanFiles() {
        _isScanningOrphans.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val customFolder = downloadPreferences.downloadFolder.first()
                val dirs = mutableListOf<File>()
                if (customFolder.isNotEmpty()) {
                    dirs.add(File(File(customFolder), "video"))
                    dirs.add(File(File(customFolder), "audio"))
                } else {
                    dirs.add(File(appContext.filesDir, "Silo/video"))
                    dirs.add(File(appContext.filesDir, "Silo/audio"))
                }
                
                val mediaFiles = mutableListOf<File>()
                dirs.distinct().forEach { dir ->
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
                } catch (_: Exception) {}
                
                try {
                    downloadRepository.getAllDownloadsOnce().forEach { download ->
                        if (download.filePath.isNotEmpty()) {
                            registeredPaths.add(File(download.filePath).absolutePath)
                        }
                    }
                } catch (_: Exception) {}
                
                val orphans = mediaFiles.filter { file ->
                    file.absolutePath !in registeredPaths
                }.map { file ->
                    val isAudio = file.parentFile?.name == "audio"
                    OrphanFile(
                        name = file.name,
                        absolutePath = file.absolutePath,
                        sizeBytes = file.length(),
                        isAudio = isAudio
                    )
                }
                
                _orphanFiles.value = orphans
            } catch (e: Exception) {
                android.util.Log.e("ExportImportViewModel", "Failed to scan orphan files", e)
            } finally {
                _isScanningOrphans.value = false
            }
        }
    }

    fun deleteOrphanFile(orphan: OrphanFile) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = File(orphan.absolutePath)
                if (file.exists()) {
                    file.delete()
                }
                _orphanFiles.value = _orphanFiles.value.filter { it.absolutePath != orphan.absolutePath }
            } catch (e: Exception) {
                android.util.Log.e("ExportImportViewModel", "Failed to delete orphan file", e)
            }
        }
    }

    fun deleteAllOrphans() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _orphanFiles.value.forEach { orphan ->
                    val file = File(orphan.absolutePath)
                    if (file.exists()) {
                        file.delete()
                    }
                }
                _orphanFiles.value = emptyList()
            } catch (e: Exception) {
                android.util.Log.e("ExportImportViewModel", "Failed to delete all orphan files", e)
            }
        }
    }

    fun formatOrphanSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
        return String.format(java.util.Locale.US, "%.1f %s", bytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
    }

    fun resetState() {
        _state.value = ExportImportState.Idle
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
        _state.value = ExportImportState.InProgress("Queueing downloads", 0f)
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
                    _state.value = ExportImportState.Success("Queued $queuedCount missing files for re-download")
                } else {
                    _state.value = ExportImportState.Success("No missing files found to download")
                }
            } catch (e: Exception) {
                _state.value = ExportImportState.Error("Failed to queue re-downloads: ${e.message}")
            }
        }
    }
}
