package com.example.silo.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class BackupManagerTest {

    private lateinit var manager: BackupManager

    @Before
    fun setUp() {
        manager = BackupManager()
    }

    @Test
    fun migrationState_updatesAndResetRespectsInProgress() {
        assertEquals(MigrationState.Idle, manager.migrationState.value)

        val inProgress = MigrationState.InProgress("video.mp4", 1, 4, 0.25f)
        manager.updateMigrationState(inProgress)
        assertEquals(inProgress, manager.migrationState.value)

        // resetMigrationState must not clear an active migration
        manager.resetMigrationState()
        assertEquals(inProgress, manager.migrationState.value)

        manager.updateMigrationState(MigrationState.Success(4))
        assertEquals(MigrationState.Success(4), manager.migrationState.value)

        manager.resetMigrationState()
        assertEquals(MigrationState.Idle, manager.migrationState.value)
    }

    @Test
    fun repairUiState_selectionAndSingleOrphanRemovalUpdateReviewState() {
        val orphan1 = File("/tmp/nonexistent_orphan_1.mp4")
        val orphan2 = File("/tmp/nonexistent_orphan_2.mp4")
        val diagnosis = RepairDiagnosis(
            filesFound = 2,
            orphanFiles = listOf(orphan1, orphan2),
            orphanBytes = 100L
        )
        val initialSelection = RepairSelection(fixMovedPaths = true, removeOrphanFiles = false)

        manager.updateRepairUiState(LibraryRepairUiState.Review(diagnosis, initialSelection))

        val updatedSelection = initialSelection.copy(removeOrphanFiles = true)
        manager.updateRepairSelection(updatedSelection)
        val afterSelection = manager.repairUiState.value as LibraryRepairUiState.Review
        assertTrue(afterSelection.selection.removeOrphanFiles)

        manager.removeSingleRepairOrphan(orphan1.absolutePath)
        val afterRemoval = manager.repairUiState.value as LibraryRepairUiState.Review
        assertEquals(listOf(orphan2), afterRemoval.diagnosis.orphanFiles)
        assertEquals(0L, afterRemoval.diagnosis.orphanBytes)
    }

    @Test
    fun repairUiState_resetRespectsCheckingAndApplying() {
        manager.updateRepairUiState(LibraryRepairUiState.Checking(0.5f))
        manager.resetRepairFlow()
        assertTrue(manager.repairUiState.value is LibraryRepairUiState.Checking)

        manager.updateRepairUiState(LibraryRepairUiState.Applying(0.3f))
        manager.resetRepairFlow()
        assertTrue(manager.repairUiState.value is LibraryRepairUiState.Applying)

        manager.updateRepairUiState(LibraryRepairUiState.Done(RepairResult(pathsFixed = 2)))
        manager.resetRepairFlow()
        assertEquals(LibraryRepairUiState.Idle, manager.repairUiState.value)
    }

    @Test
    fun importInspection_resetRespectsInspecting() {
        manager.updateImportInspection(ImportInspectionState.Inspecting)
        manager.resetImportInspection()
        assertEquals(ImportInspectionState.Inspecting, manager.importInspection.value)

        manager.updateImportInspection(ImportInspectionState.Error("Inspection failed"))
        manager.resetImportInspection()
        assertEquals(ImportInspectionState.Idle, manager.importInspection.value)
    }

    @Test
    fun orphanFiles_updateAndRemove() {
        val o1 = OrphanFile("a.mp4", "/data/video/a.mp4", 1024L, isAudio = false)
        val o2 = OrphanFile("b.m4a", "/data/audio/b.m4a", 512L, isAudio = true)

        manager.setScanningOrphans(true)
        assertTrue(manager.isScanningOrphans.value)

        manager.updateOrphanFiles(listOf(o1, o2))
        manager.setScanningOrphans(false)
        assertFalse(manager.isScanningOrphans.value)
        assertEquals(listOf(o1, o2), manager.orphanFiles.value)

        manager.removeOrphanFile(o1)
        assertEquals(listOf(o2), manager.orphanFiles.value)
    }

    @Test
    fun forceResetActiveStates_resetsAllInProgressStatesOnly() {
        manager.updateProgress(BackupProgress("Exporting", "Writing", 10L, 100L, 0.1f))
        manager.updateExportImportState(ExportImportState.InProgress("Repairing", 0.2f))
        manager.updateImportInspection(ImportInspectionState.Inspecting)
        manager.updateMigrationState(MigrationState.InProgress("clip.mp4", 1, 2, 0.5f))
        manager.updateRepairUiState(LibraryRepairUiState.Checking(0.4f))
        manager.setScanningOrphans(true)

        manager.forceResetActiveStates()

        assertEquals(BackupJobState.Idle, manager.state.value)
        assertEquals(ExportImportState.Idle, manager.exportImportState.value)
        assertEquals(ImportInspectionState.Idle, manager.importInspection.value)
        assertEquals(MigrationState.Idle, manager.migrationState.value)
        assertEquals(LibraryRepairUiState.Idle, manager.repairUiState.value)
        assertFalse(manager.isScanningOrphans.value)

        // Completed/review states must not be cleared by forceResetActiveStates
        val review = LibraryRepairUiState.Review(RepairDiagnosis(), RepairSelection())
        manager.updateRepairUiState(review)
        manager.markSuccess("Done", isExport = true)
        manager.forceResetActiveStates()
        assertEquals(review, manager.repairUiState.value)
        assertTrue(manager.state.value is BackupJobState.Success)
    }

    @Test
    fun versionCounters_incrementOnNotify() {
        assertEquals(0, manager.localBackupsVersion.value)
        assertEquals(0, manager.backupPreviewVersion.value)

        manager.notifyLocalBackupsChanged()
        manager.notifyBackupPreviewChanged()

        assertEquals(1, manager.localBackupsVersion.value)
        assertEquals(1, manager.backupPreviewVersion.value)
    }
}
