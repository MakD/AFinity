@file:OptIn(UnstableApi::class)

package com.makd.afinity.ui.tv.item

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.paging.compose.collectAsLazyPagingItems
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideoPlaylist
import com.makd.afinity.ui.admin.refresh.RefreshMetadataDialog
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.BackdropStyle
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.LandscapeDetailArrangement
import com.makd.afinity.ui.components.LandscapeDetailLayout
import com.makd.afinity.ui.components.LocalDetailReveal
import com.makd.afinity.ui.components.mediainfo.JellyfinMediaInfoSheet
import com.makd.afinity.ui.components.rememberDetailReveal
import com.makd.afinity.ui.item.CollectionPlayButton
import com.makd.afinity.ui.item.DeleteConfirmationDialog
import com.makd.afinity.ui.item.ItemDetailActions
import com.makd.afinity.ui.item.ItemDetailHost
import com.makd.afinity.ui.item.ItemDetailUiState
import com.makd.afinity.ui.item.ItemDetailViewModel
import com.makd.afinity.ui.item.collections.CollectionDialog
import com.makd.afinity.ui.item.collections.CollectionDialogHost
import com.makd.afinity.ui.item.collections.collectionMenuActions
import com.makd.afinity.ui.item.components.shared.AdminAction
import com.makd.afinity.ui.item.components.shared.MediaSourceOption
import com.makd.afinity.ui.item.components.shared.PlaybackSelection
import com.makd.afinity.ui.item.components.shared.PrimaryPlaybackButton
import com.makd.afinity.ui.item.components.shared.itemMenuActions
import com.makd.afinity.ui.item.components.shared.rememberItemBackdropChain
import com.makd.afinity.ui.item.components.shared.supportsShuffle
import com.makd.afinity.ui.item.deleteScope
import com.makd.afinity.ui.item.handlePlayRequest
import com.makd.afinity.ui.item.hasTrailer
import com.makd.afinity.ui.item.identifyItemType
import com.makd.afinity.ui.item.playTrailer
import com.makd.afinity.ui.item.refreshIncludesChildren
import com.makd.afinity.ui.item.rememberMediaSourceOptions
import com.makd.afinity.ui.item.rememberMissingCollectionParts
import com.makd.afinity.ui.item.rememberMissingSeasons
import com.makd.afinity.ui.item.rememberRelatedRows
import com.makd.afinity.ui.item.shufflePlay
import com.makd.afinity.ui.music.components.AddToPlaylistDialog
import com.makd.afinity.ui.music.components.addToPlaylistResultHandler
import com.makd.afinity.ui.tv.components.TvActionButton
import com.makd.afinity.ui.tv.components.TvActionButtonSize
import com.makd.afinity.ui.tv.components.TvActionRow
import com.makd.afinity.ui.tv.components.TvActionSpacing
import com.makd.afinity.ui.tv.components.TvFavoriteButton
import com.makd.afinity.ui.tv.components.TvMoreButton
import com.makd.afinity.ui.tv.components.TvWatchedButton
import com.makd.afinity.ui.tv.components.TvWatchlistButton
import com.makd.afinity.ui.tv.requests.TvRequestDialog
import com.makd.afinity.ui.utils.bringIntoViewFromTopOnTv
import com.makd.afinity.ui.utils.forgetRowOnTvFocus
import com.makd.afinity.ui.utils.rememberTopBarOpacity
import org.jellyfin.sdk.model.api.MediaType

private val ButtonSize = TvActionButtonSize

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
    val listState = rememberLazyListState()
    val topBarOpacity by rememberTopBarOpacity(listState)
    val playFocusRequester = remember { FocusRequester() }
    val reveal = rememberDetailReveal(isLoaded = uiState.item != null)

    ItemDetailHost(
        actions = actions,
        viewModel = viewModel,
        modifier = modifier,
        allowDownloads = false,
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
            val item = uiState.item ?: uiState.preview
            val error = uiState.error
            when {
                error != null ->
                    FullScreenError(
                        message = error,
                        actionText = stringResource(R.string.action_retry),
                        onActionClick = { viewModel.loadItem() },
                    )
                item != null ->
                    CompositionLocalProvider(LocalDetailReveal provides reveal) {
                        TvItemDetailContent(
                            item = item,
                            uiState = uiState,
                            actions = actions,
                            onPlayClick = onPlayClick,
                            viewModel = viewModel,
                            widthSizeClass = widthSizeClass,
                            listState = listState,
                            playFocusRequester = playFocusRequester,
                        )
                    }
                uiState.isLoading -> FullScreenLoading()
            }
        }
    }

    if (uiState.seerrShow != null) {
        TvRequestDialog(viewModel = hiltViewModel())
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
    actions: ItemDetailActions,
    onPlayClick: (AfinityItem, PlaybackSelection?) -> Unit,
    viewModel: ItemDetailViewModel,
    widthSizeClass: WindowWidthSizeClass,
    listState: LazyListState,
    playFocusRequester: FocusRequester,
) {
    val context = LocalContext.current
    val isPreview = uiState.item == null
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val selectedMediaSource by viewModel.selectedMediaSource.collectAsStateWithLifecycle()
    val mediaSourceOptions = rememberMediaSourceOptions(item)
    val relatedRows = rememberRelatedRows(uiState)
    val missingCollectionParts = rememberMissingCollectionParts(uiState)
    val missingSeasons = rememberMissingSeasons(uiState, actions.onNavigateToSeerrMedia)
    val episodes = uiState.episodesPagingData?.collectAsLazyPagingItems()
    val focusedEpisode = remember(item.id) { mutableStateOf<AfinityEpisode?>(null) }

    LaunchedEffect(mediaSourceOptions, isPreview) {
        if (!isPreview && selectedMediaSource == null && mediaSourceOptions.isNotEmpty()) {
            viewModel.selectMediaSource(mediaSourceOptions.first())
        }
    }

    LandscapeDetailLayout(
        backdropStyle = BackdropStyle.Cinematic,
        backdrop = rememberItemBackdropChain(item, isPreview),
        listState = listState,
        arrangement = LandscapeDetailArrangement.Single,
        backdropDescription = stringResource(R.string.cd_backdrop_fmt, item.name),
        contentTop = TvDetailHeaderTop,
        items = {
            item(key = "header") {
                TvDetailHeader(
                    item = item,
                    uiState = uiState,
                    selectedSourceId = selectedMediaSource?.id,
                    focusedEpisode = { focusedEpisode.value },
                    modifier = Modifier.forgetRowOnTvFocus().bringIntoViewFromTopOnTv(),
                ) {
                    TvActionRow(
                        spacing = TvActionSpacing,
                        modifier = Modifier.fillMaxWidth(),
                        mainFocus = playFocusRequester,
                    ) {
                        if (uiState.hasPlayButton(item)) {
                            Box(modifier = Modifier.focusRequester(playFocusRequester)) {
                                if (item is AfinityBoxSet) {
                                    CollectionPlayButton(
                                        isLoading = uiState.isStartingCollectionPlayback,
                                        onClick = { viewModel.playCollection() },
                                        compactHeight = ButtonSize,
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
                                        compactHeight = ButtonSize,
                                    )
                                }
                            }
                        }

                        TvItemActions(
                            item = item,
                            uiState = uiState,
                            isOffline = isOffline,
                            mediaSourceOptions = mediaSourceOptions,
                            selectedSource = selectedMediaSource,
                            actions = actions,
                            viewModel = viewModel,
                        )
                    }
                }
            }

            if (isPreview) return@LandscapeDetailLayout

            tvDetailSections(
                item = item,
                uiState = uiState,
                selectedSourceId = selectedMediaSource?.id,
                episodes = episodes,
                relatedRows = relatedRows,
                missingCollectionParts = missingCollectionParts,
                missingSeasons = missingSeasons,
                isOffline = isOffline,
                actions = actions,
                onPlayClick = onPlayClick,
                viewModel = viewModel,
                context = context,
                widthSizeClass = widthSizeClass,
                onEpisodeFocusChange = { focusedEpisode.value = it },
            )
        },
    )
}

@Composable
private fun TvItemActions(
    item: AfinityItem,
    uiState: ItemDetailUiState,
    isOffline: Boolean,
    mediaSourceOptions: List<MediaSourceOption>,
    selectedSource: MediaSourceOption?,
    actions: ItemDetailActions,
    viewModel: ItemDetailViewModel,
) {
    val context = LocalContext.current
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val mayDeleteMedia by viewModel.mayDeleteMedia.collectAsStateWithLifecycle()
    val deletableItemIds by viewModel.deletableItemIds.collectAsStateWithLifecycle()
    val canManageCollections by viewModel.canManageCollections.collectAsStateWithLifecycle()
    var showMediaInfo by remember { mutableStateOf(false) }
    var showRefreshDialog by remember { mutableStateOf(false) }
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

    val shuffle = {
        if (item is AfinityBoxSet) viewModel.playCollection(shuffle = true)
        else shufflePlay(item, uiState.nextEpisode, context)
    }
    val menuActions =
        itemMenuActions(
            onShufflePlay = shuffle.takeIf { supportsShuffle(item, uiState.canPlayCollection) },
            onShowMediaInfo = if (item.sources.isNotEmpty()) ({ showMediaInfo = true }) else null,
            hasPlayableItems = uiState.hasPlayableItems,
            isAdmin = isAdmin && !isOffline,
            canIdentify = identifyItemType(item) != null,
            canDelete = !isOffline && item.id in deletableItemIds,
            onAdminAction = { action ->
                when (action) {
                    AdminAction.EditMetadata,
                    AdminAction.SplitVersions -> Unit
                    AdminAction.Identify ->
                        identifyItemType(item)?.let { itemType ->
                            actions.onIdentifyClick(item.id.toString(), itemType)
                        }
                    AdminAction.EditImages ->
                        actions.onEditImagesClick(
                            item.id.toString(),
                            (item as? AfinitySeason)?.seriesId?.toString(),
                        )
                    AdminAction.Refresh -> showRefreshDialog = true
                    AdminAction.Delete -> showDeleteDialog = true
                }
            },
            onAddToPlaylist = if (canAddToPlaylist) ({ showAddToPlaylist = true }) else null,
            onAddToCollection = collectionActions.onAdd,
            onRemoveFromCollection = collectionActions.onRemove,
            onManageCollectionItems = collectionActions.onManage,
        )

    if (hasTrailer(item, uiState.localTrailers)) {
        TvActionButton(
            iconRes = R.drawable.ic_video,
            label = stringResource(R.string.feature_trailer),
            onClick = {
                playTrailer(
                    item,
                    uiState.localTrailers,
                    context,
                    viewModel,
                    actions.onShowSnackbar,
                )
            },
            size = ButtonSize,
            description = stringResource(R.string.hero_btn_play_trailer),
        )
    }
    if (!isOffline) {
        TvWatchlistButton(
            isInWatchlist = item.liked,
            onClick = { viewModel.toggleWatchlist() },
            size = ButtonSize,
        )
        TvFavoriteButton(
            isFavorite = item.favorite,
            onClick = { viewModel.toggleFavorite() },
            size = ButtonSize,
        )
        TvWatchedButton(
            isPlayed = item.played && uiState.hasPlayableItems,
            onClick = { viewModel.toggleWatched() },
            size = ButtonSize,
            enabled = uiState.hasPlayableItems,
        )
    }
    if (item is AfinitySeason) {
        TvActionButton(
            iconRes = R.drawable.ic_list_details,
            label = stringResource(R.string.livetv_series),
            onClick = { actions.onSeriesClick(item.seriesId.toString()) },
            size = ButtonSize,
            description = stringResource(R.string.cd_go_to_series),
        )
    }
    TvVersionButton(
        options = mediaSourceOptions,
        selected = selectedSource,
        onSelect = viewModel::selectMediaSource,
        size = ButtonSize,
    )
    TvMoreButton(actions = menuActions, size = ButtonSize)

    if (showMediaInfo) {
        JellyfinMediaInfoSheet(
            subtitle =
                if (item is AfinityEpisode) listOf(item.seriesName, item.name).joinToString(" · ")
                else item.name,
            sources = item.sources,
            runtimeTicks = item.runtimeTicks,
            selectedSourceId = selectedSource?.id,
            onDismiss = { showMediaInfo = false },
        )
    }

    if (showRefreshDialog) {
        val refreshQueuedMessage = stringResource(R.string.admin_refresh_queued)
        RefreshMetadataDialog(
            itemId = item.id.toString(),
            itemName = item.name,
            includesChildren = refreshIncludesChildren(item),
            onDismiss = { showRefreshDialog = false },
            onQueued = { actions.onShowSnackbar(refreshQueuedMessage) },
        )
    }

    if (showAddToPlaylist) {
        AddToPlaylistDialog(
            trackIds = listOf(item.id),
            viewModel = hiltViewModel(),
            mediaType = MediaType.VIDEO,
            onDismiss = { showAddToPlaylist = false },
            onResult = addToPlaylistResultHandler(actions.onShowSnackbar),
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
