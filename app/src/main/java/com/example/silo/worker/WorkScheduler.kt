package com.example.silo.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.UUID
import java.util.concurrent.TimeUnit

object WorkScheduler {
    const val BULK_DOWNLOAD_PREP_WORK_NAME = "bulk_download_prep"
    const val UPDATE_DOWNLOAD_WORK_NAME = "update_download"
    const val UPDATE_CHECK_WORK_NAME = "update_check"
    const val ONE_TIME_SYNC_WORK_NAME = "one_time_sync"
    const val LIBRARY_DELETE_WORK_NAME = "library_delete"
    const val SUBSCRIPTION_NORMALIZATION_WORK_NAME = "subscription_normalization"
    private const val LIBRARY_DELETE_VIDEO_CHUNK_SIZE = 200

    fun scheduleSubscriptionCheck(context: Context) {
        val request = PeriodicWorkRequestBuilder<SubscriptionWorker>(
            6, TimeUnit.HOURS
        ).setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "subscription_check",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun scheduleSync(
        context: Context,
        intervalHours: Long = 6,
        policy: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.KEEP
    ) {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(
            intervalHours, TimeUnit.HOURS
        ).setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "sync_check",
            policy,
            request
        )
    }

    fun updateSyncInterval(context: Context, intervalHours: Long) {
        scheduleSync(context, intervalHours, ExistingPeriodicWorkPolicy.REPLACE)
    }

    fun scheduleAutoBackup(
        context: Context,
        intervalHours: Long,
        policy: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.KEEP
    ) {
        if (intervalHours <= 0) {
            cancelAutoBackup(context)
            return
        }
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(
            intervalHours, TimeUnit.HOURS
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "auto_backup",
            policy,
            request
        )
    }

    fun cancelAutoBackup(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork("auto_backup")
    }

    fun updateAutoBackupInterval(context: Context, intervalHours: Long) {
        if (intervalHours <= 0) {
            cancelAutoBackup(context)
        } else {
            scheduleAutoBackup(context, intervalHours, ExistingPeriodicWorkPolicy.REPLACE)
        }
    }

    fun bulkPrepTag(jobId: Long): String = "bulk_prep_$jobId"

    fun enqueueBulkDownloadPreparation(context: Context, jobId: Long) {
        val request = OneTimeWorkRequestBuilder<BulkDownloadPreparationWorker>()
            .addTag(bulkPrepTag(jobId))
            .setInputData(
                Data.Builder()
                    .putLong(BulkDownloadPreparationWorker.INPUT_JOB_ID, jobId)
                    .build()
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            BULK_DOWNLOAD_PREP_WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
    }

    suspend fun cancelBulkDownloadPreparation(
        context: Context,
        jobId: Long,
        bulkDownloadDao: com.example.silo.data.local.dao.BulkDownloadDao
    ) {
        val workManager = WorkManager.getInstance(context)
        runCatching {
            workManager.cancelAllWorkByTag(bulkPrepTag(jobId)).result.get()
        }
        val remainingJobs = bulkDownloadDao.getPendingOrRunningJobsOnce()
            .filter { it.id != jobId }
        remainingJobs.forEach { remaining ->
            enqueueBulkDownloadPreparation(context, remaining.id)
        }
    }

    fun enqueueUpdateDownload(context: Context, downloadUrl: String) {
        val request = OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
            .setInputData(
                Data.Builder()
                    .putString(UpdateDownloadWorker.KEY_URL, downloadUrl)
                    .build()
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(
                androidx.work.BackoffPolicy.LINEAR,
                30, TimeUnit.SECONDS
            )
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            UPDATE_DOWNLOAD_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelUpdateDownload(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UPDATE_DOWNLOAD_WORK_NAME)
    }

    fun scheduleUpdateCheck(
        context: Context,
        intervalHours: Long,
        policy: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.KEEP
    ) {
        if (intervalHours <= 0) {
            cancelUpdateCheck(context)
            return
        }
        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(
            intervalHours, TimeUnit.HOURS
        ).setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UPDATE_CHECK_WORK_NAME,
            policy,
            request
        )
    }

    fun cancelUpdateCheck(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UPDATE_CHECK_WORK_NAME)
    }

    fun updateUpdateCheckInterval(context: Context, intervalHours: Long) {
        if (intervalHours <= 0) {
            cancelUpdateCheck(context)
        } else {
            scheduleUpdateCheck(context, intervalHours, ExistingPeriodicWorkPolicy.REPLACE)
        }
    }

    fun enqueueOneTimeSync(context: Context): UUID {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setInputData(
                Data.Builder()
                    .putBoolean(SyncWorker.INPUT_MANUAL_SYNC, true)
                    .build()
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            ONE_TIME_SYNC_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
        return request.id
    }

    fun enqueueLibraryFolderDeletion(
        context: Context,
        folderId: Long,
        folderName: String,
        deleteDownloads: Boolean
    ): UUID {
        val request = OneTimeWorkRequestBuilder<LibraryDeleteWorker>()
            .setInputData(
                Data.Builder()
                    .putString(LibraryDeleteWorker.KEY_MODE, LibraryDeleteWorker.MODE_FOLDER)
                    .putLong(LibraryDeleteWorker.KEY_FOLDER_ID, folderId)
                    .putString(LibraryDeleteWorker.KEY_FOLDER_NAME, folderName)
                    .putBoolean(LibraryDeleteWorker.KEY_DELETE_DOWNLOADS, deleteDownloads)
                    .build()
            )
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            LIBRARY_DELETE_WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
        return request.id
    }

    fun enqueueLibraryVideosDeletion(
        context: Context,
        videoIds: List<String>,
        deleteDownloads: Boolean
    ): List<UUID> {
        if (videoIds.isEmpty()) return emptyList()
        val workManager = WorkManager.getInstance(context)
        return videoIds.chunked(LIBRARY_DELETE_VIDEO_CHUNK_SIZE).map { chunk ->
            val request = OneTimeWorkRequestBuilder<LibraryDeleteWorker>()
                .setInputData(
                    Data.Builder()
                        .putString(LibraryDeleteWorker.KEY_MODE, LibraryDeleteWorker.MODE_VIDEOS)
                        .putStringArray(LibraryDeleteWorker.KEY_VIDEO_IDS, chunk.toTypedArray())
                        .putBoolean(LibraryDeleteWorker.KEY_DELETE_DOWNLOADS, deleteDownloads)
                        .build()
                )
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()

            workManager.enqueueUniqueWork(
                LIBRARY_DELETE_WORK_NAME,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
            )
            request.id
        }
    }

    fun enqueueSubscriptionNormalization(context: Context) {
        val request = OneTimeWorkRequestBuilder<SubscriptionNormalizationWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            SUBSCRIPTION_NORMALIZATION_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }
}
