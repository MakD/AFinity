package com.makd.afinity.ui.item

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.makd.afinity.R
import com.makd.afinity.data.manager.AdminChangeBroadcaster
import com.makd.afinity.data.manager.AdminChangeKind
import com.makd.afinity.data.manager.Connectivity
import com.makd.afinity.data.manager.DownloadPermissions
import com.makd.afinity.data.manager.MediaChangeManager
import com.makd.afinity.data.manager.MediaChangeSource
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.manager.PlaybackEvent
import com.makd.afinity.data.manager.PlaybackStateManager
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.manager.UnreachableReason
import com.makd.afinity.data.manager.putFrom
import com.makd.afinity.data.manager.resolveTargetItem
import com.makd.afinity.data.models.admin.AdminPermissionDeniedException
import com.makd.afinity.data.models.admin.AdminRequestStillRunningException
import com.makd.afinity.data.models.curated.CuratedPlacement
import com.makd.afinity.data.models.download.DownloadInfo
import com.makd.afinity.data.models.download.DownloadQuality
import com.makd.afinity.data.models.download.DownloadStatus
import com.makd.afinity.data.models.download.combinedSecondsLeft
import com.makd.afinity.data.models.download.expectedTotalBytes
import com.makd.afinity.data.models.download.hasEstimatedTotal
import com.makd.afinity.data.models.extensions.toAfinityAlbum
import com.makd.afinity.data.models.extensions.toAfinityArtist
import com.makd.afinity.data.models.extensions.toAfinityBoxSet
import com.makd.afinity.data.models.extensions.toAfinityItem
import com.makd.afinity.data.models.extensions.toAfinityMusicVideo
import com.makd.afinity.data.models.extensions.toAfinitySeason
import com.makd.afinity.data.models.extensions.toAfinityTrack
import com.makd.afinity.data.models.extensions.toAfinityVideo
import com.makd.afinity.data.models.extensions.toAfinityVideoPlaylist
import com.makd.afinity.data.models.external.ExternalTitles
import com.makd.afinity.data.models.jellyseerr.MediaDetails
import com.makd.afinity.data.models.jellyseerr.MediaType as SeerrMediaType
import com.makd.afinity.data.models.mdblist.MdbListRating
import com.makd.afinity.data.models.mdblist.MdbListRatingBadges
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityChapter
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinitySourceType
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.ThemeSong
import com.makd.afinity.data.models.media.UserDataPatch
import com.makd.afinity.data.models.media.missingChaptersVersionId
import com.makd.afinity.data.models.media.toAfinityEpisode
import com.makd.afinity.data.models.media.toAfinityMovie
import com.makd.afinity.data.models.media.toAfinityShow
import com.makd.afinity.data.models.media.toServerSourceId
import com.makd.afinity.data.models.media.withUserDataFrom
import com.makd.afinity.data.models.media.withUserDataPatch
import com.makd.afinity.data.models.music.AfinityAlbum
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.player.VideoQuality
import com.makd.afinity.data.models.tmdb.TmdbRegionProviders
import com.makd.afinity.data.models.tmdb.TmdbReview
import com.makd.afinity.data.models.wikidata.WikidataAwards
import com.makd.afinity.data.models.wikidata.WikidataSubjectType
import com.makd.afinity.data.paging.EpisodesPagingSource
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.ExternalTitlesRepository
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.admin.AdminRepository
import com.makd.afinity.data.repository.auth.AuthRepository
import com.makd.afinity.data.repository.curated.CuratedListRepository
import com.makd.afinity.data.repository.download.DownloadRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.media.VersionDetailsLoader
import com.makd.afinity.data.repository.metadata.ItemMetadataFetcher
import com.makd.afinity.data.repository.music.MusicRepository
import com.makd.afinity.data.repository.server.ServerRepository
import com.makd.afinity.data.repository.userdata.UserDataRepository
import com.makd.afinity.data.repository.wikidata.WikidataAwardsRepository
import com.makd.afinity.data.storage.StorageLocationProvider
import com.makd.afinity.data.storage.StorageVolumeInfo
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.data.store.QueryInvalidator
import com.makd.afinity.data.store.QueryKey
import com.makd.afinity.data.store.withUserDataOverlay
import com.makd.afinity.navigation.ItemDetailKey
import com.makd.afinity.player.theme.ThemeMusicPlayer
import com.makd.afinity.ui.components.DownloadConfirm
import com.makd.afinity.ui.components.DownloadConfirmKind
import com.makd.afinity.ui.components.EpisodeSelection
import com.makd.afinity.ui.components.singleDownloadConfirm
import com.makd.afinity.ui.curated.CuratedListCardState
import com.makd.afinity.ui.item.components.shared.MediaSourceOption
import com.makd.afinity.ui.item.components.shared.peopleOfKind
import com.makd.afinity.ui.item.delegates.ItemDownloadDelegate
import com.makd.afinity.ui.item.delegates.ItemUserDataDelegate
import com.makd.afinity.ui.player.PlaylistManager
import com.makd.afinity.util.NetworkConnectivityMonitor
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.PersonKind
import org.jellyfin.sdk.model.api.UserItemDataDto
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import timber.log.Timber

@HiltViewModel(assistedFactory = ItemDetailViewModel.Factory::class)
class ItemDetailViewModel
@AssistedInject
constructor(
    @param:ApplicationContext private val context: Context,
    private val appDataRepository: AppDataRepository,
    private val userDataRepository: UserDataRepository,
    private val mediaRepository: MediaRepository,
    private val sessionManager: SessionManager,
    private val itemMetadataFetcher: ItemMetadataFetcher,
    private val downloadRepository: DownloadRepository,
    private val databaseRepository: DatabaseRepository,
    private val offlineModeManager: OfflineModeManager,
    private val authRepository: AuthRepository,
    private val playbackStateManager: PlaybackStateManager,
    private val adminChangeBroadcaster: AdminChangeBroadcaster,
    private val adminRepository: AdminRepository,
    private val mediaChangeManager: MediaChangeManager,
    private val serverRepository: ServerRepository,
    private val itemDownloadDelegate: ItemDownloadDelegate,
    private val itemUserDataDelegate: ItemUserDataDelegate,
    private val preferencesRepository: PreferencesRepository,
    private val storageLocationProvider: StorageLocationProvider,
    networkMonitor: NetworkConnectivityMonitor,
    private val downloadPermissions: DownloadPermissions,
    private val itemStore: ItemStore,
    private val queryInvalidator: QueryInvalidator,
    private val wikidataAwardsRepository: WikidataAwardsRepository,
    private val externalTitlesRepository: ExternalTitlesRepository,
    private val musicRepository: MusicRepository,
    val themeMusicPlayer: ThemeMusicPlayer,
    private val playlistManager: PlaylistManager,
    private val curatedListRepository: CuratedListRepository,
    private val jellyseerrRepository: JellyseerrRepository,
    private val versionDetailsLoader: VersionDetailsLoader,
    @param:Assisted private val navKey: ItemDetailKey,
    @Assisted openedItem: AfinityItem?,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: ItemDetailKey, openedItem: AfinityItem?): ItemDetailViewModel
    }

    private val itemId: UUID = UUID.fromString(navKey.itemId)

    private val itemType: String? = navKey.itemType
    private val seriesId: UUID? =
        navKey.seriesId?.let {
            try {
                UUID.fromString(it)
            } catch (_: Exception) {
                null
            }
        }

    private val _episodesPagingData = MutableStateFlow<Flow<PagingData<AfinityEpisode>>?>(null)
    private var currentEpisodesPagingSource: EpisodesPagingSource? = null

    private fun applyUpdatesToPagingFlow(
        baseFlow: Flow<PagingData<AfinityEpisode>>,
    ): Flow<PagingData<AfinityEpisode>> {
        return baseFlow.withUserDataOverlay(appDataRepository.userDataOverlay, itemStore)
    }

    private var bulkDownloadJob: Job? = null
    private var boxSetLoadJob: Job? = null
    private var itemLastLoadedAt = System.currentTimeMillis()
    private var itemLastServerFetchAt = 0L
    private var themeLookupStarted = false

    private companion object {
        const val SERVER_SYNC_FRESHNESS_MS = 3_000L
    }

    private val _uiState =
        MutableStateFlow(
            ItemDetailUiState(preview = openedItem ?: itemStore.getAs<AfinityItem>(itemId)),
        )
    val uiState: StateFlow<ItemDetailUiState> =
        itemStore.project(viewModelScope, _uiState) { state ->
            val similar = live(state.similarItems)
            val boxSet = live(state.boxSetItems)
            val boxSetAlbums = liveOwners(state.boxSetAlbums)
            val boxSetArtists = liveOwners(state.boxSetArtists)
            val boxSetTracks = liveOwners(state.boxSetTracks)
            val seasons = live(state.seasons)
            val parts = live(state.movieParts)
            val specials = live(state.specialFeatures)
            val trailers = live(state.localTrailers)
            val containing = live(state.containingBoxSets)
            val related =
                liveNested(
                    state.relatedRows,
                    { it.items },
                    { row, items -> row.copy(items = items) },
                )
            if (
                similar === state.similarItems &&
                    boxSet === state.boxSetItems &&
                    boxSetAlbums === state.boxSetAlbums &&
                    boxSetArtists === state.boxSetArtists &&
                    boxSetTracks === state.boxSetTracks &&
                    seasons === state.seasons &&
                    parts === state.movieParts &&
                    specials === state.specialFeatures &&
                    trailers === state.localTrailers &&
                    containing === state.containingBoxSets &&
                    related === state.relatedRows
            ) {
                state
            } else {
                state.copy(
                    similarItems = similar,
                    boxSetItems = boxSet,
                    boxSetAlbums = boxSetAlbums,
                    boxSetArtists = boxSetArtists,
                    boxSetTracks = boxSetTracks,
                    seasons = seasons,
                    movieParts = parts,
                    specialFeatures = specials,
                    localTrailers = trailers,
                    containingBoxSets = containing,
                    relatedRows = related,
                )
            }
        }

    val isAdmin: StateFlow<Boolean> =
        sessionManager.currentSession
            .map { it?.isAdmin == true }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val isOffline: StateFlow<Boolean> = offlineModeManager.isOffline

    val canManageCollections: StateFlow<Boolean> =
        sessionManager.currentSession
            .map { it?.canManageCollections == true || it?.isAdmin == true }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val mayDeleteMedia: StateFlow<Boolean> =
        sessionManager.currentSession
            .map { it?.isAdmin == true || it?.canDeleteMedia == true }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _deletableItemIds = MutableStateFlow<Set<UUID>>(emptySet())
    val deletableItemIds: StateFlow<Set<UUID>> = _deletableItemIds.asStateFlow()

    val isDownloadAllowedByServer: StateFlow<Boolean> = downloadPermissions.isAllowedByServer

    val canDownloadOnNetwork: StateFlow<Boolean> = downloadPermissions.isAllowedOnNetwork

    private val _selectedMediaSource = MutableStateFlow<MediaSourceOption?>(null)
    val selectedMediaSource = _selectedMediaSource.asStateFlow()
    private var versionPositionsJob: Job? = null
    private var versionDetailsOutdated = false

    private val _collectionPlaybackEvents = MutableSharedFlow<CollectionPlaybackEvent>()
    val collectionPlaybackEvents: SharedFlow<CollectionPlaybackEvent> =
        _collectionPlaybackEvents.asSharedFlow()
    private var collectionPlaybackJob: Job? = null

    private val showKeys = MutableStateFlow<Map<UUID, UUID>>(emptyMap())

    private suspend fun showCuratedLists(placements: List<CuratedPlacement>) {
        _uiState.update { state ->
            state.copy(curatedLists = placements.map { CuratedListCardState(it) })
        }
        val lists = placements.map { it.list }
        val counts =
            lists.filterNot { it.isRanked }.associateWith { curatedListRepository.ownedCount(it) }
        if (counts.isNotEmpty()) {
            _uiState.update { state ->
                state.copy(
                    curatedLists =
                        placements.map { CuratedListCardState(it, ownedCount = counts[it.list]) },
                )
            }
        }
        curatedListRepository.preparePages(lists)
    }

    fun selectMediaSource(source: MediaSourceOption) {
        _selectedMediaSource.value = source
    }

    init {
        viewModelScope.launch {
            _uiState.first { it.item != null || it.error != null }
            val loaded = _uiState.value.item
            if (loaded == null || loaded is AfinityBoxSet) return@launch
            try {
                val boxSets =
                    mediaRepository.getBoxSetsContaining(
                        itemId = itemId,
                        fields = FieldSets.MEDIA_ITEM_CARDS,
                    )
                _uiState.update { it.copy(containingBoxSets = boxSets) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load containing BoxSets in init")
            }
        }

        viewModelScope.launch {
            _uiState
                .mapNotNull { state ->
                    state.item?.takeIf { it is AfinityMovie || it is AfinityShow }
                }
                .map { item ->
                    Triple(
                        item.providerIds?.get("Imdb"),
                        item.providerIds?.get("Tmdb"),
                        item is AfinityShow,
                    )
                }
                .distinctUntilChanged()
                .collectLatest { (imdbId, tmdbId, isSeries) ->
                    curatedListRepository.placements(imdbId, tmdbId, isSeries).collectLatest {
                        placements ->
                        showCuratedLists(placements)
                    }
                }
        }

        loadItem()
        observeDownloadStatus()
        observeSeerrShow()

        viewModelScope.launch {
            networkMonitor.isNetworkAvailable
                .filter { it }
                .drop(1)
                .collect {
                    val item = _uiState.value.item ?: return@collect
                    _uiState.update { it.copy(hasInternet = true) }
                    if (
                        (item is AfinityShow || item is AfinitySeason) &&
                            _uiState.value.nextEpisode == null
                    ) {
                        fetchNextEpisodeFor(item)
                    }
                    if (
                        _uiState.value.wikidataAwards == null &&
                            !_uiState.value.isLoadingWikidataAwards
                    ) {
                        loadWikidataAwards(item, hasInternet = true)
                    }
                    if (item !is AfinityMovie && item !is AfinityShow) return@collect
                    val s = _uiState.value
                    if (
                        !s.isLoadingReviews &&
                            s.tmdbReviews.isEmpty() &&
                            s.mdbRatings.isEmpty() &&
                            !s.mdbRatingBadges.hasAny &&
                            s.omdbAwards == null &&
                            s.watchProviders == null
                    ) {
                        loadReviewsAndRatings(item)
                    }
                }
        }

        viewModelScope.launch {
            adminChangeBroadcaster.changes
                .filter { it.itemId == itemId.toString() && it.kind == AdminChangeKind.METADATA }
                .collect {
                    forceReloadFromServer()
                    refreshContainingBoxSets()
                }
        }

        viewModelScope.launch {
            adminChangeBroadcaster.changes
                .filter { it.kind == AdminChangeKind.IMAGES && it.itemId in castIds() }
                .collect { refreshCastImages() }
        }

        viewModelScope.launch {
            queryInvalidator.invalidations.collect { keys ->
                if (
                    QueryKey.BoxSetChildren(itemId) in keys && _uiState.value.item is AfinityBoxSet
                ) {
                    loadBoxSetItems(itemId)
                }
                if (QueryKey.ContainingBoxSets(itemId) in keys) {
                    try {
                        refreshContainingBoxSets()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to refresh containing BoxSets")
                    }
                }
            }
        }

        viewModelScope.launch {
            playbackStateManager.playbackEvents.collect { event ->
                if (_uiState.value.item == null) return@collect
                when (event) {
                    is PlaybackEvent.Stopped -> {
                        if (offlineModeManager.isCurrentlyOffline()) {
                            applyLocalPlayback(
                                event.itemId,
                                UserDataPatch(
                                    played = if (event.played) true else null,
                                    playbackPositionTicks = event.positionTicks,
                                ),
                            )
                        }
                    }
                    is PlaybackEvent.SavedLocally -> applyStoredPlayback(event.itemId)
                }
            }
        }

        viewModelScope.launch {
            appDataRepository.lastResyncAt.collect { at ->
                if (at <= itemLastLoadedAt) return@collect
                Timber.d("Resync after reconnect — refreshing item detail")
                itemLastLoadedAt = System.currentTimeMillis()
                refreshFromCacheImmediate()
                refreshVersionPositions()
            }
        }

        viewModelScope.launch {
            _uiState
                .map { state -> state.item?.let { alternateVersionIds(it) }.orEmpty() }
                .distinctUntilChanged()
                .collect { refreshVersionPositions() }
        }

        viewModelScope.launch {
            mediaChangeManager.mediaChanges.collect { event ->
                val item = _uiState.value.item ?: return@collect
                val versionIds = alternateVersionIds(item)
                if (versionIds.isEmpty()) return@collect
                if (event.itemId == item.id || event.itemId in versionIds.values) {
                    if (event.isContentChange) versionDetailsOutdated = true
                    refreshVersionPositions()
                }
            }
        }

        viewModelScope.launch {
            mediaChangeManager.mediaChanges.collect { event ->
                val currentItem = _uiState.value.item ?: return@collect
                val targetItem =
                    event.resolveTargetItem(
                        mediaRepository = mediaRepository,
                        heldItem = { id ->
                            _uiState.value.item?.takeIf { it.id == id }
                                ?: episodeSelection.selected.value?.takeIf { it.id == id }
                                ?: uiState.value.similarItems.firstOrNull { it.id == id }
                                ?: uiState.value.boxSetItems.firstOrNull { it.id == id }
                                ?: _uiState.value.nextEpisode?.takeIf { it.id == id }
                                ?: itemStore.get(id) as? AfinityItem
                        },
                    )
                val trueSeriesId =
                    event.seriesId
                        ?: (targetItem as? AfinityEpisode)?.seriesId
                        ?: (targetItem as? AfinitySeason)?.seriesId
                val trueSeasonId = event.seasonId ?: (targetItem as? AfinityEpisode)?.seasonId
                val isInBoxSet = _uiState.value.boxSetItems.any { it.id == event.itemId }

                val isRelated =
                    event.itemId == currentItem.id ||
                        trueSeriesId == currentItem.id ||
                        trueSeasonId == currentItem.id ||
                        event.itemId == _uiState.value.nextEpisode?.id ||
                        isInBoxSet
                if (
                    !event.isContentChange &&
                        trueSeriesId != null &&
                        trueSeriesId != event.itemId &&
                        event.parentItem == null &&
                        uiState.value.similarItems.any { it.id == trueSeriesId }
                ) {
                    this@launch.launch {
                        try {
                            mediaRepository.refreshItemUserData(trueSeriesId)?.let {
                                itemStore.putUserDataFrom(listOf(it))
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to refresh series in similar items: $trueSeriesId")
                        }
                    }
                }

                if (!isRelated) return@collect

                targetItem?.let { item ->
                    if (item is AfinityEpisode) {
                        itemStore.putFrom(event, listOf(item))
                        episodeSelection.refresh(item)
                    }

                    if (item.id == currentItem.id) {
                        _uiState.update { it.copy(item = item) }
                        val membershipMayHaveChanged =
                            currentItem !is AfinityBoxSet &&
                                event.source != MediaChangeSource.PLAYBACK &&
                                !event.isUserDataChange
                        if (membershipMayHaveChanged) {
                            this@launch.launch {
                                try {
                                    val freshBoxSets =
                                        mediaRepository.getBoxSetsContaining(
                                            itemId = currentItem.id,
                                            fields = FieldSets.MEDIA_ITEM_CARDS,
                                        )
                                    if (freshBoxSets != _uiState.value.containingBoxSets) {
                                        _uiState.update {
                                            it.copy(containingBoxSets = freshBoxSets)
                                        }
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Timber.e(e, "Failed to refresh containing BoxSets")
                                }
                            }
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            mediaChangeManager.batches.collect { batch ->
                val state = _uiState.value
                val currentItem = state.item ?: return@collect
                val isInBoxSet = state.boxSetItems.any { batch.affects(it.id) }

                if (
                    currentItem !is AfinityShow &&
                        currentItem !is AfinitySeason &&
                        !(currentItem is AfinityBoxSet && isInBoxSet)
                ) {
                    return@collect
                }
                val concernsPage =
                    isInBoxSet ||
                        batch.affects(currentItem.id) ||
                        (currentItem is AfinityShow &&
                            batch.affectsAny(state.seasons.map { it.id })) ||
                        batch.changes.any { it.isUserDataChange && it.seriesId != null }
                if (!concernsPage) return@collect

                try {
                    val nextEp =
                        when (currentItem) {
                            is AfinityShow -> mediaRepository.getEpisodeToPlay(currentItem.id)
                            is AfinitySeason ->
                                mediaRepository.getEpisodeToPlayForSeason(
                                    currentItem.id,
                                    currentItem.seriesId,
                                )
                            else -> null
                        }
                    if (nextEp != null) itemStore.putUserDataFrom(listOf(nextEp))
                    if (nextEp != null && nextEp != _uiState.value.nextEpisode) {
                        _uiState.update { it.copy(nextEpisode = nextEp) }
                    }

                    if (currentItem is AfinityShow) {
                        val freshSeasons =
                            mediaRepository.getSeasons(currentItem.id, FieldSets.SEASON_CARDS)
                        itemStore.putUserDataFrom(freshSeasons)
                        _uiState.update { it.copy(seasons = freshSeasons) }
                    }

                    val carried =
                        batch.changes
                            .firstNotNullOfOrNull { change ->
                                change.parentItem?.takeIf { it.id == currentItem.id }
                                    ?: change.updatedItem?.takeIf {
                                        batch.source == MediaChangeSource.WEBSOCKET &&
                                            it.id == currentItem.id
                                    }
                            }
                            ?.takeIf { it::class == currentItem::class }
                            ?.let { currentItem.withUserDataFrom(it) }
                    val freshMainItem = carried ?: mediaRepository.getItemById(currentItem.id)
                    if (freshMainItem != null) itemStore.put(freshMainItem)
                    if (freshMainItem != null && freshMainItem != _uiState.value.item) {
                        _uiState.update { it.copy(item = freshMainItem) }

                        if (currentItem is AfinityBoxSet) {
                            mediaChangeManager.notifyItemChanged(currentItem.id, null, null)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed background patch for series/season/boxset counts")
                }
            }
        }
    }

    private fun showKeyOf(seriesId: UUID): String =
        (showKeys.value[seriesId] ?: seriesId).toString()

    private fun seriesNeedingKey(
        item: AfinityItem?,
        boxSetItems: List<AfinityItem>,
        downloads: List<DownloadInfo>,
    ): Set<UUID> {
        val shows = buildList {
            when (item) {
                is AfinityShow -> add(item.id to item.name)
                is AfinitySeason -> add(item.seriesId to item.seriesName)
                is AfinityBoxSet ->
                    boxSetItems.forEach { child ->
                        when (child) {
                            is AfinityShow -> add(child.id to child.name)
                            is AfinitySeason -> add(child.seriesId to child.seriesName)
                            else -> Unit
                        }
                    }
                else -> Unit
            }
        }
        if (shows.isEmpty()) return emptySet()
        val episodeDownloads = downloads.filter { it.itemType == "Episode" }
        return shows
            .filter { (id, name) ->
                val idString = id.toString()
                episodeDownloads.none { it.seriesId == idString } &&
                    episodeDownloads.any { it.seriesName == name }
            }
            .mapTo(HashSet()) { it.first }
    }

    private fun observeDownloadStatus() {
        viewModelScope.launch {
            try {
                combine(
                        _uiState
                            .map { state ->
                                state.item to
                                    (if (state.item is AfinityBoxSet) state.boxSetItems
                                    else emptyList())
                            }
                            .distinctUntilChanged(),
                        downloadRepository.getAllDownloadsFlow(),
                    ) { (item, boxSetItems), downloads ->
                        seriesNeedingKey(item, boxSetItems, downloads)
                    }
                    .distinctUntilChanged()
                    .collect { pending ->
                        pending
                            .filterNot { it in showKeys.value }
                            .forEach { id ->
                                val key = mediaRepository.getShowKey(id) ?: id
                                showKeys.update { it + (id to key) }
                            }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to resolve show keys for download status")
            }
        }
        viewModelScope.launch {
            try {
                combine(
                        _uiState
                            .map { state ->
                                state.item to
                                    (if (state.item is AfinityBoxSet) state.boxSetItems
                                    else emptyList())
                            }
                            .distinctUntilChanged(),
                        downloadRepository.getAllDownloadsFlow(),
                        showKeys,
                    ) { (item, boxSetItems), downloads, _ ->
                        computeDownloadInfo(item, downloads, boxSetItems) to
                            computeDownloadUnavailable(item, downloads, boxSetItems)
                    }
                    .collect { (downloadInfo, unavailable) ->
                        _uiState.value =
                            _uiState.value.copy(
                                downloadInfo = downloadInfo,
                                downloadUnavailable = unavailable,
                            )
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to observe download status")
            }
        }
    }

    /**
     * Whether the completed download(s) for [item] live on storage that is no longer mounted (e.g.
     * an SD card was removed). For shows/seasons this is only true when *every* constituent
     * completed download is on an unavailable volume, so a partially-available set still reads as
     * available.
     */
    private fun computeDownloadUnavailable(
        item: AfinityItem?,
        downloads: List<DownloadInfo>,
        boxSetItems: List<AfinityItem>,
    ): Boolean {
        if (item == null) return false
        val relevant =
            when (item) {
                is AfinityShow -> downloads.filter { it.seriesId == showKeyOf(item.id) }
                is AfinitySeason ->
                    downloads.filter {
                        it.seriesId == showKeyOf(item.seriesId) &&
                            it.seasonNumber == item.indexNumber
                    }
                is AfinityBoxSet -> collectionDownloads(boxSetItems, downloads)
                else -> downloads.filter { it.itemId == itemId }
            }
        val completed = relevant.filter { it.status == DownloadStatus.COMPLETED }
        if (completed.isEmpty()) return false
        val mounted = storageLocationProvider.mountedVolumeIds()
        return completed.all { it.storageVolumeId !in mounted }
    }

    private fun collectionDownloads(
        boxSetItems: List<AfinityItem>,
        downloads: List<DownloadInfo>,
    ): List<DownloadInfo> {
        if (boxSetItems.isEmpty()) return emptyList()
        val itemIds = HashSet<UUID>()
        val seriesIds = HashSet<String>()
        val seasons = HashSet<Pair<String, Int?>>()
        boxSetItems.forEach { child ->
            when (child) {
                is AfinityShow -> seriesIds += showKeyOf(child.id)
                is AfinitySeason -> seasons += showKeyOf(child.seriesId) to child.indexNumber
                is AfinityMovie,
                is AfinityEpisode -> itemIds += child.id
                else -> Unit
            }
        }
        return downloads.filter { download ->
            download.itemId in itemIds ||
                download.seriesId in seriesIds ||
                (download.seriesId to download.seasonNumber) in seasons
        }
    }

    private fun computeDownloadInfo(
        item: AfinityItem?,
        downloads: List<DownloadInfo>,
        boxSetItems: List<AfinityItem>,
    ): DownloadInfo? {
        return when (item) {
            is AfinityBoxSet ->
                aggregateDownloadInfo(collectionDownloads(boxSetItems, downloads), item.id)
            is AfinityShow -> {
                val seriesDownloads = downloads.filter { it.seriesId == showKeyOf(item.id) }
                aggregateDownloadInfo(seriesDownloads, item.id)
            }
            is AfinitySeason -> {
                val seriesDownloads = downloads.filter {
                    it.seriesId == showKeyOf(item.seriesId) && it.seasonNumber == item.indexNumber
                }
                aggregateDownloadInfo(seriesDownloads, item.id)
            }
            else -> downloads.find { it.itemId == itemId }
        }
    }

    private fun aggregateDownloadInfo(
        downloads: List<DownloadInfo>,
        parentId: UUID,
    ): DownloadInfo? {
        if (downloads.isEmpty()) return null
        val status =
            when {
                downloads.any { it.status == DownloadStatus.DOWNLOADING } ->
                    DownloadStatus.DOWNLOADING
                downloads.any { it.status == DownloadStatus.QUEUED } -> DownloadStatus.QUEUED
                downloads.all { it.status == DownloadStatus.COMPLETED } -> DownloadStatus.COMPLETED
                downloads.any { it.status == DownloadStatus.FAILED } -> DownloadStatus.FAILED
                else -> DownloadStatus.PAUSED
            }
        val first = downloads.first()
        return DownloadInfo(
            id = parentId,
            itemId = parentId,
            itemName = first.seriesName ?: first.itemName,
            itemType = first.itemType,
            sourceId = "",
            sourceName = "",
            status = status,
            progress = downloads.map { it.progress }.average().toFloat(),
            bytesDownloaded = downloads.sumOf { it.bytesDownloaded },
            totalBytes = downloads.expectedTotalBytes(),
            filePath = null,
            error = null,
            createdAt = downloads.minOf { it.createdAt },
            updatedAt = downloads.maxOf { it.updatedAt },
            serverId = first.serverId,
            userId = first.userId,
            isTotalEstimated = downloads.hasEstimatedTotal(),
            secondsLeft = downloads.combinedSecondsLeft(),
        )
    }

    private fun refreshFromCacheImmediate() {
        viewModelScope.launch {
            try {
                val cachedItem = loadItemFromDatabase()
                if (cachedItem != null) {
                    val resolvedItem =
                        if (cachedItem is AfinitySeason && cachedItem.runtimeTicks == 0L) {
                            val currentItem = _uiState.value.item
                            if (currentItem is AfinitySeason && currentItem.runtimeTicks > 0L) {
                                cachedItem.copy(runtimeTicks = currentItem.runtimeTicks)
                            } else cachedItem
                        } else cachedItem

                    if (resolvedItem != _uiState.value.item) {
                        _uiState.update { state -> state.copy(item = resolvedItem) }
                    }

                    if (resolvedItem is AfinityBoxSet) {
                        loadBoxSetItems(resolvedItem.id)
                    }
                }

                launch { syncWithServerInBackground() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh from cache")
            }
        }
    }

    private suspend fun syncWithServerInBackground() {
        if (System.currentTimeMillis() - itemLastServerFetchAt < SERVER_SYNC_FRESHNESS_MS) {
            Timber.d("Skipping background sync — item fetched from server moments ago")
            return
        }
        try {
            itemLastServerFetchAt = System.currentTimeMillis()
            val serverItem =
                mediaRepository.getItemDetail(itemId)?.let { baseItemDto ->
                    when (baseItemDto.type) {
                        BaseItemKind.MOVIE ->
                            baseItemDto.toAfinityMovie(mediaRepository.getBaseUrl(), null)
                        BaseItemKind.SERIES ->
                            baseItemDto.toAfinityShow(mediaRepository.getBaseUrl())
                        BaseItemKind.EPISODE ->
                            baseItemDto.toAfinityEpisode(mediaRepository.getBaseUrl(), null)
                        BaseItemKind.BOX_SET ->
                            baseItemDto.toAfinityBoxSet(mediaRepository.getBaseUrl())
                        BaseItemKind.PLAYLIST ->
                            baseItemDto.toAfinityVideoPlaylist(mediaRepository.getBaseUrl())
                        BaseItemKind.VIDEO ->
                            baseItemDto.toAfinityVideo(mediaRepository.getBaseUrl())
                        BaseItemKind.MUSIC_VIDEO ->
                            baseItemDto.toAfinityMusicVideo(mediaRepository.getBaseUrl())
                        BaseItemKind.SEASON -> {
                            val season = baseItemDto.toAfinitySeason(mediaRepository.getBaseUrl())
                            if (season.runtimeTicks == 0L) {
                                try {
                                    val series =
                                        mediaRepository.getItem(
                                            season.seriesId,
                                            fields = FieldSets.REFRESH_USER_DATA,
                                        )
                                    season.copy(runtimeTicks = series?.runTimeTicks ?: 0L)
                                } catch (_: Exception) {
                                    season
                                }
                            } else season
                        }
                        else -> null
                    }
                }

            if (serverItem != null) {
                itemStore.put(serverItem)
                if (serverItem != _uiState.value.item) {
                    _uiState.update { state -> state.copy(item = serverItem) }
                }

                when (serverItem) {
                    is AfinityShow ->
                        coroutineScope {
                            launch {
                                try {
                                    val nextEpisode =
                                        mediaRepository.getEpisodeToPlay(serverItem.id)
                                    if (nextEpisode != null) {
                                        itemStore.putUserDataFrom(listOf(nextEpisode))
                                    }
                                    if (nextEpisode != _uiState.value.nextEpisode) {
                                        _uiState.update { it.copy(nextEpisode = nextEpisode) }
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Timber.w(e, "Failed to refresh next episode in background sync")
                                }
                            }
                            launch {
                                try {
                                    val seasons =
                                        mediaRepository.getSeasons(
                                            serverItem.id,
                                            FieldSets.SEASON_CARDS,
                                        )
                                    itemStore.putUserDataFrom(seasons)
                                    if (seasons != _uiState.value.seasons) {
                                        _uiState.update { it.copy(seasons = seasons) }
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Timber.w(e, "Failed to refresh seasons in background sync")
                                }
                            }
                        }
                    is AfinitySeason -> {
                        try {
                            val nextEpisode =
                                mediaRepository.getEpisodeToPlayForSeason(
                                    serverItem.id,
                                    serverItem.seriesId,
                                )
                            if (nextEpisode != null) itemStore.putUserDataFrom(listOf(nextEpisode))
                            if (nextEpisode != _uiState.value.nextEpisode) {
                                _uiState.update { it.copy(nextEpisode = nextEpisode) }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.w(e, "Failed to refresh next episode in background sync")
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Background server sync failed (non-critical)")
        }
    }

    fun retryBoxSetItems() {
        val boxSet = _uiState.value.item as? AfinityBoxSet ?: return
        _uiState.update { it.copy(boxSetLoad = BoxSetLoad.LOADING) }
        loadBoxSetItems(boxSet.id)
    }

    private fun loadBoxSetItems(boxSetId: UUID) {
        boxSetLoadJob?.cancel()
        boxSetLoadJob = viewModelScope.launch {
            val dtos =
                mediaRepository
                    .getBoxSetChildrenResult(
                        boxSetId = boxSetId,
                        limit = 100,
                        fields = FieldSets.MINIMAL + ItemFields.PROVIDER_IDS,
                    )
                    .getOrElse { e ->
                        Timber.e(e, "Failed to load boxset items")
                        _uiState.update {
                            if (it.boxSetLoad == BoxSetLoad.LOADED) it
                            else it.copy(boxSetLoad = BoxSetLoad.FAILED)
                        }
                        return@launch
                    }
            try {
                val baseUrl = mediaRepository.getBaseUrl()
                val content =
                    withContext(Dispatchers.Default) {
                        yield()
                        val items = mutableListOf<AfinityItem>()
                        val albums = mutableListOf<AfinityAlbum>()
                        val artists = mutableListOf<AfinityArtist>()
                        val tracks = mutableListOf<AfinityTrack>()
                        dtos.forEach { dto ->
                            when (dto.type) {
                                BaseItemKind.MUSIC_ALBUM -> albums += dto.toAfinityAlbum(baseUrl)
                                BaseItemKind.MUSIC_ARTIST -> artists += dto.toAfinityArtist(baseUrl)
                                BaseItemKind.AUDIO -> tracks += dto.toAfinityTrack(baseUrl)
                                else -> dto.toAfinityItem(baseUrl)?.let { items += it }
                            }
                        }
                        BoxSetChildren(items, albums, artists, tracks)
                    }
                val seriesIdsNeedingRuntime =
                    content.items
                        .filterIsInstance<AfinitySeason>()
                        .filter { it.runtimeTicks == 0L }
                        .map { it.seriesId }
                        .distinct()
                val seriesRuntimes =
                    if (seriesIdsNeedingRuntime.isEmpty()) emptyMap()
                    else
                        mediaRepository
                            .getItemsByIds(seriesIdsNeedingRuntime, FieldSets.MINIMAL)
                            .associate { it.id to it.runtimeTicks }
                val items =
                    content.items.map { item ->
                        if (item is AfinitySeason && item.runtimeTicks == 0L)
                            item.copy(runtimeTicks = seriesRuntimes[item.seriesId] ?: 0L)
                        else item
                    }
                _uiState.update {
                    it.copy(
                        boxSetItems = items,
                        boxSetAlbums = content.albums,
                        boxSetArtists = content.artists,
                        boxSetTracks = content.tracks,
                        boxSetLoad = BoxSetLoad.LOADED,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to convert boxset items")
                _uiState.update {
                    if (it.boxSetLoad == BoxSetLoad.LOADED) it
                    else it.copy(boxSetLoad = BoxSetLoad.FAILED)
                }
            }
        }
    }

    fun toggleBoxSetTrackFavorite(trackId: UUID) {
        val track = uiState.value.boxSetTracks.find { it.id == trackId } ?: return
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

    fun loadItem() {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                val isOffline = offlineModeManager.isCurrentlyOffline()
                val hasInternet = offlineModeManager.isInternetAvailable()

                if (!isOffline && itemType?.uppercase() in setOf("SERIES", "SEASON")) {
                    fetchNextUp()
                }
                if (!isOffline && itemType?.uppercase() == "SERIES") {
                    fetchSeasons()
                }

                var specialFeatureCount = 0
                var localTrailerCount = 0
                var freshUserData: UserItemDataDto? = null
                val item =
                    if (isOffline) {
                        loadItemFromDatabase()
                    } else {
                        itemLastServerFetchAt = System.currentTimeMillis()
                        mediaRepository.getItemDetail(itemId)?.let { baseItemDto ->
                            specialFeatureCount = baseItemDto.specialFeatureCount ?: 0
                            localTrailerCount = baseItemDto.localTrailerCount ?: 0
                            freshUserData = baseItemDto.userData?.copy(itemId = baseItemDto.id)
                            when (baseItemDto.type) {
                                BaseItemKind.MOVIE ->
                                    baseItemDto.toAfinityMovie(mediaRepository.getBaseUrl(), null)
                                BaseItemKind.SERIES ->
                                    baseItemDto.toAfinityShow(mediaRepository.getBaseUrl())
                                BaseItemKind.EPISODE ->
                                    baseItemDto.toAfinityEpisode(mediaRepository.getBaseUrl(), null)
                                BaseItemKind.BOX_SET ->
                                    baseItemDto.toAfinityBoxSet(mediaRepository.getBaseUrl())
                                BaseItemKind.PLAYLIST ->
                                    baseItemDto.toAfinityVideoPlaylist(mediaRepository.getBaseUrl())
                                BaseItemKind.VIDEO ->
                                    baseItemDto.toAfinityVideo(mediaRepository.getBaseUrl())
                                BaseItemKind.MUSIC_VIDEO ->
                                    baseItemDto.toAfinityMusicVideo(mediaRepository.getBaseUrl())
                                BaseItemKind.SEASON -> {
                                    val season =
                                        baseItemDto.toAfinitySeason(mediaRepository.getBaseUrl())
                                    if (season.runtimeTicks == 0L) {
                                        try {
                                            val series =
                                                mediaRepository.getItem(
                                                    season.seriesId,
                                                    fields = FieldSets.REFRESH_USER_DATA,
                                                )
                                            season.copy(runtimeTicks = series?.runTimeTicks ?: 0L)
                                        } catch (_: Exception) {
                                            season
                                        }
                                    } else season
                                }
                                else -> null
                            }
                        }
                    }

                if (item == null) {
                    _uiState.value =
                        _uiState.value.copy(
                            isLoading = false,
                            themeResolved = true,
                            error =
                                when {
                                    offlineModeManager.connectivity.value
                                        .let { it as? Connectivity.ServerUnreachable }
                                        ?.reason == UnreachableReason.NO_ROUTE ->
                                        context.getString(R.string.item_error_no_route)
                                    isOffline -> context.getString(R.string.item_error_offline)
                                    !hasInternet ->
                                        context.getString(R.string.item_error_connection)
                                    else -> context.getString(R.string.item_error_not_found)
                                },
                        )
                    return@launch
                }

                _uiState.value =
                    _uiState.value.copy(item = item, isLoading = false, hasInternet = hasInternet)
                itemLastLoadedAt = System.currentTimeMillis()
                freshUserData?.let { launch { mediaChangeManager.reconcileUserData(it) } }
                if (!isOffline) {
                    launch { backfillOfflineFields(item) }
                }
                if (!themeLookupStarted) {
                    themeLookupStarted = true
                    launch {
                        val song =
                            if (isOffline) {
                                null
                            } else {
                                try {
                                    themeMusicPlayer.resolve(item)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Timber.w(e, "Theme song lookup failed")
                                    null
                                }
                            }
                        _uiState.update { it.copy(themeSong = song, themeResolved = true) }
                    }
                }

                if (!isOffline) {
                    launchParallelFetches(item, specialFeatureCount)
                    if (localTrailerCount > 0) {
                        launch {
                            val trailers = mediaRepository.getLocalTrailers(itemId)
                            _uiState.update { it.copy(localTrailers = trailers) }
                        }
                    }
                }

                if (!isOffline) {
                    val nextEpisodeFetchCovered =
                        when (item) {
                            is AfinityShow -> itemType?.uppercase() == "SERIES"
                            is AfinitySeason ->
                                itemType?.uppercase() == "SEASON" && seriesId != null
                            else -> true
                        }
                    if (!nextEpisodeFetchCovered) {
                        fetchNextEpisodeFor(item)
                    }
                }
                if (item is AfinityMovie || item is AfinityShow || item is AfinitySeason) {
                    launch { loadWikidataAwards(item, hasInternet) }
                }
                if (!isOffline && (item is AfinityMovie || item is AfinityShow)) {
                    launch { loadRelatedRows(item) }
                }
                if (item is AfinityMovie || item is AfinityShow) {
                    if (hasInternet) {
                        launch { loadReviewsAndRatings(item) }
                    } else {
                        val offlineSession = sessionManager.currentSession.value
                        val cachedMetadata =
                            if (offlineSession != null) {
                                databaseRepository.getItemMetadata(
                                    item.id,
                                    offlineSession.serverId,
                                    offlineSession.userId.toString(),
                                )
                            } else null
                        if (cachedMetadata != null) {
                            _uiState.value =
                                _uiState.value.copy(
                                    tmdbReviews = cachedMetadata.tmdbReviews,
                                    mdbRatings = cachedMetadata.mdbRatings,
                                    mdbRatingBadges = cachedMetadata.mdbRatingBadges,
                                    omdbAwards = cachedMetadata.omdbAwards,
                                    watchProviders = cachedMetadata.watchProviders,
                                    isRatingsFromCache = true,
                                )
                        }
                    }
                }

                if (!isOffline) {
                    if (item is AfinityBoxSet) {
                        loadBoxSetItems(item.id)
                        launch { loadCollectionParts(item) }
                    }
                    if (item is AfinityMovie && (item.partCount ?: 0) > 1) {
                        launch {
                            try {
                                val parts = mediaRepository.getAdditionalParts(item.id)
                                if (parts.isNotEmpty()) {
                                    _uiState.update { it.copy(movieParts = parts) }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Timber.e(e, "Failed to fetch movie parts")
                            }
                        }
                    }
                } else {
                    when (item) {
                        is AfinityShow -> {
                            if (item.seasons.isNotEmpty()) {
                                _uiState.value =
                                    _uiState.value.copy(
                                        seasons = item.seasons,
                                        nextEpisode = getNextEpisodeOffline(item),
                                    )
                            }
                        }
                        is AfinitySeason -> {
                            if (item.episodes.isNotEmpty()) {
                                val pagingData =
                                    kotlinx.coroutines.flow.flowOf(
                                        PagingData.from(item.episodes.toList()),
                                    )
                                _episodesPagingData.value = pagingData
                                _uiState.value =
                                    _uiState.value.copy(
                                        episodesPagingData = pagingData,
                                        nextEpisode = getNextEpisodeForSeasonOffline(item),
                                    )
                            } else {
                                val emptyPagingData =
                                    kotlinx.coroutines.flow.flowOf(
                                        PagingData.empty<AfinityEpisode>(),
                                    )
                                _episodesPagingData.value = emptyPagingData
                                _uiState.value =
                                    _uiState.value.copy(episodesPagingData = emptyPagingData)
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        isLoading = false,
                        themeResolved = true,
                        error =
                            context.getString(R.string.error_failed_load_item_fmt, e.message ?: ""),
                    )
            }
        }
    }

    private fun observeSeerrShow() {
        viewModelScope.launch {
            combine(
                    _uiState.map { state ->
                        (state.item as? AfinityShow)?.providerIds?.get("Tmdb")?.toIntOrNull()
                    },
                    jellyseerrRepository.isAuthenticated,
                    offlineModeManager.isOffline,
                ) { tmdbId, isSignedIn, isOffline ->
                    tmdbId.takeIf { isSignedIn && !isOffline }
                }
                .distinctUntilChanged()
                .collectLatest { tmdbId ->
                    _uiState.update { it.copy(seerrShow = null) }
                    if (tmdbId == null) return@collectLatest
                    loadSeerrShow(tmdbId)
                    jellyseerrRepository.requestEvents
                        .filter { event ->
                            event.request.media.tmdbId == tmdbId &&
                                event.request.getMediaType() == SeerrMediaType.TV
                        }
                        .collect { loadSeerrShow(tmdbId) }
                }
        }
    }

    private suspend fun loadSeerrShow(tmdbId: Int) {
        jellyseerrRepository
            .getTvDetails(tmdbId)
            .onSuccess { show -> _uiState.update { it.copy(seerrShow = show) } }
            .onFailure { Timber.w(it, "Failed to load Seerr seasons for $tmdbId") }
    }

    private suspend fun loadCollectionParts(boxSet: AfinityBoxSet) {
        val collectionId = boxSet.providerIds?.get("Tmdb")?.toIntOrNull() ?: return
        val parts = externalTitlesRepository.getCollectionParts(collectionId) ?: return
        _uiState.update { it.copy(collectionParts = parts) }
    }

    private suspend fun loadRelatedRows(item: AfinityItem) {
        val genre =
            when (item) {
                is AfinityMovie -> item.genres.firstOrNull()
                is AfinityShow -> item.genres.firstOrNull()
                else -> null
            }
        val actor = item.peopleOfKind(PersonKind.ACTOR).firstOrNull()
        val rows = coroutineScope {
            val starring = actor?.let { person ->
                async {
                    RelatedRow(
                        kind = RelatedRow.Kind.STARRING,
                        subject = person.name,
                        items =
                            mediaRepository.getRelatedItems(
                                item.id,
                                personId = person.id,
                                excludeProviderIds = item.providerIds,
                            ),
                    )
                }
            }
            val inGenre = genre?.let { name ->
                async {
                    RelatedRow(
                        kind = RelatedRow.Kind.GENRE,
                        subject = name,
                        items =
                            mediaRepository.getRelatedItems(
                                item.id,
                                genre = name,
                                excludeProviderIds = item.providerIds,
                            ),
                    )
                }
            }
            listOfNotNull(starring?.await(), inGenre?.await()).filter { it.items.isNotEmpty() }
        }
        _uiState.update { state -> state.copy(relatedRows = rows) }
    }

    private fun launchParallelFetches(item: AfinityItem, specialFeatureCount: Int) {
        when (itemType?.uppercase()) {
            "SERIES" -> {
                viewModelScope.launch {
                    try {
                        val similar = mediaRepository.getSimilarItems(itemId)
                        _uiState.update { it.copy(similarItems = similar) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to get similar items")
                    }
                }
                if (specialFeatureCount > 0) {
                    viewModelScope.launch {
                        try {
                            getCurrentUserId()?.let { id ->
                                val features = mediaRepository.getSpecialFeatures(itemId, id)
                                _uiState.update { it.copy(specialFeatures = features) }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to get special features")
                        }
                    }
                }
            }
            "SEASON" -> {
                if (specialFeatureCount > 0) {
                    viewModelScope.launch {
                        try {
                            getCurrentUserId()?.let { id ->
                                val features = mediaRepository.getSpecialFeatures(itemId, id)
                                _uiState.update { it.copy(specialFeatures = features) }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to get special features")
                        }
                    }
                }
                if (seriesId != null) {
                    viewModelScope.launch {
                        try {
                            if (_episodesPagingData.value == null) {
                                val basePagerFlow =
                                    Pager(
                                            config =
                                                PagingConfig(
                                                    pageSize = 50,
                                                    enablePlaceholders = false,
                                                    initialLoadSize = 50,
                                                ),
                                        ) {
                                            EpisodesPagingSource(mediaRepository, itemId, seriesId)
                                                .also { currentEpisodesPagingSource = it }
                                        }
                                        .flow
                                        .cachedIn(viewModelScope)

                                val patchedFlow = applyUpdatesToPagingFlow(basePagerFlow)
                                _episodesPagingData.value = patchedFlow
                                _uiState.update { it.copy(episodesPagingData = patchedFlow) }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to get episodes flow")
                        }
                    }
                }
            }
            "PLAYLIST" -> {}
            else -> {
                if (item !is AfinityBoxSet && item !is AfinityMusicVideo) {
                    viewModelScope.launch {
                        try {
                            val similar = mediaRepository.getSimilarItems(itemId)
                            _uiState.update { it.copy(similarItems = similar) }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to get similar items")
                        }
                    }
                }
                if (specialFeatureCount > 0) {
                    viewModelScope.launch {
                        try {
                            getCurrentUserId()?.let { id ->
                                val features = mediaRepository.getSpecialFeatures(itemId, id)
                                _uiState.update { it.copy(specialFeatures = features) }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to get special features")
                        }
                    }
                }
            }
        }
    }

    private fun fetchSeasons() {
        viewModelScope.launch {
            try {
                val seasons = mediaRepository.getSeasons(itemId, FieldSets.SEASON_CARDS)
                _uiState.update { it.copy(seasons = seasons) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get seasons")
            }
        }
    }

    private fun fetchNextUp() {
        _uiState.update { it.copy(isNextEpisodeLoading = true) }
        viewModelScope.launch {
            try {
                val nextEp =
                    when (itemType?.uppercase()) {
                        "SERIES" -> mediaRepository.getEpisodeToPlay(itemId)
                        "SEASON" -> {
                            if (seriesId != null)
                                mediaRepository.getEpisodeToPlayForSeason(itemId, seriesId)
                            else null
                        }
                        else -> null
                    }
                if (nextEp != null) {
                    _uiState.update { it.copy(nextEpisode = nextEp) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to fetch parallel next episode")
            } finally {
                _uiState.update { it.copy(isNextEpisodeLoading = false) }
            }
        }
    }

    private fun fetchNextEpisodeFor(item: AfinityItem) {
        _uiState.update { it.copy(isNextEpisodeLoading = true) }
        viewModelScope.launch {
            try {
                val nextEp =
                    when (item) {
                        is AfinityShow -> mediaRepository.getEpisodeToPlay(item.id)
                        is AfinitySeason ->
                            mediaRepository.getEpisodeToPlayForSeason(item.id, item.seriesId)
                        else -> null
                    }
                if (nextEp != null && nextEp != _uiState.value.nextEpisode) {
                    _uiState.update { it.copy(nextEpisode = nextEp) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to fetch next episode for item: ${item.id}")
            } finally {
                _uiState.update { it.copy(isNextEpisodeLoading = false) }
            }
        }
    }

    private suspend fun backfillOfflineFields(item: AfinityItem) {
        val serverId = sessionManager.currentSession.value?.serverId ?: return
        try {
            when (item) {
                is AfinityMovie -> {
                    if (item.providerIds.isNullOrEmpty() && item.externalUrls.isNullOrEmpty()) {
                        return
                    }
                    databaseRepository.updateMovieExternalIds(
                        movieId = item.id,
                        serverId = serverId,
                        providerIds = item.providerIds,
                        externalUrls = item.externalUrls,
                    )
                }
                is AfinityShow -> {
                    if (item.providerIds.isNullOrEmpty() && item.externalUrls.isNullOrEmpty()) {
                        return
                    }
                    databaseRepository.updateShowExternalIds(
                        showId = item.id,
                        serverId = serverId,
                        providerIds = item.providerIds,
                        externalUrls = item.externalUrls,
                        tagline = item.tagline,
                    )
                }
                is AfinitySeason -> {
                    if (item.productionYear == null && item.premiereDate == null) return
                    databaseRepository.updateSeasonDates(
                        seasonId = item.id,
                        serverId = serverId,
                        productionYear = item.productionYear,
                        premiereDate = item.premiereDate,
                    )
                }
                else -> Unit
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to backfill offline fields for ${item.id}")
        }
    }

    private suspend fun loadItemFromDatabase(): AfinityItem? {
        return try {
            val userId = authRepository.currentUser.value?.id ?: return null
            val item =
                databaseRepository.getMovie(itemId, userId)
                    ?: databaseRepository.getShow(itemId, userId)
                    ?: databaseRepository.getSeason(itemId, userId)
                    ?: databaseRepository.getEpisode(itemId, userId)
                    ?: databaseRepository.getVideo(itemId, userId)
                    ?: databaseRepository.getMusicVideo(itemId, userId)
                    ?: return null
            if (item is AfinitySeason && item.runtimeTicks == 0L) {
                val seriesRuntime =
                    databaseRepository.getShow(item.seriesId, userId)?.runtimeTicks ?: 0L
                if (seriesRuntime > 0L) item.copy(runtimeTicks = seriesRuntime) else item
            } else item
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun loadWikidataAwards(item: AfinityItem, hasInternet: Boolean) {
        val session = sessionManager.currentSession.value
        if (
            session == null ||
                !preferencesRepository.getShowAwards() ||
                !preferencesRepository.getWikidataEnabled(
                    session.serverId,
                    session.userId.toString(),
                )
        ) {
            _uiState.update { it.copy(wikidataAwards = null, isLoadingWikidataAwards = false) }
            return
        }

        val subject = wikidataSubjectFor(item)
        val tmdbId = subject?.second
        if (subject == null || tmdbId == null) {
            _uiState.update { it.copy(wikidataAwards = null, isLoadingWikidataAwards = false) }
            return
        }

        _uiState.update { it.copy(isLoadingWikidataAwards = true) }

        val awards =
            if (hasInternet) wikidataAwardsRepository.getAwards(subject.first, tmdbId)
            else wikidataAwardsRepository.cachedAwards(subject.first, tmdbId)

        if (_uiState.value.item?.id != item.id) return

        _uiState.update {
            it.copy(
                wikidataAwards = awards?.takeIf { loaded -> loaded.found },
                isLoadingWikidataAwards = false,
            )
        }
    }

    private suspend fun wikidataSubjectFor(item: AfinityItem): Pair<WikidataSubjectType, String?>? =
        when (item) {
            is AfinityMovie -> WikidataSubjectType.MOVIE to item.providerIds?.get("Tmdb")
            is AfinityShow -> WikidataSubjectType.TV to item.providerIds?.get("Tmdb")
            is AfinitySeason -> WikidataSubjectType.TV to seriesTmdbId(item.seriesId)
            else -> null
        }

    private suspend fun seriesTmdbId(seriesId: UUID): String? {
        storedSeriesTmdbId(seriesId)?.let {
            return it
        }
        return wikidataAwardsRepository.resolveSeriesTmdbId(seriesId) {
            mediaRepository.getItemResult(seriesId, listOf(ItemFields.PROVIDER_IDS)).map {
                it?.providerIds?.get("Tmdb")
            }
        }
    }

    private suspend fun storedSeriesTmdbId(seriesId: UUID): String? {
        val userId = sessionManager.currentSession.value?.userId ?: return null
        return try {
            databaseRepository.getShow(seriesId, userId)?.providerIds?.get("Tmdb")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to read stored series $seriesId")
            null
        }
    }

    private suspend fun loadReviewsAndRatings(item: AfinityItem) {
        try {
            _uiState.update { it.copy(isLoadingReviews = true) }
            val session = sessionManager.currentSession.value
            val cachedMetadata = session?.let {
                itemMetadataFetcher.cached(item.id, it.serverId, it.userId)
            }
            val region = itemMetadataFetcher.watchRegion()

            if (cachedMetadata != null && itemMetadataFetcher.isFresh(cachedMetadata, region)) {
                _uiState.update {
                    it.copy(
                        tmdbReviews = cachedMetadata.tmdbReviews,
                        mdbRatings = cachedMetadata.mdbRatings,
                        mdbRatingBadges = cachedMetadata.mdbRatingBadges,
                        omdbAwards = cachedMetadata.omdbAwards,
                        watchProviders = cachedMetadata.watchProviders,
                        isRatingsFromCache = true,
                        isLoadingReviews = false,
                    )
                }
            } else {
                val fetched =
                    itemMetadataFetcher.fetchAndStore(
                        item = item,
                        serverId = session?.serverId ?: serverRepository.currentServer.value?.id,
                        userId = session?.userId,
                        region = region,
                    ) { ratings ->
                        _uiState.update {
                            it.copy(
                                mdbRatings = ratings.mdbRatings,
                                mdbRatingBadges = ratings.badges,
                                omdbAwards = ratings.omdbAwards,
                                isLoadingReviews = true,
                            )
                        }
                    }

                _uiState.update {
                    it.copy(
                        tmdbReviews = fetched.tmdbReviews,
                        mdbRatings = fetched.mdbRatings,
                        mdbRatingBadges = fetched.mdbRatingBadges,
                        omdbAwards = fetched.omdbAwards,
                        watchProviders = fetched.watchProviders,
                        isRatingsFromCache = false,
                        isLoadingReviews = false,
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load reviews/ratings")
            _uiState.update { it.copy(isLoadingReviews = false) }
        }
    }

    fun forceReloadFromServer() {
        loadItem()
    }

    private fun castIds(): Set<String> =
        when (val item = _uiState.value.item) {
            is AfinityMovie -> item.people
            is AfinityShow -> item.people
            is AfinityEpisode -> item.people
            else -> emptyList()
        }.mapTo(HashSet()) { it.id.toString() }

    private suspend fun refreshCastImages() {
        val fresh =
            try {
                mediaRepository.getItemById(itemId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh cast images for $itemId")
                null
            } ?: return
        _uiState.update { state ->
            if (state.item?.id == fresh.id) state.copy(item = fresh) else state
        }
    }

    private suspend fun refreshContainingBoxSets() {
        if (_uiState.value.item is AfinityBoxSet) return
        val boxSets =
            mediaRepository.getBoxSetsContaining(
                itemId = itemId,
                fields = FieldSets.MEDIA_ITEM_CARDS,
            )
        _uiState.update { it.copy(containingBoxSets = boxSets) }
    }

    fun onScreenResumed() {
        if (appDataRepository.lastUserDataChangedAt.value > itemLastLoadedAt) {
            refreshFromCacheImmediate()
            itemLastLoadedAt = System.currentTimeMillis()
        }
        refreshVersionPositions()
    }

    private fun alternateVersionIds(item: AfinityItem): Map<String, UUID> {
        val remoteSources = item.sources.filter { it.type == AfinitySourceType.REMOTE }
        if (remoteSources.size < 2) return emptyMap()
        return remoteSources
            .mapNotNull { source ->
                source.id.toUUIDOrNull()?.takeIf { it != item.id }?.let { source.id to it }
            }
            .toMap()
    }

    private fun refreshVersionPositions() {
        val versionIds = _uiState.value.item?.let { alternateVersionIds(it) }.orEmpty()
        versionPositionsJob?.cancel()
        if (versionIds.isEmpty() || offlineModeManager.isOffline.value) {
            if (_uiState.value.versionPositions.isNotEmpty()) {
                _uiState.update { it.copy(versionPositions = emptyMap()) }
            }
            return
        }
        versionPositionsJob = viewModelScope.launch {
            val loadedChapters: Map<String, List<AfinityChapter>> =
                if (versionDetailsOutdated) emptyMap() else _uiState.value.versionChapters
            val details =
                (versionIds - loadedChapters.keys)
                    .map { (sourceId, versionId) ->
                        async { sourceId to versionDetailsLoader.fetch(versionId) }
                    }
                    .awaitAll()
                    .mapNotNull { (sourceId, version) -> version?.let { sourceId to it } }
                    .toMap()
            val userData =
                userDataRepository.getUserDataBatch((versionIds - details.keys).values.toList())
            val positions =
                versionIds
                    .mapNotNull { (sourceId, versionId) ->
                        val position =
                            details[sourceId]?.positionTicks
                                ?: userData[versionId]?.playbackPositionTicks
                        position?.let { sourceId to it }
                    }
                    .toMap()
            versionDetailsOutdated = false
            _uiState.update { state ->
                state.copy(
                    versionPositions = positions,
                    versionChapters =
                        loadedChapters + details.mapValues { (_, version) -> version.chapters },
                )
            }
        }
    }

    fun getTrailerUrl(item: AfinityItem): String? =
        when (item) {
            is AfinityMovie -> item.trailer
            is AfinityShow -> item.trailer
            is AfinityVideo -> item.trailer
            else -> null
        }

    private fun getCurrentUserId(): UUID? = sessionManager.currentSession.value?.userId

    private val episodeSelection =
        EpisodeSelection(
            scope = viewModelScope,
            mediaRepository = mediaRepository,
            userDataRepository = userDataRepository,
            itemUserDataDelegate = itemUserDataDelegate,
            downloadRepository = downloadRepository,
            fallbackLoader = { episodeId ->
                authRepository.currentUser.value?.id?.let {
                    databaseRepository.getEpisode(episodeId, it)
                }
            },
        )
    val selectedEpisode: StateFlow<AfinityEpisode?> = episodeSelection.selected
    val selectedEpisodeWatchlistStatus: StateFlow<Boolean> = episodeSelection.watchlistStatus
    val selectedEpisodeDownloadInfo: StateFlow<DownloadInfo?> = episodeSelection.downloadInfo

    fun selectEpisode(episode: AfinityEpisode) = episodeSelection.select(episode)

    fun clearSelectedEpisode() = episodeSelection.clear()

    fun onDownloadClick() {
        val selectedEpisode = episodeSelection.selected.value
        val currentItem = _uiState.value.item
        when {
            selectedEpisode != null ||
                (currentItem !is AfinityShow &&
                    currentItem !is AfinitySeason &&
                    currentItem !is AfinityBoxSet) -> {
                itemDownloadDelegate.onDownloadClick(
                    viewModelScope,
                    selectedEpisode ?: currentItem,
                ) {
                    showQualityDialogWithVolumes()
                }
            }
            currentItem is AfinityBoxSet -> {
                bulkDownloadJob = viewModelScope.launch {
                    downloadRepository
                        .startBoxSetDownload(currentItem.id)
                        .onSuccess { count ->
                            Timber.i("Queued $count items for collection ${currentItem.name}")
                        }
                        .onFailure { Timber.e(it, "Failed to start collection download") }
                }
            }
            currentItem is AfinitySeason -> {
                bulkDownloadJob = viewModelScope.launch {
                    downloadRepository
                        .startSeasonDownload(currentItem.id, currentItem.seriesId)
                        .onSuccess { count ->
                            Timber.i("Queued $count episodes for season ${currentItem.name}")
                        }
                        .onFailure { Timber.e(it, "Failed to initMonitoring season download") }
                }
            }
            currentItem is AfinityShow -> {
                bulkDownloadJob = viewModelScope.launch {
                    downloadRepository
                        .startSeriesDownload(currentItem.id)
                        .onSuccess { count ->
                            Timber.i("Queued $count episodes for series ${currentItem.name}")
                        }
                        .onFailure { Timber.e(it, "Failed to initMonitoring series download") }
                }
            }
        }
    }

    /**
     * Long-press entry point. Always opens the version/location dialog for the leaf item (movie or
     * episode), even when there is a single version — letting the user pick a storage location. For
     * bulk show/season downloads, opens a picker for the download quality, plus the storage
     * location when more than one volume is available.
     */
    fun onDownloadLongClick() {
        val selectedEpisode = episodeSelection.selected.value
        val currentItem = _uiState.value.item
        val leaf =
            selectedEpisode
                ?: currentItem?.takeIf {
                    it !is AfinityShow && it !is AfinitySeason && it !is AfinityBoxSet
                }
        if (leaf != null) {
            showQualityDialogWithVolumes()
        } else {
            showLocationDialogWithVolumes()
        }
    }

    private fun showQualityDialogWithVolumes() {
        viewModelScope.launch {
            val volumes = storageLocationProvider.listVolumes()
            val defaultVolumeId = preferencesRepository.getDownloadStorageVolumeId()
            val defaultQuality = preferencesRepository.getVideoDownloadQuality()
            _uiState.value =
                _uiState.value.copy(
                    showQualityDialog = true,
                    availableVolumes = volumes,
                    selectedVolumeId = defaultVolumeId,
                    defaultVideoDownloadQuality = defaultQuality,
                )
        }
    }

    fun onVolumeSelected(volumeId: String) {
        _uiState.value = _uiState.value.copy(selectedVolumeId = volumeId)
    }

    private fun showLocationDialogWithVolumes() {
        viewModelScope.launch {
            val volumes = storageLocationProvider.listVolumes()
            val defaultVolumeId = preferencesRepository.getDownloadStorageVolumeId()
            val defaultQuality = preferencesRepository.getVideoDownloadQuality()
            _uiState.value =
                _uiState.value.copy(
                    showLocationDialog = true,
                    availableVolumes = volumes,
                    selectedVolumeId = defaultVolumeId,
                    defaultVideoDownloadQuality = defaultQuality,
                )
        }
    }

    fun onLocationConfirmed(quality: DownloadQuality? = null) {
        val volumeId = _uiState.value.selectedVolumeId
        val currentItem = _uiState.value.item
        dismissLocationDialog()
        when (currentItem) {
            is AfinitySeason -> {
                bulkDownloadJob = viewModelScope.launch {
                    downloadRepository
                        .startSeasonDownload(
                            currentItem.id,
                            currentItem.seriesId,
                            volumeId,
                            quality,
                        )
                        .onSuccess { count ->
                            Timber.i("Queued $count episodes for season ${currentItem.name}")
                        }
                        .onFailure { Timber.e(it, "Failed to initMonitoring season download") }
                }
            }
            is AfinityShow -> {
                bulkDownloadJob = viewModelScope.launch {
                    downloadRepository
                        .startSeriesDownload(currentItem.id, volumeId, quality)
                        .onSuccess { count ->
                            Timber.i("Queued $count episodes for series ${currentItem.name}")
                        }
                        .onFailure { Timber.e(it, "Failed to initMonitoring series download") }
                }
            }
            is AfinityBoxSet -> {
                bulkDownloadJob = viewModelScope.launch {
                    downloadRepository
                        .startBoxSetDownload(currentItem.id, volumeId, quality)
                        .onSuccess { count ->
                            Timber.i("Queued $count items for collection ${currentItem.name}")
                        }
                        .onFailure { Timber.e(it, "Failed to start collection download") }
                }
            }
            else -> {}
        }
    }

    fun dismissLocationDialog() {
        _uiState.value = _uiState.value.copy(showLocationDialog = false, selectedVolumeId = null)
    }

    fun onQualitySelected(sourceId: String, quality: DownloadQuality? = null) {
        itemDownloadDelegate.onQualitySelected(
            viewModelScope,
            episodeSelection.selected.value ?: _uiState.value.item,
            sourceId,
            _uiState.value.selectedVolumeId,
            quality,
        ) {
            dismissQualityDialog()
        }
    }

    fun pauseDownload() = itemDownloadDelegate.pauseDownload(viewModelScope, activeDownloadInfo())

    fun resumeDownload() {
        val currentItem = _uiState.value.item
        if (
            episodeSelection.selected.value != null ||
                (currentItem !is AfinityShow &&
                    currentItem !is AfinitySeason &&
                    currentItem !is AfinityBoxSet)
        ) {
            itemDownloadDelegate.resumeDownload(viewModelScope, activeDownloadInfo())
            return
        }
        viewModelScope.launch {
            val downloads = downloadRepository.getAllDownloadsFlow().first()
            val candidates =
                if (currentItem is AfinityBoxSet)
                    collectionDownloads(_uiState.value.boxSetItems, downloads)
                else downloads
            val paused = candidates.filter { download ->
                download.status == DownloadStatus.PAUSED &&
                    when (currentItem) {
                        is AfinityShow -> download.seriesId == showKeyOf(currentItem.id)
                        is AfinitySeason ->
                            download.seriesId == showKeyOf(currentItem.seriesId) &&
                                download.seasonNumber == currentItem.indexNumber
                        is AfinityBoxSet -> true
                        else -> false
                    }
            }
            paused.forEach { download ->
                downloadRepository.resumeDownload(download.id).onFailure {
                    Timber.e(it, "Failed to resume download")
                }
            }
        }
    }

    private fun activeDownloadInfo(): DownloadInfo? =
        if (episodeSelection.selected.value != null) episodeSelection.downloadInfo.value
        else _uiState.value.downloadInfo

    private fun isBulkDownloadItem(item: AfinityItem?): Boolean =
        item is AfinityShow || item is AfinitySeason || item is AfinityBoxSet

    private fun bulkDownloadMembers(
        item: AfinityItem?,
        downloads: List<DownloadInfo>,
    ): List<DownloadInfo> =
        when (item) {
            is AfinityShow -> downloads.filter { it.seriesId == showKeyOf(item.id) }
            is AfinitySeason ->
                downloads.filter {
                    it.seriesId == showKeyOf(item.seriesId) && it.seasonNumber == item.indexNumber
                }
            is AfinityBoxSet -> collectionDownloads(_uiState.value.boxSetItems, downloads)
            else -> emptyList()
        }

    fun cancelDownload() {
        val selectedEpisode = episodeSelection.selected.value
        val currentItem = _uiState.value.item
        viewModelScope.launch {
            val confirm =
                if (selectedEpisode == null && isBulkDownloadItem(currentItem)) {
                    val isDelete = _uiState.value.downloadInfo?.status == DownloadStatus.COMPLETED
                    val targets =
                        bulkDownloadMembers(
                                currentItem,
                                downloadRepository.getAllDownloadsFlow().first(),
                            )
                            .filter { (it.status == DownloadStatus.COMPLETED) == isDelete }
                    if (targets.isEmpty()) return@launch
                    DownloadConfirm(
                        kind =
                            if (isDelete) DownloadConfirmKind.DELETE
                            else DownloadConfirmKind.CANCEL,
                        title = currentItem?.name.orEmpty(),
                        count = targets.size,
                        bytes = targets.sumOf { it.totalBytes },
                    )
                } else {
                    val info = activeDownloadInfo() ?: return@launch
                    info.singleDownloadConfirm(selectedEpisode?.name ?: currentItem?.name.orEmpty())
                }
            if (confirm == null) performCancelDownload(deleteCompleted = false)
            else _uiState.update { it.copy(downloadConfirm = confirm) }
        }
    }

    fun confirmDownloadAction() {
        val confirm = _uiState.value.downloadConfirm ?: return
        _uiState.update { it.copy(downloadConfirm = null) }
        performCancelDownload(deleteCompleted = confirm.kind == DownloadConfirmKind.DELETE)
    }

    fun dismissDownloadConfirm() {
        _uiState.update { it.copy(downloadConfirm = null) }
    }

    private fun performCancelDownload(deleteCompleted: Boolean) {
        val selectedEpisode = episodeSelection.selected.value
        val currentItem = _uiState.value.item
        if (selectedEpisode == null && isBulkDownloadItem(currentItem)) {
            if (!deleteCompleted) {
                bulkDownloadJob?.cancel()
                bulkDownloadJob = null
            }
            viewModelScope.launch {
                bulkDownloadMembers(currentItem, downloadRepository.getAllDownloadsFlow().first())
                    .filter { (it.status == DownloadStatus.COMPLETED) == deleteCompleted }
                    .forEach { itemDownloadDelegate.cancelDownload(viewModelScope, it) }
            }
            return
        }
        val info = activeDownloadInfo() ?: return
        if ((info.status == DownloadStatus.COMPLETED) == deleteCompleted) {
            itemDownloadDelegate.cancelDownload(viewModelScope, info)
        }
    }

    fun playCollection(shuffle: Boolean = false) {
        val boxSet = _uiState.value.item as? AfinityBoxSet ?: return
        if (collectionPlaybackJob?.isActive == true) return
        collectionPlaybackJob = viewModelScope.launch {
            _uiState.update { it.copy(isStartingCollectionPlayback = true) }
            try {
                val items =
                    playlistManager.prepareCollectionQueue(boxSet.id).getOrElse { e ->
                        Timber.e(e, "Failed to load collection queue for ${boxSet.name}")
                        _collectionPlaybackEvents.emit(CollectionPlaybackEvent.Failed)
                        return@launch
                    }
                val start =
                    if (shuffle) items.firstOrNull()
                    else
                        items.firstOrNull { !it.played && it.playbackPositionTicks > 0 }
                            ?: items.firstOrNull { !it.played }
                            ?: items.firstOrNull()
                if (start == null) {
                    _collectionPlaybackEvents.emit(CollectionPlaybackEvent.Empty)
                    return@launch
                }
                val resumeMs =
                    if (!shuffle && !start.played && start.playbackPositionTicks > 0)
                        start.playbackPositionTicks / 10000
                    else 0L
                _collectionPlaybackEvents.emit(
                    CollectionPlaybackEvent.Launch(
                        itemId = start.id,
                        mediaSourceId =
                            start.sources.firstOrNull { it.type == AfinitySourceType.LOCAL }?.id
                                ?: start.sources.firstOrNull()?.id
                                ?: "",
                        startPositionMs = resumeMs,
                        collectionId = boxSet.id,
                        shuffle = shuffle,
                    ),
                )
            } finally {
                _uiState.update { it.copy(isStartingCollectionPlayback = false) }
            }
        }
    }

    fun toggleFavorite() {
        val currentItem = _uiState.value.item ?: return
        val optimisticItem =
            when (currentItem) {
                is AfinityMovie -> currentItem.copy(favorite = !currentItem.favorite)
                is AfinityShow -> currentItem.copy(favorite = !currentItem.favorite)
                is AfinityEpisode -> currentItem.copy(favorite = !currentItem.favorite)
                is AfinityBoxSet -> currentItem.copy(favorite = !currentItem.favorite)
                is AfinitySeason -> currentItem.copy(favorite = !currentItem.favorite)
                is AfinityVideo -> currentItem.copy(favorite = !currentItem.favorite)
                is AfinityMusicVideo -> currentItem.copy(favorite = !currentItem.favorite)
                else -> currentItem
            }
        itemUserDataDelegate.toggleFavorite(
            scope = viewModelScope,
            item = currentItem,
            updateOptimisticUI = { _uiState.value = _uiState.value.copy(item = optimisticItem) },
            revertUI = { _uiState.value = _uiState.value.copy(item = currentItem) },
        )
    }

    fun toggleWatchlist() {
        val currentItem = _uiState.value.item ?: return
        val optimisticItem =
            when (currentItem) {
                is AfinityMovie -> currentItem.copy(liked = !currentItem.liked)
                is AfinityShow -> currentItem.copy(liked = !currentItem.liked)
                is AfinityEpisode -> currentItem.copy(liked = !currentItem.liked)
                is AfinitySeason -> currentItem.copy(liked = !currentItem.liked)
                is AfinityBoxSet -> currentItem.copy(liked = !currentItem.liked)
                is AfinityVideo -> currentItem.copy(liked = !currentItem.liked)
                is AfinityMusicVideo -> currentItem.copy(liked = !currentItem.liked)
                else -> currentItem
            }
        itemUserDataDelegate.toggleWatchlist(
            scope = viewModelScope,
            item = currentItem,
            updateOptimisticUI = { _uiState.value = _uiState.value.copy(item = optimisticItem) },
            revertUI = { _uiState.value = _uiState.value.copy(item = currentItem) },
        )
    }

    fun toggleEpisodeFavorite(episode: AfinityEpisode) = episodeSelection.toggleFavorite(episode)

    fun toggleEpisodeWatchlist(episode: AfinityEpisode) = episodeSelection.toggleWatchlist(episode)

    fun toggleWatched() {
        viewModelScope.launch {
            val currentItem = _uiState.value.item ?: return@launch
            val isNowPlayed = !currentItem.played
            _uiState.update { it.copy(item = currentItem.withPlayed(isNowPlayed)) }

            try {
                val success =
                    if (currentItem.played) {
                        userDataRepository.markUnwatched(currentItem.id)
                    } else {
                        userDataRepository.markWatched(currentItem.id)
                    }

                if (success) {
                    if (
                        currentItem is AfinitySeason ||
                            currentItem is AfinityShow ||
                            currentItem is AfinityBoxSet
                    ) {
                        currentEpisodesPagingSource?.invalidate()
                        refreshFromCacheImmediate()
                        if (currentItem is AfinityBoxSet) {
                            loadBoxSetItems(currentItem.id)
                        }
                    }
                } else {
                    _uiState.update { it.copy(item = currentItem) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error toggling watched status")
                _uiState.update { it.copy(item = currentItem) }
            }
        }
    }

    private fun AfinityItem.withPlayed(played: Boolean): AfinityItem =
        when (this) {
            is AfinityMovie ->
                copy(
                    played = played,
                    playbackPositionTicks = if (played) 0L else playbackPositionTicks,
                )
            is AfinityShow -> copy(played = played)
            is AfinitySeason -> copy(played = played)
            is AfinityEpisode ->
                copy(
                    played = played,
                    playbackPositionTicks = if (played) 0L else playbackPositionTicks,
                )
            is AfinityBoxSet -> copy(played = played)
            is AfinityVideo ->
                copy(
                    played = played,
                    playbackPositionTicks = if (played) 0L else playbackPositionTicks,
                )
            is AfinityMusicVideo ->
                copy(
                    played = played,
                    playbackPositionTicks = if (played) 0L else playbackPositionTicks,
                )
            else -> this
        }

    fun toggleEpisodeWatched(episode: AfinityEpisode) = episodeSelection.toggleWatched(episode)

    fun dismissQualityDialog() {
        _uiState.value = _uiState.value.copy(showQualityDialog = false, selectedVolumeId = null)
    }

    fun getImageBase(): String = mediaRepository.getImageBase()

    private fun applyLocalPlayback(playedItemId: UUID, patch: UserDataPatch) {
        itemStore.applyPatch(playedItemId, patch)
        _uiState.update { state ->
            val item = state.item
            val nextEpisode = state.nextEpisode
            state.copy(
                item = if (item?.id == playedItemId) item.withUserDataPatch(patch) else item,
                nextEpisode =
                    if (nextEpisode?.id == playedItemId) {
                        nextEpisode.withUserDataPatch(patch) as AfinityEpisode
                    } else {
                        nextEpisode
                    },
            )
        }
        val selected = episodeSelection.selected.value ?: return
        if (selected.id == playedItemId) {
            episodeSelection.refresh(selected.withUserDataPatch(patch) as AfinityEpisode)
        }
    }

    private suspend fun applyStoredPlayback(playedItemId: UUID) {
        try {
            val userId = getCurrentUserId() ?: return
            val stored = databaseRepository.getUserData(userId, playedItemId) ?: return
            applyLocalPlayback(
                playedItemId,
                UserDataPatch(
                    played = stored.played,
                    playbackPositionTicks = stored.playbackPositionTicks,
                ),
            )
            if (offlineModeManager.isCurrentlyOffline()) refreshNextEpisodeOffline(playedItemId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to apply stored playback state for $playedItemId")
        }
    }

    private suspend fun refreshNextEpisodeOffline(playedItemId: UUID) {
        val pageItem = _uiState.value.item
        if (pageItem !is AfinityShow && pageItem !is AfinitySeason) return
        val nextEpisode =
            when (val stored = loadItemFromDatabase()) {
                is AfinityShow -> {
                    val isInShow =
                        stored.seasons.any { season ->
                            season.episodes.any { it.id == playedItemId }
                        }
                    if (!isInShow) return
                    getNextEpisodeOffline(stored)
                }
                is AfinitySeason -> {
                    if (stored.episodes.none { it.id == playedItemId }) return
                    getNextEpisodeForSeasonOffline(stored)
                }
                else -> return
            }
        _uiState.update { it.copy(nextEpisode = nextEpisode) }
    }

    private fun getNextEpisodeOffline(show: AfinityShow): AfinityEpisode? {
        val allEpisodes =
            show.seasons
                .filter { it.indexNumber > 0 }
                .sortedBy { it.indexNumber }
                .flatMap { season -> season.episodes.sortedBy { it.indexNumber } }
        return allEpisodes.firstOrNull { it.playbackPositionTicks > 0 && !it.played }
            ?: allEpisodes.firstOrNull { !it.played }
    }

    private fun getNextEpisodeForSeasonOffline(season: AfinitySeason): AfinityEpisode? {
        val episodes = season.episodes.sortedBy { it.indexNumber }
        return episodes.firstOrNull { it.playbackPositionTicks > 0 && !it.played }
            ?: episodes.firstOrNull { !it.played }
    }

    fun checkCanDelete(targetItemId: UUID) {
        if (targetItemId in _deletableItemIds.value) return
        viewModelScope.launch {
            if (adminRepository.canDeleteItem(targetItemId.toString())) {
                _deletableItemIds.update { it + targetItemId }
            }
        }
    }

    fun deleteItem(targetItemId: UUID, onResult: (DeleteOutcome) -> Unit) {
        viewModelScope.launch {
            val target = uiState.value.item?.takeIf { it.id == targetItemId }
            val isMovie =
                when (target) {
                    is AfinityMovie -> true
                    is AfinityShow -> false
                    else -> null
                }
            val tmdbId =
                if (isMovie != null) target?.providerIds?.get("Tmdb")?.toIntOrNull() else null
            val outcome =
                adminRepository
                    .deleteItem(targetItemId.toString(), tmdbId, isMovie)
                    .toDeleteOutcome()
            if (outcome == DeleteOutcome.DELETED) {
                _deletableItemIds.update { it - targetItemId }
                if (target == null) {
                    currentEpisodesPagingSource?.invalidate()
                    refreshFromCacheImmediate()
                }
            }
            onResult(outcome)
        }
    }

    fun splitVersions(targetItemId: UUID, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val isSplit = adminRepository.splitVersions(targetItemId.toString()).isSuccess
            if (isSplit) {
                if (targetItemId == itemId) {
                    _selectedMediaSource.value = null
                } else {
                    currentEpisodesPagingSource?.invalidate()
                    refreshFromCacheImmediate()
                }
            }
            onResult(isSplit)
        }
    }
}

enum class DeleteOutcome {
    DELETED,
    STILL_RUNNING,
    NOT_ALLOWED,
    FAILED,
}

fun Result<*>.toDeleteOutcome(): DeleteOutcome =
    when (exceptionOrNull()) {
        null -> DeleteOutcome.DELETED
        is AdminRequestStillRunningException -> DeleteOutcome.STILL_RUNNING
        is AdminPermissionDeniedException -> DeleteOutcome.NOT_ALLOWED
        else -> DeleteOutcome.FAILED
    }

sealed interface CollectionPlaybackEvent {
    data class Launch(
        val itemId: UUID,
        val mediaSourceId: String,
        val startPositionMs: Long,
        val collectionId: UUID,
        val shuffle: Boolean,
    ) : CollectionPlaybackEvent

    data object Empty : CollectionPlaybackEvent

    data object Failed : CollectionPlaybackEvent
}

data class RelatedRow(val kind: Kind, val subject: String, val items: List<AfinityItem>) {
    enum class Kind {
        STARRING,
        GENRE,
    }
}

enum class BoxSetLoad {
    LOADING,
    LOADED,
    FAILED,
}

private class BoxSetChildren(
    val items: List<AfinityItem>,
    val albums: List<AfinityAlbum>,
    val artists: List<AfinityArtist>,
    val tracks: List<AfinityTrack>,
)

data class ItemDetailUiState(
    val item: AfinityItem? = null,
    val preview: AfinityItem? = null,
    val seasons: List<AfinitySeason> = emptyList(),
    val boxSetItems: List<AfinityItem> = emptyList(),
    val boxSetAlbums: List<AfinityAlbum> = emptyList(),
    val boxSetArtists: List<AfinityArtist> = emptyList(),
    val boxSetTracks: List<AfinityTrack> = emptyList(),
    val boxSetLoad: BoxSetLoad = BoxSetLoad.LOADING,
    val containingBoxSets: List<AfinityBoxSet> = emptyList(),
    val curatedLists: List<CuratedListCardState> = emptyList(),
    val similarItems: List<AfinityItem> = emptyList(),
    val relatedRows: List<RelatedRow> = emptyList(),
    val collectionParts: ExternalTitles? = null,
    val seerrShow: MediaDetails? = null,
    val specialFeatures: List<AfinityItem> = emptyList(),
    val localTrailers: List<AfinityVideo> = emptyList(),
    val versionPositions: Map<String, Long> = emptyMap(),
    val versionChapters: Map<String, List<AfinityChapter>> = emptyMap(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val hasInternet: Boolean = true,
    val nextEpisode: AfinityEpisode? = null,
    val isNextEpisodeLoading: Boolean = false,
    val isStartingCollectionPlayback: Boolean = false,
    val downloadConfirm: DownloadConfirm? = null,
    val episodesPagingData: Flow<PagingData<AfinityEpisode>>? = null,
    val showQualityDialog: Boolean = false,
    val defaultVideoDownloadQuality: Int = VideoQuality.ORIGINAL_BITRATE,
    val showLocationDialog: Boolean = false,
    val availableVolumes: List<StorageVolumeInfo> = emptyList(),
    val selectedVolumeId: String? = null,
    val downloadInfo: DownloadInfo? = null,
    val downloadUnavailable: Boolean = false,
    val tmdbReviews: List<TmdbReview> = emptyList(),
    val isLoadingReviews: Boolean = false,
    val mdbRatings: List<MdbListRating> = emptyList(),
    val mdbRatingBadges: MdbListRatingBadges = MdbListRatingBadges(),
    val omdbAwards: String? = null,
    val watchProviders: TmdbRegionProviders? = null,
    val wikidataAwards: WikidataAwards? = null,
    val isLoadingWikidataAwards: Boolean = false,
    val isRatingsFromCache: Boolean = false,
    val movieParts: List<AfinityItem> = emptyList(),
    val themeSong: ThemeSong? = null,
    val themeResolved: Boolean = false,
) {
    val extras: List<AfinityItem> =
        if (localTrailers.isEmpty()) specialFeatures else localTrailers + specialFeatures

    fun chaptersFor(item: AfinityItem, sourceId: String?): List<AfinityChapter> =
        if (item.missingChaptersVersionId(sourceId) == null) item.chapters
        else versionChapters[sourceId?.toServerSourceId()].orEmpty()

    val hasPlayableItems: Boolean
        get() =
            when (item) {
                is AfinityShow,
                is AfinitySeason -> nextEpisode != null && !nextEpisode.missing
                is AfinityEpisode -> !item.missing
                else -> true
            }

    val canPlayCollection: Boolean
        get() =
            boxSetLoad != BoxSetLoad.LOADED ||
                boxSetItems.any {
                    it is AfinityMovie ||
                        it is AfinityShow ||
                        it is AfinitySeason ||
                        it is AfinityEpisode
                }
}
