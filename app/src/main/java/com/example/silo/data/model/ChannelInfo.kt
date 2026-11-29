package com.example.silo.data.model

data class ChannelInfo(
    val channelId: String,
    val url: String,
    val name: String,
    val avatarUrl: String?,
    val bannerUrl: String? = null,
    val subscriberCount: Long?,
    val description: String?,
    val videoCount: Int,
    val uploads: List<ExtractedVideoInfo>
)
