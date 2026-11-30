package com.example.silo.data.backup

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BackupMetadata(
    @EncodeDefault(EncodeDefault.Mode.NEVER) val appVersion: String = "1.0",
    @EncodeDefault(EncodeDefault.Mode.NEVER) val schemaVersion: Int = 8,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val exportedAt: Long = System.currentTimeMillis(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val videoCount: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val downloadCount: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val mediaFileCount: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val totalMediaBytes: Long = 0L,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val includeHistory: Boolean = true,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val includeFoldersAndPlaylists: Boolean = true,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val includeSubscriptions: Boolean = true,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val includePreferencesAndLinks: Boolean = true
)

data class ExportOptions(
    val includeMedia: Boolean = true,
    val includeHistory: Boolean = true,
    val includeFoldersAndPlaylists: Boolean = true,
    val includeSubscriptions: Boolean = true,
    val includePreferencesAndLinks: Boolean = true
)

data class BackupPreviewInfo(
    val videoCount: Int = 0,
    val downloadCount: Int = 0,
    val mediaFileCount: Int = 0,
    val mediaSizeBytes: Long = 0L,
    val historyCount: Int = 0,
    val folderCount: Int = 0,
    val playlistCount: Int = 0,
    val subscriptionCount: Int = 0,
    val linkHistoryCount: Int = 0,
    val estimatedMetadataBytes: Long = 0L
)

data class BackupProgress(
    val operation: String,
    val stage: String,
    val bytesProcessed: Long,
    val totalBytes: Long,
    val progress: Float
)

data class ExistingLibrarySummary(
    val videoCount: Int = 0,
    val downloadCount: Int = 0,
    val folderCount: Int = 0,
    val playlistCount: Int = 0,
    val subscriptionCount: Int = 0,
    val historyCount: Int = 0
) {
    val hasAnyData: Boolean
        get() = videoCount > 0 || downloadCount > 0 || folderCount > 0 ||
            playlistCount > 0 || subscriptionCount > 0 || historyCount > 0
}

data class ImportPreviewInfo(
    val hasMedia: Boolean,
    val mediaFileCount: Int,
    val totalZipBytes: Long,
    val metadata: BackupMetadata?,
    val existingLibrary: ExistingLibrarySummary
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BackupVideo(
    val id: String,
    val title: String,
    val channelName: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val channelId: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val durationSeconds: Long = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val thumbnailUrl: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val description: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val uploadDate: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val localFilePath: String = "",
    @EncodeDefault(EncodeDefault.Mode.NEVER) val favorite: Boolean = false,
    val addedAt: Long,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val lastPlayedAt: Long? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val downloadedAt: Long? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val syncVersion: Long = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val watchCount: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val mediaType: String = "VIDEO"
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BackupDownload(
    val id: Long,
    val videoId: String,
    val url: String,
    val format: String,
    val quality: String,
    val title: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val thumbnailUrl: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val filePath: String = "",
    @EncodeDefault(EncodeDefault.Mode.NEVER) val fileSizeBytes: Long = 0,
    val downloadedAt: Long,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val lastPlayedAt: Long? = null,
    val status: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val progress: Float = 0f,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val errorMessage: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val retryCount: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val videoUrl: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val updatedAt: Long = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val syncVersion: Long = 0
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BackupHistory(
    val videoId: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val positionMillis: Long = 0,
    val playedAt: Long,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val totalWatchTimeMillis: Long = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val syncVersion: Long = 0
)

@Serializable
data class BackupWatchSession(
    val videoId: String,
    val watchedAt: Long
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BackupLinkHistory(
    val url: String,
    val title: String,
    val extractedAt: Long,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val linkType: String = "VIDEO"
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BackupFolder(
    val id: Long,
    val name: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val parentId: Long? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class BackupVideoFolderJoin(
    val videoId: String,
    val folderId: Long,
    val addedAt: Long
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BackupPlaylist(
    val id: Long,
    val name: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val description: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val thumbnailUrl: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val youtubePlaylistId: String = "",
    @EncodeDefault(EncodeDefault.Mode.NEVER) val uploaderName: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val videoCount: Int = 0,
    val createdAt: Long,
    val updatedAt: Long
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BackupSubscription(
    val id: Long,
    val sourceType: String,
    val sourceId: String,
    val name: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val thumbnailUrl: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val uploaderName: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val autoDownload: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val audioOnly: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val lastCheckedAt: Long = 0,
    val createdAt: Long,
    val updatedAt: Long
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BackupPreferences(
    @EncodeDefault(EncodeDefault.Mode.NEVER) val downloads: Map<String, String> = emptyMap(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val playback: Map<String, String> = emptyMap()
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BackupData(
    val metadata: BackupMetadata,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val videos: List<BackupVideo> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val downloads: List<BackupDownload> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val history: List<BackupHistory> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val folders: List<BackupFolder> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val videoFolderJoins: List<BackupVideoFolderJoin> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val playlists: List<BackupPlaylist> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val subscriptions: List<BackupSubscription> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val watchSessions: List<BackupWatchSession> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val linkHistory: List<BackupLinkHistory> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val preferences: BackupPreferences = BackupPreferences()
)
