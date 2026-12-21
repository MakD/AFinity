package com.makd.afinity.ui.tv.search

import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.common.CollectionType
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityPhoto
import com.makd.afinity.data.models.media.AfinityPhotoAlbum
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.music.AfinityAlbum
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.data.models.music.AfinityPlaylist
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.ui.search.SearchUiState

internal data class TvSearchResults(
    val movies: List<AfinityItem> = emptyList(),
    val shows: List<AfinityItem> = emptyList(),
    val episodes: List<AfinityEpisode> = emptyList(),
    val collections: List<AfinityItem> = emptyList(),
    val audiobooks: List<AfinityItem> = emptyList(),
    val videos: List<AfinityItem> = emptyList(),
    val photoAlbums: List<AfinityItem> = emptyList(),
    val photos: List<AfinityItem> = emptyList(),
    val others: List<AfinityItem> = emptyList(),
    val albums: List<AfinityAlbum> = emptyList(),
    val artists: List<AfinityArtist> = emptyList(),
    val tracks: List<AfinityTrack> = emptyList(),
    val playlists: List<AfinityPlaylist> = emptyList(),
    val requests: List<SearchResultItem> = emptyList(),
    val audiobookshelfItems: List<LibraryItem> = emptyList(),
) {
    val isEmpty: Boolean
        get() = this == None

    companion object {
        private val None = TvSearchResults()
    }
}

internal val SearchUiState.isAnySearchRunning: Boolean
    get() =
        isSearching ||
            isEpisodeSearching ||
            isMusicSearching ||
            isJellyseerrSearching ||
            isAudiobookshelfSearching

internal fun SearchUiState.tvSearchResults(): TvSearchResults {
    if (isJellyseerrSearchMode) return TvSearchResults(requests = jellyseerrSearchResults)
    if (isAudiobookshelfSearchMode) {
        return TvSearchResults(audiobookshelfItems = audiobookshelfSearchResults)
    }
    val library = selectedLibrary
    val showsMusic = library == null || library.type == CollectionType.Music
    val music = musicSearchResults.takeIf { showsMusic }
    return TvSearchResults(
        movies = searchResults.filterIsInstance<AfinityMovie>(),
        shows = searchResults.filterIsInstance<AfinityShow>(),
        episodes = episodeResults,
        collections = searchResults.filterIsInstance<AfinityBoxSet>(),
        audiobooks = searchResults.filterIsInstance<AfinityAudiobook>(),
        videos = searchResults.filter { it is AfinityVideo || it is AfinityMusicVideo },
        photoAlbums = searchResults.filterIsInstance<AfinityPhotoAlbum>(),
        photos = searchResults.filterIsInstance<AfinityPhoto>(),
        others = if (library == null) emptyList() else searchResults.filterNot { it.hasOwnRow },
        albums = music?.albums.orEmpty(),
        artists = music?.artists.orEmpty(),
        tracks = music?.tracks.orEmpty(),
        playlists = if (library == null) emptyList() else music?.playlists.orEmpty(),
        requests = if (library == null) jellyseerrSearchResults else emptyList(),
        audiobookshelfItems = if (library == null) audiobookshelfSearchResults else emptyList(),
    )
}

private val AfinityItem.hasOwnRow: Boolean
    get() =
        this is AfinityMovie ||
            this is AfinityShow ||
            this is AfinityBoxSet ||
            this is AfinityBook ||
            this is AfinityAudiobook ||
            this is AfinityVideo ||
            this is AfinityMusicVideo ||
            this is AfinityPhotoAlbum ||
            this is AfinityPhoto
