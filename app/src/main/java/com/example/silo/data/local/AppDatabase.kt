package com.example.silo.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.silo.data.local.dao.SubscriptionDao
import com.example.silo.data.local.dao.VideoDao
import com.example.silo.data.local.dao.DownloadDao
import com.example.silo.data.local.dao.FolderDao
import com.example.silo.data.local.dao.HistoryDao
import com.example.silo.data.local.dao.PlaylistDao
import com.example.silo.data.local.dao.VideoFolderDao
import com.example.silo.data.local.dao.BulkDownloadDao
import com.example.silo.data.local.entity.SubscriptionEntity
import com.example.silo.data.local.entity.VideoEntity
import com.example.silo.data.local.entity.DownloadEntity
import com.example.silo.data.local.entity.FolderEntity
import com.example.silo.data.local.entity.HistoryEntity
import com.example.silo.data.local.entity.PlaylistEntity
import com.example.silo.data.local.entity.VideoFolderJoin
import com.example.silo.data.local.entity.WatchSessionEntity
import com.example.silo.data.local.entity.BulkDownloadJobEntity
import com.example.silo.data.local.entity.BulkDownloadItemEntity

import com.example.silo.data.local.dao.LinkHistoryDao
import com.example.silo.data.local.dao.NotificationDao
import com.example.silo.data.local.entity.LinkHistoryEntity
import com.example.silo.data.local.entity.AppNotificationEntity

@Database(
    entities = [
        VideoEntity::class,
        DownloadEntity::class,
        HistoryEntity::class,
        PlaylistEntity::class,
        FolderEntity::class,
        VideoFolderJoin::class,
        SubscriptionEntity::class,
        WatchSessionEntity::class,
        LinkHistoryEntity::class,
        BulkDownloadJobEntity::class,
        BulkDownloadItemEntity::class,
        AppNotificationEntity::class
    ],
    version = 18,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao
    abstract fun downloadDao(): DownloadDao
    abstract fun historyDao(): HistoryDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun folderDao(): FolderDao
    abstract fun videoFolderDao(): VideoFolderDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun linkHistoryDao(): LinkHistoryDao
    abstract fun bulkDownloadDao(): BulkDownloadDao
    abstract fun notificationDao(): NotificationDao
}
