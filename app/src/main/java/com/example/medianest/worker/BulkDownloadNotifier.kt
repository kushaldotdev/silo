package com.example.medianest.worker

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.medianest.MainActivity
import com.example.medianest.R
import com.example.medianest.data.local.entity.AppNotificationEntity
import com.example.medianest.data.repository.NotificationRepository

object BulkDownloadNotifier {
    private const val CANCELLED_NOTIFICATION_BASE_ID = 2100

    fun cancelNotificationId(jobId: Long): Int {
        return if (jobId > 0L) {
            CANCELLED_NOTIFICATION_BASE_ID + (jobId % 1000L).toInt()
        } else {
            BulkDownloadPreparationWorker.FAILED_NOTIFICATION_ID
        }
    }

    suspend fun notifyCancelled(
        context: Context,
        notificationRepository: NotificationRepository,
        jobId: Long,
        sourceName: String,
        cause: String
    ) {
        val cleanSource = sourceName.trim()
        val cleanCause = cause.trim().ifBlank { "Bulk download cancelled" }
        val bodyText = if (cleanSource.isNotEmpty()) {
            "$cleanSource: $cleanCause"
        } else {
            cleanCause
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            action = "com.example.medianest.ACTION_NAVIGATE_DOWNLOADS"
        }
        val pendingTapIntent = PendingIntent.getActivity(
            context,
            cancelNotificationId(jobId),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, BulkDownloadPreparationWorker.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Bulk download cancelled")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setContentIntent(pendingTapIntent)
            .setOngoing(false)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(cancelNotificationId(jobId), notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS may be denied; in-app notification below still records the cause.
        }

        notificationRepository.insert(
            AppNotificationEntity(
                type = AppNotificationEntity.TYPE_DOWNLOAD,
                title = "Bulk download cancelled",
                message = bodyText
            )
        )
    }
}
