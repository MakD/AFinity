package com.makd.afinity.data.models.music

import com.makd.afinity.data.models.media.AfinityExternalUrl
import com.makd.afinity.data.models.media.AfinityImages
import com.makd.afinity.data.models.media.AfinityUserDataOwner
import java.util.UUID

data class AfinityArtist(
    override val id: UUID,
    val name: String,
    val overview: String?,
    val externalUrls: List<AfinityExternalUrl>? = null,
    val albumCount: Int?,
    val genres: List<String>,
    override val favorite: Boolean,
    val images: AfinityImages,
    override val liked: Boolean = false,
    override val played: Boolean = false,
    override val playbackPositionTicks: Long = 0L,
    val musicBrainzId: String? = null,
) : AfinityUserDataOwner

fun artistNamed(id: UUID, name: String?): AfinityArtist =
    AfinityArtist(
        id = id,
        name = name.orEmpty(),
        overview = null,
        albumCount = null,
        genres = emptyList(),
        favorite = false,
        images = AfinityImages(),
    )

fun AfinityTrack.mainArtist(): AfinityArtist? = artistId?.let { id ->
    artistNamed(id, artists.firstOrNull() ?: artist)
}

fun AfinityAlbum.mainArtist(): AfinityArtist? = artistId?.let { id ->
    artistNamed(id, artists.firstOrNull() ?: artist)
}
