package com.example.silo.worker

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.example.silo.MainActivity
import com.example.silo.R
import com.example.silo.data.local.dao.VideoDao
import com.example.silo.data.local.entity.DownloadEntity
import com.example.silo.data.local.entity.DownloadStatus
import com.example.silo.data.local.entity.SubscriptionEntity
import com.example.silo.data.preferences.DownloadPreferences
import com.example.silo.data.repository.DownloadRepository
import com.example.silo.data.repository.SubscriptionRepository
import com.example.silo.extraction.YouTubeExtractor
import com.example.silo.service.DownloadService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.UUID

@HiltWorker
class SubscriptionWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted private val workerParams: WorkerParameters,
    private val subscriptionRepository: SubscriptionRepository,
    private val downloadRepository: DownloadRepository,
    private val downloadPreferences: DownloadPreferences,
    private val youTubeExtractor: YouTubeExtractor,
    private val videoDao: VideoDao
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val CHANNEL_ID = "subscriptions"
        const val NOTIFICATION_ID = 2009
        const val SUMMARY_NOTIFICATION_ID = 2010

        internal fun subscriptionsToScan(subscriptions: List<SubscriptionEntity>): List<SubscriptionEntity> {
            return subscriptions.filter { it.autoDownload }
        }

        internal fun shouldShowScanNotifications(subscriptions: List<SubscriptionEntity>): Boolean {
            return subscriptions.any { it.autoDownload }
        }

        internal fun shouldShowSummaryNotification(
            hasAutoDownload: Boolean,
            newVideosCount: Int,
            queuedDownloadsCount: Int
        ): Boolean {
            return queuedDownloadsCount > 0 || (hasAutoDownload && newVideosCount > 0)
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return createForegroundInfo(0, 0, "Checking subscriptions…")
    }

    override suspend fun doWork(): Result {
        val subscriptions = subscriptionsToScan(subscriptionRepository.getAllSubscriptionsOnce())
        if (subscriptions.isEmpty()) {
            return Result.success()
        }

        val hasAutoDownload = shouldShowScanNotifications(subscriptions)

        if (hasAutoDownload) {
            try {
                setForeground(createForegroundInfo(0, subscriptions.size, "Checking subscriptions…"))
            } catch (e: Exception) {
                android.util.Log.w("SubscriptionWorker", "Failed to promote to foreground: ${e.message}")
            }
        }

        var shouldRetry = false
        var newVideosCount = 0
        var queuedDownloadsCount = 0

        for ((index, sub) in subscriptions.withIndex()) {
            try {
                if (hasAutoDownload) {
                    try {
                        setForeground(
                            createForegroundInfo(
                                processed = index,
                                total = subscriptions.size,
                                currentName = sub.name.ifBlank { "Checking subscription" }
                            )
                        )
                    } catch (_: Exception) {
                    }
                }

                val newVideos = subscriptionRepository.checkForUpdates(sub)
                newVideosCount += newVideos.size

                if (newVideos.isNotEmpty() && sub.autoDownload) {
                    for (video in newVideos) {
                        try {
                            val url = "https://youtube.com/watch?v=${video.id}"
                            val info = youTubeExtractor.extractVideo(url)
                            val streams = if (sub.audioOnly) {
                                info.streamSources.filter { it.format == "audio" }
                            } else {
                                info.streamSources.filter { it.format == "video" }
                            }
                            val best = streams.maxByOrNull { parseQuality(it.quality) }
                            if (best != null) {
                                val existing = downloadRepository.getDownload(video.id, best.format, best.quality)
                                if (existing == null) {
                                    val entity = DownloadEntity(
                                        videoId = video.id,
                                        url = best.url,
                                        videoUrl = url,
                                        format = best.format,
                                        quality = best.quality,
                                        status = DownloadStatus.QUEUED,
                                        title = video.title,
                                        thumbnailUrl = video.thumbnailUrl,
                                        downloadUuid = UUID.randomUUID().toString(),
                                        outputRoot = downloadPreferences.downloadFolder.first()
                                    )
                                    if (downloadRepository.insert(entity) > 0L) {
                                        queuedDownloadsCount++
                                    }
                                    try {
                                        applicationContext.startForegroundService(
                                            Intent(applicationContext, DownloadService::class.java)
                                        )
                                    } catch (e: Exception) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                            e is android.app.ForegroundServiceStartNotAllowedException
                                        ) {
                                            shouldRetry = true
                                        }
                                    }
                                }
                            }
                        } catch (_: Exception) {
                            // Skip video if extraction fails
                        }
                    }
                }
            } catch (_: Exception) {
                // Skip subscription if check fails
            }
        }

        if (shouldShowSummaryNotification(hasAutoDownload, newVideosCount, queuedDownloadsCount)) {
            showSummaryNotification(newVideosCount, queuedDownloadsCount)
        }

        return if (shouldRetry) Result.retry() else Result.success()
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

        val progressText = if (total > 0) {
            "$processed of $total: $currentName"
        } else {
            currentName
        }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Checking subscriptions")
            .setContentText(progressText)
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

    private fun showSummaryNotification(newVideosCount: Int, queuedDownloadsCount: Int) {
        val tapIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingTap = PendingIntent.getActivity(
            applicationContext,
            SUMMARY_NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = buildString {
            append("Found $newVideosCount new video${if (newVideosCount == 1) "" else "s"}")
            if (queuedDownloadsCount > 0) {
                append(", queued $queuedDownloadsCount download${if (queuedDownloadsCount == 1) "" else "s"}")
            }
        }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Subscriptions updated")
            .setContentText(text)
            .setContentIntent(pendingTap)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(applicationContext).notify(SUMMARY_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    private fun parseQuality(quality: String): Int {
        return quality.filter { it.isDigit() }.toIntOrNull() ?: 0
    }
}
