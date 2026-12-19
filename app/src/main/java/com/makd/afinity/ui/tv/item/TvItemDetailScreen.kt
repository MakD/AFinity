@file:OptIn(UnstableApi::class)

package com.makd.afinity.ui.tv.item

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.paging.compose.collectAsLazyPagingItems
import com.makd.afinity.R
import com.makd.afinity.data.models.common.DetailLayout
import com.makd.afinity.data.models.common.EpisodeLayout
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideoPlaylist
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.BackdropStyle
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.LandscapeDetailArrangement
import com.makd.afinity.ui.components.LandscapeDetailLayout
import com.makd.afinity.ui.item.CollectionPlayButton
import com.makd.afinity.ui.item.DeleteConfirmationDialog
import com.makd.afinity.ui.item.ItemDetailActions
import com.makd.afinity.ui.item.ItemDetailHost
import com.makd.afinity.ui.item.ItemDetailUiState
import com.makd.afinity.ui.item.ItemDetailViewModel
import com.makd.afinity.ui.item.ModernSeasonTitle
import com.makd.afinity.ui.item.collections.CollectionDialog
import com.makd.afinity.ui.item.collections.CollectionDialogHost
import com.makd.afinity.ui.item.collections.collectionMenuActions
import com.makd.afinity.ui.item.components.shared.ActionButtonsRow
import com.makd.afinity.ui.item.components.shared.AdminAction
import com.makd.afinity.ui.item.components.shared.LocalDetailLayout
import com.makd.afinity.ui.item.components.shared.MediaLogoHeader
import com.makd.afinity.ui.item.components.shared.MetadataRow
import com.makd.afinity.ui.item.components.shared.PlaybackSelection
import com.makd.afinity.ui.item.components.shared.PrimaryPlaybackButton
import com.makd.afinity.ui.item.components.shared.RatingChipsRow
import com.makd.afinity.ui.item.components.shared.VideoQualitySelection
import com.makd.afinity.ui.item.components.shared.WhereToWatchStrip
import com.makd.afinity.ui.item.components.shared.rememberItemBackdropChain
import com.makd.afinity.ui.item.deleteScope
import com.makd.afinity.ui.item.handlePlayRequest
import com.makd.afinity.ui.item.hasTrailer
import com.makd.afinity.ui.item.playSpecialFeature
import com.makd.afinity.ui.item.playTrailer
import com.makd.afinity.ui.item.rememberDetailLayout
import com.makd.afinity.ui.item.rememberMediaSourceOptions
import com.makd.afinity.ui.item.rememberMissingCollectionParts
import com.makd.afinity.ui.item.rememberRelatedRows
import com.makd.afinity.ui.item.shufflePlay
import com.makd.afinity.ui.item.typeSpecificItems
import com.makd.afinity.ui.music.components.AddToPlaylistDialog
import com.makd.afinity.ui.utils.bringIntoViewFromTopOnTv
import com.makd.afinity.ui.utils.forgetRowOnTvFocus
import com.makd.afinity.ui.utils.rememberTopBarOpacity
import com.makd.afinity.util.rememberPreferencesRepository
import org.jellyfin.sdk.model.api.MediaType

private val PlayButtonMaxWidth = 200.dp

@Composable
fun TvItemDetailScreen(
    actions: ItemDetailActions,
    onBackClick: () -> Unit,
    onHomeClick: (() -> Unit)?,
    viewModel: ItemDetailViewModel,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val detailLayout = rememberDetailLayout()
    val listState = rememberLazyListState()
    val topBarOpacity by rememberTopBarOpacity(listState)
    val playFocusRequester = remember { FocusRequester() }

    ItemDetailHost(
        actions = actions,
        viewModel = viewModel,
        modifier = modifier,
        allowDownloads = false,
        allowMetadataEditing = false,
    ) { onPlayClick ->
        AfinityScreen(
            topBar = { backgroundOpacity ->
                AfinityTopAppBar(
                    title = {},
                    onBackClick = onBackClick,
                    onHomeClick = onHomeClick,
                    backgroundOpacity = backgroundOpacity,
                )
            },
            mode = AfinityScreenMode.Hero,
            scrollOpacity = { topBarOpacity },
            preferredFocus = {
                if (uiState.expectsPlayButton && listState.firstVisibleItemIndex == 0) {
                    playFocusRequester
                } else {
                    null
                }
            },
        ) {
            val item = uiState.item
            val error = uiState.error
            when {
                uiState.isLoading -> FullScreenLoading()
                error != null ->
                    FullScreenError(
                        message = error,
                        actionText = stringResource(R.string.action_retry),
                        onActionClick = { viewModel.loadItem() },
                    )
                item != null && detailLayout != null ->
                    CompositionLocalProvider(LocalDetailLayout provides detailLayout) {
                        TvItemDetailContent(
                            item = item,
                            uiState = uiState,
                            detailLayout = detailLayout,
                            actions = actions,
                            onPlayClick = onPlayClick,
                            viewModel = viewModel,
                            widthSizeClass = widthSizeClass,
                            listState = listState,
                            playFocusRequester = playFocusRequester,
                        )
                    }
            }
        }
    }
}

private val ItemDetailUiState.expectsPlayButton: Boolean
    get() = error == null && (item == null || hasPlayButton(item))

private fun ItemDetailUiState.hasPlayButton(item: AfinityItem): Boolean =
    if (item is AfinityBoxSet) canPlayCollection else item !is AfinityVideoPlaylist && item.canPlay

@Composable
private fun TvItemDetailContent(
    item: AfinityItem,
    uiState: ItemDetailUiState,
    detailLayout: DetailLayout,
    actions: ItemDetailActions,
    onPlayClick: (AfinityItem, PlaybackSelection?) -> Unit,
    viewModel: ItemDetailViewModel,
    widthSizeClass: WindowWidthSizeClass,
    listState: LazyListState,
    playFocusRequester: FocusRequester,
) {
    val context = LocalContext.current
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val selectedMediaSource by viewModel.selectedMediaSource.collectAsStateWithLifecycle()
    val mediaSourceOptions = rememberMediaSourceOptions(item)
    val relatedRows = rememberRelatedRows(uiState)
    val missingCollectionParts = rememberMissingCollectionParts(uiState)
    val episodeLayout = rememberEpisodeLayout(detailLayout)
    val episodes = uiState.episodesPagingData?.collectAsLazyPagingItems()
    val isModern = detailLayout == DetailLayout.MODERN

    LaunchedEffect(mediaSourceOptions) {
        if (selectedMediaSource == null && mediaSourceOptions.isNotEmpty()) {
            viewModel.selectMediaSource(mediaSourceOptions.first())
        }
    }

    LandscapeDetailLayout(
        backdropStyle = BackdropStyle.Cinematic,
        backdrop = rememberItemBackdropChain(item),
        listState = listState,
        arrangement = LandscapeDetailArrangement.Single,
        backdropDescription = stringResource(R.string.cd_backdrop_fmt, item.name),
        items = {
            item(key = "header") {
                Column(
                    modifier = Modifier.forgetRowOnTvFocus().bringIntoViewFromTopOnTv(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    MediaLogoHeader(
                        item = item,
                        isLandscape = true,
                        showSeasonName = !(isModern && item is AfinitySeason),
                    )

                    if (isModern && item is AfinitySeason) {
                        ModernSeasonTitle(
                            season = item,
                            isLandscape = true,
                            onSeriesClick = { actions.onSeriesClick(item.seriesId.toString()) },
                        )
                    }

                    MetadataRow(
                        item = item,
                        boxSetItems = uiState.boxSetItems,
                        selectedSourceId = selectedMediaSource?.id,
                        positionTicks =
                            uiState.versionPositions[selectedMediaSource?.id]
                                ?: item.playbackPositionTicks,
                        resumeEpisode = uiState.nextEpisode,
                    )

                    if (isModern && LocalShowRatings.current) {
                        RatingChipsRow(
                            item = item,
                            mdbRatings = uiState.mdbRatings,
                            mdbRatingBadges = uiState.mdbRatingBadges,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (uiState.hasPlayButton(item)) {
                            Box(
                                modifier =
                                    Modifier.widthIn(max = PlayButtonMaxWidth)
                                        .focusRequester(playFocusRequester),
                            ) {
                                if (item is AfinityBoxSet) {
                                    CollectionPlayButton(
                                        isLoading = uiState.isStartingCollectionPlayback,
                                        onClick = { viewModel.playCollection() },
                                    )
                                } else {
                                    PrimaryPlaybackButton(
                                        item = item,
                                        nextEpisode = uiState.nextEpisode,
                                        selectedMediaSource = selectedMediaSource,
                                        isLoading =
                                            uiState.isLoading || uiState.isNextEpisodeLoading,
                                        onPlayRequested = { target, selection ->
                                            handlePlayRequest(
                                                item,
                                                target,
                                                selection,
                                                context,
                                                onPlayClick,
                                            )
                                        },
                                        versionPositions = uiState.versionPositions,
                                    )
                                }
                            }
                        }

                        TvItemActions(
                            item = item,
                            uiState = uiState,
                            isOffline = isOffline,
                            selectedSourceId = selectedMediaSource?.id,
                            actions = actions,
                            viewModel = viewModel,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    val providers = uiState.watchProviders
                    if (isModern && providers != null) {
                        WhereToWatchStrip(providers = providers)
                    }

                    VideoQualitySelection(
                        mediaSourceOptions = mediaSourceOptions,
                        selectedSource = selectedMediaSource,
                        onSourceSelected = viewModel::selectMediaSource,
                    )
                }
            }

            typeSpecificItems(
                item = item,
                seasons = uiState.seasons,
                boxSetItems = uiState.boxSetItems,
                boxSetAlbums = uiState.boxSetAlbums,
                boxSetArtists = uiState.boxSetArtists,
                boxSetTracks = uiState.boxSetTracks,
                boxSetLoad = uiState.boxSetLoad,
                containingBoxSets = uiState.containingBoxSets,
                similarItems = uiState.similarItems,
                relatedRows = relatedRows,
                missingCollectionParts = missingCollectionParts,
                nextEpisode = uiState.nextEpisode,
                imageBase = viewModel.getImageBase(),
                specialFeatures = uiState.extras,
                lazyEpisodeItems = episodes,
                episodeLayout = episodeLayout,
                tmdbReviews = uiState.tmdbReviews,
                mdbRatings = uiState.mdbRatings,
                mdbRatingBadges = uiState.mdbRatingBadges,
                omdbAwards = uiState.omdbAwards,
                wikidataAwards = uiState.wikidataAwards,
                isRatingsFromCache = uiState.isRatingsFromCache,
                movieParts = uiState.movieParts,
                selectedSourceId = selectedMediaSource?.id,
                onPlayClick = onPlayClick,
                onBoxSetItemClick = { boxSetItem ->
                    if (boxSetItem is AfinityEpisode) viewModel.selectEpisode(boxSetItem)
                    else actions.onItemClick(boxSetItem)
                },
                onSpecialFeatureClick = { playSpecialFeature(it, context) },
                onItemClick = actions.onItemClick,
                onSeasonClick = actions.onSeasonClick,
                onPersonClick = if (isOffline) null else actions.onPersonClick,
                onNavigateToSeerrMedia = actions.onNavigateToSeerrMedia,
                onMusicArtistClick = if (isOffline) null else actions.onMusicArtistClick,
                onMusicAlbumClick = if (isOffline) null else actions.onMusicAlbumClick,
                viewModel = viewModel,
                context = context,
                widthSizeClass = widthSizeClass,
                horizontalPadding = 0.dp,
                detailLayout = detailLayout,
                watchProviders = uiState.watchProviders,
                showExternalLinks = false,
            )
        },
    )
}

@Composable
private fun TvItemActions(
    item: AfinityItem,
    uiState: ItemDetailUiState,
    isOffline: Boolean,
    selectedSourceId: String?,
    actions: ItemDetailActions,
    viewModel: ItemDetailViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mayDeleteMedia by viewModel.mayDeleteMedia.collectAsStateWithLifecycle()
    val deletableItemIds by viewModel.deletableItemIds.collectAsStateWithLifecycle()
    val canManageCollections by viewModel.canManageCollections.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var collectionDialog by remember { mutableStateOf<CollectionDialog?>(null) }
    val collectionActions =
        collectionMenuActions(
            item,
            uiState.containingBoxSets,
            canManageCollections && !isOffline,
        ) {
            collectionDialog = it
        }
    val canAddToPlaylist =
        !isOffline &&
            (item is AfinityMovie ||
                item is AfinityEpisode ||
                item is AfinityShow ||
                item is AfinitySeason)

    LaunchedEffect(item.id, mayDeleteMedia) {
        if (mayDeleteMedia) viewModel.checkCanDelete(item.id)
    }

    ActionButtonsRow(
        item = item,
        isInWatchlist = item.liked,
        hasTrailer = hasTrailer(item, uiState.localTrailers),
        downloadInfo = null,
        onPlayTrailer = {
            playTrailer(item, uiState.localTrailers, context, viewModel, actions.onShowSnackbar)
        },
        onToggleWatchlist = { viewModel.toggleWatchlist() },
        onShufflePlay = {
            if (item is AfinityBoxSet) viewModel.playCollection(shuffle = true)
            else shufflePlay(item, uiState.nextEpisode, context)
        },
        onToggleFavorite = { viewModel.toggleFavorite() },
        onToggleWatched = { viewModel.toggleWatched() },
        onDownloadClick = {},
        onPauseDownload = {},
        onResumeDownload = {},
        onCancelDownload = {},
        modifier = modifier,
        hasPlayableItems = uiState.hasPlayableItems,
        canPlayCollection = uiState.canPlayCollection,
        isDownloadAllowedByServer = false,
        isLandscape = true,
        canDelete = !isOffline && item.id in deletableItemIds,
        showUserDataToggles = !isOffline,
        onAdminAction = { action ->
            if (action == AdminAction.Delete) showDeleteDialog = true
        },
        onAddToPlaylist = if (canAddToPlaylist) ({ showAddToPlaylist = true }) else null,
        onAddToCollection = collectionActions.onAdd,
        onRemoveFromCollection = collectionActions.onRemove,
        onManageCollectionItems = collectionActions.onManage,
        selectedSourceId = selectedSourceId,
    )

    if (showAddToPlaylist) {
        AddToPlaylistDialog(
            trackIds = listOf(item.id),
            viewModel = hiltViewModel(),
            mediaType = MediaType.VIDEO,
            onDismiss = { showAddToPlaylist = false },
            onResult = {},
        )
    }

    CollectionDialogHost(
        dialog = collectionDialog,
        item = item,
        containingBoxSets = uiState.containingBoxSets,
        boxSetItems = uiState.boxSetItems,
        onDismiss = { collectionDialog = null },
        onShowSnackbar = actions.onShowSnackbar,
        onCollectionCreated = actions.onCollectionCreated,
    )

    if (showDeleteDialog) {
        DeleteConfirmationDialog(
            targetId = item.id,
            targetName = item.name,
            isMainItem = true,
            scope = deleteScope(item),
            viewModel = viewModel,
            onItemDeleted = actions.onItemDeleted,
            onMessage = actions.onShowSnackbar,
            onDismiss = { showDeleteDialog = false },
        )
    }
}

@Composable
private fun rememberEpisodeLayout(detailLayout: DetailLayout): EpisodeLayout {
    val preferencesRepository = rememberPreferencesRepository()
    val episodeLayoutFlow =
        remember(preferencesRepository) { preferencesRepository.getEpisodeLayoutFlow() }
    val preference by episodeLayoutFlow.collectAsState(initial = EpisodeLayout.HORIZONTAL)
    return if (detailLayout == DetailLayout.MODERN) EpisodeLayout.VERTICAL else preference
}
