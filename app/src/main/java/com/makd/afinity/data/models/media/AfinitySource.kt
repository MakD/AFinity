package com.makd.afinity.data.models.media

import com.makd.afinity.data.database.dao.ServerDatabaseDao
import com.makd.afinity.data.database.entities.AfinitySourceDto
import java.io.File
import java.util.UUID
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStreamType

internal const val LOCAL_SOURCE_SUFFIX = "_local"

data class AfinitySource(
    val id: String,
    val name: String,
    val type: AfinitySourceType,
    val path: String,
    val size: Long,
    val mediaStreams: List<AfinityMediaStream>,
    val downloadId: Long? = null,
    val bitrate: Long? = null,
    val container: String? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val width: Int? = null,
    val height: Int? = null,
)

fun MediaSourceInfo.toAfinitySource(
    baseUrl: String,
    itemId: UUID,
): AfinitySource {
    val videoStream = mediaStreams?.firstOrNull { it.type == MediaStreamType.VIDEO }
    val audioStream = mediaStreams?.firstOrNull { it.type == MediaStreamType.AUDIO }
    return AfinitySource(
        id = id.orEmpty(),
        name = name.orEmpty(),
        type = AfinitySourceType.REMOTE,
        path = path.orEmpty(),
        size = size ?: 0,
        mediaStreams = mediaStreams?.map { it.toAfinityMediaStream(baseUrl) } ?: emptyList(),
        bitrate = bitrate?.toLong(),
        container = container,
        videoCodec = videoStream?.codec,
        audioCodec = audioStream?.codec,
        width = videoStream?.width,
        height = videoStream?.height,
    )
}

suspend fun AfinitySourceDto.toAfinitySource(serverDatabaseDao: ServerDatabaseDao): AfinitySource {
    return AfinitySource(
        id = id,
        name = name,
        type = type,
        path = path,
        size = File(path).length(),
        mediaStreams =
            serverDatabaseDao.getMediaStreamsBySourceId(id).map { it.toAfinityMediaStream() },
        downloadId = downloadId,
        bitrate = bitrate,
        container = container,
    )
}

fun String.toServerSourceId(): String = removeSuffix(LOCAL_SOURCE_SUFFIX)

fun List<AfinitySource>.forServerSource(serverSourceId: String?): AfinitySource? =
    firstOrNull { it.id == serverSourceId }
        ?: firstOrNull { it.id.toServerSourceId() == serverSourceId }

enum class AfinitySourceType {
    REMOTE,
    LOCAL,
}
