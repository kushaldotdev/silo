package com.example.silo.worker

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.example.silo.MainActivity
import com.example.silo.R
import com.example.silo.data.sync.SyncManager
import com.example.silo.data.sync.SyncState
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted private val params: WorkerParameters,
    private val syncManager: SyncManager
) : CoroutineWorker(context, params) {

    companion object {
        const val CHANNEL_ID = "sync"
        const val NOTIFICATION_ID = 2011
        const val INPUT_MANUAL_SYNC = "manual_sync"
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return createForegroundInfo()
    }

    override suspend fun doWork(): Result {
        val isManual = inputData.getBoolean(INPUT_MANUAL_SYNC, false)
        if (isManual) {
            try {
                setForeground(createForegroundInfo())
            } catch (e: Exception) {
                android.util.Log.w("SyncWorker", "Failed to promote manual sync to foreground: ${e.message}")
            }
        }

        return try {
            val state = syncManager.sync()
            if (state is SyncState.Error) {
                if (isManual) Result.failure() else Result.retry()
            } else {
                Result.success()
            }
        } catch (e: Exception) {
            if (isManual) Result.failure() else Result.retry()
        }
    }

    private fun createForegroundInfo(): ForegroundInfo {
        val tapIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingTap = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Syncing library")
            .setContentText("Syncing watch history and library with server…")
            .setContentIntent(pendingTap)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(0, 0, true)
            .build()

        val foregroundServiceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }

        return ForegroundInfo(NOTIFICATION_ID, notification, foregroundServiceType)
    }
}
