package com.makd.afinity.ui.music.genre

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.manager.AdminChangeBroadcaster
import com.makd.afinity.data.manager.AdminChangeKind
import com.makd.afinity.data.manager.DownloadPermissions
import com.makd.afinity.data.models.download.DownloadInfo
import com.makd.afinity.data.models.media.UserDataPatch
import com.makd.afinity.data.models.music.AfinityAlbum
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.download.DownloadRepository
import com.makd.afinity.data.repository.music.MusicRepository
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.navigation.MusicGenreKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

data class MusicGenreUiState(
    val albums: List<AfinityAlbum> = emptyList(),
    val artists: List<AfinityArtist> = emptyList(),
    val tracks: List<AfinityTrack> = emptyList(),
    val recentlyAdded: List<AfinityAlbum> = emptyList(),
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val trackDownloadInfos: Map<UUID, DownloadInfo> = emptyMap(),
)

@HiltViewModel(assistedFactory = MusicGenreViewModel.Factory::class)
class MusicGenreViewModel
@AssistedInject
constructor(
    private val musicRepository: MusicRepository,
    private val appDataRepository: AppDataRepository,
    private val downloadRepository: DownloadRepository,
    private val downloadPermissions: DownloadPermissions,
    private val adminChangeBroadcaster: AdminChangeBroadcaster,
    private val itemStore: ItemStore,
    @param:Assisted private val navKey: MusicGenreKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: MusicGenreKey): MusicGenreViewModel
    }

    val genreName: String = navKey.genreName
    val genreImageUrl: String? = navKey.imageUrl
    val genreId: UUID? =
        navKey.genreId?.let {
            runCatching { UUID.fromString(it) }.getOrNull()
        }
    private val libraryId: UUID? =
        navKey.libraryId?.let {
            runCatching { UUID.fromString(it) }.getOrNull()
        }

    val isDownloadAllowedByServer: StateFlow<Boolean> = downloadPermissions.isAllowedByServer

    val canDownloadOnNetwork: StateFlow<Boolean> = downloadPermissions.isAllowedOnNetwork

    val userProfileImageUrl: StateFlow<String?> = appDataRepository.userProfileImageUrl

    private val _uiState = MutableStateFlow(MusicGenreUiState())
    val uiState: StateFlow<MusicGenreUiState> =
        itemStore.project(viewModelScope, _uiState) { state ->
            val albums = liveOwners(state.albums)
            val artists = liveOwners(state.artists)
            val tracks = liveOwners(state.tracks)
            val recentlyAdded = liveOwners(state.recentlyAdded)
            if (
                albums === state.albums &&
                    artists === state.artists &&
                    tracks === state.tracks &&
                    recentlyAdded === state.recentlyAdded
            ) {
                state
            } else {
                state.copy(
                    albums = albums,
                    artists = artists,
                    tracks = tracks,
                    recentlyAdded = recentlyAdded,
                )
            }
        }

    init {
        viewModelScope.launch { loadGenreContent() }
        observeDownloads()

        viewModelScope.launch {
            adminChangeBroadcaster.changes.collect { change ->
                if (change.kind == AdminChangeKind.DELETED) return@collect
                val state = _uiState.value
                val ownIds = mutableSetOf<String>()
                genreId?.let { ownIds.add(it.toString()) }
                state.tracks.mapTo(ownIds) { it.id.toString() }
                state.albums.mapTo(ownIds) { it.id.toString() }
                if (change.itemId in ownIds) loadGenreContent(showLoading = false)
            }
        }
    }

    fun removeTrack(trackId: UUID) {
        _uiState.update { state ->
            state.copy(tracks = state.tracks.filterNot { it.id == trackId })
        }
    }

    private fun observeDownloads() {
        viewModelScope.launch {
            downloadRepository.getAllDownloadsFlow().collect { allDownloads ->
                _uiState.update {
                    it.copy(
                        trackDownloadInfos =
                            allDownloads
                                .filter { d -> d.itemType == "Audio" }
                                .associateBy { d -> d.itemId },
                    )
                }
            }
        }
    }

    fun toggleTrackFavorite(trackId: UUID) {
        val track = uiState.value.tracks.find { it.id == trackId } ?: return
        val newFavorite = !track.favorite
        itemStore.applyPatch(trackId, UserDataPatch(favorite = newFavorite))
        viewModelScope.launch {
            runCatching { musicRepository.setFavorite(trackId, newFavorite) }
                .onSuccess { appDataRepository.updateTrackFavoriteStatus(track, newFavorite) }
                .onFailure {
                    itemStore.applyPatch(trackId, UserDataPatch(favorite = track.favorite))
                }
        }
    }

    fun downloadTrack(trackId: UUID, volumeId: String? = null) {
        viewModelScope.launch {
            downloadRepository.startDownload(trackId, "", volumeId = volumeId).onFailure {
                Timber.e(it, "Failed to download track $trackId")
            }
        }
    }

    fun cancelTrackDownload(trackId: UUID) {
        val info = _uiState.value.trackDownloadInfos[trackId] ?: return
        viewModelScope.launch { downloadRepository.cancelDownload(info.id) }
    }

    private suspend fun loadGenreContent(showLoading: Boolean = true) {
        if (genreName.isBlank()) {
            _uiState.value = _uiState.value.copy(isLoading = false)
            return
        }
        if (showLoading) _uiState.value = _uiState.value.copy(isLoading = true, loadFailed = false)
        try {
            coroutineScope {
                val albumsJob = async {
                    musicRepository.getAlbumsByGenreResult(
                        genreName,
                        limit = 50,
                        parentId = libraryId,
                    )
                }
                val artistsJob = async {
                    musicRepository.getArtistsByGenreResult(
                        genreName,
                        limit = 50,
                        parentId = libraryId,
                    )
                }
                val tracksJob = async {
                    musicRepository.getTracksByGenreResult(
                        genreName,
                        limit = 50,
                        parentId = libraryId,
                    )
                }
                val recentJob = async {
                    musicRepository.getRecentlyAddedAlbumsByGenreResult(
                        genreName,
                        limit = 20,
                        parentId = libraryId,
                    )
                }
                val albums = albumsJob.await()
                val artists = artistsJob.await()
                val tracks = tracksJob.await()
                val recent = recentJob.await()
                val anyFailed =
                    albums.isFailure || artists.isFailure || tracks.isFailure || recent.isFailure
                if (anyFailed) {
                    listOf(albums, artists, tracks, recent).forEach { result ->
                        result.exceptionOrNull()?.let {
                            Timber.e(it, "Failed to load genre content for: $genreName")
                        }
                    }
                }
                val current = _uiState.value
                val hasContent =
                    current.albums.isNotEmpty() ||
                        current.artists.isNotEmpty() ||
                        current.tracks.isNotEmpty() ||
                        current.recentlyAdded.isNotEmpty()
                if (anyFailed && !showLoading && hasContent) return@coroutineScope
                _uiState.value =
                    current.copy(
                        albums = albums.getOrDefault(emptyList()),
                        artists = artists.getOrDefault(emptyList()),
                        tracks = tracks.getOrDefault(emptyList()),
                        recentlyAdded = recent.getOrDefault(emptyList()),
                        isLoading = false,
                        loadFailed = anyFailed,
                    )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load genre content for: $genreName")
            _uiState.value = _uiState.value.copy(isLoading = false, loadFailed = true)
        }
    }

    fun refresh() {
        viewModelScope.launch { loadGenreContent() }
    }
}
