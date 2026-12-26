package com.makd.afinity.ui.music.artist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.manager.AdminChangeBroadcaster
import com.makd.afinity.data.manager.AdminChangeKind
import com.makd.afinity.data.manager.DownloadPermissions
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.models.download.DownloadInfo
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.UserDataPatch
import com.makd.afinity.data.models.music.AfinityAlbum
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.network.HotTracks
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.download.DownloadRepository
import com.makd.afinity.data.repository.lastfm.ArtistPopularity
import com.makd.afinity.data.repository.lastfm.LastFmRepository
import com.makd.afinity.data.repository.lastfm.PopularRanking
import com.makd.afinity.data.repository.lastfm.PopularitySource
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.music.MusicRepository
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.navigation.MusicArtistKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

data class MusicArtistUiState(
    val artist: AfinityArtist? = null,
    val preview: AfinityArtist? = null,
    val topTracks: List<AfinityTrack> = emptyList(),
    val albums: List<AfinityAlbum> = emptyList(),
    val appearsOn: List<AfinityAlbum> = emptyList(),
    val musicVideos: List<AfinityMusicVideo> = emptyList(),
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val trackDownloadInfos: Map<UUID, DownloadInfo> = emptyMap(),
    val isPopularRanked: Boolean = false,
    val hotTrackIds: Set<UUID> = emptySet(),
    val popularitySource: PopularitySource? = null,
)

@HiltViewModel(assistedFactory = MusicArtistViewModel.Factory::class)
class MusicArtistViewModel
@AssistedInject
constructor(
    private val musicRepository: MusicRepository,
    private val downloadRepository: DownloadRepository,
    private val adminChangeBroadcaster: AdminChangeBroadcaster,
    private val appDataRepository: AppDataRepository,
    private val downloadPermissions: DownloadPermissions,
    private val itemStore: ItemStore,
    private val lastFmRepository: LastFmRepository,
    private val offlineModeManager: OfflineModeManager,
    private val preferencesRepository: PreferencesRepository,
    private val mediaRepository: MediaRepository,
    @param:Assisted private val navKey: MusicArtistKey,
    @Assisted openedArtist: AfinityArtist?,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: MusicArtistKey, openedArtist: AfinityArtist?): MusicArtistViewModel
    }

    val artistId: UUID = UUID.fromString(navKey.artistId)

    val isDownloadAllowedByServer: StateFlow<Boolean> = downloadPermissions.isAllowedByServer

    val canDownloadOnNetwork: StateFlow<Boolean> = downloadPermissions.isAllowedOnNetwork

    private val _uiState =
        MutableStateFlow(
            MusicArtistUiState(
                preview =
                    itemStore.getAs<AfinityArtist>(artistId)
                        ?: openedArtist?.takeIf { it.name.isNotBlank() },
            ),
        )
    val uiState: StateFlow<MusicArtistUiState> =
        itemStore.project(viewModelScope, _uiState) { state ->
            val artist = state.artist?.let { liveOwner(it) }
            val topTracks = liveOwners(state.topTracks)
            val albums = liveOwners(state.albums)
            val appearsOn = liveOwners(state.appearsOn)
            val musicVideos = live(state.musicVideos)
            if (
                artist === state.artist &&
                    topTracks === state.topTracks &&
                    albums === state.albums &&
                    appearsOn === state.appearsOn &&
                    musicVideos === state.musicVideos
            ) {
                state
            } else {
                state.copy(
                    artist = artist,
                    topTracks = topTracks,
                    albums = albums,
                    appearsOn = appearsOn,
                    musicVideos = musicVideos,
                )
            }
        }

    private var popularityJob: Job? = null
    private var ranking: PopularRanking? = null
    private var playCountOrder: List<AfinityTrack> = emptyList()
    private var sortByLastFm = true

    init {
        load()
        observeDownloads()

        viewModelScope.launch {
            adminChangeBroadcaster.changes.collect { change ->
                if (change.kind == AdminChangeKind.DELETED) return@collect
                val state = _uiState.value
                val ownIds = mutableSetOf(artistId.toString())
                state.albums.mapTo(ownIds) { it.id.toString() }
                state.topTracks.mapTo(ownIds) { it.id.toString() }
                if (change.itemId in ownIds) load(showLoading = false)
            }
        }

        viewModelScope.launch {
            offlineModeManager.isOffline
                .drop(1)
                .filter { !it }
                .collect {
                    val state = _uiState.value
                    state.artist?.let { observeRanking(it, state.albums) }
                }
        }

        viewModelScope.launch {
            preferencesRepository
                .getLastFmPopularSortFlow()
                .distinctUntilChanged()
                .drop(1)
                .collect { enabled ->
                    sortByLastFm = enabled
                    popularityJob?.cancel()
                    _uiState.update {
                        if (enabled) it.copy(hotTrackIds = emptySet())
                        else
                            it.copy(
                                topTracks = playCountOrder,
                                isPopularRanked = false,
                            )
                    }
                    val state = _uiState.value
                    state.artist?.let { observeRanking(it, state.albums) }
                }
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

    suspend fun allTracks(): List<AfinityTrack> =
        musicRepository.getArtistTracks(artistId).ifEmpty { _uiState.value.topTracks }

    fun removeTrack(trackId: UUID) {
        _uiState.update { state ->
            state.copy(topTracks = state.topTracks.filterNot { it.id == trackId })
        }
    }

    private fun load(showLoading: Boolean = true) {
        viewModelScope.launch {
            if (showLoading) _uiState.update { it.copy(isLoading = true, loadFailed = false) }
            try {
                val artistDeferred = async { musicRepository.getArtistByIdResult(artistId) }
                val tracksDeferred = async {
                    musicRepository.getArtistTopTracks(artistId, limit = POPULAR_COUNT)
                }
                val albumsDeferred = async { musicRepository.getArtistAlbums(artistId) }
                val appearsDeferred = async { musicRepository.getArtistAppearsOn(artistId) }
                val musicVideosDeferred = async {
                    if (offlineModeManager.isCurrentlyOffline()) emptyList()
                    else mediaRepository.getMusicVideos(artistIds = listOf(artistId))
                }
                val sortDeferred = async {
                    preferencesRepository.getLastFmPopularSortFlow().first()
                }
                val rankingDeferred = async {
                    if (sortDeferred.await()) lastFmRepository.cachedRanking(artistId) else null
                }
                val rankedDeferred = async {
                    val cached = rankingDeferred.await() ?: return@async emptyList()
                    val byId = musicRepository.getTracksByIds(cached.trackIds).associateBy { it.id }
                    cached.trackIds.mapNotNull { byId[it] }
                }

                val artistResult = artistDeferred.await()
                if (artistResult.isFailure && !showLoading && _uiState.value.artist != null) {
                    return@launch
                }
                val artist = artistResult.getOrNull()
                val topTracks = tracksDeferred.await()
                val albums = albumsDeferred.await()
                val appearsOn = appearsDeferred.await()
                val musicVideos = musicVideosDeferred.await()
                val ranked = rankedDeferred.await()
                ranking = rankingDeferred.await()
                sortByLastFm = sortDeferred.await()
                playCountOrder = topTracks
                val popular =
                    if (ranked.isEmpty()) topTracks
                    else (ranked + topTracks).distinctBy { it.id }.take(POPULAR_COUNT)
                _uiState.update {
                    it.copy(
                        artist = artist,
                        topTracks = popular,
                        albums = albums,
                        appearsOn = appearsOn,
                        musicVideos = musicVideos,
                        isPopularRanked = ranked.isNotEmpty(),
                        isLoading = false,
                        loadFailed = artistResult.isFailure,
                    )
                }
                artist?.let { observeRanking(it, albums) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load artist $artistId")
                _uiState.update { it.copy(isLoading = false, loadFailed = true) }
            }
        }
    }

    fun refresh() = load()

    private fun observeRanking(artist: AfinityArtist, albums: List<AfinityAlbum>) {
        if (sortByLastFm) observePopularity(artist, albums) else observeHits(artist, albums)
    }

    private suspend fun popularityOf(artist: AfinityArtist, albums: List<AfinityAlbum>) =
        lastFmRepository.popularity(
            artistName = artist.name,
            artistId = artistId,
            musicBrainzId = artist.musicBrainzId,
            allowNetwork = offlineModeManager.isInternetAvailable(),
            freshForMs = LastFmRepository.freshnessFor(albums.map { it.productionYear }),
        )

    private fun observeHits(artist: AfinityArtist, albums: List<AfinityAlbum>) {
        popularityJob?.cancel()
        popularityJob = viewModelScope.launch {
            popularityOf(artist, albums).collect { popularity ->
                val shown = _uiState.value.topTracks
                val hot =
                    withContext(Dispatchers.Default) {
                        HotTracks.hits(shown, { it.name }, popularity.index).map { it.id }.toSet()
                    }
                _uiState.update {
                    it.copy(hotTrackIds = hot, popularitySource = popularity.source)
                }
            }
        }
    }

    private fun observePopularity(artist: AfinityArtist, albums: List<AfinityAlbum>) {
        popularityJob?.cancel()
        popularityJob = viewModelScope.launch {
            var trackCount: Int? = null
            var countLoaded = false
            popularityOf(artist, albums).collect { popularity ->
                if (!countLoaded) {
                    trackCount = musicRepository.getArtistTrackCount(artistId)
                    countLoaded = true
                }
                val current = ranking
                val upToDate =
                    current != null &&
                        current.lastFmVersion == popularity.version &&
                        (trackCount == null || current.trackCount == trackCount)
                if (!upToDate || !_uiState.value.isPopularRanked) {
                    rebuildPopular(popularity, trackCount)
                }
                _uiState.update { it.copy(popularitySource = popularity.source) }
            }
        }
    }

    private suspend fun rebuildPopular(popularity: ArtistPopularity, trackCount: Int?) {
        val pool = musicRepository.getArtistTopTracks(artistId, limit = POPULARITY_POOL_SIZE)
        val ranked =
            withContext(Dispatchers.Default) {
                HotTracks.rank(
                    pool.sortedWith(
                        compareByDescending<AfinityTrack> { it.playCount ?: 0 }
                            .thenBy { it.productionYear ?: Int.MAX_VALUE },
                    ),
                    { it.name },
                    popularity.index,
                )
            }
        if (ranked.isEmpty()) return
        val popular = (ranked + playCountOrder).distinctBy { it.id }.take(POPULAR_COUNT)
        _uiState.update { it.copy(topTracks = popular, isPopularRanked = true) }
        if (trackCount != null) {
            val updated =
                PopularRanking(
                    trackIds = ranked.take(POPULAR_COUNT).map { it.id },
                    trackCount = trackCount,
                    lastFmVersion = popularity.version,
                )
            ranking = updated
            lastFmRepository.saveRanking(artistId, updated)
        }
    }

    fun toggleTrackFavorite(trackId: UUID) {
        val track = uiState.value.topTracks.find { it.id == trackId } ?: return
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

    fun toggleFavorite() {
        val artist = uiState.value.artist ?: return
        val newFavorite = !artist.favorite
        itemStore.applyPatch(artist.id, UserDataPatch(favorite = newFavorite))
        viewModelScope.launch {
            runCatching { musicRepository.setFavorite(artist.id, newFavorite) }
                .onSuccess {
                    appDataRepository.updateArtistFavoriteStatus(artist, newFavorite)
                    adminChangeBroadcaster.notifyItemChanged(artist.id.toString())
                }
                .onFailure {
                    itemStore.applyPatch(artist.id, UserDataPatch(favorite = artist.favorite))
                }
        }
    }

    fun downloadArtist() {
        viewModelScope.launch {
            downloadRepository.startArtistDownload(artistId).onFailure {
                Timber.e(it, "Failed to initMonitoring artist download")
            }
        }
    }

    fun downloadAlbum(albumId: UUID) {
        viewModelScope.launch {
            downloadRepository.startAlbumDownload(albumId).onFailure {
                Timber.e(it, "Failed to initMonitoring album download for $albumId")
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

    private companion object {
        const val POPULAR_COUNT = 10
        const val POPULARITY_POOL_SIZE = 500
    }
}
