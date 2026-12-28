package com.makd.afinity.ui.surprise

import androidx.annotation.StringRes
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.ui.theme.CardDimensions
import java.util.UUID

enum class SurpriseType(
    @param:StringRes val labelRes: Int,
    val itemTypes: List<String>,
    val coverRatio: Float,
) {
    MOVIE(
        R.string.media_type_movie,
        listOf("MOVIE"),
        CardDimensions.ASPECT_RATIO_PORTRAIT,
    ),
    SHOW(
        R.string.surprise_type_show,
        listOf("SERIES"),
        CardDimensions.ASPECT_RATIO_PORTRAIT,
    ),
    BOOK(
        R.string.media_type_book,
        listOf("BOOK"),
        CardDimensions.ASPECT_RATIO_PORTRAIT,
    ),
    VIDEO(
        R.string.media_info_section_video,
        listOf("VIDEO", "MUSIC_VIDEO"),
        CardDimensions.ASPECT_RATIO_LANDSCAPE,
    ),
    ALBUM(
        R.string.music_fallback_album,
        listOf("MUSIC_ALBUM"),
        CardDimensions.ASPECT_RATIO_SQUARE,
    ),
    AUDIOBOOK(
        R.string.notif_untitled_audiobook,
        listOf("AUDIO_BOOK"),
        CardDimensions.ASPECT_RATIO_SQUARE,
    ),
    PODCAST(
        R.string.media_type_podcast,
        emptyList(),
        CardDimensions.ASPECT_RATIO_SQUARE,
    );

    val isWatchable: Boolean
        get() = this == MOVIE || this == SHOW || this == VIDEO

    companion object {
        val TALL = setOf(MOVIE, SHOW, BOOK)
    }
}

sealed interface SurpriseScope {
    data object Everything : SurpriseScope

    data class JellyfinLibrary(val id: UUID, val name: String, val types: Set<SurpriseType>) :
        SurpriseScope

    data class AudiobookshelfLibrary(
        val id: String,
        val name: String,
        val isPodcast: Boolean,
    ) : SurpriseScope
}

data class SurpriseSources(
    val types: List<SurpriseType>,
    val hasJellyfinBooks: Boolean,
    val audiobookLibraryIds: List<String>,
    val podcastLibraryIds: List<String>,
)

sealed interface SurpriseTarget {
    data class Item(val item: AfinityItem) : SurpriseTarget

    data class Album(val id: String) : SurpriseTarget

    data class AudiobookshelfItem(val id: String) : SurpriseTarget
}

data class SurprisePick(
    val key: String,
    val type: SurpriseType,
    val title: String,
    val target: SurpriseTarget,
    val imageUrl: String?,
    val blurHash: String? = null,
    val year: Int? = null,
    val creator: String? = null,
    val communityRating: Float? = null,
    val criticRating: Float? = null,
)
