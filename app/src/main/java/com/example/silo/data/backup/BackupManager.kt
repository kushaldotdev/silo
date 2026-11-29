package com.example.silo.data.backup

import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed class BackupJobState {
    data object Idle : BackupJobState()
    data class InProgress(val progress: BackupProgress) : BackupJobState()
    data class Success(val message: String, val isExport: Boolean) : BackupJobState()
    data class Error(val message: String, val isExport: Boolean) : BackupJobState()
}

sealed class ExportImportState {
    data object Idle : ExportImportState()
    data class InProgress(val operation: String, val progress: Float = 0f) : ExportImportState()
    data class Success(val message: String, val details: List<String> = emptyList()) : ExportImportState()
    data class Error(val message: String) : ExportImportState()
}

sealed class ImportInspectionState {
    data object Idle : ImportInspectionState()
    data object Inspecting : ImportInspectionState()
    data class NeedsConfirmation(val uri: Uri, val preview: ImportPreviewInfo) : ImportInspectionState()
    data class Error(val message: String) : ImportInspectionState()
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

data class OrphanFile(
    val name: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val isAudio: Boolean
)

@Singleton
class BackupManager @Inject constructor() {
    private val _state = MutableStateFlow<BackupJobState>(BackupJobState.Idle)
    val state: StateFlow<BackupJobState> = _state.asStateFlow()

    private val _exportImportState = MutableStateFlow<ExportImportState>(ExportImportState.Idle)
    val exportImportState: StateFlow<ExportImportState> = _exportImportState.asStateFlow()

    private val _importInspection = MutableStateFlow<ImportInspectionState>(ImportInspectionState.Idle)
    val importInspection: StateFlow<ImportInspectionState> = _importInspection.asStateFlow()

    private val _migrationState = MutableStateFlow<MigrationState>(MigrationState.Idle)
    val migrationState: StateFlow<MigrationState> = _migrationState.asStateFlow()

    private val _repairUiState = MutableStateFlow<LibraryRepairUiState>(LibraryRepairUiState.Idle)
    val repairUiState: StateFlow<LibraryRepairUiState> = _repairUiState.asStateFlow()

    private val _orphanFiles = MutableStateFlow<List<OrphanFile>>(emptyList())
    val orphanFiles: StateFlow<List<OrphanFile>> = _orphanFiles.asStateFlow()

    private val _isScanningOrphans = MutableStateFlow(false)
    val isScanningOrphans: StateFlow<Boolean> = _isScanningOrphans.asStateFlow()

    private val _localBackupsVersion = MutableStateFlow(0)
    val localBackupsVersion: StateFlow<Int> = _localBackupsVersion.asStateFlow()

    private val _backupPreviewVersion = MutableStateFlow(0)
    val backupPreviewVersion: StateFlow<Int> = _backupPreviewVersion.asStateFlow()

    fun updateProgress(progress: BackupProgress) {
        _state.value = BackupJobState.InProgress(progress)
    }

    fun markSuccess(message: String, isExport: Boolean) {
        _state.value = BackupJobState.Success(message, isExport)
    }

    fun markError(message: String, isExport: Boolean) {
        _state.value = BackupJobState.Error(message, isExport)
    }

    fun reset() {
        if (_state.value !is BackupJobState.InProgress) {
            _state.value = BackupJobState.Idle
        }
    }

    fun forceReset() {
        _state.value = BackupJobState.Idle
    }

    fun updateExportImportState(state: ExportImportState) {
        _exportImportState.value = state
    }

    fun resetExportImportState() {
        if (_exportImportState.value !is ExportImportState.InProgress) {
            _exportImportState.value = ExportImportState.Idle
        }
    }

    fun updateImportInspection(state: ImportInspectionState) {
        _importInspection.value = state
    }

    fun resetImportInspection() {
        if (_importInspection.value !is ImportInspectionState.Inspecting) {
            _importInspection.value = ImportInspectionState.Idle
        }
    }

    fun updateMigrationState(state: MigrationState) {
        _migrationState.value = state
    }

    fun resetMigrationState() {
        if (_migrationState.value !is MigrationState.InProgress) {
            _migrationState.value = MigrationState.Idle
        }
    }

    fun updateRepairUiState(state: LibraryRepairUiState) {
        _repairUiState.value = state
    }

    fun updateRepairSelection(selection: RepairSelection) {
        val current = _repairUiState.value as? LibraryRepairUiState.Review ?: return
        _repairUiState.value = current.copy(selection = selection)
    }

    fun removeSingleRepairOrphan(filePath: String) {
        val current = _repairUiState.value as? LibraryRepairUiState.Review ?: return
        val remaining = current.diagnosis.orphanFiles.filter { it.absolutePath != filePath }
        val updatedDiagnosis = current.diagnosis.copy(
            orphanFiles = remaining,
            orphanBytes = remaining.sumOf { it.length() }
        )
        _repairUiState.value = current.copy(diagnosis = updatedDiagnosis)
    }

    fun resetRepairFlow() {
        val current = _repairUiState.value
        if (current !is LibraryRepairUiState.Checking && current !is LibraryRepairUiState.Applying) {
            _repairUiState.value = LibraryRepairUiState.Idle
        }
    }

    fun updateOrphanFiles(files: List<OrphanFile>) {
        _orphanFiles.value = files
    }

    fun removeOrphanFile(orphan: OrphanFile) {
        _orphanFiles.value = _orphanFiles.value.filter { it.absolutePath != orphan.absolutePath }
    }

    fun setScanningOrphans(scanning: Boolean) {
        _isScanningOrphans.value = scanning
    }

    fun forceResetActiveStates() {
        if (_state.value is BackupJobState.InProgress) {
            _state.value = BackupJobState.Idle
        }
        if (_exportImportState.value is ExportImportState.InProgress) {
            _exportImportState.value = ExportImportState.Idle
        }
        if (_importInspection.value is ImportInspectionState.Inspecting) {
            _importInspection.value = ImportInspectionState.Idle
        }
        if (_migrationState.value is MigrationState.InProgress) {
            _migrationState.value = MigrationState.Idle
        }
        val repair = _repairUiState.value
        if (repair is LibraryRepairUiState.Checking || repair is LibraryRepairUiState.Applying) {
            _repairUiState.value = LibraryRepairUiState.Idle
        }
        _isScanningOrphans.value = false
    }

    fun notifyLocalBackupsChanged() {
        _localBackupsVersion.value += 1
    }

    fun notifyBackupPreviewChanged() {
        _backupPreviewVersion.value += 1
    }
}
