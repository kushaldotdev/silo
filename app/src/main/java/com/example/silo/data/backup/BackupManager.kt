package com.example.silo.data.backup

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

@Singleton
class BackupManager @Inject constructor() {
    private val _state = MutableStateFlow<BackupJobState>(BackupJobState.Idle)
    val state: StateFlow<BackupJobState> = _state.asStateFlow()

    private val _localBackupsVersion = MutableStateFlow(0)
    val localBackupsVersion: StateFlow<Int> = _localBackupsVersion.asStateFlow()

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

    fun notifyLocalBackupsChanged() {
        _localBackupsVersion.value += 1
    }
}
