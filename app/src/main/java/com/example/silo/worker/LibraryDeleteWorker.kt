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
import com.example.silo.data.local.dao.FolderDao
import com.example.silo.data.local.dao.VideoDao
import com.example.silo.data.local.dao.VideoFolderDao
import com.example.silo.data.local.entity.VideoEntity
import com.example.silo.data.repository.DownloadRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

@HiltWorker
class LibraryDeleteWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted private val params: WorkerParameters,
    private val folderDao: FolderDao,
    private val videoFolderDao: VideoFolderDao,
    private val videoDao: VideoDao,
    private val downloadRepository: DownloadRepository
) : CoroutineWorker(context, params) {

    companion object {
        const val KEY_MODE = "mode"
        const val MODE_FOLDER = "folder"
        const val MODE_VIDEOS = "videos"
        const val KEY_FOLDER_ID = "folder_id"
        const val KEY_FOLDER_NAME = "folder_name"
        const val KEY_VIDEO_IDS = "video_ids"
        const val KEY_DELETE_DOWNLOADS = "delete_downloads"

        const val CHANNEL_ID = "library_operations"
        const val NOTIFICATION_ID = 2013
        const val COMPLETE_NOTIFICATION_ID = 2014
        const val ERROR_NOTIFICATION_ID = 2015
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return createForegroundInfo("Deleting library items…", 0, 0)
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val mode = inputData.getString(KEY_MODE) ?: return@withContext Result.failure()
        val deleteDownloads = inputData.getBoolean(KEY_DELETE_DOWNLOADS, false)

        try {
            setForeground(createForegroundInfo("Preparing deletion…", 0, 0))
        } catch (e: Exception) {
            android.util.Log.w("LibraryDeleteWorker", "Failed to promote to foreground: ${e.message}")
        }

        return@withContext try {
            when (mode) {
                MODE_FOLDER -> {
                    val folderId = inputData.getLong(KEY_FOLDER_ID, -1L)
                    if (folderId <= 0L) return@withContext Result.failure()
                    val folderName = inputData.getString(KEY_FOLDER_NAME).orEmpty().ifBlank { "Folder" }

                    var deletedFiles = 0
                    if (deleteDownloads) {
                        val videosInFolder = getVideosInFolderRecursive(folderId)
                        videosInFolder.forEachIndexed { index, video ->
                            updateForegroundProgress(
                                title = "Deleting \"$folderName\"",
                                processed = index,
                                total = videosInFolder.size
                            )
                            if (deleteVideoDownloads(video)) {
                                deletedFiles++
                            }
                        }
                    }

                    folderDao.getFolderById(folderId)?.let { folderDao.delete(it) }

                    val summary = if (deleteDownloads) {
                        "Deleted \"$folderName\" and $deletedFiles local file${if (deletedFiles == 1) "" else "s"}"
                    } else {
                        "Deleted folder \"$folderName\""
                    }
                    showCompletionNotification("Folder deleted", summary)
                    Result.success()
                }
                MODE_VIDEOS -> {
                    val videoIds = inputData.getStringArray(KEY_VIDEO_IDS)?.toList().orEmpty()
                    if (videoIds.isEmpty()) return@withContext Result.success()

                    videoIds.forEachIndexed { index, videoId ->
                        updateForegroundProgress(
                            title = "Deleting ${videoIds.size} video${if (videoIds.size == 1) "" else "s"}",
                            processed = index,
                            total = videoIds.size
                        )
                        if (deleteDownloads) {
                            videoDao.getVideoById(videoId)?.let { deleteVideoDownloads(it) }
                        }
                        videoDao.deleteById(videoId)
                    }

                    val summary = if (deleteDownloads) {
                        "Deleted ${videoIds.size} video${if (videoIds.size == 1) "" else "s"} and local files"
                    } else {
                        "Deleted ${videoIds.size} video${if (videoIds.size == 1) "" else "s"} from library"
                    }
                    showCompletionNotification("Videos deleted", summary)
                    Result.success()
                }
                else -> Result.failure()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            showErrorNotification(e.message?.takeIf { it.isNotBlank() } ?: "Failed to delete library items")
            Result.failure()
        }
    }

    private suspend fun getVideosInFolderRecursive(folderId: Long): List<VideoEntity> {
        val videosList = mutableListOf<VideoEntity>()
        suspend fun recurse(fId: Long) {
            val directVideos = videoFolderDao.getVideosInFolder(fId).first()
            videosList.addAll(directVideos)
            val children = folderDao.getChildFolders(fId).first()
            children.forEach { child ->
                recurse(child.id)
            }
        }
        recurse(folderId)
        return videosList.distinctBy { it.id }
    }

    private suspend fun deleteVideoDownloads(video: VideoEntity): Boolean {
        var deletedFile = false
        if (video.localFilePath.isNotEmpty()) {
            try {
                val file = File(video.localFilePath)
                if (file.exists() && file.delete()) {
                    deletedFile = true
                }
            } catch (_: Exception) {
            }
            videoDao.update(video.copy(localFilePath = ""))
        }
        val downloads = downloadRepository.getLocalDownloadsForVideo(video.id)
        downloads.forEach { download ->
            downloadRepository.delete(download)
        }
        return deletedFile
    }

    private suspend fun updateForegroundProgress(title: String, processed: Int, total: Int) {
        try {
            setForeground(createForegroundInfo(title, processed, total))
        } catch (_: Exception) {
        }
    }

    private fun createForegroundInfo(title: String, processed: Int, total: Int): ForegroundInfo {
        val tapIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingTap = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = if (total > 0) "$processed of $total items" else "Cleaning up files…"
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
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

    private fun showCompletionNotification(title: String, message: String) {
        val tapIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingTap = PendingIntent.getActivity(
            applicationContext,
            COMPLETE_NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(pendingTap)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(applicationContext).notify(COMPLETE_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    private fun showErrorNotification(message: String) {
        val tapIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingTap = PendingIntent.getActivity(
            applicationContext,
            ERROR_NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Deletion failed")
            .setContentText(message)
            .setContentIntent(pendingTap)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(applicationContext).notify(ERROR_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }
}
