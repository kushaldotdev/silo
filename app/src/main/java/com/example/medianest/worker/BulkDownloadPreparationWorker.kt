package com.example.medianest.worker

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
import com.example.medianest.MainActivity
import com.example.medianest.R
import com.example.medianest.data.local.dao.BulkDownloadDao
import com.example.medianest.data.local.entity.BulkDownloadItemStatus
import com.example.medianest.data.local.entity.BulkDownloadJobStatus
import com.example.medianest.data.local.entity.DownloadEntity
import com.example.medianest.data.local.entity.DownloadStatus
import com.example.medianest.data.preferences.DownloadPreferences
import com.example.medianest.data.repository.DownloadRepository
import com.example.medianest.data.repository.NotificationRepository
import com.example.medianest.data.repository.VideoRepository
import com.example.medianest.service.DownloadService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@HiltWorker
class BulkDownloadPreparationWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val bulkDownloadDao: BulkDownloadDao,
    private val videoRepository: VideoRepository,
    private val downloadRepository: DownloadRepository,
    private val notificationRepository: NotificationRepository,
    private val downloadPreferences: DownloadPreferences
) : CoroutineWorker(context, params) {

    companion object {
        const val INPUT_JOB_ID = "bulk_job_id"
        const val CHANNEL_ID = "bulk_downloads"
        const val NOTIFICATION_ID = 2002
        const val READY_NOTIFICATION_ID = 2003
        const val FAILED_NOTIFICATION_ID = 2004

        fun cancelPrepNotification(context: Context) {
            try {
                NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            } catch (_: SecurityException) {
            }
        }

        fun cancelStatusNotifications(context: Context) {
            try {
                val nm = NotificationManagerCompat.from(context)
                nm.cancel(READY_NOTIFICATION_ID)
                nm.cancel(FAILED_NOTIFICATION_ID)
            } catch (_: SecurityException) {
            }
        }

        fun cancelNotifications(context: Context) {
            try {
                val nm = NotificationManagerCompat.from(context)
                nm.cancel(NOTIFICATION_ID)
                nm.cancel(READY_NOTIFICATION_ID)
                nm.cancel(FAILED_NOTIFICATION_ID)
            } catch (_: SecurityException) {
            }
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val jobId = inputData.getLong(INPUT_JOB_ID, -1L)
        if (jobId <= 0L) return@withContext Result.failure()

        val job = bulkDownloadDao.getJobOnce(jobId) ?: return@withContext Result.failure()
        if (job.status == BulkDownloadJobStatus.CANCELLED ||
            job.status == BulkDownloadJobStatus.CONFIRMED ||
            job.status == BulkDownloadJobStatus.FAILED
        ) {
            return@withContext Result.success()
        }

        try {
            cancelStatusNotifications(applicationContext)
            bulkDownloadDao.updateJobStatus(jobId, BulkDownloadJobStatus.RUNNING)
            setForeground(createForegroundInfo(jobId, job.sourceName, 0, job.totalVideos, "Starting"))

            val sourceItems = bulkDownloadDao.getItemsOnce(jobId)

            var processed = 0
            var downloadable = 0
            var alreadyPresent = 0
            var unavailable = 0
            var failed = 0
            var totalSize = 0L

            for ((index, item) in sourceItems.withIndex()) {
                if (bulkDownloadDao.getJobOnce(jobId)?.status == BulkDownloadJobStatus.CANCELLED) {
                    return@withContext Result.success()
                }

                val currentTitle = item.title.ifBlank { "Unknown" }
                bulkDownloadDao.updateJobState(
                    jobId = jobId,
                    status = BulkDownloadJobStatus.RUNNING,
                    processedVideos = processed,
                    currentTitle = currentTitle,
                    downloadableVideos = downloadable,
                    unavailableVideos = unavailable,
                    failedVideos = failed,
                    totalSizeBytes = totalSize,
                    usableSpaceBytes = 0L,
                    errorMessage = null
                )
                setForeground(createForegroundInfo(jobId, job.sourceName, processed, sourceItems.size, currentTitle))

                val info = try {
                    fetchVideoInfo(item.videoId)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }

                processed = index + 1
                if (info == null) {
                    failed++
                    bulkDownloadDao.updateItemStatus(item.id, BulkDownloadItemStatus.FAILED, "Failed to fetch metadata")
                    continue
                }

                val selected = selectStream(info, job.quality)
                if (selected == null) {
                    unavailable++
                    bulkDownloadDao.updateItemStatus(item.id, BulkDownloadItemStatus.UNAVAILABLE, "No ${job.quality} stream available")
                    continue
                }

                val dbQuality = if (selected.format == "audio") {
                    selected.quality
                } else {
                    "${selected.quality} (${selected.codec})"
                }
                if (downloadRepository.getDownload(item.videoId, selected.format, dbQuality) != null) {
                    alreadyPresent++
                    bulkDownloadDao.updateItemStatus(
                        item.id,
                        BulkDownloadItemStatus.UNAVAILABLE,
                        "Already downloaded or queued"
                    )
                    continue
                }

                val estimatedSize = estimateSize(info, selected)
                totalSize += estimatedSize
                downloadable++
                bulkDownloadDao.updateItem(
                    itemId = item.id,
                    status = BulkDownloadItemStatus.READY,
                    quality = selected.quality,
                    format = selected.format,
                    codec = selected.codec,
                    url = selected.url,
                    contentLengthBytes = estimatedSize,
                    errorMessage = null
                )
            }

            if (bulkDownloadDao.getJobOnce(jobId)?.status == BulkDownloadJobStatus.CANCELLED) {
                return@withContext Result.success()
            }

            if (downloadable == 0) {
                val cause = BulkDownloadPolicy.noDownloadableCause(
                    totalVideos = sourceItems.size,
                    alreadyPresentCount = alreadyPresent,
                    unavailableCount = unavailable,
                    failedCount = failed
                )
                cancelJobWithCause(
                    jobId = jobId,
                    sourceName = job.sourceName,
                    cause = cause,
                    processed = sourceItems.size,
                    downloadable = downloadable,
                    unavailable = unavailable + alreadyPresent,
                    failed = failed,
                    totalSize = totalSize,
                    usableSpace = 0L
                )
                return@withContext Result.success()
            }

            val usableSpace = resolveUsableSpace()
            val storageCheck = BulkDownloadPolicy.checkBulkStorage(totalSize, usableSpace)
            if (!storageCheck.isSufficient) {
                val cause = storageCheck.cause ?: "Insufficient storage space"
                cancelJobWithCause(
                    jobId = jobId,
                    sourceName = job.sourceName,
                    cause = cause,
                    processed = sourceItems.size,
                    downloadable = downloadable,
                    unavailable = unavailable + alreadyPresent,
                    failed = failed,
                    totalSize = totalSize,
                    usableSpace = usableSpace
                )
                return@withContext Result.success()
            }

            val readyItems = bulkDownloadDao.getItemsOnce(jobId)
                .filter { it.status == BulkDownloadItemStatus.READY }
            val downloadFolder = downloadPreferences.downloadFolder.first()
            var enqueuedCount = 0

            for (item in readyItems) {
                val dbQuality = if (item.format == "audio") item.quality else "${item.quality} (${item.codec})"
                if (downloadRepository.getDownload(item.videoId, item.format, dbQuality) != null) {
                    continue
                }

                val entity = DownloadEntity(
                    videoId = item.videoId,
                    url = item.url,
                    videoUrl = "https://www.youtube.com/watch?v=${item.videoId}",
                    format = item.format,
                    quality = dbQuality,
                    status = DownloadStatus.QUEUED,
                    title = item.title,
                    thumbnailUrl = item.thumbnailUrl,
                    downloadUuid = UUID.randomUUID().toString(),
                    outputRoot = downloadFolder
                )
                if (downloadRepository.insert(entity) > 0L) {
                    enqueuedCount++
                }
            }

            bulkDownloadDao.markJobConfirmed(jobId)
            bulkDownloadDao.pruneFinishedJobs()

            if (enqueuedCount > 0) {
                startDownloadServiceSafely()
            } else {
                val cause = "All selected videos are already downloaded or queued"
                BulkDownloadNotifier.notifyCancelled(
                    context = applicationContext,
                    notificationRepository = notificationRepository,
                    jobId = jobId,
                    sourceName = job.sourceName,
                    cause = cause
                )
            }

            Result.success()
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                val cause = "Cancelled by user"
                if (bulkDownloadDao.cancelJobIfActive(jobId, cause) > 0) {
                    BulkDownloadNotifier.notifyCancelled(
                        context = applicationContext,
                        notificationRepository = notificationRepository,
                        jobId = jobId,
                        sourceName = job.sourceName,
                        cause = cause
                    )
                }
                cancelPrepNotification(applicationContext)
            }
            throw e
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val cause = e.message?.takeIf { it.isNotBlank() } ?: "Bulk download preparation failed"
            if (bulkDownloadDao.cancelJobIfActive(jobId, cause) > 0) {
                BulkDownloadNotifier.notifyCancelled(
                    context = applicationContext,
                    notificationRepository = notificationRepository,
                    jobId = jobId,
                    sourceName = job.sourceName,
                    cause = cause
                )
            }
            Result.success()
        }
    }

    private suspend fun cancelJobWithCause(
        jobId: Long,
        sourceName: String,
        cause: String,
        processed: Int,
        downloadable: Int,
        unavailable: Int,
        failed: Int,
        totalSize: Long,
        usableSpace: Long
    ) {
        val updated = bulkDownloadDao.cancelJobIfActive(jobId, cause)
        if (updated > 0) {
            bulkDownloadDao.updateJobState(
                jobId = jobId,
                status = BulkDownloadJobStatus.CANCELLED,
                processedVideos = processed,
                currentTitle = cause,
                downloadableVideos = downloadable,
                unavailableVideos = unavailable,
                failedVideos = failed,
                totalSizeBytes = totalSize,
                usableSpaceBytes = usableSpace,
                errorMessage = cause
            )
            BulkDownloadNotifier.notifyCancelled(
                context = applicationContext,
                notificationRepository = notificationRepository,
                jobId = jobId,
                sourceName = sourceName,
                cause = cause
            )
        }
    }

    private fun startDownloadServiceSafely() {
        val intent = Intent(applicationContext, DownloadService::class.java)
        try {
            applicationContext.startForegroundService(intent)
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e.javaClass.name == "android.app.ForegroundServiceStartNotAllowedException"
            ) {
                android.util.Log.w(
                    "BulkDownloadPrepWorker",
                    "ForegroundServiceStartNotAllowedException starting DownloadService; queued downloads remain in DB",
                    e
                )
            } else {
                android.util.Log.e("BulkDownloadPrepWorker", "Failed to start DownloadService", e)
            }
        }
    }

    private suspend fun fetchVideoInfo(videoId: String) = withContext(Dispatchers.IO) {
        var attempts = 0
        while (attempts < 3) {
            try {
                return@withContext videoRepository.searchAndSave("https://www.youtube.com/watch?v=$videoId")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                attempts++
                if (attempts < 3) delay(1_000L)
            }
        }
        null
    }

    private fun selectStream(
        info: com.example.medianest.data.model.ExtractedVideoInfo,
        targetQuality: String
    ): com.example.medianest.data.model.StreamSource? {
        if (targetQuality == "Audio") {
            return info.streamSources
                .filter { it.format == "audio" }
                .maxByOrNull { it.quality.replace("kbps", "").toIntOrNull() ?: 0 }
        }

        val targetHeight = Regex("""\d+""").find(targetQuality)?.value?.toIntOrNull() ?: 360
        val videoStreams = info.streamSources.filter { it.format == "video" || it.format == "video_only" }
        val groupedByHeight = videoStreams.groupBy { Regex("""\d+""").find(it.quality)?.value?.toIntOrNull() ?: 0 }
        val sortedHeights = (groupedByHeight.keys.filter { it <= targetHeight }.sortedDescending() +
            groupedByHeight.keys.filter { it > targetHeight }.sorted())
        val chosenHeight = sortedHeights.firstOrNull() ?: return null
        val streamsForHeight = groupedByHeight[chosenHeight] ?: return null

        return streamsForHeight.firstOrNull { it.format == "video" }
            ?: streamsForHeight.firstOrNull { it.format == "video_only" }
    }

    private fun estimateSize(
        info: com.example.medianest.data.model.ExtractedVideoInfo,
        selected: com.example.medianest.data.model.StreamSource
    ): Long {
        val baseSize = selected.contentLength ?: 0L
        if (selected.format != "video_only") return baseSize

        val bestAudio = info.streamSources
            .filter { it.format == "audio" }
            .maxByOrNull { it.quality.replace("kbps", "").toIntOrNull() ?: 0 }
        return baseSize + (bestAudio?.contentLength ?: 0L)
    }

    private suspend fun resolveUsableSpace(): Long {
        val customFolder = downloadPreferences.downloadFolder.first().trim()
        val base = if (customFolder.isEmpty()) {
            applicationContext.getExternalFilesDir(null) ?: applicationContext.filesDir
        } else {
            File(customFolder)
        }
        if (!base.exists()) base.mkdirs()
        return base.usableSpace
    }

    private fun createForegroundInfo(
        jobId: Long,
        sourceName: String,
        processed: Int,
        total: Int,
        currentTitle: String
    ): ForegroundInfo {
        val tapIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            action = "com.example.medianest.ACTION_NAVIGATE_DOWNLOADS"
        }
        val pendingTap = PendingIntent.getActivity(
            applicationContext,
            jobId.toInt(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(applicationContext, BulkDownloadCancelReceiver::class.java).apply {
            action = BulkDownloadCancelReceiver.ACTION_CANCEL_BULK_DOWNLOAD
            putExtra(BulkDownloadCancelReceiver.EXTRA_JOB_ID, jobId)
        }
        val cancelPendingIntent = PendingIntent.getBroadcast(
            applicationContext,
            jobId.toInt(),
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = "$sourceName: $processed of $total videos"
        val progress = if (total > 0) (processed * 100 / total).coerceIn(0, 100) else 0
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Preparing bulk download")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$text\n$currentTitle"))
            .setContentIntent(pendingTap)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, total <= 0)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Cancel",
                cancelPendingIntent
            )
            .build()

        return ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }
}
