package com.example.medianest.data.cache

import com.example.medianest.data.cache.ArtworkCanonicalizer.ArtworkLookupTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OfflineImageSupportTest {

    @Test
    fun extractYouTubeVideoId_handlesStandardAndWebpAndMirrors() {
        assertEquals(
            "dQw4w9WgXcQ",
            ArtworkCanonicalizer.extractYouTubeVideoId(
                "https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg"
            )
        )
        assertEquals(
            "dQw4w9WgXcQ",
            ArtworkCanonicalizer.extractYouTubeVideoId(
                "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg?sqp=-oaymwEcCNACELwBSFXyq4qpAw4IARUAAIhCGAFwAcABBg==&rs=AOn4CLAbc"
            )
        )
        assertEquals(
            "dQw4w9WgXcQ",
            ArtworkCanonicalizer.extractYouTubeVideoId(
                "https://i.ytimg.com/vi_webp/dQw4w9WgXcQ/sddefault.webp"
            )
        )
        assertEquals(
            "abc_123-XY",
            ArtworkCanonicalizer.extractYouTubeVideoId(
                "https://img.youtube.com/vi/abc_123-XY/0.jpg"
            )
        )
        assertEquals(
            "abc_123-XY",
            ArtworkCanonicalizer.extractYouTubeVideoId(
                "https://i9.ytimg.com/vi/abc_123-XY/hqdefault.jpg"
            )
        )
        assertNull(
            ArtworkCanonicalizer.extractYouTubeVideoId(
                "https://i.ytimg.com/sb/dQw4w9WgXcQ/storyboard3_L0/M0.jpg"
            )
        )
        assertNull(ArtworkCanonicalizer.extractYouTubeVideoId(null))
        assertNull(ArtworkCanonicalizer.extractYouTubeVideoId("   "))
    }

    @Test
    fun canonicalKey_normalizesYouTubeThumbnailResolutionAndQueryVariants() {
        val hqWithSqpA =
            "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg?sqp=-oaymwEcCNACELwBSFXyq4qpAw4IARUAAIhCGAFwAcABBg==&rs=AOn4CLAAA"
        val hqWithSqpB =
            "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg?sqp=-oaymwEbCKgBEF5IVfKriqkDDggBFQAAiEIYAXABwAEG&rs=AOn4CLBBB"
        val maxres = "https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg"
        val webp = "https://i.ytimg.com/vi_webp/dQw4w9WgXcQ/mqdefault.webp"

        val expected = "yt_video:dQw4w9WgXcQ"
        assertEquals(expected, ArtworkCanonicalizer.canonicalKey(hqWithSqpA))
        assertEquals(expected, ArtworkCanonicalizer.canonicalKey(hqWithSqpB))
        assertEquals(expected, ArtworkCanonicalizer.canonicalKey(maxres))
        assertEquals(expected, ArtworkCanonicalizer.canonicalKey(webp))
    }

    @Test
    fun canonicalKey_normalizesGoogleAvatarAndBannerSizes() {
        val avatar176 = "https://yt3.ggpht.com/ytc/AIdro_k12345=s176-c-k-c0x00ffffff-no-rj"
        val avatar800 = "https://yt3.ggpht.com/ytc/AIdro_k12345=s800"
        val avatar88 = "https://yt3.ggpht.com/ytc/AIdro_k12345=s88-c-k-c0x00ffffff-no-rj-mo"

        assertEquals(
            "gimg:yt3.ggpht.com/ytc/AIdro_k12345",
            ArtworkCanonicalizer.canonicalKey(avatar176)
        )
        assertEquals(
            ArtworkCanonicalizer.canonicalKey(avatar176),
            ArtworkCanonicalizer.canonicalKey(avatar800)
        )
        assertEquals(
            ArtworkCanonicalizer.canonicalKey(avatar176),
            ArtworkCanonicalizer.canonicalKey(avatar88)
        )

        val banner2120 =
            "https://yt3.googleusercontent.com/bannerXYZ=w2120-fcrop64=1,00005a57ffffa5a8-k-c0xffffffff-no-nd-rj"
        val banner800 = "https://yt3.googleusercontent.com/bannerXYZ=w800"
        assertEquals(
            "gimg:yt3.googleusercontent.com/bannerXYZ",
            ArtworkCanonicalizer.canonicalKey(banner2120)
        )
        assertEquals(
            ArtworkCanonicalizer.canonicalKey(banner2120),
            ArtworkCanonicalizer.canonicalKey(banner800)
        )

        val lh3A = "https://lh3.googleusercontent.com/cover123=w800-h450-p-k-no-nu"
        val lh3B = "https://lh3.googleusercontent.com/cover123=s1600"
        assertEquals(
            ArtworkCanonicalizer.canonicalKey(lh3A),
            ArtworkCanonicalizer.canonicalKey(lh3B)
        )
    }

    @Test
    fun canonicalKey_normalizesGenericUrlsAndIgnoresLocalSchemes() {
        val urlA = "https://Example.COM/assets/channel-logo.png?v=1&size=small#hash"
        val urlB = "http://example.com/assets/channel-logo.png?v=2"
        val urlOther = "https://example.com/assets/other-logo.png"

        assertEquals("url:example.com/assets/channel-logo.png", ArtworkCanonicalizer.canonicalKey(urlA))
        assertEquals(ArtworkCanonicalizer.canonicalKey(urlA), ArtworkCanonicalizer.canonicalKey(urlB))
        assertNotEquals(ArtworkCanonicalizer.canonicalKey(urlA), ArtworkCanonicalizer.canonicalKey(urlOther))

        assertNull(ArtworkCanonicalizer.canonicalKey("file:///data/local/thumb.jpg"))
        assertNull(ArtworkCanonicalizer.canonicalKey("content://media/external/images/1"))
        assertNull(ArtworkCanonicalizer.canonicalKey(""))
    }

    @Test
    fun resolveFallbackOrder_prioritizesVideoArtworkThenCanonicalThenExtractedFrame() {
        val ytTargets = ArtworkCanonicalizer.resolveFallbackOrder(
            url = "https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg"
        )
        assertEquals(
            listOf(
                ArtworkLookupTarget.VideoArtwork("dQw4w9WgXcQ"),
                ArtworkLookupTarget.DownloadedVideoFrame("dQw4w9WgXcQ")
            ),
            ytTargets
        )

        val avatarTargets = ArtworkCanonicalizer.resolveFallbackOrder(
            url = "https://yt3.ggpht.com/ytc/AIdro_k12345=s800"
        )
        assertEquals(
            listOf(
                ArtworkLookupTarget.CanonicalArtwork("gimg:yt3.ggpht.com/ytc/AIdro_k12345")
            ),
            avatarTargets
        )

        val explicitVideoIdTargets = ArtworkCanonicalizer.resolveFallbackOrder(
            url = "https://example.com/custom-thumb.jpg?t=1",
            explicitVideoId = "vid_001"
        )
        assertEquals(
            listOf(
                ArtworkLookupTarget.VideoArtwork("vid_001"),
                ArtworkLookupTarget.CanonicalArtwork("url:example.com/custom-thumb.jpg"),
                ArtworkLookupTarget.DownloadedVideoFrame("vid_001")
            ),
            explicitVideoIdTargets
        )
    }
}
