package com.example.medianest.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.medianest.data.local.dao.BulkDownloadDao
import com.example.medianest.data.repository.NotificationRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BulkDownloadCancelReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_CANCEL_BULK_DOWNLOAD = "com.example.medianest.ACTION_CANCEL_BULK_DOWNLOAD"
        const val EXTRA_JOB_ID = "bulk_job_id"
    }

    @Inject lateinit var bulkDownloadDao: BulkDownloadDao
    @Inject lateinit var notificationRepository: NotificationRepository

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_CANCEL_BULK_DOWNLOAD) return
        val jobId = intent.getLongExtra(EXTRA_JOB_ID, -1L)
        if (jobId <= 0L) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val job = bulkDownloadDao.getJobOnce(jobId)
                val cause = "Cancelled by user"
                val updated = bulkDownloadDao.cancelJobIfActive(jobId, cause)
                if (updated > 0) {
                    BulkDownloadNotifier.notifyCancelled(
                        context = appContext,
                        notificationRepository = notificationRepository,
                        jobId = jobId,
                        sourceName = job?.sourceName ?: "Bulk download",
                        cause = cause
                    )
                }
                try {
                    NotificationManagerCompat.from(appContext).cancel(BulkDownloadPreparationWorker.NOTIFICATION_ID)
                } catch (_: SecurityException) {
                }
                WorkScheduler.cancelBulkDownloadPreparation(appContext, jobId, bulkDownloadDao)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
