package com.example.silo.data.mapper

import com.example.silo.data.local.entity.VideoEntity
import com.example.silo.data.model.ExtractedVideoInfo

fun ExtractedVideoInfo.toVideoEntity(): VideoEntity = VideoEntity(
    id = videoId,
    title = title,
    channelName = channelName,
    channelId = channelId,
    durationSeconds = durationSeconds,
    thumbnailUrl = thumbnailUrl,
    description = description,
    uploadDate = uploadDate,
    addedAt = System.currentTimeMillis()
)
