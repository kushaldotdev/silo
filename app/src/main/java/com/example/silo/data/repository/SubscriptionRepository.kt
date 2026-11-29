package com.example.silo.data.repository

import com.example.silo.data.cache.OfflineArtworkStore
import com.example.silo.data.local.dao.PlaylistDao
import com.example.silo.data.local.dao.SubscriptionDao
import com.example.silo.data.local.dao.VideoDao
import com.example.silo.data.local.entity.PlaylistEntity
import com.example.silo.data.local.entity.SubscriptionEntity
import com.example.silo.data.local.entity.VideoEntity
import com.example.silo.data.mapper.toVideoEntity
import com.example.silo.extraction.YouTubeExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SubscriptionRepository @Inject constructor(
    private val subscriptionDao: SubscriptionDao,
    private val playlistDao: PlaylistDao,
    private val videoDao: VideoDao,
    private val youTubeExtractor: YouTubeExtractor,
    private val offlineArtworkStore: OfflineArtworkStore
) {
    private val artworkScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private fun cleanSourceId(sourceType: String, sourceId: String): String {
        return if (sourceType == "channel" && sourceId.startsWith("http")) {
            youTubeExtractor.extractChannelIdFromUrl(sourceId) ?: sourceId
        } else if (sourceType == "playlist" && sourceId.startsWith("http")) {
            sourceId.substringAfter("list=").substringBefore("&")
        } else {
            sourceId
        }
    }

    internal fun needsNormalization(sub: SubscriptionEntity): Boolean {
        return when (sub.sourceType) {
            "channel" -> {
                val cleaned = cleanSourceId(sub.sourceType, sub.sourceId)
                !cleaned.startsWith("UC") || cleaned != sub.sourceId
            }
            "playlist" -> {
                val cleaned = cleanSourceId(sub.sourceType, sub.sourceId)
                cleaned != sub.sourceId
            }
            else -> false
        }
    }

    suspend fun countSubscriptionsNeedingNormalization(): Int {
        return subscriptionDao.getAllSubscriptionsOnce().count(::needsNormalization)
    }

    suspend fun normalizeSubscriptions(
        onProgress: suspend (processed: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> }
    ): Int {
        val toNormalize = subscriptionDao.getAllSubscriptionsOnce().filter(::needsNormalization)
        if (toNormalize.isEmpty()) return 0

        var updatedCount = 0
        toNormalize.forEachIndexed { index, sub ->
            onProgress(index, toNormalize.size, sub.name.ifBlank { sub.sourceId })
            if (sub.sourceType == "channel") {
                val cleaned = cleanSourceId(sub.sourceType, sub.sourceId)
                if (!cleaned.startsWith("UC")) {
                    runCatching {
                        val channelInfo = youTubeExtractor.extractChannel(sub.sourceId)
                        val resolvedId = channelInfo.channelId
                        if (resolvedId.isNotEmpty() && resolvedId.startsWith("UC")) {
                            subscriptionDao.update(sub.copy(sourceId = resolvedId))
                            updatedCount++
                        }
                    }
                } else if (cleaned != sub.sourceId) {
                    subscriptionDao.update(sub.copy(sourceId = cleaned))
                    updatedCount++
                }
            } else if (sub.sourceType == "playlist") {
                val cleaned = cleanSourceId(sub.sourceType, sub.sourceId)
                if (cleaned != sub.sourceId) {
                    subscriptionDao.update(sub.copy(sourceId = cleaned))
                    updatedCount++
                }
            }
        }
        return updatedCount
    }

    fun getAllSubscriptions(): Flow<List<SubscriptionEntity>> = subscriptionDao.getAllSubscriptions()

    suspend fun getAllSubscriptionsOnce(): List<SubscriptionEntity> = subscriptionDao.getAllSubscriptionsOnce()

    fun getChannels(): Flow<List<SubscriptionEntity>> = subscriptionDao.getByType("channel")

    fun getPlaylistSubscriptions(): Flow<List<SubscriptionEntity>> = subscriptionDao.getByType("playlist")

    suspend fun getById(id: Long): SubscriptionEntity? = subscriptionDao.getById(id)

    suspend fun getBySource(sourceType: String, sourceId: String): SubscriptionEntity? {
        val clean = cleanSourceId(sourceType, sourceId)
        return subscriptionDao.getBySource(sourceType, clean)
    }

    suspend fun isSubscribed(sourceType: String, sourceId: String): Boolean {
        if (getBySource(sourceType, sourceId) != null) return true
        if (sourceType == "channel") {
            val clean = cleanSourceId(sourceType, sourceId)
            val all = subscriptionDao.getAllSubscriptionsOnce()
            return all.any { sub ->
                sub.sourceType == "channel" && (
                    sub.sourceId == clean ||
                    sub.sourceId.contains(clean) ||
                    clean.contains(sub.sourceId.removePrefix("https://").removePrefix("www.youtube.com/").removePrefix("@").removePrefix("channel/").removePrefix("c/").trim())
                )
            }
        }
        return false
    }

    suspend fun subscribe(
        sourceType: String,
        sourceId: String,
        name: String,
        thumbnailUrl: String? = null,
        uploaderName: String? = null
    ): Long {
        val clean = cleanSourceId(sourceType, sourceId)
        val existing = subscriptionDao.getBySource(sourceType, clean)
        if (existing != null) {
            val targetUrl = thumbnailUrl?.takeIf { it.isNotBlank() } ?: existing.thumbnailUrl
            if (!targetUrl.isNullOrBlank()) {
                artworkScope.launch { offlineArtworkStore.prewarmUrl(targetUrl) }
            }
            return existing.id
        }
        val insertedId = subscriptionDao.insert(
            SubscriptionEntity(
                sourceType = sourceType,
                sourceId = clean,
                name = name,
                thumbnailUrl = thumbnailUrl,
                uploaderName = uploaderName
            )
        )
        if (!thumbnailUrl.isNullOrBlank()) {
            artworkScope.launch { offlineArtworkStore.prewarmUrl(thumbnailUrl) }
        }
        return insertedId
    }

    suspend fun unsubscribe(id: Long) {
        val sub = subscriptionDao.getById(id) ?: return
        subscriptionDao.delete(sub)
    }

    suspend fun unsubscribeBySourceId(sourceId: String) {
        // Since we don't know the sourceType here, we'll try channel cleaning if it's not a playlist
        val clean = if (sourceId.contains("list=")) {
            cleanSourceId("playlist", sourceId)
        } else {
            cleanSourceId("channel", sourceId)
        }
        subscriptionDao.deleteBySourceId(clean)
    }

    suspend fun updateAutoDownload(id: Long, autoDownload: Boolean, audioOnly: Boolean) {
        subscriptionDao.updateAutoDownload(id, autoDownload, audioOnly)
    }

    suspend fun checkForUpdates(subscription: SubscriptionEntity): List<VideoEntity> {
        return if (subscription.sourceType == "channel") {
            checkChannel(subscription)
        } else {
            checkPlaylist(subscription)
        }
    }

    private suspend fun checkChannel(subscription: SubscriptionEntity): List<VideoEntity> {
        val channel = youTubeExtractor.extractChannel(subscription.sourceId)
        if (!channel.avatarUrl.isNullOrBlank()) {
            artworkScope.launch { offlineArtworkStore.prewarmUrl(channel.avatarUrl) }
            if (subscription.thumbnailUrl.isNullOrBlank()) {
                subscriptionDao.update(subscription.copy(thumbnailUrl = channel.avatarUrl))
            }
        }
        if (!channel.bannerUrl.isNullOrBlank()) {
            artworkScope.launch { offlineArtworkStore.prewarmUrl(channel.bannerUrl) }
        }
        val newVideos = mutableListOf<VideoEntity>()
        for (video in channel.uploads) {
            val existing = videoDao.getVideoById(video.videoId)
            if (existing == null) {
                val entity = video.toVideoEntity()
                videoDao.insert(entity)
                newVideos.add(entity)
            }
        }
        subscriptionDao.updateLastChecked(subscription.id)
        return newVideos
    }

    private suspend fun checkPlaylist(subscription: SubscriptionEntity): List<VideoEntity> {
        val playlist = youTubeExtractor.extractPlaylist(subscription.sourceId)
        val coverUrl = playlist.thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: playlist.videos.firstOrNull()?.thumbnailUrl
        if (!coverUrl.isNullOrBlank()) {
            artworkScope.launch { offlineArtworkStore.prewarmUrl(coverUrl) }
            if (subscription.thumbnailUrl.isNullOrBlank()) {
                subscriptionDao.update(subscription.copy(thumbnailUrl = coverUrl))
            }
        }
        val newVideos = mutableListOf<VideoEntity>()

        val existingPlaylist = playlistDao.getByYoutubePlaylistId(playlist.playlistId)
        if (existingPlaylist == null) {
            playlistDao.insert(
                PlaylistEntity(
                    name = playlist.name,
                    thumbnailUrl = playlist.thumbnailUrl,
                    youtubePlaylistId = playlist.playlistId,
                    uploaderName = playlist.uploaderName,
                    videoCount = playlist.videos.size
                )
            )
        }

        for (video in playlist.videos) {
            val existing = videoDao.getVideoById(video.videoId)
            if (existing == null) {
                val entity = video.toVideoEntity()
                videoDao.insert(entity)
                newVideos.add(entity)
            }
        }
        subscriptionDao.updateLastChecked(subscription.id)
        return newVideos
    }
}
