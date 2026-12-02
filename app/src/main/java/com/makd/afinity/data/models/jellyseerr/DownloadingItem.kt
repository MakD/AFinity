package com.makd.afinity.data.models.jellyseerr

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DownloadingItem(
    @SerialName("mediaType") val mediaType: String? = null,
    @SerialName("externalId") val externalId: Int? = null,
    @SerialName("size") val size: Double = 0.0,
    @SerialName("sizeLeft") val sizeLeft: Double = 0.0,
    @SerialName("status") val status: String? = null,
    @SerialName("timeLeft") val timeLeft: String? = null,
    @SerialName("estimatedCompletionTime") val estimatedCompletionTime: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("downloadId") val downloadId: String? = null,
    @SerialName("episode") val episode: DownloadEpisode? = null,
)

@Serializable
data class DownloadEpisode(
    @SerialName("seasonNumber") val seasonNumber: Int? = null,
    @SerialName("episodeNumber") val episodeNumber: Int? = null,
)
