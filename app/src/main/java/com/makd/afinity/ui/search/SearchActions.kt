package com.makd.afinity.ui.search

import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.media.AfinityItem

class SearchActions(
    val onBackClick: () -> Unit,
    val onItemClick: (AfinityItem) -> Unit,
    val onGenreClick: (String) -> Unit,
    val onSeriesClick: (String) -> Unit,
    val onPersonClick: (String) -> Unit,
    val onAudiobookshelfItemClick: (String) -> Unit,
    val onAudiobookshelfGenreClick: (String) -> Unit,
    val onMusicAlbumClick: (String) -> Unit,
    val onMusicArtistClick: (String) -> Unit,
    val onMusicPlaylistClick: (String) -> Unit,
    val onSeerrMediaClick: (SearchResultItem) -> Unit,
    val onEditMetadataClick: (String) -> Unit,
    val onEditImagesClick: (String) -> Unit,
    val onEditLyricsClick: (String) -> Unit,
)
