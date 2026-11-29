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
import com.example.silo.data.repository.SubscriptionRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@HiltWorker
class SubscriptionNormalizationWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted private val params: WorkerParameters,
    private val subscriptionRepository: SubscriptionRepository
) : CoroutineWorker(context, params) {

    companion object {
        const val CHANNEL_ID = SubscriptionWorker.CHANNEL_ID
        const val NOTIFICATION_ID = 2016
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return createForegroundInfo(0, 0, "Normalizing subscriptions…")
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val pendingCount = subscriptionRepository.countSubscriptionsNeedingNormalization()
        if (pendingCount == 0) {
            return@withContext Result.success()
        }

        try {
            setForeground(createForegroundInfo(0, pendingCount, "Normalizing subscriptions…"))
        } catch (e: Exception) {
            android.util.Log.w("SubNormWorker", "Failed to promote to foreground: ${e.message}")
        }

        subscriptionRepository.normalizeSubscriptions { processed, total, currentName ->
            try {
                setForeground(createForegroundInfo(processed, total, currentName))
            } catch (_: Exception) {
            }
        }

        Result.success()
    }

    private fun createForegroundInfo(
        processed: Int,
        total: Int,
        currentName: String
    ): ForegroundInfo {
        val tapIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingTap = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = if (total > 0) "$processed of $total: $currentName" else currentName
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Updating subscriptions")
            .setContentText(text)
            .setContentIntent(pendingTap)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(total.coerceAtLeast(1), processed.coerceIn(0, total.coerceAtLeast(1)), total <= 0)
            .build()

        val foregroundServiceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }

        return ForegroundInfo(NOTIFICATION_ID, notification, foregroundServiceType)
    }
}
