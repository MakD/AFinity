package com.makd.afinity.data.models.download

import java.util.UUID

data class DownloadInfo(
    val id: UUID,
    val itemId: UUID,
    val itemName: String,
    val itemType: String,
    val sourceId: String,
    val sourceName: String,
    val status: DownloadStatus,
    val progress: Float,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val filePath: String?,
    val error: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val serverId: String,
    val userId: UUID,
    val imageUrl: String? = null,
    val seriesImageUrl: String? = null,
    val seriesName: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val releaseYear: String? = null,
    val runtimeTicks: Long? = null,
    val seriesId: String? = null,
    val storageVolumeId: String = "primary",
    val playlistId: String? = null,
    val transcodeBitrate: Int? = null,
    val transcodedContainer: String? = null,
    val isTotalEstimated: Boolean = transcodedContainer != null,
    val rate: TransferRate? = null,
    val secondsLeft: Double? = null,
) {
    val isTranscoded: Boolean
        get() = transcodedContainer != null
}
