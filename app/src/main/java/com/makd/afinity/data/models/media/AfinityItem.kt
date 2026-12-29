package com.makd.afinity.data.models.media

import com.makd.afinity.data.database.dao.ServerDatabaseDao
import com.makd.afinity.data.models.extensions.toAfinityAudiobook
import com.makd.afinity.data.models.extensions.toAfinityBook
import com.makd.afinity.data.models.extensions.toAfinityBoxSet
import com.makd.afinity.data.models.extensions.toAfinityChannel
import com.makd.afinity.data.models.extensions.toAfinityFolder
import com.makd.afinity.data.models.extensions.toAfinityMusicVideo
import com.makd.afinity.data.models.extensions.toAfinityPhoto
import com.makd.afinity.data.models.extensions.toAfinityPhotoAlbum
import com.makd.afinity.data.models.extensions.toAfinityVideo
import com.makd.afinity.data.models.extensions.toAfinityVideoPlaylist
import java.util.UUID
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.serializer.toUUIDOrNull

interface AfinityItem : AfinityUserDataOwner {
    override val id: UUID
    val name: String
    val originalTitle: String?
    val overview: String
    override val played: Boolean
    override val favorite: Boolean
    override val liked: Boolean
    val canPlay: Boolean
    val canDownload: Boolean
    val sources: List<AfinitySource>
    val runtimeTicks: Long
    override val playbackPositionTicks: Long
    val unplayedItemCount: Int?
    val images: AfinityImages
    val chapters: List<AfinityChapter>
    val providerIds: Map<String, String>?
    val externalUrls: List<AfinityExternalUrl>?
    val people: List<AfinityPerson>
        get() = emptyList()
}

suspend fun BaseItemDto.toAfinityItem(
    baseUrl: String,
    serverDatabase: ServerDatabaseDao? = null,
): AfinityItem? {
    return when (type) {
        BaseItemKind.MOVIE -> toAfinityMovie(baseUrl, serverDatabase)
        BaseItemKind.EPISODE -> toAfinityEpisode(baseUrl)
        BaseItemKind.SEASON -> toAfinitySeason(baseUrl)
        BaseItemKind.SERIES -> toAfinityShow(baseUrl)
        BaseItemKind.BOX_SET -> toAfinityBoxSet(baseUrl)
        BaseItemKind.PLAYLIST -> toAfinityVideoPlaylist(baseUrl)
        BaseItemKind.FOLDER -> toAfinityFolder(baseUrl)
        BaseItemKind.VIDEO -> toAfinityVideo(baseUrl)
        BaseItemKind.MUSIC_VIDEO -> toAfinityMusicVideo(baseUrl)
        BaseItemKind.PHOTO -> toAfinityPhoto(baseUrl)
        BaseItemKind.PHOTO_ALBUM -> toAfinityPhotoAlbum(baseUrl)
        BaseItemKind.BOOK -> toAfinityBook(baseUrl)
        BaseItemKind.AUDIO_BOOK -> toAfinityAudiobook(baseUrl)
        BaseItemKind.TV_CHANNEL -> toAfinityChannel(baseUrl)
        else -> null
    }
}

fun AfinityItem.runtimeTicksFor(sourceId: String?): Long =
    sources.runtimeTicksFor(sourceId) ?: runtimeTicks

fun AfinityItem.missingChaptersVersionId(sourceId: String?): UUID? {
    if (sources.count { it.type == AfinitySourceType.REMOTE } == 1) return null
    val loadedVersionId = chapters.firstOrNull()?.imageItemId?.toUUIDOrNull() ?: id
    return sourceId?.toServerSourceId()?.toUUIDOrNull()?.takeIf { it != loadedVersionId }
}

fun AfinityItem.isDownloading(): Boolean {
    return sources
        .filter { it.type == AfinitySourceType.LOCAL }
        .any { it.path.endsWith(".download") }
}

fun AfinityItem.isDownloaded(): Boolean {
    return sources
        .filter { it.type == AfinitySourceType.LOCAL }
        .any { !it.path.endsWith(".download") }
}
