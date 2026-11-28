package com.example.medianest.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.medianest.MainActivity
import com.example.medianest.data.cache.OfflineArtworkStore
import com.example.medianest.data.local.dao.BulkDownloadDao
import com.example.medianest.data.local.dao.VideoDao
import com.example.medianest.data.local.entity.AppNotificationEntity
import com.example.medianest.data.local.entity.DownloadEntity
import com.example.medianest.data.local.entity.DownloadStatus
import com.example.medianest.data.local.entity.VideoEntity
import com.example.medianest.data.preferences.DownloadPreferences
import com.example.medianest.data.repository.DownloadRepository
import com.example.medianest.data.repository.NotificationRepository
import com.example.medianest.extraction.YouTubeExtractor
import com.example.medianest.service.DownloadPathResolver
import com.example.medianest.worker.BulkDownloadNotifier
import com.example.medianest.worker.BulkDownloadPolicy
import com.example.medianest.worker.WorkScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlin.coroutines.coroutineContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

fun sanitizeFileName(name: String): String {
    if (name.isBlank()) return "media"
    val stripped = name.replace("[^\\p{L}\\p{N}\\s-_]".toRegex(), "")
    val separatorRegex = "[\\s-_]+".toRegex()
    var sanitized = stripped.replace(separatorRegex, "-")
    sanitized = sanitized.trim { it == '-' || it == '_' }
    if (sanitized.length > 100) {
        sanitized = sanitized.substring(0, 100).trim { it == '-' || it == '_' }
    }
    return if (sanitized.isEmpty()) "media" else sanitized
}

internal fun <V : Any> ConcurrentHashMap<String, V>.getCachedThumbnail(url: String?): V? {
    val key = url?.takeIf { it.isNotBlank() } ?: return null
    return this[key]
}

internal fun <V : Any> ConcurrentHashMap<String, V>.putCachedThumbnail(url: String?, value: V?) {
    val key = url?.takeIf { it.isNotBlank() } ?: return
    if (value != null) {
        this[key] = value
    }
}

@AndroidEntryPoint
class DownloadService : Service() {

    companion object {
        const val CHANNEL_ID = "downloads"
        const val NOTIFICATION_ID = 1001
        const val ACTION_PAUSE = "com.example.medianest.PAUSE_DOWNLOAD"
        const val ACTION_RESUME = "com.example.medianest.RESUME_DOWNLOAD"
        const val ACTION_CANCEL = "com.example.medianest.CANCEL_DOWNLOAD"
        const val ACTION_DELETE = "com.example.medianest.DELETE_DOWNLOAD"
        const val ACTION_EXTRACT_AUDIO = "com.example.medianest.EXTRACT_AUDIO"
        const val ACTION_RESTART = "com.example.medianest.RESTART_DOWNLOAD"
        const val ACTION_PAUSE_ALL = "com.example.medianest.PAUSE_ALL_DOWNLOADS"
        const val ACTION_RESUME_ALL = "com.example.medianest.RESUME_ALL_DOWNLOADS"
        const val ACTION_CANCEL_ALL = "com.example.medianest.CANCEL_ALL_DOWNLOADS"
        const val EXTRA_DOWNLOAD_ID = "download_id"
        const val EXTRA_DELETE_FILES = "delete_files"

        private const val MIN_NOTIFICATION_UPDATE_INTERVAL_MS = 500L
        private const val REQUEST_CODE_CONTENT = 0
        private const val REQUEST_CODE_PAUSE_BASE = 10_000
        private const val REQUEST_CODE_RESTART_BASE = 20_000
        private const val REQUEST_CODE_CANCEL_BASE = 30_000
        private const val REQUEST_CODE_RESUME_BASE = 40_000
        private const val REQUEST_CODE_PAUSED_CANCEL_BASE = 50_000
        private const val REQUEST_CODE_PAUSED_RESTART_BASE = 60_000
        private const val REQUEST_CODE_PAUSE_ALL = 70_000
        private const val REQUEST_CODE_RESUME_ALL = 80_000
        private const val REQUEST_CODE_CANCEL_ALL = 90_000

        fun pause(context: Context, downloadId: Long) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_PAUSE
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }
            try {
                context.startForegroundService(intent)
            } catch (e: Exception) {
                android.util.Log.e("DownloadService", "Failed to start pause command", e)
            }
        }

        fun resume(context: Context, downloadId: Long) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_RESUME
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }
            try {
                context.startForegroundService(intent)
            } catch (e: Exception) {
                android.util.Log.e("DownloadService", "Failed to start resume command", e)
            }
        }

        fun cancel(context: Context, downloadId: Long) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }
            try {
                context.startForegroundService(intent)
            } catch (e: Exception) {
                android.util.Log.e("DownloadService", "Failed to start cancel command", e)
            }
        }

        fun restart(context: Context, downloadId: Long) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_RESTART
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }
            try {
                context.startForegroundService(intent)
            } catch (e: Exception) {
                android.util.Log.e("DownloadService", "Failed to start restart command", e)
            }
        }

        fun delete(context: Context, downloadId: Long, deleteFiles: Boolean) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_DELETE
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
                putExtra(EXTRA_DELETE_FILES, deleteFiles)
            }
            try {
                context.startForegroundService(intent)
            } catch (e: Exception) {
                android.util.Log.e("DownloadService", "Failed to start delete command", e)
            }
        }

        fun extractAudio(context: Context, extractionId: Long) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_EXTRACT_AUDIO
                putExtra(EXTRA_DOWNLOAD_ID, extractionId)
            }
            try {
                context.startForegroundService(intent)
            } catch (e: Exception) {
                android.util.Log.e("DownloadService", "Failed to start extraction command", e)
            }
        }
    }

    @Inject lateinit var repository: DownloadRepository
    @Inject lateinit var preferences: DownloadPreferences
    @Inject lateinit var extractor: YouTubeExtractor
    @Inject lateinit var okHttpClient: OkHttpClient
    @Inject lateinit var videoDao: VideoDao
    @Inject lateinit var audioExtractor: AudioExtractor
    @Inject lateinit var notificationRepository: NotificationRepository
    @Inject lateinit var bulkDownloadDao: BulkDownloadDao
    @Inject lateinit var offlineArtworkStore: OfflineArtworkStore

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun getOutputDir(download: DownloadEntity): File =
        DownloadPathResolver.resolveOutputDir(download, filesDir)
    data class ActiveProgress(
        val title: String,
        val progress: Float,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long = 0L,
        val thumbnailUrl: String? = null
    )

    private val activeJobs = ConcurrentHashMap<Long, Job>()
    private val pauseFlags = ConcurrentHashMap<Long, Boolean>()
    private val cancelFlags = ConcurrentHashMap<Long, Boolean>()
    private val putToQueueFlags = ConcurrentHashMap<Long, Boolean>()
    private val activeProgress = ConcurrentHashMap<Long, ActiveProgress>()
    private val activeStartedAt = ConcurrentHashMap<Long, Long>()
    private val activeCalls = ConcurrentHashMap<Long, okhttp3.Call>()
    private val thumbnailCache = ConcurrentHashMap<String, Bitmap>()
    private val attemptedThumbnails = ConcurrentHashMap.newKeySet<String>()
    private val queueMutex = kotlinx.coroutines.sync.Mutex()
    private val intentMutex = kotlinx.coroutines.sync.Mutex()
    private val notificationMutex = kotlinx.coroutines.sync.Mutex()
    private val pausedDownloads = ConcurrentHashMap<Long, DownloadEntity>()
    private val pendingExtractionIds = ConcurrentHashMap.newKeySet<Long>()
    private val pendingRestartIds = ConcurrentHashMap.newKeySet<Long>()
    private val pendingCommandCount = java.util.concurrent.atomic.AtomicInteger(0)
    private val diskFullFailedIds = ConcurrentHashMap.newKeySet<Long>()
    private var isFirstStart = true
    @Volatile
    private var isForeground = false
    private var lastNotificationUpdateAtMs = 0L
    private var lastNotificationStateKey: String? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        
        serviceScope.launch {
            try {
                repository.resetStaleDownloads()
                repository.cancelStaleExtractions()
                repository.getDownloadsByStatus(DownloadStatus.PAUSED).first().forEach {
                    pausedDownloads[it.id] = it
                }
            } catch (e: Exception) {
                android.util.Log.e("DownloadService", "Failed to load initial paused downloads", e)
            }
            preferences.maxConcurrentDownloads.collect { max ->
                withContext(Dispatchers.Main) {
                    processQueue()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val id = intent?.getLongExtra(EXTRA_DOWNLOAD_ID, -1L) ?: -1L
        val deleteFiles = intent?.getBooleanExtra(EXTRA_DELETE_FILES, false) ?: false
        if (!isForeground) {
            try {
                val initialDownloadId = id.takeIf {
                    it != -1L &&
                        action != ACTION_PAUSE_ALL &&
                        action != ACTION_RESUME_ALL &&
                        action != ACTION_CANCEL_ALL
                }
                startForeground(NOTIFICATION_ID, buildNotification(0, 0, initialDownloadId))
                isForeground = true
            } catch (e: Exception) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
                    && e.javaClass.name == "android.app.ForegroundServiceStartNotAllowedException") {
                    stopSelf()
                    return START_NOT_STICKY
                }
                throw e
            }
        }
        if (id != -1L) {
            // Keep service alive while commands wait for intentMutex.
            when (action) {
                ACTION_EXTRACT_AUDIO -> pendingExtractionIds.add(id)
                ACTION_RESTART -> pendingRestartIds.add(id)
            }
        }
        pendingCommandCount.incrementAndGet()

        serviceScope.launch {
            try {
                intentMutex.withLock {
                    when (action) {
                        ACTION_PAUSE -> if (id != -1L) pauseDownload(id) else processQueue()
                        ACTION_RESUME -> if (id != -1L) resumeDownload(id) else processQueue()
                        ACTION_CANCEL -> if (id != -1L) cancelDownload(id) else processQueue()
                        ACTION_DELETE -> if (id != -1L) deleteDownload(id, deleteFiles) else processQueue()
                        ACTION_EXTRACT_AUDIO -> if (id != -1L) startAudioExtraction(id) else processQueue()
                        ACTION_RESTART -> if (id != -1L) restartDownload(id) else processQueue()
                        ACTION_PAUSE_ALL -> pauseAllDownloads()
                        ACTION_RESUME_ALL -> resumeAllDownloads()
                        ACTION_CANCEL_ALL -> cancelAllDownloads()
                        else -> processQueue()
                    }
                }
            } finally {
                if (pendingCommandCount.decrementAndGet() == 0) {
                    processQueue()
                }
            }
        }
        return START_STICKY
    }

    private suspend fun updateDownloadStatus(id: Long, status: DownloadStatus, progress: Float) {
        repository.updateStatus(id, status, progress)
        if (status == DownloadStatus.PAUSED) {
            val download = repository.getDownloadById(id)
            if (download != null) {
                pausedDownloads[id] = download
            }
        } else {
            pausedDownloads.remove(id)
        }
    }

    private suspend fun markDownloadCompleted(id: Long, fileSizeBytes: Long, filePath: String) {
        repository.markCompleted(id, fileSizeBytes, filePath)
        pausedDownloads.remove(id)
        val download = repository.getDownloadById(id)
        if (download != null) {
            serviceScope.launch {
                offlineArtworkStore.prewarmUrl(download.thumbnailUrl, download.videoId)
            }
            notificationRepository.insert(
                AppNotificationEntity(
                    type = AppNotificationEntity.TYPE_DOWNLOAD,
                    title = "Download complete",
                    message = "${download.title} is ready to play",
                    targetVideoId = download.videoId,
                    targetDownloadId = id
                )
            )
        }
    }

    private suspend fun markDownloadFailed(id: Long, errorMessage: String, retryCount: Int) {
        repository.markFailed(id, errorMessage, retryCount)
        pausedDownloads.remove(id)
        val download = repository.getDownloadById(id)
        if (download != null) {
            notificationRepository.insert(
                AppNotificationEntity(
                    type = AppNotificationEntity.TYPE_DOWNLOAD,
                    title = "Download failed",
                    message = errorMessage.ifBlank { "Download failed" },
                    targetVideoId = download.videoId,
                    targetDownloadId = id
                )
            )
        }
    }

    private suspend fun handleInsufficientStorage(
        download: DownloadEntity,
        outputDir: File,
        cause: String,
        retries: Int = download.retryCount,
        diskIsFull: Boolean = outputDir.usableSpace < BulkDownloadPolicy.MIN_UNKNOWN_FILE_SPACE_BYTES
    ) {
        diskFullFailedIds.add(download.id)
        val tmpFile = DownloadPathResolver.tempVideoFile(download, outputDir)
        val audioFile = DownloadPathResolver.tempAudioFile(download, outputDir)
        if (tmpFile.exists()) tmpFile.delete()
        if (audioFile.exists()) audioFile.delete()

        val cleanCause = cause.ifBlank { "Insufficient storage space" }
        repository.markFailed(download.id, cleanCause, retries)
        pausedDownloads.remove(download.id)

        val title = download.title.ifBlank { download.quality.ifBlank { "Download" } }
        val message = "$title: $cleanCause"

        val tapIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            action = "com.example.medianest.ACTION_NAVIGATE_DOWNLOADS"
        }
        val pendingTap = PendingIntent.getActivity(
            this,
            download.id.toInt() + 7000,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val sysNotification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("Download failed: Insufficient storage space")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(pendingTap)
            .setOngoing(false)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(this).notify(2200 + (download.id % 1000).toInt(), sysNotification)
        } catch (_: SecurityException) {
        }

        notificationRepository.insert(
            AppNotificationEntity(
                type = AppNotificationEntity.TYPE_DOWNLOAD,
                title = "Download failed: Insufficient storage space",
                message = message,
                targetVideoId = download.videoId,
                targetDownloadId = download.id
            )
        )

        if (diskIsFull) {
            // Cancel remaining queued downloads so the queue stops cleanly instead of failing one-by-one.
            val queuedDownloads = repository.getDownloadsByStatus(DownloadStatus.QUEUED).first()
                .filter { it.id != download.id && it.format != "audio_extracted" }
            queuedDownloads.forEach { queued ->
                repository.markCanceled(queued.id, cleanCause)
                pausedDownloads.remove(queued.id)
            }

            // Cancel any pending/running bulk download preparation jobs and notify with the same cause.
            val pendingBulkJobs = bulkDownloadDao.getPendingOrRunningJobsOnce()
            pendingBulkJobs.forEach { bulkJob ->
                if (bulkDownloadDao.cancelJobIfActive(bulkJob.id, cleanCause) > 0) {
                    BulkDownloadNotifier.notifyCancelled(
                        context = this,
                        notificationRepository = notificationRepository,
                        jobId = bulkJob.id,
                        sourceName = bulkJob.sourceName,
                        cause = cleanCause
                    )
                }
                WorkScheduler.cancelBulkDownloadPreparation(this, bulkJob.id, bulkDownloadDao)
            }
        }
    }

    private fun processQueue() {
        serviceScope.launch {
            queueMutex.withLock {
                val maxConcurrent = preferences.maxConcurrentDownloads.first()
                val queue = repository.getDownloadsByStatus(DownloadStatus.QUEUED).first()
                    .filter { !activeJobs.containsKey(it.id) && !pendingRestartIds.contains(it.id) }
                val paused = pausedDownloads.values.toList()

                val downloading = repository.getDownloadsByStatus(DownloadStatus.DOWNLOADING).first()
                    .filter { it.format != "audio_extracted" && !activeJobs.containsKey(it.id) && !pendingRestartIds.contains(it.id) }

                android.util.Log.d("DownloadService", "processQueue: maxConcurrent=$maxConcurrent, queueSize=${queue.size}, activeJobsSize=${activeJobs.size}, activeJobsKeys=${activeJobs.keys}, downloadingSize=${downloading.size}, pausedSize=${paused.size}")

                // Re-enqueue ghost downloading entries (e.g. killed abruptly)
                downloading.forEach { download ->
                    if (activeJobs.size < maxConcurrent) {
                        android.util.Log.d("DownloadService", "Re-enqueuing ghost downloading entry: ${download.id}")
                        enqueueDownload(download)
                    } else {
                        android.util.Log.d("DownloadService", "Marking ghost downloading entry as QUEUED due to limit: ${download.id}")
                        updateDownloadStatus(download.id, DownloadStatus.QUEUED, download.progress)
                    }
                }

                if (activeJobs.size > maxConcurrent) {
                    val excess = activeJobs.size - maxConcurrent
                    android.util.Log.w("DownloadService", "Active jobs size (${activeJobs.size}) exceeds maxConcurrent ($maxConcurrent) by $excess")
                }

                val slots = (maxConcurrent - activeJobs.size).coerceAtLeast(0)
                android.util.Log.d("DownloadService", "Available slots: $slots")

                if (queue.isEmpty() && activeJobs.isEmpty() && downloading.isEmpty() && pendingExtractionIds.isEmpty() && pendingRestartIds.isEmpty() && pendingCommandCount.get() == 0) {
                    android.util.Log.d("DownloadService", "All queues and jobs empty. Stopping service.")
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    try {
                        NotificationManagerCompat.from(this@DownloadService).cancel(NOTIFICATION_ID)
                    } catch (_: SecurityException) { }
                    isForeground = false
                    stopSelf()
                    return@launch
                }
                
                if (slots > 0 && queue.isNotEmpty()) {
                    queue.take(slots).forEach {
                        if (it.format == "audio_extracted") {
                            startAudioExtraction(it.id)
                        } else {
                            android.util.Log.d("DownloadService", "Enqueuing queued download: ${it.id} (title=${it.title})")
                            enqueueDownload(it)
                        }
                    }
                }
                updateNotification(force = true)
            }
        }
    }

    private fun enqueueDownload(download: DownloadEntity) {
        // Guard: user may have clicked pause/cancel between processQueue finding
        // this download as QUEUED and this enqueue call actually running
        if (isPaused(download.id)) {
            serviceScope.launch {
                updateDownloadStatus(download.id, DownloadStatus.PAUSED, download.progress)
                updateNotification(force = true)
                processQueue()
            }
            return
        }
        if (isCancelled(download.id)) {
            serviceScope.launch {
                updateDownloadStatus(download.id, DownloadStatus.CANCELED, download.progress)
                updateNotification(force = true)
                processQueue()
            }
            return
        }
        cancelFlags.remove(download.id)
        putToQueueFlags.remove(download.id)
        activeStartedAt[download.id] = SystemClock.elapsedRealtime()
        activeProgress[download.id] = ActiveProgress(
            title = download.title.ifEmpty { download.quality },
            progress = download.progress,
            bytesDownloaded = (download.progress * download.fileSizeBytes).toLong(),
            totalBytes = download.fileSizeBytes,
            thumbnailUrl = download.thumbnailUrl
        )
        val job = serviceScope.launch(start = CoroutineStart.LAZY) {
            try {
                downloadFile(download)
            } finally {
                withContext(NonCancellable) {
                    val progress = activeProgress[download.id]?.progress ?: download.progress

                    if (isPaused(download.id)) {
                        updateDownloadStatus(download.id, DownloadStatus.PAUSED, progress)
                    } else if (isCancelled(download.id)) {
                        updateDownloadStatus(download.id, DownloadStatus.CANCELED, progress)
                    } else if (isPutToQueue(download.id)) {
                        updateDownloadStatus(download.id, DownloadStatus.QUEUED, progress)
                    }

                    activeJobs.remove(download.id)
                    activeCalls.remove(download.id)
                    activeProgress.remove(download.id)
                    activeStartedAt.remove(download.id)
                    updateNotification(force = true)
                    processQueue()
                }
            }
        }
        activeJobs[download.id] = job
        job.start()
    }

    private suspend fun downloadUrlToFile(
        download: DownloadEntity,
        url: String,
        tmpFile: File,
        startProgress: Float,
        endProgress: Float,
        progressMessage: String?,
        isAudioStream: Boolean = false,
        onUrlExpired: suspend () -> String?
    ): Boolean {
        val transferStartedAt = activeStartedAt[download.id] ?: SystemClock.elapsedRealtime()
        fun transferProgress(offset: Long, totalSize: Long): Float {
            if (totalSize <= 0L) return startProgress
            val parts = progressMessage?.split("|").orEmpty()
            val progress = when {
                progressMessage?.startsWith("downloading_video") == true -> {
                    val audioTotal = parts.getOrNull(1)?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                    offset.toDouble() / (totalSize + audioTotal).coerceAtLeast(1L)
                }
                progressMessage?.startsWith("downloading_audio") == true -> {
                    val videoTotal = parts.getOrNull(1)?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                    (videoTotal + offset).toDouble() / (videoTotal + totalSize).coerceAtLeast(1L)
                }
                else -> startProgress + (offset.toDouble() / totalSize) * (endProgress - startProgress)
            }
            return progress.toFloat().coerceIn(0f, 1f)
        }
        var currentUrl = url
        var retries = 0
        val maxRetries = 3
        val FIRST_CHUNK_SIZE = 2L * 1024 * 1024   // 2 MB
        val NORMAL_CHUNK_SIZE = 10L * 1024 * 1024  // 10 MB

        while (retries <= maxRetries) {
            if (isPaused(download.id) || isCancelled(download.id) || isPutToQueue(download.id)) {
                return false
            }
            try {
                var offset = if (tmpFile.exists()) tmpFile.length() else 0L
                var totalSize = if (!isAudioStream && download.fileSizeBytes > 0) download.fileSizeBytes else -1L

                // Progress tracking state (persists across chunks)
                var lastProgressUpdate = 0L
                var lastProgressTime = System.currentTimeMillis()
                var lastProgressSent = transferProgress(offset, totalSize)
                var speedLastTime = System.currentTimeMillis()
                var speedLastBytes = offset
                var currentSpeedString: String? = null
                var currentSpeedBytesPerSec: Long = 0L

                // Chunked download loop — each iteration requests a bounded byte range
                while (true) {
                    if (isPaused(download.id)) {
                        val savedProgress = transferProgress(offset, totalSize)
                        updateDownloadStatus(download.id, DownloadStatus.PAUSED, savedProgress)
                        activeJobs.remove(download.id)
                        return false
                    }
                    if (isCancelled(download.id)) {
                        tmpFile.delete()
                        updateDownloadStatus(download.id, DownloadStatus.CANCELED, download.progress)
                        return false
                    }
                    if (isPutToQueue(download.id)) {
                        val savedProgress = transferProgress(offset, totalSize)
                        updateDownloadStatus(download.id, DownloadStatus.QUEUED, savedProgress)
                        activeJobs.remove(download.id)
                        return false
                    }

                    // Done: all bytes received
                    if (totalSize > 0 && offset >= totalSize) break

                    val requestOffset = offset

                    val chunkSize = if (offset == 0L) FIRST_CHUNK_SIZE else NORMAL_CHUNK_SIZE
                    val rangeEnd = if (totalSize > 0) {
                        minOf(offset + chunkSize - 1, totalSize - 1)
                    } else {
                        offset + chunkSize - 1
                    }

                    val request = Request.Builder()
                        .url(currentUrl)
                        .header("Range", "bytes=$offset-$rangeEnd")
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                        .header("Accept-Encoding", "identity")
                        .build()

                    val call = okHttpClient.newCall(request)
                    activeCalls[download.id] = call
                    val response = withContext(Dispatchers.IO) {
                        call.execute()
                    }

                    if (!response.isSuccessful) {
                        response.body?.close()
                        if (response.code == 416) {
                            val serverTotal = response.header("Content-Range")
                                ?.substringAfter("*/", "")
                                ?.toLongOrNull()
                            if (serverTotal != null && serverTotal == offset) {
                                break
                            }
                            tmpFile.delete()
                            offset = 0L
                            retries++
                            break
                        }
                        if ((response.code == 403 || response.code == 410) && retries < maxRetries) {
                            retries++
                            repository.updateRetryCount(download.id, retries)
                            val freshUrl = onUrlExpired()
                            if (freshUrl != null) {
                                currentUrl = freshUrl
                                break
                            }
                        }
                        if (isAudioStream) {
                            throw IOException("HTTP ${response.code}")
                        } else {
                            if (tmpFile.exists()) tmpFile.delete()
                            val outputDir = tmpFile.parentFile ?: return false
                            val audioFile = DownloadPathResolver.tempAudioFile(download, outputDir)
                            if (audioFile.exists()) audioFile.delete()

                            markDownloadFailed(download.id, "HTTP ${response.code}", retries)
                            return false
                        }
                    }

                    val isRange = response.code == 206

                    // Parse Content-Range to learn total file size: "bytes 0-999999/123456789"
                    if (isRange) {
                        val contentRange = response.header("Content-Range")
                        val rangeMatch = contentRange?.let {
                            Regex("bytes (\\d+)-(\\d+)/(\\d+)").matchEntire(it)
                        }
                        val rangeStart = rangeMatch?.groupValues?.get(1)?.toLongOrNull()
                        val rangeEnd = rangeMatch?.groupValues?.get(2)?.toLongOrNull()
                        val parsedTotal = rangeMatch?.groupValues?.get(3)?.toLongOrNull()
                        if (rangeStart != offset || rangeEnd == null || rangeEnd < rangeStart || parsedTotal == null || parsedTotal <= rangeEnd) {
                            response.body?.close()
                            throw IOException("Invalid Content-Range: $contentRange")
                        }
                        if (totalSize != parsedTotal) {
                            if (totalSize > 0 && totalSize != parsedTotal) {
                                response.body?.close()
                                tmpFile.delete()
                                throw IOException("Remote file size changed during resume")
                            }
                            totalSize = parsedTotal
                            if (!isAudioStream) {
                                repository.updateFileSize(download.id, totalSize)
                            }
                        }
                    }

                    // Fallback: server doesn't support range — stream entire response
                    if (!isRange && offset == 0L) {
                        if (tmpFile.exists()) tmpFile.delete()
                        val responseLength = response.body?.contentLength() ?: -1L
                        if (responseLength > 0 && responseLength != totalSize) {
                            totalSize = responseLength
                            if (!isAudioStream) {
                                repository.updateFileSize(download.id, totalSize)
                            }
                        }
                    } else if (!isRange) {
                        // Server lost range support mid-download — restart
                        response.body?.close()
                        tmpFile.delete()
                        offset = 0L
                        retries++
                        break
                    }

                    if (totalSize > 0L) {
                        val remainingBytes = (totalSize - offset).coerceAtLeast(0L)
                        val usable = tmpFile.parentFile?.usableSpace ?: 0L
                        val midSpaceCheck = BulkDownloadPolicy.checkFileStorage(remainingBytes, usable)
                        if (!midSpaceCheck.isSufficient) {
                            response.body?.close()
                            throw IOException(midSpaceCheck.cause ?: "ENOSPC: Insufficient storage space")
                        }
                    }

                    // Stream this chunk's bytes to file (always append)
                    response.body?.byteStream()?.use { input ->
                        FileOutputStream(tmpFile, true).use { output ->
                            val buffer = ByteArray(128 * 1024)

                            while (true) {
                                if (isPaused(download.id)) {
                                    offset = tmpFile.length()
                                    val savedProgress = transferProgress(offset, totalSize)
                                    updateDownloadStatus(download.id, DownloadStatus.PAUSED, savedProgress)
                                    activeJobs.remove(download.id)
                                    return false
                                }
                                if (isCancelled(download.id)) {
                                    tmpFile.delete()
                                    updateDownloadStatus(download.id, DownloadStatus.CANCELED, download.progress)
                                    return false
                                }
                                if (isPutToQueue(download.id)) {
                                    offset = tmpFile.length()
                                    val savedProgress = transferProgress(offset, totalSize)
                                    updateDownloadStatus(download.id, DownloadStatus.QUEUED, savedProgress)
                                    activeJobs.remove(download.id)
                                    return false
                                }

                                val read = input.read(buffer)
                                if (read == -1) break
                                
                                try {
                                    output.write(buffer, 0, read)
                                } catch (e: IOException) {
                                    // 6. Disk Full: Catch IOException containing "ENOSPC" or "No space left on device" and fail immediately
                                    val msg = e.message ?: ""
                                    if (msg.contains("ENOSPC", ignoreCase = true) || msg.contains("No space left", ignoreCase = true)) {
                                        throw IOException("Disk Full: $msg", e)
                                    }
                                    throw e
                                }
                                offset += read

                                val currentProgress = transferProgress(offset, totalSize)

                                val currentTime = System.currentTimeMillis()
                                val timeElapsed = currentTime - lastProgressTime >= 250

                                // Calculate download speed every 1 second
                                if (currentTime - speedLastTime >= 1000) {
                                    val bytesDiff = offset - speedLastBytes
                                    val timeDiff = currentTime - speedLastTime
                                    if (timeDiff > 0) {
                                        val bytesPerSec = (bytesDiff * 1000f) / timeDiff
                                        currentSpeedBytesPerSec = bytesPerSec.toLong()
                                        currentSpeedString = if (bytesPerSec >= 1024 * 1024) {
                                            "%.1f MB/s".format(bytesPerSec / (1024f * 1024f))
                                        } else {
                                            "%.0f KB/s".format(bytesPerSec / 1024f)
                                        }
                                    }
                                    speedLastTime = currentTime
                                    speedLastBytes = offset
                                }

                                val shouldUpdate = if (totalSize > 0) {
                                    (currentProgress - lastProgressSent >= 0.01f && timeElapsed) || (offset == totalSize)
                                } else {
                                    (offset - lastProgressUpdate > 1024 * 1024) && timeElapsed
                                }

                                 if (shouldUpdate) {
                                     if (!isPaused(download.id) && !isCancelled(download.id) && !isPutToQueue(download.id)) {
                                         val elapsedMs = SystemClock.elapsedRealtime() - transferStartedAt
                                         val remainingMs = if (currentProgress > 0f) {
                                             (elapsedMs * (1f - currentProgress) / currentProgress).toLong()
                                         } else {
                                             0L
                                         }
                                         val payload = if (progressMessage != null) {
                                             if (progressMessage.startsWith("downloading_video")) {
                                                 val parts = progressMessage.split("|")
                                                 val aSize = parts.getOrNull(1)?.toLongOrNull() ?: 0L
                                                 "downloading_video|$offset|$totalSize|$aSize|${currentSpeedString ?: ""}|$elapsedMs|$remainingMs"
                                             } else if (progressMessage.startsWith("downloading_audio")) {
                                                 val parts = progressMessage.split("|")
                                                 val vSize = parts.getOrNull(1)?.toLongOrNull() ?: 0L
                                                 "downloading_audio|$offset|$totalSize|$vSize|${currentSpeedString ?: ""}|$elapsedMs|$remainingMs"
                                             } else {
                                                 "downloading|${currentSpeedString ?: ""}|$elapsedMs|$remainingMs"
                                             }
                                         } else {
                                             "downloading|${currentSpeedString ?: ""}|$elapsedMs|$remainingMs"
                                         }
                                        repository.updateProgressAndMessage(download.id, currentProgress, payload)
                                    }
                                     val (displayedBytes, displayedTotal) = when {
                                         progressMessage?.startsWith("downloading_video") == true -> {
                                             val audioBytes = progressMessage.split("|").getOrNull(1)?.toLongOrNull() ?: 0L
                                             offset to (totalSize.coerceAtLeast(0L) + audioBytes)
                                         }
                                         progressMessage?.startsWith("downloading_audio") == true -> {
                                             val videoBytes = progressMessage.split("|").getOrNull(1)?.toLongOrNull() ?: 0L
                                             (videoBytes + offset) to (videoBytes + totalSize.coerceAtLeast(0L))
                                         }
                                         else -> {
                                             val size = if (totalSize > 0) totalSize else offset
                                             (currentProgress * size).toLong() to size
                                         }
                                     }
                                     activeProgress[download.id] = ActiveProgress(
                                         title = when {
                                             progressMessage?.startsWith("downloading_video") == true -> "Downloading video..."
                                             progressMessage?.startsWith("downloading_audio") == true -> "Downloading audio..."
                                             else -> download.title.ifEmpty { download.quality }
                                         },
                                         progress = currentProgress,
                                         bytesDownloaded = displayedBytes,
                                         totalBytes = displayedTotal,
                                         speedBytesPerSec = currentSpeedBytesPerSec,
                                         thumbnailUrl = download.thumbnailUrl
                                     )
                                    updateNotification()
                                    lastProgressSent = currentProgress
                                    lastProgressUpdate = offset
                                    lastProgressTime = currentTime
                                }
                            }
                        }
                    }

                    // Update offset from file in case stream closed early
                    val updatedOffset = tmpFile.length()
                    if (updatedOffset <= requestOffset) {
                        throw IOException("Download response made no forward progress")
                    }
                    offset = updatedOffset

                    // If server didn't support range (full response), we're done
                    if (!isRange) break
                }

                // Check if we completed successfully
                val finalSize = tmpFile.length()
                if (totalSize > 0 && finalSize == totalSize) {
                    return true
                }
                // Otherwise, retry (URL expired, 416, etc.) — continue outer while loop
                continue
            } catch (e: CancellationException) {
                return false
            } catch (e: Exception) {
                if (isPaused(download.id) || isCancelled(download.id) || isPutToQueue(download.id)) {
                    return false
                }
                // 6. Disk Full: Fail immediately if disk full exception caught
                if (BulkDownloadPolicy.isDiskFullError(e)) {
                    val outputDir = tmpFile.parentFile ?: getOutputDir(download)
                    val cause = e.message?.takeIf { it.isNotBlank() } ?: "Insufficient storage space"
                    val isActualEnospc = e.message?.contains("ENOSPC", ignoreCase = true) == true ||
                        e.message?.contains("No space left", ignoreCase = true) == true ||
                        e.cause?.message?.contains("ENOSPC", ignoreCase = true) == true ||
                        e.cause?.message?.contains("No space left", ignoreCase = true) == true
                    handleInsufficientStorage(
                        download = download,
                        outputDir = outputDir,
                        cause = cause,
                        retries = retries,
                        diskIsFull = isActualEnospc || outputDir.usableSpace < BulkDownloadPolicy.MIN_UNKNOWN_FILE_SPACE_BYTES
                    )
                    return false
                }

                if (retries < maxRetries) {
                    retries++
                    repository.updateRetryCount(download.id, retries)
                    kotlinx.coroutines.delay(1000L * retries)
                    continue
                }
                if (isAudioStream) {
                    throw e
                } else {
                    if (tmpFile.exists()) tmpFile.delete()
                    val outputDir = tmpFile.parentFile ?: return false
                    val audioFile = DownloadPathResolver.tempAudioFile(download, outputDir)
                    if (audioFile.exists()) audioFile.delete()

                    markDownloadFailed(download.id, e.message ?: "Download failed", retries)
                    return false
                }
            }
        }
        return false
    }

    private fun getStreamSize(url: String): Long {
        return try {
            val req = Request.Builder().url(url).head().build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    resp.header("Content-Length")?.toLongOrNull() ?: 0L
                } else 0L
            }
        } catch (e: Exception) {
            0L
        }
    }

    private fun getFileExtension(download: DownloadEntity): String {
        val isWebm = download.url.contains("webm", ignoreCase = true) ||
                     download.quality.contains("webm", ignoreCase = true) ||
                     download.quality.contains("vp9", ignoreCase = true) ||
                     download.quality.contains("vp09", ignoreCase = true) ||
                     download.quality.contains("opus", ignoreCase = true)
        return if (isWebm) "webm" else "mp4"
    }

    private suspend fun runFFmpegCommandWithProgress(
        command: String,
        downloadId: Long,
        durationSeconds: Long,
        startProgress: Float,
        endProgress: Float
    ): Boolean {
        return DownloadPathResolver.ffmpegMutex.withLock {
        val mergeStartedAt = SystemClock.elapsedRealtime()
        var lastStatsUpdateAt = 0L
        if (durationSeconds > 0) com.arthenica.ffmpegkit.FFmpegKitConfig.enableStatisticsCallback { stats ->
            val now = SystemClock.elapsedRealtime()
            if (now - lastStatsUpdateAt < 250L) return@enableStatisticsCallback
            lastStatsUpdateAt = now

            val timeInMs = stats.time
            val ffmpegProgress = (timeInMs / 1000f) / durationSeconds
            val boundedProgress = ffmpegProgress.coerceIn(0.0, 1.0).toFloat()
            val overallProgress = startProgress + boundedProgress * (endProgress - startProgress)
            val pct = (overallProgress * 100).toInt()
            val elapsedMs = now - mergeStartedAt
            val remainingMs = if (boundedProgress > 0f) {
                (elapsedMs * (1f - boundedProgress) / boundedProgress).toLong()
            } else {
                0L
            }
            val mergeTotalBytes = activeProgress[downloadId]?.totalBytes ?: 0L
            val mergeSpeedBytesPerSec = if (elapsedMs > 500 && mergeTotalBytes > 0L) {
                ((mergeTotalBytes * boundedProgress * 1000f) / elapsedMs).toLong()
            } else {
                0L
            }
            
            serviceScope.launch {
                if (!isPaused(downloadId) && !isCancelled(downloadId) && !isPutToQueue(downloadId)) {
                    repository.updateProgressAndMessage(downloadId, overallProgress, "merging|$pct|$elapsedMs|$remainingMs|$mergeSpeedBytesPerSec")
                    activeProgress[downloadId]?.let { progress ->
                        activeProgress[downloadId] = progress.copy(
                            progress = overallProgress,
                            bytesDownloaded = (overallProgress * progress.totalBytes).toLong(),
                            speedBytesPerSec = mergeSpeedBytesPerSec
                        )
                    }
                    updateNotification()
                }
            }
        }

        val completedSession = CompletableDeferred<com.arthenica.ffmpegkit.FFmpegSession>()
        val session = com.arthenica.ffmpegkit.FFmpegKit.executeAsync(command) { completedSession.complete(it) }
        val monitorJob = serviceScope.launch {
            while (isActive && !completedSession.isCompleted) {
                if (isPaused(downloadId) || isCancelled(downloadId) || isPutToQueue(downloadId)) {
                    com.arthenica.ffmpegkit.FFmpegKit.cancel(session.sessionId)
                    break
                }
                delay(100)
            }
        }
        try {
            val completed = completedSession.await()
            com.arthenica.ffmpegkit.ReturnCode.isSuccess(completed.returnCode)
        } finally {
            if (!completedSession.isCompleted) {
                com.arthenica.ffmpegkit.FFmpegKit.cancel(session.sessionId)
            }
            monitorJob.cancel()
            com.arthenica.ffmpegkit.FFmpegKitConfig.enableStatisticsCallback(null)
        }
        }
    }

    private suspend fun downloadFile(download: DownloadEntity) {
        // Pre-warm thumbnail cache asynchronously so the notification hot-path gets a cache hit
        prewarmThumbnail(download.thumbnailUrl, download.videoId)
        if (isPaused(download.id)) {
            updateDownloadStatus(download.id, DownloadStatus.PAUSED, download.progress)
            updateNotification(force = true)
            return
        }
        updateDownloadStatus(download.id, DownloadStatus.DOWNLOADING, download.progress)
        if (isPaused(download.id)) {
            updateDownloadStatus(download.id, DownloadStatus.PAUSED, download.progress)
            updateNotification(force = true)
            return
        }
        
        val outputDir = getOutputDir(download)
        outputDir.mkdirs()

        val preSpaceCheck = BulkDownloadPolicy.checkFileStorage(download.fileSizeBytes, outputDir.usableSpace)
        if (!preSpaceCheck.isSufficient) {
            handleInsufficientStorage(
                download = download,
                outputDir = outputDir,
                cause = preSpaceCheck.cause ?: "Insufficient storage space"
            )
            return
        }

        val tmpFile = DownloadPathResolver.tempVideoFile(download, outputDir)
        val audioFile = DownloadPathResolver.tempAudioFile(download, outputDir)
        
        val ext = getFileExtension(download)
        var videoDownloadCompleted = false

        var audioSize = 0L
        var preResolvedAudioUrl: String? = null
        if (download.format == "video_only") {
            try {
                val watchUrl = download.videoUrl ?: ("https://www.youtube.com/watch?v=" + download.videoId)
                val freshInfo = extractor.extractVideo(watchUrl)
                val isWebmVideo = ext.contains("webm", ignoreCase = true)
                val compatibleAudioStreams = freshInfo.streamSources
                    .filter { it.format == "audio" }
                    .filter {
                        val mime = it.mimeType.lowercase()
                        val codec = it.codec.lowercase()
                        if (isWebmVideo) {
                            mime.contains("webm") || mime.contains("ogg") || codec.contains("webm") || codec.contains("opus")
                        } else {
                            mime.contains("mp4") || mime.contains("m4a") || codec.contains("m4a") || codec.contains("aac")
                        }
                    }
                val audioStreamsToUse = if (compatibleAudioStreams.isNotEmpty()) compatibleAudioStreams else {
                    freshInfo.streamSources.filter { it.format == "audio" }
                }
                val audioStream = audioStreamsToUse
                    .maxByOrNull { it.quality.replace("kbps", "").toIntOrNull() ?: 0 }
                if (audioStream != null) {
                    preResolvedAudioUrl = audioStream.url
                    audioSize = audioStream.contentLength ?: 0L
                    if (audioSize <= 0L) {
                        withContext(Dispatchers.IO) {
                            audioSize = getStreamSize(audioStream.url)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("DownloadService", "Failed to pre-resolve audio size", e)
            }
        }

        if (download.format == "video_only" && tmpFile.exists() && download.fileSizeBytes > 0L && tmpFile.length() >= download.fileSizeBytes) {
            videoDownloadCompleted = true
        }

        // 12. Blank URL: Refresh the stream url proactively if downloadUrl is empty or blank
        var downloadUrl = download.url
        val isExpired = try {
            if (downloadUrl.contains("googlevideo.com") && downloadUrl.contains("expire=")) {
                val expireStr = android.net.Uri.parse(downloadUrl).getQueryParameter("expire")
                val expireEpoch = expireStr?.toLongOrNull() ?: 0L
                expireEpoch > 0 && expireEpoch < System.currentTimeMillis() / 1000
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }

        if (downloadUrl.isBlank() || isExpired) {
            try {
                val watchUrl = download.videoUrl ?: ("https://www.youtube.com/watch?v=" + download.videoId)
                val freshInfo = extractor.extractVideo(watchUrl)
                val matchingStream = freshInfo.streamSources.find {
                    it.format == download.format &&
                        (it.quality == download.quality ||
                            "${it.quality} (${it.codec})" == download.quality)
                }
                if (matchingStream != null) {
                    downloadUrl = matchingStream.url
                    repository.updateUrl(download.id, downloadUrl)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("DownloadService", "Proactive URL refresh failed, will retry on 403", e)
            }
        }

        // Step 1: Download video (or primary stream)
        val videoSuccess = if (videoDownloadCompleted) true else {
            downloadUrlToFile(
                download = download,
                url = downloadUrl,
                tmpFile = tmpFile,
                startProgress = 0.0f,
                endProgress = 1.0f,
                progressMessage = if (download.format == "video_only") "downloading_video|$audioSize" else null,
                isAudioStream = false
            ) {
                val freshInfo = extractor.extractVideo(download.videoUrl ?: ("https://www.youtube.com/watch?v=" + download.videoId))
                val matchingStream = freshInfo.streamSources.find {
                    it.format == download.format &&
                        (it.quality == download.quality ||
                            "${it.quality} (${it.codec})" == download.quality)
                }
                matchingStream?.url
            }
        }

        // 11. Stuck Downloading: Call repository.markFailed(...) when downloadFile returns early on videoSuccess failures.
        if (!videoSuccess) {
            if (diskFullFailedIds.remove(download.id)) {
                return
            }
            if (!isPaused(download.id) && !isCancelled(download.id) && !isPutToQueue(download.id)) {
                if (tmpFile.exists()) tmpFile.delete()
                if (audioFile.exists()) audioFile.delete()
                markDownloadFailed(download.id, "Video download failed", 0)
            }
            return
        }

        val outputFile = DownloadPathResolver.outputFile(download, outputDir, ext)

        // Step 2: Download and merge audio if video_only
        if (download.format == "video_only") {
            val isWebmVideo = ext.contains("webm", ignoreCase = true)
            var audioSuccess = false
            var audioRetries = 0
            val maxAudioRetries = 3

            while (audioRetries <= maxAudioRetries) {
                // 13. Stale Audio: Delete audioFile at the start of each audio retry loop in downloadFile.
                if (audioRetries > 0 && audioFile.exists()) {
                    audioFile.delete()
                }

                if (isPaused(download.id) || isCancelled(download.id) || isPutToQueue(download.id)) {
                    return
                }
                try {
                    val audioUrlToUse = if (audioRetries == 0 && preResolvedAudioUrl != null) {
                        preResolvedAudioUrl
                    } else {
                        val freshInfo = extractor.extractVideo(download.videoUrl ?: ("https://www.youtube.com/watch?v=" + download.videoId))
                        val compatibleAudioStreams = freshInfo.streamSources
                            .filter { it.format == "audio" }
                            .filter {
                                val mime = it.mimeType.lowercase()
                                val codec = it.codec.lowercase()
                                if (isWebmVideo) {
                                    mime.contains("webm") || mime.contains("ogg") || codec.contains("webm") || codec.contains("opus")
                                } else {
                                    mime.contains("mp4") || mime.contains("m4a") || codec.contains("m4a") || codec.contains("aac")
                                }
                            }
                        val audioStreamsToUse = if (compatibleAudioStreams.isNotEmpty()) compatibleAudioStreams else {
                            freshInfo.streamSources.filter { it.format == "audio" }
                        }
                        val audioStream = audioStreamsToUse
                            .maxByOrNull { it.quality.replace("kbps", "").toIntOrNull() ?: 0 }

                        if (audioStream != null) {
                            audioSize = audioStream.contentLength ?: 0L
                            if (audioSize <= 0L) {
                                withContext(Dispatchers.IO) {
                                    audioSize = getStreamSize(audioStream.url)
                                }
                            }
                            audioStream.url
                        } else {
                            throw IOException("No audio stream found for merging")
                        }
                    }

                    val audioSpaceCheck = BulkDownloadPolicy.checkFileStorage(audioSize, outputDir.usableSpace)
                    if (!audioSpaceCheck.isSufficient) {
                        handleInsufficientStorage(
                            download = download,
                            outputDir = outputDir,
                            cause = audioSpaceCheck.cause ?: "Insufficient storage space"
                        )
                        return
                    }

                    val transferStart = if (audioSize > 0L) {
                        tmpFile.length().toFloat() / (tmpFile.length() + audioSize)
                    } else {
                        0f
                    }
                    repository.updateProgressAndMessage(download.id, transferStart, "downloading_audio|0|$audioSize|${tmpFile.length()}|")
                    activeProgress[download.id] = ActiveProgress(
                        title = "Downloading audio...",
                        progress = transferStart,
                        bytesDownloaded = tmpFile.length(),
                        totalBytes = tmpFile.length() + audioSize,
                        thumbnailUrl = download.thumbnailUrl
                    )
                    updateNotification(force = true)

                    val downloadAudioSuccess = downloadUrlToFile(
                        download = download,
                        url = audioUrlToUse,
                        tmpFile = audioFile,
                        startProgress = transferStart,
                        endProgress = 1.0f,
                        progressMessage = "downloading_audio|${tmpFile.length()}",
                        isAudioStream = true
                    ) {
                        val freshAudioInfo = extractor.extractVideo(download.videoUrl ?: ("https://www.youtube.com/watch?v=" + download.videoId))
                        val compatibleFreshAudioStreams = freshAudioInfo.streamSources
                            .filter { it.format == "audio" }
                            .filter {
                                val mime = it.mimeType.lowercase()
                                val codec = it.codec.lowercase()
                                if (isWebmVideo) {
                                    mime.contains("webm") || mime.contains("ogg") || codec.contains("webm") || codec.contains("opus")
                                } else {
                                    mime.contains("mp4") || mime.contains("m4a") || codec.contains("m4a") || codec.contains("aac")
                                }
                            }
                        val freshAudioStreamsToUse = if (compatibleFreshAudioStreams.isNotEmpty()) compatibleFreshAudioStreams else {
                            freshAudioInfo.streamSources.filter { it.format == "audio" }
                        }
                        val freshAudioStream = freshAudioStreamsToUse
                            .maxByOrNull { it.quality.replace("kbps", "").toIntOrNull() ?: 0 }
                        freshAudioStream?.url
                    }

                    // 11. Stuck Downloading: Call repository.markFailed(...) when downloadFile returns early on downloadAudioSuccess failures.
                    if (!downloadAudioSuccess) {
                        if (diskFullFailedIds.remove(download.id)) {
                            return
                        }
                        if (!isPaused(download.id) && !isCancelled(download.id) && !isPutToQueue(download.id)) {
                            if (tmpFile.exists()) tmpFile.delete()
                            if (audioFile.exists()) audioFile.delete()
                            markDownloadFailed(download.id, "Audio download failed", audioRetries)
                        }
                        return
                    }

                    val mergeSpaceCheck = BulkDownloadPolicy.checkFileStorage(
                        tmpFile.length() + audioFile.length(),
                        outputDir.usableSpace
                    )
                    if (!mergeSpaceCheck.isSufficient) {
                        handleInsufficientStorage(
                            download = download,
                            outputDir = outputDir,
                            cause = mergeSpaceCheck.cause ?: "Insufficient storage space"
                        )
                        return
                    }

                    activeStartedAt[download.id] = SystemClock.elapsedRealtime()
                    repository.updateProgressAndMessage(download.id, 0f, "merging|0")
                    activeProgress[download.id] = ActiveProgress(
                        title = "Merging video & audio...",
                        progress = 0f,
                        bytesDownloaded = 0L,
                        totalBytes = tmpFile.length() + audioFile.length(),
                        thumbnailUrl = download.thumbnailUrl
                    )
                    updateNotification(force = true)

                    android.util.Log.d("DownloadService", "Bypassing native MediaMuxer merge. Trying fast FFmpeg stream copy...")
                    val ffmpegCommandCopy = "-y -i \"${tmpFile.absolutePath}\" -i \"${audioFile.absolutePath}\" -c:v copy -c:a copy \"${outputFile.absolutePath}\""
                    
                    val durationSeconds = withContext(Dispatchers.IO) {
                        videoDao.getVideoById(download.videoId)?.durationSeconds ?: 0L
                    }

                    var ffmpegSuccess = runFFmpegCommandWithProgress(
                        command = ffmpegCommandCopy,
                        downloadId = download.id,
                        durationSeconds = durationSeconds,
                        startProgress = 0f,
                        endProgress = 1.00f
                    )

                    if (!ffmpegSuccess && !isPaused(download.id) && !isCancelled(download.id) && !isPutToQueue(download.id)) {
                        android.util.Log.d("DownloadService", "FFmpeg copy merge failed. Falling back to transcoding...")
                        val audioCodec = if (ext.contains("webm", ignoreCase = true)) "opus" else "aac"
                        val ffmpegCommandTranscode = "-y -i \"${tmpFile.absolutePath}\" -i \"${audioFile.absolutePath}\" -c:v copy -c:a $audioCodec \"${outputFile.absolutePath}\""
                        ffmpegSuccess = runFFmpegCommandWithProgress(
                            command = ffmpegCommandTranscode,
                            downloadId = download.id,
                            durationSeconds = durationSeconds,
                            startProgress = 0f,
                            endProgress = 1.00f
                        )
                    }

                    if (ffmpegSuccess && !isPaused(download.id) && !isCancelled(download.id) && !isPutToQueue(download.id)) {
                        tmpFile.delete()
                        audioFile.delete()
                        audioSuccess = true
                        break
                    } else {
                        if (isPaused(download.id) || isCancelled(download.id) || isPutToQueue(download.id)) {
                            return
                        }
                        throw IOException("Both native MediaMuxer and FFmpegKit merging failed")
                    }
                } catch (e: CancellationException) {
                    return
                } catch (e: Throwable) {
                    if (BulkDownloadPolicy.isDiskFullError(e)) {
                        val cause = e.message?.takeIf { it.isNotBlank() } ?: "Insufficient storage space"
                        handleInsufficientStorage(
                            download = download,
                            outputDir = outputDir,
                            cause = cause,
                            retries = audioRetries,
                            diskIsFull = true
                        )
                        return
                    }
                    android.util.Log.e("DownloadService", "Audio download/merge attempt $audioRetries failed", e)
                    audioRetries++
                    if (audioRetries > maxAudioRetries) {
                        // 5. File Leaks: Delete tmpFile and audioFile in markFailed paths.
                        if (audioFile.exists()) audioFile.delete()
                        if (tmpFile.exists()) tmpFile.delete()
                        if (outputFile.exists()) outputFile.delete()
                        markDownloadFailed(download.id, e.message ?: "Audio download/merge failed", audioRetries)
                        return
                    }
                    kotlinx.coroutines.delay(2000)
                }
            }
            if (!audioSuccess) return
        } else {
            if (!tmpFile.renameTo(outputFile)) {
                try {
                    tmpFile.copyTo(outputFile, overwrite = true)
                    tmpFile.delete()
                } catch (e: Exception) {
                    // 5. File Leaks: Delete tmpFile and audioFile in markFailed paths.
                    if (tmpFile.exists()) tmpFile.delete()
                    if (audioFile.exists()) audioFile.delete()
                    markDownloadFailed(download.id, "Failed to move temp file: ${e.message}", 0)
                    return
                }
            }
        }

        markDownloadCompleted(download.id, outputFile.length(), outputFile.absolutePath)
        activeProgress.remove(download.id)
        updateNotification(force = true)

        // RECOMPUTE localFilePath policy: prefer video/video_only over audio_extracted
        val completedDownloads = repository.getLocalDownloadsForVideo(download.videoId)
        val bestVideoPath = completedDownloads
            .filter { it.filePath.isNotEmpty() && File(it.filePath).exists() }
            .sortedBy {
                when (it.format) {
                    "video" -> 0
                    "video_only" -> 1
                    "audio_extracted" -> 2
                    else -> 3
                }
            }
            .firstOrNull()?.filePath ?: ""

        // Update or create VideoEntity
        val existing = videoDao.getVideoById(download.videoId)
        if (existing == null) {
            videoDao.insert(
                VideoEntity(
                    id = download.videoId,
                    title = download.title.ifEmpty { download.quality },
                    channelName = "",
                    durationSeconds = 0L,
                    thumbnailUrl = download.thumbnailUrl,
                    localFilePath = bestVideoPath,
                    downloadedAt = System.currentTimeMillis()
                )
            )
        } else {
            videoDao.update(existing.copy(
                localFilePath = bestVideoPath,
                downloadedAt = System.currentTimeMillis()
            ))
        }
    }

      private fun isPaused(id: Long): Boolean = pauseFlags[id] == true
  
      private fun isCancelled(id: Long): Boolean = cancelFlags[id] == true

      private fun isPutToQueue(id: Long): Boolean = putToQueueFlags[id] == true

      private fun currentProgress(id: Long): Float? =
          activeProgress[id]?.progress
  
      private suspend fun pauseDownload(id: Long) {
          try {
              pauseFlags[id] = true
              // Capture in-memory progress before job cancellation clears it
              val progressAtPause = currentProgress(id)
              val activeSnapshot = activeProgress[id]
              val hasOtherActive = activeProgress.keys.any {
                  it != id && !isPaused(it) && !isCancelled(it) && !isPutToQueue(it)
              }
              if (activeSnapshot != null && !hasOtherActive) {
                  showPausedNotification(
                      downloadId = id,
                      title = activeSnapshot.title,
                      progress = progressAtPause ?: 0f,
                      totalBytes = activeSnapshot.totalBytes,
                      thumbnailUrl = activeSnapshot.thumbnailUrl
                  )
              }
              val job = activeJobs[id]
              activeCalls[id]?.cancel()
              job?.cancelAndJoin()

              val download = repository.getDownloadById(id) ?: return
              val effectiveProgress = progressAtPause ?: download.progress
              if (!hasOtherActive && activeSnapshot == null) {
                  showPausedNotification(
                      downloadId = id,
                      title = download.title.ifEmpty { download.quality },
                      progress = effectiveProgress,
                      totalBytes = download.fileSizeBytes,
                      thumbnailUrl = download.thumbnailUrl
                  )
              }
              updateDownloadStatus(id, DownloadStatus.PAUSED, effectiveProgress)
          } finally {
              updateNotification(force = true)
              processQueue()
          }
      }

      private suspend fun putDownloadingToQueue(id: Long) {
          putToQueueFlags[id] = true
          val job = activeJobs[id]
          if (job != null) {
              activeCalls[id]?.cancel()
              job.cancel()
          } else {
              val download = repository.getDownloadById(id) ?: return
              updateDownloadStatus(id, DownloadStatus.QUEUED, download.progress)
              withContext(Dispatchers.Main) {
                  putToQueueFlags.remove(id)
                  processQueue()
              }
          }
      }

      private suspend fun resumeDownload(id: Long) {
          var startedExtraction = false
          try {
              pauseFlags.remove(id)
              cancelFlags.remove(id)
              pausedDownloads.remove(id)
              val download = repository.getDownloadById(id) ?: return
              if (download.status == DownloadStatus.PAUSED || download.status == DownloadStatus.QUEUED) {
                  if (download.status == DownloadStatus.PAUSED) {
                      updateDownloadStatus(id, DownloadStatus.QUEUED, download.progress)
                  }
                  if (download.format == "audio_extracted") {
                      startedExtraction = true
                      startAudioExtraction(id)
                  }
              }
          } finally {
              if (!startedExtraction) {
                  processQueue()
              }
          }
      }

        private suspend fun cancelDownload(id: Long) {
            var delegatedToDelete = false
            try {
                cancelFlags[id] = true
                pauseFlags.remove(id)
                val download = repository.getDownloadById(id)
                if (download == null) {
                    pausedDownloads.remove(id)
                    cancelFlags.remove(id)
                    return
                }
                if (download.format == "audio_extracted") {
                    // Source media remains available, so discard canceled extraction state and output.
                    delegatedToDelete = true
                    deleteDownload(id, deleteFiles = true)
                    return
                }
                activeCalls[id]?.cancel()
                activeJobs[id]?.cancelAndJoin()
                if (download.filePath.isNotEmpty()) {
                    File(download.filePath).delete()
                }
                val outputDir = getOutputDir(download)
                DownloadPathResolver.deleteOwnedFiles(download, outputDir, listOf("mp4", "webm", "m4a", "ogg", "mp3"))

                updateDownloadStatus(id, DownloadStatus.CANCELED, download.progress)
                pausedDownloads.remove(id)
            } finally {
                if (!delegatedToDelete) {
                    updateNotification(force = true)
                    processQueue()
                }
            }
        }

       private suspend fun restartDownload(id: Long) {
            pendingRestartIds.add(id)
            try {
                cancelFlags.remove(id)
                pauseFlags.remove(id)
                putToQueueFlags.remove(id)
                activeCalls[id]?.cancel()
                activeJobs[id]?.cancelAndJoin()
                activeJobs.remove(id)
                activeCalls.remove(id)
                activeProgress.remove(id)
                activeStartedAt.remove(id)

                val download = repository.getDownloadById(id) ?: return
                val outputDir = getOutputDir(download)
                DownloadPathResolver.deleteOwnedFiles(download, outputDir, listOf("mp4", "webm", "m4a", "ogg", "mp3"))
                repository.update(
                    download.copy(
                        status = DownloadStatus.QUEUED,
                        progress = 0f,
                        errorMessage = null,
                        retryCount = 0,
                        fileSizeBytes = 0L
                    )
                )
                pausedDownloads.remove(id)
            } catch (e: Exception) {
                android.util.Log.e("DownloadService", "Failed to restart download $id", e)
                markDownloadFailed(id, e.message ?: "Restart failed", 0)
            } finally {
                pendingRestartIds.remove(id)
                processQueue()
            }
        }

        private suspend fun deleteDownload(id: Long, deleteFiles: Boolean) {
            try {
                cancelFlags[id] = true
                pauseFlags.remove(id)
                activeCalls[id]?.cancel()
                activeJobs[id]?.cancel()
                activeJobs[id]?.join()

                val download = repository.getDownloadById(id) ?: return
                val outputDir = getOutputDir(download)
                if (deleteFiles) {
                    if (download.filePath.isNotEmpty()) File(download.filePath).delete()
                    DownloadPathResolver.deleteOwnedFiles(
                        download,
                        outputDir,
                        listOf("mp4", "webm", "m4a", "ogg", "mp3")
                    )
                } else {
                    DownloadPathResolver.tempVideoFile(download, outputDir).delete()
                    DownloadPathResolver.tempAudioFile(download, outputDir).delete()
                }

                repository.delete(download)

                val video = videoDao.getVideoById(download.videoId)
                if (video != null) {
                    val bestPath = repository.getLocalDownloadsForVideo(download.videoId)
                        .filter { it.filePath.isNotEmpty() && File(it.filePath).exists() }
                        .sortedBy {
                            when (it.format) {
                                "video" -> 0
                                "video_only" -> 1
                                "audio_extracted" -> 2
                                else -> 3
                            }
                        }
                        .firstOrNull()?.filePath ?: ""
                    videoDao.update(video.copy(localFilePath = bestPath))
                }
            } finally {
                pausedDownloads.remove(id)
                cancelFlags.remove(id)
                activeCalls.remove(id)
                activeProgress.remove(id)
                activeStartedAt.remove(id)
                updateNotification(force = true)
                processQueue()
            }
        }

        private suspend fun startAudioExtraction(id: Long) {
            var jobStarted = false
            try {
                if (isPaused(id) || isCancelled(id)) return
                val extraction = repository.getDownloadById(id) ?: return
                if (extraction.format != "audio_extracted" || extraction.status != DownloadStatus.QUEUED) return
                if (activeJobs.containsKey(id)) return

                cancelFlags.remove(id)
                putToQueueFlags.remove(id)
                val extractionStartedAt = SystemClock.elapsedRealtime()
                activeStartedAt[id] = extractionStartedAt
                activeProgress[id] = ActiveProgress(
                    title = "Extracting audio...",
                    progress = extraction.progress,
                    bytesDownloaded = (extraction.progress * extraction.fileSizeBytes).toLong(),
                    totalBytes = extraction.fileSizeBytes,
                    thumbnailUrl = extraction.thumbnailUrl
                )
                prewarmThumbnail(extraction.thumbnailUrl)
                updateNotification(force = true)

                val source = repository.getLocalDownloadsForVideo(extraction.videoId)
                    .firstOrNull {
                        it.format != "audio_extracted" &&
                            it.filePath.isNotEmpty() &&
                            File(it.filePath).exists()
                    }
                if (source == null) {
                    activeProgress.remove(id)
                    activeStartedAt.remove(id)
                    markDownloadFailed(id, "Source media file is missing", 0)
                    updateNotification(force = true)
                    return
                }
                if (isPaused(id) || isCancelled(id)) {
                    activeProgress.remove(id)
                    activeStartedAt.remove(id)
                    return
                }

                val sourceSize = source.fileSizeBytes.takeIf { it > 0L } ?: File(source.filePath).length()
                activeProgress[id] = ActiveProgress(
                    title = "Extracting audio...",
                    progress = extraction.progress,
                    bytesDownloaded = (extraction.progress * sourceSize).toLong(),
                    totalBytes = sourceSize,
                    thumbnailUrl = source.thumbnailUrl ?: extraction.thumbnailUrl
                )
                prewarmThumbnail(source.thumbnailUrl)
                updateDownloadStatus(id, DownloadStatus.DOWNLOADING, extraction.progress)
                updateNotification(force = true)
                // Register lazy job before it can complete, so restart cannot retain a stale job entry.
                val job = serviceScope.launch(start = CoroutineStart.LAZY) {
                    try {
                        val result = audioExtractor.extractAudio(extraction, source.filePath) { progress ->
                            if (isPaused(id) || isCancelled(id) || isPutToQueue(id)) {
                                return@extractAudio
                            }
                            val elapsedMs = SystemClock.elapsedRealtime() - extractionStartedAt
                            val remainingMs = if (progress > 0f) {
                                (elapsedMs * (1f - progress) / progress).toLong()
                            } else {
                                0L
                            }
                            activeProgress[id] = ActiveProgress(
                                title = "Extracting audio...",
                                progress = progress,
                                bytesDownloaded = (progress * sourceSize).toLong(),
                                totalBytes = sourceSize,
                                thumbnailUrl = source.thumbnailUrl ?: extraction.thumbnailUrl
                            )
                            repository.updateProgressAndMessage(
                                id,
                                progress,
                                "extracting|$elapsedMs|$remainingMs"
                            )
                            updateNotification()
                        }
                        if (result.success) {
                            markDownloadCompleted(id, File(result.outputPath).length(), result.outputPath)
                        } else {
                            markDownloadFailed(id, result.errorMessage ?: "Extraction failed", 0)
                        }
                    } catch (e: CancellationException) {
                        withContext(NonCancellable) {
                            val progress = currentProgress(id) ?: extraction.progress
                            when {
                                isPaused(id) -> updateDownloadStatus(id, DownloadStatus.PAUSED, progress)
                                isPutToQueue(id) -> updateDownloadStatus(id, DownloadStatus.QUEUED, progress)
                                else -> updateDownloadStatus(id, DownloadStatus.CANCELED, progress)
                            }
                        }
                        throw e
                    } catch (e: Throwable) {
                        markDownloadFailed(id, e.message ?: "Extraction failed", 0)
                    } finally {
                        withContext(NonCancellable) {
                            activeJobs.remove(id)
                            activeProgress.remove(id)
                            activeStartedAt.remove(id)
                            activeCalls.remove(id)
                            updateNotification(force = true)
                            processQueue()
                        }
                    }
                }
                activeJobs[id] = job
                job.start()
                jobStarted = true
            } finally {
                pendingExtractionIds.remove(id)
                if (!jobStarted) {
                    updateNotification()
                    processQueue()
                }
            }
        }

       private suspend fun pauseAllDownloads() {
           val downloading = repository.getDownloadsByStatus(DownloadStatus.DOWNLOADING).first()
               .filter { it.format != "audio_extracted" }
           val queued = repository.getDownloadsByStatus(DownloadStatus.QUEUED).first()
               .filter { it.format != "audio_extracted" }
           
           downloading.forEach { pauseFlags[it.id] = true }
           queued.forEach { pauseFlags[it.id] = true }
           
           downloading.forEach {
               activeCalls[it.id]?.cancel()
               activeJobs[it.id]?.cancelAndJoin()
           }
           
           downloading.forEach { updateDownloadStatus(it.id, DownloadStatus.PAUSED, currentProgress(it.id) ?: it.progress) }
           queued.forEach { updateDownloadStatus(it.id, DownloadStatus.PAUSED, it.progress) }
           
           updateNotification(force = true)
           processQueue()
       }

       private suspend fun resumeAllDownloads() {
           val paused = pausedDownloads.values.toList() // In-memory cache
           paused.forEach { download ->
               pauseFlags.remove(download.id)
               updateDownloadStatus(download.id, DownloadStatus.QUEUED, download.progress)
           }
           processQueue()
       }

       private suspend fun cancelAllDownloads() {
           val downloading = repository.getDownloadsByStatus(DownloadStatus.DOWNLOADING).first()
               .filter { it.format != "audio_extracted" }
           val queued = repository.getDownloadsByStatus(DownloadStatus.QUEUED).first()
               .filter { it.format != "audio_extracted" }
           val paused = pausedDownloads.values.toList() // In-memory cache
           
           val all = downloading + queued + paused
           all.forEach { download ->
               cancelFlags[download.id] = true
               pauseFlags.remove(download.id)
           }
           
           all.forEach {
               activeCalls[it.id]?.cancel()
               activeJobs[it.id]?.cancelAndJoin()
           }
           
           all.forEach { download ->
               if (download.filePath.isNotEmpty()) {
                   File(download.filePath).delete()
               }
                 val outputDir = getOutputDir(download)
                 DownloadPathResolver.deleteOwnedFiles(download, outputDir, listOf("mp4", "webm", "m4a", "ogg", "mp3"))

                updateDownloadStatus(download.id, DownloadStatus.CANCELED, download.progress)
           }
           updateNotification(force = true)
           processQueue()
       }
 
      private fun createNotificationChannel() {
          val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
              .setName("Downloads")
              .build()
          NotificationManagerCompat.from(this).createNotificationChannel(channel)
      }
 
     private fun perDownloadRequestCode(base: Int, downloadId: Long): Int =
         base + (downloadId.coerceAtLeast(0L) % 10_000L).toInt()

     private fun downloadsContentIntent(): PendingIntent = PendingIntent.getActivity(
         this,
         REQUEST_CODE_CONTENT,
         Intent(this, MainActivity::class.java).apply {
             flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
             action = "com.example.medianest.ACTION_NAVIGATE_DOWNLOADS"
         },
         PendingIntent.FLAG_IMMUTABLE
     )

     private fun serviceActionPendingIntent(
         action: String,
         requestCode: Int,
         downloadId: Long? = null
     ): PendingIntent {
         val intent = Intent(this, DownloadService::class.java).apply {
             this.action = action
             if (downloadId != null) {
                 putExtra(EXTRA_DOWNLOAD_ID, downloadId)
             }
         }
         return servicePendingIntent(
             this,
             requestCode,
             intent,
             PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
         )
     }

     private fun restartConfirmPendingIntent(requestCode: Int, downloadId: Long): PendingIntent {
         val intent = Intent(this, MainActivity::class.java).apply {
             action = "com.example.medianest.ACTION_CONFIRM_RESTART"
             putExtra("download_id", downloadId)
             flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
         }
         return PendingIntent.getActivity(
             this,
             requestCode,
             intent,
             PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
         )
     }

     private fun baseNotificationBuilder(title: String): NotificationCompat.Builder =
         NotificationCompat.Builder(this, CHANNEL_ID)
             .setContentTitle(title)
             .setSmallIcon(android.R.drawable.stat_sys_download)
             .setOngoing(true)
             .setOnlyAlertOnce(true)
             .setContentIntent(downloadsContentIntent())

     private fun NotificationCompat.Builder.applyContentAndStyle(
         contentText: String?,
         thumbnail: Bitmap? = null
     ): NotificationCompat.Builder {
         if (!contentText.isNullOrBlank()) {
             setContentText(contentText)
             if (contentText.contains('\n')) {
                 setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
             }
         }
         if (thumbnail != null) {
             setLargeIcon(thumbnail)
         }
         return this
     }

     private fun prewarmThumbnail(url: String?, videoId: String? = null) {
         val key = url?.takeIf { it.isNotBlank() }
         if (key != null && thumbnailCache.getCachedThumbnail(key) != null) return
         val dedupeKey = key ?: videoId?.takeIf { it.isNotBlank() } ?: return
         if (!attemptedThumbnails.add(dedupeKey)) return
         serviceScope.launch {
             val bitmap = loadThumbnail(key, videoId)
             if (bitmap != null) {
                 updateNotification(force = true)
             }
         }
     }

     private fun buildNotification(progress: Int, max: Int, downloadId: Long? = null): Notification {
         val title = if (max > 0) "Downloading $progress of $max" else "Preparing download…"
         val builder = baseNotificationBuilder(title)
             .setProgress(max, progress, max == 0)
         if (downloadId != null && downloadId != -1L) {
             builder
                 .addAction(
                     android.R.drawable.ic_media_pause,
                     "Pause",
                     serviceActionPendingIntent(
                         ACTION_PAUSE,
                         perDownloadRequestCode(REQUEST_CODE_PAUSE_BASE, downloadId),
                         downloadId
                     )
                 )
                 .addAction(
                     android.R.drawable.ic_menu_close_clear_cancel,
                     "Cancel",
                     serviceActionPendingIntent(
                         ACTION_CANCEL,
                         perDownloadRequestCode(REQUEST_CODE_CANCEL_BASE, downloadId),
                         downloadId
                     )
                 )
         } else {
             builder
                 .addAction(
                     android.R.drawable.ic_media_pause,
                     "Pause All",
                     serviceActionPendingIntent(ACTION_PAUSE_ALL, REQUEST_CODE_PAUSE_ALL)
                 )
                 .addAction(
                     android.R.drawable.ic_menu_close_clear_cancel,
                     "Cancel All",
                     serviceActionPendingIntent(ACTION_CANCEL_ALL, REQUEST_CODE_CANCEL_ALL)
                 )
         }
         return builder.build()
     }

      private fun formatTransferDuration(durationMs: Long): String {
          val seconds = (durationMs / 1000L).coerceAtLeast(0L)
          val minutes = seconds / 60L
          return if (minutes > 0L) "${minutes}m ${seconds % 60L}s" else "${seconds}s"
      }

      private fun compactDuration(ms: Long): String {
          val seconds = (ms / 1000L).coerceAtLeast(0L)
          if (seconds <= 0L) return "0s"
          if (seconds < 60L) return "${seconds}s"
          val minutes = seconds / 60L
          if (minutes < 60L) return "%dm%02ds".format(minutes, seconds % 60L)
          val hours = minutes / 60L
          return "%dh%02dm".format(hours, minutes % 60L)
      }

      private fun formatSpeed(bytesPerSec: Long): String {
          if (bytesPerSec <= 0L) return ""
          return if (bytesPerSec >= 1024 * 1024) {
              "%.1f MB/s".format(bytesPerSec / (1024f * 1024f))
          } else {
              "%.0f KB/s".format(bytesPerSec / 1024f)
          }
      }

      private suspend fun loadThumbnail(thumbnailUrl: String?, videoId: String? = null): Bitmap? {
          val key = thumbnailUrl?.takeIf { it.isNotBlank() }
          // Cache hit: return synchronously - never blocks the caller
          if (key != null) {
              thumbnailCache.getCachedThumbnail(key)?.let { return it }
          }
          return withContext(Dispatchers.IO) {
              try {
                  val persistedFile = offlineArtworkStore.resolveOfflineFile(key, videoId)
                  if (persistedFile != null) {
                      val bitmap = offlineArtworkStore.decodeBitmap(persistedFile)
                      if (bitmap != null) {
                          if (key != null) thumbnailCache.putCachedThumbnail(key, bitmap)
                          return@withContext bitmap
                      }
                  }
                  if (key == null) return@withContext null
                  val request = Request.Builder().url(key).build()
                  val response = okHttpClient.newCall(request).execute()
                  response.use {
                      if (!it.isSuccessful || it.body == null) return@withContext null
                      val bytes = it.body!!.bytes()
                      offlineArtworkStore.saveBytes(bytes, key, videoId)
                      val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                      thumbnailCache.putCachedThumbnail(key, bitmap)
                      bitmap
                  }
              } catch (e: Exception) {
                  null
              }
          }
      }

      private fun transferTiming(startedAt: Long?, progress: Int): String {
          if (startedAt == null) return ""
          val elapsedMs = SystemClock.elapsedRealtime() - startedAt
          val remainingMs = if (progress > 0) elapsedMs * (100L - progress) / progress else 0L
          return buildString {
              append(compactDuration(elapsedMs))
              if (remainingMs > 0L) append(" \u00b7 ${compactDuration(remainingMs)} left")
          }
      }

      private suspend fun updateNotification(force: Boolean = false) {
         // 8. Zombie Notification: Check serviceScope.isActive in updateNotification()
         if (!serviceScope.isActive || !isForeground) return

         notificationMutex.withLock {
             if (!serviceScope.isActive) return@withLock

             val paused = pausedDownloads.values.toList() // 9. SQLite Hammering: Cache the paused count in memory

             // Filter out downloads flagged for pause/cancel/queue but not yet cleaned up
             val reallyActive = activeProgress.filterKeys { id ->
                 !isPaused(id) && !isCancelled(id) && !isPutToQueue(id)
             }

             val realJobIds = activeJobs.keys.filter { id ->
                 !isPaused(id) && !isCancelled(id) && !isPutToQueue(id)
             }
             val hasRealJobs = realJobIds.isNotEmpty() || pendingExtractionIds.isNotEmpty() || pendingRestartIds.isNotEmpty()
             val singlePreparingId = when {
                 realJobIds.size == 1 -> realJobIds.first()
                 realJobIds.isEmpty() && pendingExtractionIds.size == 1 && pendingRestartIds.isEmpty() ->
                     pendingExtractionIds.first()
                 else -> null
             }

             if (reallyActive.isEmpty() && paused.isEmpty() && !hasRealJobs) {
                 try {
                     NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID)
                 } catch (_: SecurityException) {}
                 lastNotificationStateKey = "idle_cancelled"
                 return@withLock
             }

             val stateKey = when {
                 reallyActive.isEmpty() && paused.isEmpty() && hasRealJobs ->
                     "preparing:${singlePreparingId ?: "multi"}"
                 reallyActive.isEmpty() && paused.size == 1 -> {
                     val d = paused.first()
                     val hasThumb = thumbnailCache.getCachedThumbnail(d.thumbnailUrl) != null
                     "paused_single:${d.id}:$hasThumb"
                 }
                 reallyActive.isEmpty() ->
                     "paused_multi:${paused.map { it.id }.sorted()}"
                 reallyActive.size == 1 -> {
                     val id = reallyActive.keys.first()
                     val active = reallyActive.values.first()
                     val hasThumb = thumbnailCache.getCachedThumbnail(active.thumbnailUrl) != null
                     "active_single:$id:${active.title}:$hasThumb"
                 }
                 else ->
                     "active_multi:${reallyActive.keys.sorted()}"
             }

             val now = SystemClock.elapsedRealtime()
             val stateChanged = stateKey != lastNotificationStateKey
             if (!force && !stateChanged && (now - lastNotificationUpdateAtMs) < MIN_NOTIFICATION_UPDATE_INTERVAL_MS) {
                 return@withLock
             }

             val notification = if (reallyActive.isEmpty()) {
                 if (paused.isEmpty()) {
                     val builder = baseNotificationBuilder("Preparing download\u2026")
                         .setProgress(0, 0, true)
                     if (singlePreparingId != null) {
                         builder
                             .addAction(
                                 android.R.drawable.ic_media_pause,
                                 "Pause",
                                 serviceActionPendingIntent(
                                     ACTION_PAUSE,
                                     perDownloadRequestCode(REQUEST_CODE_PAUSE_BASE, singlePreparingId),
                                     singlePreparingId
                                 )
                             )
                             .addAction(
                                 android.R.drawable.ic_menu_close_clear_cancel,
                                 "Cancel",
                                 serviceActionPendingIntent(
                                     ACTION_CANCEL,
                                     perDownloadRequestCode(REQUEST_CODE_CANCEL_BASE, singlePreparingId),
                                     singlePreparingId
                                 )
                             )
                     } else {
                         builder
                             .addAction(
                                 android.R.drawable.ic_media_pause,
                                 "Pause All",
                                 serviceActionPendingIntent(ACTION_PAUSE_ALL, REQUEST_CODE_PAUSE_ALL)
                             )
                             .addAction(
                                 android.R.drawable.ic_menu_close_clear_cancel,
                                 "Cancel All",
                                 serviceActionPendingIntent(ACTION_CANCEL_ALL, REQUEST_CODE_CANCEL_ALL)
                             )
                     }
                     builder.build()
                 } else if (paused.size == 1) {
                     val download = paused.first()
                     val pct = (download.progress * 100).toInt()
                     val downloadedMb = "%.1f".format((download.progress * download.fileSizeBytes) / (1024f * 1024f))
                     val totalMb = "%.1f".format(download.fileSizeBytes / (1024f * 1024f))
                     val contentText = if (download.fileSizeBytes > 0) {
                         "Paused \u00b7 $pct% (${downloadedMb}/${totalMb} MB)"
                     } else {
                         "Paused"
                     }

                     val pendingResume = serviceActionPendingIntent(
                         ACTION_RESUME,
                         perDownloadRequestCode(REQUEST_CODE_RESUME_BASE, download.id),
                         download.id
                     )
                     val pendingCancel = serviceActionPendingIntent(
                         ACTION_CANCEL,
                         perDownloadRequestCode(REQUEST_CODE_PAUSED_CANCEL_BASE, download.id),
                         download.id
                     )
                     val pendingRestart = restartConfirmPendingIntent(
                         perDownloadRequestCode(REQUEST_CODE_PAUSED_RESTART_BASE, download.id),
                         download.id
                     )

                     val thumbBitmap = thumbnailCache.getCachedThumbnail(download.thumbnailUrl)
                     if (thumbBitmap == null) {
                         prewarmThumbnail(download.thumbnailUrl)
                     }

                     baseNotificationBuilder(download.title.ifEmpty { download.quality })
                         .setProgress(100, pct, download.fileSizeBytes <= 0)
                         .applyContentAndStyle(contentText, thumbBitmap)
                         .addAction(android.R.drawable.ic_media_play, "Resume", pendingResume)
                         .addAction(android.R.drawable.ic_menu_revert, "Restart", pendingRestart)
                         .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", pendingCancel)
                         .build()
                 } else {
                     val pendingResumeAll = serviceActionPendingIntent(ACTION_RESUME_ALL, REQUEST_CODE_RESUME_ALL)
                     val pendingCancelAll = serviceActionPendingIntent(ACTION_CANCEL_ALL, REQUEST_CODE_CANCEL_ALL)

                     baseNotificationBuilder("Downloads paused")
                         .applyContentAndStyle("${paused.size} downloads paused")
                         .addAction(android.R.drawable.ic_media_play, "Resume All", pendingResumeAll)
                         .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel All", pendingCancelAll)
                         .build()
                 }
             } else if (reallyActive.size == 1) {
                 val downloadId = reallyActive.keys.first()
                 val active = reallyActive.values.first()
                 val pct = (active.progress.coerceIn(0f, 1f) * 100).toInt()
                 val downloadedMb = "%.1f".format(active.bytesDownloaded / (1024f * 1024f))
                 val totalMb = "%.1f".format(active.totalBytes / (1024f * 1024f))
                 val timing = transferTiming(activeStartedAt[downloadId], pct)

                 val pendingPause = serviceActionPendingIntent(
                     ACTION_PAUSE,
                     perDownloadRequestCode(REQUEST_CODE_PAUSE_BASE, downloadId),
                     downloadId
                 )
                 val pendingRestart = restartConfirmPendingIntent(
                     perDownloadRequestCode(REQUEST_CODE_RESTART_BASE, downloadId),
                     downloadId
                 )
                 val pendingCancel = serviceActionPendingIntent(
                     ACTION_CANCEL,
                     perDownloadRequestCode(REQUEST_CODE_CANCEL_BASE, downloadId),
                     downloadId
                 )

                 val speedText = formatSpeed(active.speedBytesPerSec)
                 val line1 = "$pct% \u2014 ${downloadedMb}/${totalMb} MB"
                 val line2 = (if (speedText.isNotEmpty()) speedText else "") +
                     (if (timing.isNotEmpty() && speedText.isNotEmpty()) " \u00b7 " else "") +
                     timing.trim()
                 val contentTextSingle = if (line2.isBlank()) line1 else "$line1\n$line2"

                 val thumbBitmap = thumbnailCache.getCachedThumbnail(active.thumbnailUrl)
                 if (thumbBitmap == null) {
                     prewarmThumbnail(active.thumbnailUrl)
                 }

                 baseNotificationBuilder(active.title)
                     .setProgress(100, pct, active.totalBytes <= 0)
                     .applyContentAndStyle(contentTextSingle, thumbBitmap)
                     .addAction(android.R.drawable.ic_media_pause, "Pause", pendingPause)
                     .addAction(android.R.drawable.ic_menu_revert, "Restart", pendingRestart)
                     .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", pendingCancel)
                     .build()
             } else {
                 var totalBytes: Long = 0
                 var downloadedBytes: Long = 0
                 var indeterminate = false
                 reallyActive.values.forEach {
                     if (it.totalBytes <= 0) {
                         indeterminate = true
                     }
                     totalBytes += it.totalBytes
                     downloadedBytes += it.bytesDownloaded
                 }
                 val pct = (reallyActive.values.map { it.progress }.average() * 100).toInt()
                 val downloadedMb = "%.1f".format(downloadedBytes / (1024f * 1024f))
                 val totalMb = "%.1f".format(totalBytes / (1024f * 1024f))
                 val timing = transferTiming(reallyActive.keys.mapNotNull { activeStartedAt[it] }.minOrNull(), pct)
                 val totalSpeed = reallyActive.values.sumOf { it.speedBytesPerSec }
                 val speedText = formatSpeed(totalSpeed)
                 val line1Multi = "$pct% \u2014 ${downloadedMb}/${totalMb} MB"
                 val line2Multi = (if (speedText.isNotEmpty()) "$speedText total" else "") +
                     (if (timing.isNotEmpty() && speedText.isNotEmpty()) " \u00b7 " else "") +
                     timing.trim()
                 val contentTextMulti = if (line2Multi.isBlank()) line1Multi else "$line1Multi\n$line2Multi"

                 val pendingPauseAll = serviceActionPendingIntent(ACTION_PAUSE_ALL, REQUEST_CODE_PAUSE_ALL)
                 val pendingCancelAll = serviceActionPendingIntent(ACTION_CANCEL_ALL, REQUEST_CODE_CANCEL_ALL)

                 baseNotificationBuilder("Downloading ${reallyActive.size} files")
                     .setProgress(100, pct, indeterminate || totalBytes <= 0)
                     .applyContentAndStyle(contentTextMulti)
                     .addAction(android.R.drawable.ic_media_pause, "Pause All", pendingPauseAll)
                     .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel All", pendingCancelAll)
                     .build()
             }

             if (!serviceScope.isActive || !isForeground) return@withLock
             lastNotificationUpdateAtMs = now
             lastNotificationStateKey = stateKey
             try {
                 NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
             } catch (_: SecurityException) {}
         }
     }

     private fun servicePendingIntent(
         context: Context,
         requestCode: Int,
         intent: Intent,
         flags: Int
     ): PendingIntent = PendingIntent.getForegroundService(context, requestCode, intent, flags)

     private fun showPausedNotification(
         downloadId: Long,
         title: String,
         progress: Float,
         totalBytes: Long,
         thumbnailUrl: String? = null
     ) {
         // 8. Zombie Notification: Check serviceScope.isActive in showPausedNotification()
         if (!serviceScope.isActive || !isForeground) return

         val boundedProgress = progress.coerceIn(0f, 1f)
         val pct = (boundedProgress * 100).toInt()
         val contentText = if (totalBytes > 0) {
             val downloadedMb = "%.1f".format((boundedProgress * totalBytes) / (1024f * 1024f))
             val totalMb = "%.1f".format(totalBytes / (1024f * 1024f))
             "Paused \u00b7 $pct% (${downloadedMb}/${totalMb} MB)"
         } else {
             "Paused"
         }

         val pendingResume = serviceActionPendingIntent(
             ACTION_RESUME,
             perDownloadRequestCode(REQUEST_CODE_RESUME_BASE, downloadId),
             downloadId
         )
         val pendingCancel = serviceActionPendingIntent(
             ACTION_CANCEL,
             perDownloadRequestCode(REQUEST_CODE_PAUSED_CANCEL_BASE, downloadId),
             downloadId
         )
         val pendingRestart = restartConfirmPendingIntent(
             perDownloadRequestCode(REQUEST_CODE_PAUSED_RESTART_BASE, downloadId),
             downloadId
         )

         // Non-suspend cache read: showPausedNotification is not a suspend fun,
         // so we cannot call suspend loadThumbnail() here. The cache is pre-warmed
         // when the download starts and populated by the suspend updateNotification() path.
         val thumbBitmap = thumbnailCache.getCachedThumbnail(thumbnailUrl)
         val notification = baseNotificationBuilder(title)
             .setProgress(100, pct, totalBytes <= 0)
             .applyContentAndStyle(contentText, thumbBitmap)
             .addAction(android.R.drawable.ic_media_play, "Resume", pendingResume)
             .addAction(android.R.drawable.ic_menu_revert, "Restart", pendingRestart)
             .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", pendingCancel)
             .build()

         try {
             NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
         } catch (_: SecurityException) {}
     }

     private suspend fun mergeAudioVideoNative(videoFile: File, audioFile: File, outputFile: File): Boolean {
         var videoExtractor: MediaExtractor? = null
         var audioExtractor: MediaExtractor? = null
         var muxer: MediaMuxer? = null
         try {
             videoExtractor = MediaExtractor().apply { setDataSource(videoFile.absolutePath) }
             audioExtractor = MediaExtractor().apply { setDataSource(audioFile.absolutePath) }

             var videoTrackIndex = -1
             var videoFormat: MediaFormat? = null
             for (i in 0 until videoExtractor.trackCount) {
                 val format = videoExtractor.getTrackFormat(i)
                 val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                 if (mime.startsWith("video/")) {
                     videoTrackIndex = i
                     videoFormat = format
                     break
                 }
             }

             var audioTrackIndex = -1
             var audioFormat: MediaFormat? = null
             for (i in 0 until audioExtractor.trackCount) {
                 val format = audioExtractor.getTrackFormat(i)
                 val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                 if (mime.startsWith("audio/")) {
                     audioTrackIndex = i
                     audioFormat = format
                     break
                 }
             }

             if (videoTrackIndex == -1 || audioTrackIndex == -1 || videoFormat == null || audioFormat == null) {
                 android.util.Log.e("DownloadService", "Native merge: Missing video or audio track. Video track index: $videoTrackIndex, Audio track index: $audioTrackIndex")
                 return false
             }

             videoExtractor.selectTrack(videoTrackIndex)
             audioExtractor.selectTrack(audioTrackIndex)

             val outputFormat = if (outputFile.name.endsWith(".webm", ignoreCase = true)) {
                 MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM
             } else {
                 MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
             }

             muxer = MediaMuxer(outputFile.absolutePath, outputFormat)
             val muxerVideoTrack = muxer.addTrack(videoFormat)
             val muxerAudioTrack = muxer.addTrack(audioFormat)
             muxer.start()

             val bufferSize = 1024 * 1024
             val byteBuffer = ByteBuffer.allocate(bufferSize)
             val bufferInfo = android.media.MediaCodec.BufferInfo()

             // Mux video track
             while (true) {
                 // 4. Merge Cancellation: Add ensureActive() inside MediaMuxer sample muxing loops
                 coroutineContext.ensureActive()

                 byteBuffer.clear()
                 val sampleSize = videoExtractor.readSampleData(byteBuffer, 0)
                 if (sampleSize < 0) break

                 bufferInfo.offset = 0
                 bufferInfo.size = sampleSize
                 bufferInfo.presentationTimeUs = videoExtractor.sampleTime
                 bufferInfo.flags = videoExtractor.sampleFlags

                 muxer.writeSampleData(muxerVideoTrack, byteBuffer, bufferInfo)
                 videoExtractor.advance()
             }

             // Mux audio track
             while (true) {
                 // 4. Merge Cancellation: Add ensureActive() inside MediaMuxer sample muxing loops
                 coroutineContext.ensureActive()

                 byteBuffer.clear()
                 val sampleSize = audioExtractor.readSampleData(byteBuffer, 0)
                 if (sampleSize < 0) break

                 bufferInfo.offset = 0
                 bufferInfo.size = sampleSize
                 bufferInfo.presentationTimeUs = audioExtractor.sampleTime
                 bufferInfo.flags = audioExtractor.sampleFlags

                 muxer.writeSampleData(muxerAudioTrack, byteBuffer, bufferInfo)
                 audioExtractor.advance()
             }

             muxer.stop()
             android.util.Log.d("DownloadService", "Native MediaMuxer merge completed successfully")
             return true
         } catch (e: Exception) {
             android.util.Log.e("DownloadService", "Native MediaMuxer merge failed with exception", e)
             return false
         } finally {
             runCatching { videoExtractor?.release() }
             runCatching { audioExtractor?.release() }
             runCatching { muxer?.release() }
         }
     }
 
      override fun onBind(intent: Intent?): IBinder? = null

      override fun onTaskRemoved(rootIntent: Intent?) {
          if (activeJobs.isEmpty() && pendingExtractionIds.isEmpty() && pendingRestartIds.isEmpty() && pendingCommandCount.get() == 0) {
              stopForeground(STOP_FOREGROUND_REMOVE)
              try {
                  NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID)
              } catch (_: SecurityException) {}
              isForeground = false
              stopSelf()
          }
          super.onTaskRemoved(rootIntent)
      }

      override fun onDestroy() {
          serviceScope.cancel()
          stopForeground(STOP_FOREGROUND_REMOVE)
          try {
              NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID)
          } catch (_: SecurityException) {}
          isForeground = false
          super.onDestroy()
      }
  }
