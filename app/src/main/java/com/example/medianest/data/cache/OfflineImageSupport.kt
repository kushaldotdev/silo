package com.example.medianest.data.cache

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import coil.decode.DataSource
import coil.disk.DiskCache
import coil.intercept.Interceptor
import coil.request.CachePolicy
import coil.request.ErrorResult
import coil.request.ImageResult
import coil.request.SuccessResult
import com.example.medianest.data.local.dao.DownloadDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URI
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure URL canonicalizer for YouTube thumbnails, Google avatars/banners, and generic image URLs.
 *
 * Coil's default disk cache keys by the exact URL string, so `?sqp=`/`&rs=` variations,
 * `maxresdefault` vs `hqdefault`, or `=s176` vs `=s800` miss offline even when the same
 * artwork was already loaded online at another resolution or query signature.
 */
object ArtworkCanonicalizer {
    private val googleSizeSuffixRegex = Regex("""=(?:s|w|h)\d+.*$""")
    private val ytVideoPathRegex = Regex("""^/(?:vi|vi_webp)/([^/?#]+)/""")

    fun extractYouTubeVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!isYouTubeImageHost(host)) return null
        val path = uri.rawPath ?: return null
        val match = ytVideoPathRegex.find(path) ?: return null
        return match.groupValues[1].takeIf { it.isNotBlank() }
    }

    fun canonicalKey(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }

        extractYouTubeVideoId(trimmed)?.let { videoId ->
            return "yt_video:$videoId"
        }

        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val host = uri.host?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        var path = uri.rawPath ?: ""

        if (isGoogleUserContentHost(host)) {
            path = googleSizeSuffixRegex.replace(path, "")
            return "gimg:$host$path"
        }

        val normalizedPath = if (path.length > 1) path.trimEnd('/') else path
        return "url:$host$normalizedPath"
    }

    sealed class ArtworkLookupTarget {
        data class VideoArtwork(val videoId: String) : ArtworkLookupTarget()
        data class CanonicalArtwork(val canonicalKey: String) : ArtworkLookupTarget()
        data class DownloadedVideoFrame(val videoId: String) : ArtworkLookupTarget()
    }

    fun resolveFallbackOrder(url: String?, explicitVideoId: String? = null): List<ArtworkLookupTarget> {
        val videoId = explicitVideoId?.takeIf { it.isNotBlank() } ?: extractYouTubeVideoId(url)
        val key = canonicalKey(url)
        val targets = mutableListOf<ArtworkLookupTarget>()
        if (videoId != null) {
            targets.add(ArtworkLookupTarget.VideoArtwork(videoId))
        }
        if (key != null && (videoId == null || key != "yt_video:$videoId")) {
            targets.add(ArtworkLookupTarget.CanonicalArtwork(key))
        }
        if (videoId != null) {
            targets.add(ArtworkLookupTarget.DownloadedVideoFrame(videoId))
        }
        return targets
    }

    private fun isYouTubeImageHost(host: String): Boolean {
        return host == "img.youtube.com" ||
            host == "ytimg.com" ||
            host.endsWith(".ytimg.com")
    }

    private fun isGoogleUserContentHost(host: String): Boolean {
        return host == "yt3.ggpht.com" ||
            host.endsWith(".ggpht.com") ||
            host == "googleusercontent.com" ||
            host.endsWith(".googleusercontent.com")
    }
}

/**
 * Persistent canonical artwork store under `filesDir/artwork/`.
 *
 * Unlike `cacheDir`, `filesDir/artwork/` is never purged by the OS under storage pressure,
 * ensuring downloaded video thumbnails and subscribed channel/playlist logos remain available offline.
 */
@Singleton
class OfflineArtworkStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val downloadDao: DownloadDao
) {
    private val artworkRoot: File by lazy { File(context.filesDir, "artwork").apply { mkdirs() } }
    private val videosDir: File by lazy { File(artworkRoot, "videos").apply { mkdirs() } }
    private val canonicalDir: File by lazy { File(artworkRoot, "canonical").apply { mkdirs() } }

    fun getVideoArtworkFile(videoId: String): File {
        val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(videosDir, "$safeId.jpg")
    }

    fun getCanonicalArtworkFile(canonicalKey: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonicalKey.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return File(canonicalDir, "$hex.img")
    }

    fun hasArtwork(url: String?, videoId: String? = null): Boolean {
        return resolveExistingFile(url, videoId) != null
    }

    fun resolveExistingFile(url: String?, videoId: String? = null): File? {
        for (target in ArtworkCanonicalizer.resolveFallbackOrder(url, videoId)) {
            when (target) {
                is ArtworkCanonicalizer.ArtworkLookupTarget.VideoArtwork -> {
                    val file = getVideoArtworkFile(target.videoId)
                    if (file.exists() && file.length() > 0L) return file
                }
                is ArtworkCanonicalizer.ArtworkLookupTarget.CanonicalArtwork -> {
                    val file = getCanonicalArtworkFile(target.canonicalKey)
                    if (file.exists() && file.length() > 0L) return file
                }
                is ArtworkCanonicalizer.ArtworkLookupTarget.DownloadedVideoFrame -> Unit
            }
        }
        return null
    }

    suspend fun resolveOfflineFile(url: String?, videoId: String? = null): File? = withContext(Dispatchers.IO) {
        resolveExistingFile(url, videoId)?.let { return@withContext it }

        val resolvedVideoId = videoId?.takeIf { it.isNotBlank() }
            ?: ArtworkCanonicalizer.extractYouTubeVideoId(url)
        if (resolvedVideoId != null) {
            return@withContext extractVideoFrameIfDownloaded(resolvedVideoId)
        }
        null
    }

    suspend fun extractVideoFrameIfDownloaded(videoId: String): File? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        val targetFile = getVideoArtworkFile(videoId)
        if (targetFile.exists() && targetFile.length() > 0L) return@withContext targetFile

        val downloads = runCatching { downloadDao.getCompletedDownloadsForVideo(videoId) }
            .getOrDefault(emptyList())
        val videoFile = downloads
            .asSequence()
            .filter {
                it.format != "audio" &&
                    it.format != "audio_extracted" &&
                    it.filePath.isNotBlank() &&
                    !isAudioExtension(it.filePath)
            }
            .map { File(it.filePath) }
            .firstOrNull { it.exists() && it.length() > 0L }
            ?: return@withContext null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val bitmap = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
                ?: return@withContext null
            try {
                writeBitmapAsJpeg(bitmap, targetFile)
            } finally {
                bitmap.recycle()
            }
            targetFile.takeIf { it.exists() && it.length() > 0L }
        } catch (e: Exception) {
            Timber.w(e, "Failed to extract video frame for $videoId")
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun saveBytes(bytes: ByteArray, url: String?, videoId: String? = null): File? {
        if (bytes.isEmpty()) return null
        val resolvedVideoId = videoId?.takeIf { it.isNotBlank() }
            ?: ArtworkCanonicalizer.extractYouTubeVideoId(url)
        var savedFile: File? = null

        if (resolvedVideoId != null) {
            val videoFile = getVideoArtworkFile(resolvedVideoId)
            if (writeBytesAtomically(bytes, videoFile)) {
                savedFile = videoFile
            }
        }

        val canonicalKey = ArtworkCanonicalizer.canonicalKey(url)
        if (canonicalKey != null && !canonicalKey.startsWith("yt_video:")) {
            val canonicalFile = getCanonicalArtworkFile(canonicalKey)
            if (writeBytesAtomically(bytes, canonicalFile) && savedFile == null) {
                savedFile = canonicalFile
            }
        }

        return savedFile
    }

    fun copyFileToStore(sourceFile: File, url: String?, videoId: String? = null): File? {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return null
        return runCatching {
            saveBytes(sourceFile.readBytes(), url, videoId)
        }.getOrNull()
    }

    suspend fun prewarmUrl(url: String?, videoId: String? = null): File? = withContext(Dispatchers.IO) {
        val cleanUrl = url?.takeIf { it.isNotBlank() }
        resolveExistingFile(cleanUrl, videoId)?.let { return@withContext it }

        if (cleanUrl == null ||
            (!cleanUrl.startsWith("http://", ignoreCase = true) &&
                !cleanUrl.startsWith("https://", ignoreCase = true))
        ) {
            return@withContext if (videoId != null) extractVideoFrameIfDownloaded(videoId) else null
        }

        try {
            val request = Request.Builder().url(cleanUrl).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext if (videoId != null) extractVideoFrameIfDownloaded(videoId) else null
                }
                val bytes = response.body?.bytes()
                    ?: return@withContext if (videoId != null) extractVideoFrameIfDownloaded(videoId) else null
                saveBytes(bytes, cleanUrl, videoId)
            }
        } catch (e: Exception) {
            Timber.d(e, "Prewarm artwork failed for $cleanUrl")
            if (videoId != null) extractVideoFrameIfDownloaded(videoId) else null
        }
    }

    fun decodeBitmap(file: File): Bitmap? {
        if (!file.exists() || file.length() == 0L) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    private fun writeBitmapAsJpeg(bitmap: Bitmap, targetFile: File): Boolean {
        val baos = ByteArrayOutputStream()
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, baos)) return false
        return writeBytesAtomically(baos.toByteArray(), targetFile)
    }

    private fun writeBytesAtomically(bytes: ByteArray, targetFile: File): Boolean {
        return try {
            targetFile.parentFile?.mkdirs()
            val tmpFile = File(targetFile.parentFile, "${targetFile.name}.${System.nanoTime()}.tmp")
            tmpFile.outputStream().use { it.write(bytes) }
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
            true
        } catch (e: Exception) {
            Timber.w(e, "Failed to write artwork file ${targetFile.name}")
            false
        }
    }

    private fun isAudioExtension(path: String): Boolean {
        val lower = path.lowercase()
        return lower.endsWith(".mp3") ||
            lower.endsWith(".m4a") ||
            lower.endsWith(".opus") ||
            lower.endsWith(".aac") ||
            lower.endsWith(".ogg") ||
            lower.endsWith(".wav") ||
            lower.endsWith(".flac")
    }
}

/**
 * Coil [Interceptor] that:
 * 1. Persists successfully fetched remote images into [OfflineArtworkStore] under canonical keys.
 * 2. When offline or when a remote variant fails (e.g., `?sqp=` mismatch, `maxresdefault` 404,
 *    or `=s800` vs `=s176`), falls back seamlessly to the canonical cached artwork or
 *    extracted frame from a downloaded video file.
 */
class OfflineImageInterceptor(
    private val context: Context,
    private val offlineArtworkStore: OfflineArtworkStore,
    private val diskCacheProvider: () -> DiskCache?
) : Interceptor {

    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val url = extractUrl(request.data) ?: return chain.proceed(request)
        val videoId = ArtworkCanonicalizer.extractYouTubeVideoId(url)

        val networkDisabled = !request.networkCachePolicy.readEnabled || !isNetworkAvailable()
        if (networkDisabled) {
            val cacheOnlyRequest = request.newBuilder()
                .networkCachePolicy(CachePolicy.DISABLED)
                .build()
            val cachedResult = chain.proceed(cacheOnlyRequest)
            if (cachedResult is SuccessResult) {
                persistResultAsync(cachedResult, url, videoId)
                return cachedResult
            }
            val offlineFile = offlineArtworkStore.resolveOfflineFile(url, videoId)
            if (offlineFile != null) {
                return chain.proceed(request.newBuilder().data(offlineFile).build())
            }
            return cachedResult
        }

        val result = chain.proceed(request)
        if (result is SuccessResult) {
            if (result.dataSource == DataSource.NETWORK || !hasArtworkAsync(url, videoId)) {
                persistResultAsync(result, url, videoId)
            }
            return result
        }

        if (result is ErrorResult) {
            val offlineFile = offlineArtworkStore.resolveOfflineFile(url, videoId)
            if (offlineFile != null) {
                return chain.proceed(request.newBuilder().data(offlineFile).build())
            }
        }

        return result
    }

    private suspend fun hasArtworkAsync(url: String, videoId: String?): Boolean =
        withContext(Dispatchers.IO) {
            offlineArtworkStore.hasArtwork(url, videoId)
        }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    private fun persistResultAsync(result: SuccessResult, url: String, videoId: String?) {
        persistScope.launch {
            val diskCacheKey = result.diskCacheKey
            val diskCache = diskCacheProvider()
            if (diskCacheKey != null && diskCache != null) {
                val copied = runCatching {
                    diskCache.openSnapshot(diskCacheKey)?.use { snapshot ->
                        offlineArtworkStore.copyFileToStore(snapshot.data.toFile(), url, videoId) != null
                    } ?: false
                }.getOrDefault(false)
                if (copied) return@launch
            }

            val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@launch
            val baos = ByteArrayOutputStream()
            if (bitmap.compress(Bitmap.CompressFormat.JPEG, 88, baos)) {
                offlineArtworkStore.saveBytes(baos.toByteArray(), url, videoId)
            }
        }
    }

    private fun extractUrl(data: Any): String? {
        val raw = when (data) {
            is String -> data
            is HttpUrl -> data.toString()
            is Uri -> data.toString()
            else -> return null
        }
        return raw.takeIf {
            it.startsWith("http://", ignoreCase = true) ||
                it.startsWith("https://", ignoreCase = true)
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
