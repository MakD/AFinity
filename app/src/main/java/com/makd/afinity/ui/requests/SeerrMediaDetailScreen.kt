package com.makd.afinity.ui.requests

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.jellyseerr.CastMember
import com.makd.afinity.data.models.jellyseerr.MediaDownloads
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.Permissions
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.jellyseerr.SeerrSeasonStatus
import com.makd.afinity.data.models.jellyseerr.hasPermission
import com.makd.afinity.data.models.jellyseerr.isAdmin
import com.makd.afinity.data.models.jellyseerr.seerrSeasonEntries
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.BackdropStyle
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.CircleFlagIcon
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.ImageHeroKind
import com.makd.afinity.ui.components.LandscapeDetailArrangement
import com.makd.afinity.ui.components.LandscapeDetailLayout
import com.makd.afinity.ui.components.PortraitDetailLayout
import com.makd.afinity.ui.components.PortraitHero
import com.makd.afinity.ui.components.RequestConfirmationDialog
import com.makd.afinity.ui.components.SeparatedFlowRow
import com.makd.afinity.ui.components.WatchlistToggleButton
import com.makd.afinity.ui.components.afinitySectionTitleStyle
import com.makd.afinity.ui.components.backdropChainOf
import com.makd.afinity.ui.components.formatRuntime
import com.makd.afinity.ui.components.formatRuntimeMinutes
import com.makd.afinity.ui.components.getAutoFlagUrl
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.loadingFade
import com.makd.afinity.ui.components.loadingPlaceholder
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.portraitWidth
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.rememberTopBarOpacity
import com.makd.afinity.ui.utils.tvFocusRing
import com.makd.afinity.util.DateSkeleton
import com.makd.afinity.util.localizedDateFormatter
import java.util.Locale

@Composable
fun SeerrMediaDetailScreen(
    onItemClick: (jellyfinItemId: String, itemType: String?) -> Unit,
    onNavigateToFilteredMedia: (FilterParams) -> Unit,
    onNavigateToSeerrMedia: (item: SearchResultItem) -> Unit,
    onBackClick: () -> Unit,
    onNavigateHome: (() -> Unit)?,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
    viewModel: SeerrMediaDetailViewModel,
    requestDialogViewModel: SeerrRequestDialogViewModel = hiltViewModel(),
) {
    SeerrMediaDetailHost(
        viewModel = viewModel,
        requestDialogViewModel = requestDialogViewModel,
        requestDialog = { SeerrRequestDialogHost(requestDialogViewModel = requestDialogViewModel) },
        modifier = modifier,
    ) { uiState, downloadUi ->
        SeerrDetailContent(
            uiState = uiState,
            mediaType = viewModel.mediaType,
            tmdbId = viewModel.tmdbId,
            onItemClick = onItemClick,
            onNavigateToFilteredMedia = onNavigateToFilteredMedia,
            onNavigateToSeerrMedia = onNavigateToSeerrMedia,
            onBackClick = onBackClick,
            onNavigateHome = onNavigateHome,
            onToggleWatchlist = viewModel::toggleWatchlist,
            requestDialogViewModel = requestDialogViewModel,
            widthSizeClass = widthSizeClass,
            downloadUi = downloadUi,
        )
    }
}

@Composable
internal fun SeerrMediaDetailHost(
    viewModel: SeerrMediaDetailViewModel,
    requestDialogViewModel: SeerrRequestDialogViewModel,
    requestDialog: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    content: @Composable (SeerrMediaDetailUiState, SeerrDownloadUi) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val publicSettings by requestDialogViewModel.publicSettings.collectAsStateWithLifecycle()
    val currentUser by requestDialogViewModel.currentUser.collectAsStateWithLifecycle()
    var sheetOpen by remember { mutableStateOf(false) }
    var sheetSeason by remember { mutableStateOf<Int?>(null) }
    val mediaDownloads = downloads[viewModel.mediaKey]
    val details = uiState.details

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onScreenResumed()
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.onScreenPaused()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val downloadUi =
        SeerrDownloadUi(
            mediaType = viewModel.mediaType,
            downloads = mediaDownloads,
            includeSpecials = publicSettings?.enableSpecialEpisodes == true,
            canRequest = currentUser.canRequest(viewModel.mediaType),
            onOpenDownloads = { season ->
                sheetSeason = season
                sheetOpen = true
            },
            onSeasonRequest = { season ->
                details?.let { d ->
                    requestDialogViewModel.showRequestDialog(
                        tmdbId = viewModel.tmdbId,
                        mediaType = viewModel.mediaType,
                        title = d.title ?: d.name ?: "",
                        posterUrl = d.getPosterUrl(),
                        existingStatus = d.mediaInfo?.laneStatus(is4k = false),
                        existingStatus4k = d.mediaInfo?.laneStatus(is4k = true),
                        knownDetails = d,
                        preselectSeasons = listOf(season),
                    )
                }
            },
        )

    Box(modifier = modifier.fillMaxSize().loadingFade()) {
        when {
            uiState.isLoading ->
                if (viewModel.previewTitle != null || viewModel.previewImageUrl != null) {
                    Box(modifier = Modifier.fillMaxSize().loadingPlaceholder()) {
                        SeerrLoadingPreview(
                            title = viewModel.previewTitle,
                            imageUrl = viewModel.previewImageUrl,
                        )
                    }
                } else {
                    FullScreenLoading()
                }
            uiState.error != null ->
                FullScreenError(
                    message = uiState.error!!,
                    actionText = onRetry?.let { stringResource(R.string.action_retry) },
                    onActionClick = onRetry,
                )
            uiState.details != null -> content(uiState, downloadUi)
        }

        requestDialog()

        if (sheetOpen && details != null) {
            SeerrDownloadSheet(
                title = details.title ?: details.name ?: "",
                mediaType = viewModel.mediaType,
                downloads = mediaDownloads,
                seasonFilter = sheetSeason,
                serviceUrl = details.mediaInfo?.serviceUrl,
                serviceUrl4k = details.mediaInfo?.serviceUrl4k,
                showServiceLink = currentUser?.isAdmin() == true,
                onDismiss = { sheetOpen = false },
            )
        }
    }
}

internal data class SeerrDownloadUi(
    val mediaType: MediaType,
    val downloads: MediaDownloads?,
    val includeSpecials: Boolean,
    val canRequest: Boolean,
    val onOpenDownloads: (Int?) -> Unit,
    val onSeasonRequest: (Int) -> Unit,
)

@Composable
private fun SeerrDetailContent(
    uiState: SeerrMediaDetailUiState,
    mediaType: MediaType,
    tmdbId: Int,
    onItemClick: (String, String?) -> Unit,
    onNavigateToFilteredMedia: (FilterParams) -> Unit,
    onNavigateToSeerrMedia: (SearchResultItem) -> Unit,
    onBackClick: () -> Unit,
    onNavigateHome: (() -> Unit)?,
    onToggleWatchlist: () -> Unit,
    requestDialogViewModel: SeerrRequestDialogViewModel,
    widthSizeClass: WindowWidthSizeClass,
    downloadUi: SeerrDownloadUi,
) {
    val isLandscape = isLandscapeWindow()
    val lazyListState = rememberLazyListState()
    val topBarOpacity by rememberTopBarOpacity(lazyListState)

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = {},
                onBackClick = onBackClick,
                onHomeClick = onNavigateHome,
                backgroundOpacity = backgroundOpacity,
            )
        },
        mode = AfinityScreenMode.Hero,
        scrollOpacity = { topBarOpacity },
    ) {
        if (isLandscape) {
            SeerrLandscapeContent(
                uiState = uiState,
                mediaType = mediaType,
                tmdbId = tmdbId,
                onItemClick = onItemClick,
                onNavigateToFilteredMedia = onNavigateToFilteredMedia,
                onNavigateToSeerrMedia = onNavigateToSeerrMedia,
                onToggleWatchlist = onToggleWatchlist,
                requestDialogViewModel = requestDialogViewModel,
                widthSizeClass = widthSizeClass,
                lazyListState = lazyListState,
                downloadUi = downloadUi,
            )
        } else {
            SeerrPortraitContent(
                uiState = uiState,
                mediaType = mediaType,
                tmdbId = tmdbId,
                onItemClick = onItemClick,
                onNavigateToFilteredMedia = onNavigateToFilteredMedia,
                onNavigateToSeerrMedia = onNavigateToSeerrMedia,
                onToggleWatchlist = onToggleWatchlist,
                requestDialogViewModel = requestDialogViewModel,
                widthSizeClass = widthSizeClass,
                lazyListState = lazyListState,
                downloadUi = downloadUi,
            )
        }
    }
}

@Composable
private fun SeerrRequestActionButton(
    details: com.makd.afinity.data.models.jellyseerr.MediaDetails,
    mediaType: MediaType,
    tmdbId: Int,
    onItemClick: (String, String?) -> Unit,
    requestDialogViewModel: SeerrRequestDialogViewModel,
    isOnWatchlist: Boolean,
    isRefreshing: Boolean,
    onToggleWatchlist: () -> Unit,
    downloadUi: SeerrDownloadUi,
) {
    val actions = seerrTitleActions(details, mediaType, tmdbId, requestDialogViewModel, downloadUi)
    val jellyfinId4k = actions.jellyfinId4k
    val extraDownload = actions.extraDownload

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                SeerrPrimaryActionButton(
                    actions = actions,
                    onItemClick = onItemClick,
                    requestEnabled = actions.canRequest && !isRefreshing,
                    onDownloadClick = { downloadUi.onOpenDownloads(null) },
                )
            }
            if (actions.canUseWatchlist) {
                WatchlistToggleButton(isInWatchlist = isOnWatchlist, onClick = onToggleWatchlist)
            }
        }
        if (jellyfinId4k != null) {
            OutlinedButton(
                onClick = { onItemClick(jellyfinId4k, actions.jellyfinType) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_4k),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(stringResource(R.string.seerr_detail_open_library_4k))
                }
            }
        }
        if (extraDownload != null) {
            SeerrDownloadButton(
                download = extraDownload,
                onClick = { downloadUi.onOpenDownloads(null) },
            )
        }
        if (actions.canRequest4k && actions.main != SeerrMainAction.REQUEST) {
            OutlinedButton(
                onClick = { actions.openRequest(true) },
                enabled = !isRefreshing,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_4k),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(stringResource(R.string.request_4k_title))
                }
            }
        }
    }
}

@Composable
private fun SeerrPrimaryActionButton(
    actions: SeerrTitleActions,
    onItemClick: (String, String?) -> Unit,
    requestEnabled: Boolean,
    onDownloadClick: () -> Unit,
) {
    val status = actions.status
    val download = actions.mainDownload
    when (actions.main) {
        SeerrMainAction.OPEN_IN_LIBRARY -> {
            Button(
                onClick = { actions.jellyfinId?.let { onItemClick(it, actions.jellyfinType) } },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(
                    text = stringResource(R.string.seerr_detail_open_library),
                    textAlign = TextAlign.Center,
                )
            }
        }
        SeerrMainAction.BLOCKED -> {
            Button(
                onClick = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(text = MediaStatus.getDisplayName(status), textAlign = TextAlign.Center)
            }
        }
        SeerrMainAction.WAITING -> {
            if (download != null) {
                SeerrDownloadButton(download = download, onClick = onDownloadClick)
            } else {
                Button(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(text = MediaStatus.getDisplayName(status), textAlign = TextAlign.Center)
                }
            }
        }
        SeerrMainAction.REQUEST -> {
            Button(
                onClick = { actions.openRequest(false) },
                enabled = requestEnabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_download_arrow),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.seerr_detail_request),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SeerrDetailSections(
    uiState: SeerrMediaDetailUiState,
    onItemClick: (String, String?) -> Unit,
    onNavigateToFilteredMedia: (FilterParams) -> Unit,
    onNavigateToSeerrMedia: (SearchResultItem) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    downloadUi: SeerrDownloadUi,
    showRatings: Boolean = true,
    afterCast: (@Composable () -> Unit)? = null,
    castCardWidth: Dp? = null,
) {
    val details = uiState.details ?: return
    val cast = details.credits?.cast.orEmpty()

    if (downloadUi.mediaType == MediaType.TV) {
        val seasons =
            remember(details, downloadUi.downloads, downloadUi.includeSpecials) {
                seerrSeasonEntries(
                    details = details,
                    downloads = downloadUi.downloads,
                    includeSpecials = downloadUi.includeSpecials,
                    nowMillis = System.currentTimeMillis(),
                )
            }
        val libraryId = details.mediaInfo?.getJellyfinItemId()
        SeerrSeasonsSection(
            seasons = seasons,
            showPosterUrl = details.getPosterUrl(),
            widthSizeClass = widthSizeClass,
            isClickable = { season ->
                season.download != null ||
                    (season.status == SeerrSeasonStatus.REQUESTABLE && downloadUi.canRequest) ||
                    ((season.status == SeerrSeasonStatus.AVAILABLE ||
                        season.status == SeerrSeasonStatus.PARTIAL) && libraryId != null)
            },
            onSeasonClick = { season ->
                when {
                    season.download != null -> downloadUi.onOpenDownloads(season.seasonNumber)
                    season.status == SeerrSeasonStatus.REQUESTABLE ->
                        downloadUi.onSeasonRequest(season.seasonNumber)
                    libraryId != null -> onItemClick(libraryId, "Series")
                }
            },
        )
    }

    val handleMediaItemClick: (SearchResultItem) -> Unit = { item ->
        if (item.mediaInfo?.isFullyAvailable() == true) {
            item.mediaInfo.getAvailableJellyfinItemId()?.let { id ->
                onItemClick(id, if (item.mediaType.lowercase() == "tv") "Series" else "Movie")
            } ?: onNavigateToSeerrMedia(item)
        } else {
            onNavigateToSeerrMedia(item)
        }
    }

    if (cast.isNotEmpty()) {
        SeerrCastSection(
            cast = cast,
            onPersonClick = { member ->
                onNavigateToFilteredMedia(
                    FilterParams(type = FilterType.PERSON, id = member.id, name = member.name),
                )
            },
            widthSizeClass = widthSizeClass,
            fixedCardWidth = castCardWidth,
        )
    }

    afterCast?.invoke()

    if (showRatings && LocalShowRatings.current) {
        SeerrRatingsSection(ratings = seerrRatings(uiState))
    }

    if (uiState.collectionParts.isNotEmpty()) {
        DiscoverSection(
            title = uiState.collectionName ?: stringResource(R.string.seerr_collection_fallback),
            items = uiState.collectionParts,
            onItemClick = handleMediaItemClick,
            widthSizeClass = widthSizeClass,
            horizontalPadding = 0.dp,
        )
    }

    if (uiState.recommendations.isNotEmpty()) {
        DiscoverSection(
            title = stringResource(R.string.seerr_recommendations_title),
            items = uiState.recommendations,
            onItemClick = handleMediaItemClick,
            widthSizeClass = widthSizeClass,
            horizontalPadding = 0.dp,
        )
    }

    if (uiState.similar.isNotEmpty()) {
        DiscoverSection(
            title = stringResource(R.string.similar_items_title),
            items = uiState.similar,
            onItemClick = handleMediaItemClick,
            widthSizeClass = widthSizeClass,
            horizontalPadding = 0.dp,
        )
    }
}

@Composable
private fun SeerrCastSection(
    cast: List<CastMember>,
    onPersonClick: (CastMember) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    fixedCardWidth: Dp?,
) {
    val cardWidth = fixedCardWidth ?: widthSizeClass.portraitWidth

    Column(verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap)) {
        Text(
            text = stringResource(R.string.cast_section_title),
            style = afinitySectionTitleStyle(),
            color = MaterialTheme.colorScheme.onBackground,
        )

        CardRow {
            items(cast.take(15), key = { it.id }) { member ->
                val interactionSource = remember { MutableInteractionSource() }
                Column(
                    modifier =
                        Modifier.width(cardWidth).clickable(
                            indication = null,
                            interactionSource = interactionSource,
                        ) {
                            onPersonClick(member)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AsyncImage(
                        imageUrl = member.profilePath?.let { "https://image.tmdb.org/t/p/w300$it" },
                        contentDescription = member.name,
                        blurHash = null,
                        targetWidth = cardWidth,
                        targetHeight = cardWidth,
                        modifier =
                            Modifier.size(cardWidth)
                                .tvFocusRing(interactionSource, CircleShape)
                                .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(id = R.drawable.ic_person_placeholder),
                        error = painterResource(id = R.drawable.ic_person_placeholder),
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement =
                            Arrangement.spacedBy(if (LocalIsTelevision.current) 0.dp else 4.dp),
                    ) {
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )

                        Text(
                            text =
                                member.character
                                    ?.takeIf { it.isNotBlank() }
                                    ?.let { stringResource(R.string.cast_role_format, it) }
                                    .orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier =
                                Modifier.height(
                                    CardDimensions.textHeight(MaterialTheme.typography.bodySmall),
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeerrRequestDialogHost(requestDialogViewModel: SeerrRequestDialogViewModel) {
    val uiState by requestDialogViewModel.uiState.collectAsStateWithLifecycle()
    val currentUser by requestDialogViewModel.currentUser.collectAsStateWithLifecycle()
    val publicSettings by requestDialogViewModel.publicSettings.collectAsStateWithLifecycle()

    if (uiState.showRequestDialog && uiState.pendingRequest != null) {
        val pending = uiState.pendingRequest!!
        RequestConfirmationDialog(
            mediaTitle = pending.title,
            mediaPosterUrl = pending.posterUrl,
            mediaType = pending.mediaType,
            availableSeasons = pending.availableSeasons,
            seasonNumbers = pending.seasonNumbers,
            selectedSeasons = uiState.selectedSeasons,
            onSeasonsChange = { requestDialogViewModel.setSelectedSeasons(it) },
            disabledSeasons = uiState.disabledSeasons,
            canSelectSeasons = publicSettings?.partialRequestsEnabled ?: true,
            quota =
                uiState.userQuota?.let {
                    if (pending.mediaType == MediaType.TV) it.tv else it.movie
                },
            existingStatus =
                if (uiState.is4kRequested) pending.existingStatus4k else pending.existingStatus,
            is4kLaneBlocked = uiState.is4kLaneBlocked,
            isLoading = uiState.isCreatingRequest,
            detailsLoading = uiState.isFetchingTvDetails,
            onConfirm = { requestDialogViewModel.confirmRequest() },
            onDismiss = { requestDialogViewModel.dismissRequestDialog() },
            mediaBackdropUrl = pending.backdropUrl,
            mediaTagline = pending.tagline,
            mediaOverview = pending.overview,
            releaseDate = pending.releaseDate,
            runtime = pending.runtime,
            voteAverage = pending.voteAverage,
            certification = pending.certification,
            originalLanguage = pending.originalLanguage,
            director = pending.director,
            genres = pending.genres,
            ratingsCombined = pending.ratingsCombined,
            can4k = currentUser.canRequest4k(pending.mediaType, publicSettings),
            is4k = uiState.is4kRequested,
            onIs4kChange = { requestDialogViewModel.setIs4kRequested(it) },
            canAdvanced =
                currentUser?.hasPermission(Permissions.REQUEST_ADVANCED) == true ||
                    currentUser?.hasPermission(Permissions.MANAGE_REQUESTS) == true,
            availableServers = uiState.availableServers,
            selectedServer = uiState.selectedServer,
            onServerSelected = { requestDialogViewModel.selectServer(it) },
            availableProfiles = uiState.availableProfiles,
            selectedProfile = uiState.selectedProfile,
            onProfileSelected = { requestDialogViewModel.selectProfile(it) },
            selectedRootFolder = uiState.selectedRootFolder,
            isLoadingServers = uiState.isLoadingServers,
            isLoadingProfiles = uiState.isLoadingProfiles,
            tvdbCandidates = uiState.tvdbCandidates,
            selectedTvdbId = uiState.selectedTvdbId,
            onTvdbSelected = { requestDialogViewModel.selectTvdbCandidate(it) },
            availableLanguageProfiles = uiState.availableLanguageProfiles,
            selectedLanguageProfile = uiState.selectedLanguageProfile,
            onLanguageProfileSelected = { requestDialogViewModel.selectLanguageProfile(it) },
            availableTags = uiState.availableTags,
            selectedTagIds = uiState.selectedTagIds,
            onTagToggle = { requestDialogViewModel.toggleTag(it) },
            availableUsers = uiState.availableUsers,
            selectedRequestUser = uiState.selectedRequestUser,
            onRequestUserSelected = { requestDialogViewModel.selectRequestUser(it) },
            availableRootFolders = uiState.availableRootFolders,
            onRootFolderSelected = { requestDialogViewModel.selectRootFolder(it) },
            errorMessage = uiState.requestDialogError,
        )
    }
}

@Composable
private fun SeerrPortraitContent(
    uiState: SeerrMediaDetailUiState,
    mediaType: MediaType,
    tmdbId: Int,
    onItemClick: (String, String?) -> Unit,
    onNavigateToFilteredMedia: (FilterParams) -> Unit,
    onNavigateToSeerrMedia: (SearchResultItem) -> Unit,
    onToggleWatchlist: () -> Unit,
    requestDialogViewModel: SeerrRequestDialogViewModel,
    widthSizeClass: WindowWidthSizeClass,
    lazyListState: LazyListState,
    downloadUi: SeerrDownloadUi,
) {
    val details = uiState.details ?: return

    PortraitDetailLayout(
        hero =
            PortraitHero.Image(
                kind = ImageHeroKind.Backdrop,
                backdrop = backdropChainOf(details.getBackdropUrl() ?: details.getPosterUrl()),
            ),
        listState = lazyListState,
        header = {
            SeerrTitleHeader(
                title = details.title ?: details.name ?: "",
                logoUrl = uiState.logoUrl,
                isLandscape = false,
            )

            SeerrMetadataRow(details = details, mediaType = mediaType)

            SeerrRequestActionButton(
                details = details,
                mediaType = mediaType,
                tmdbId = tmdbId,
                onItemClick = onItemClick,
                requestDialogViewModel = requestDialogViewModel,
                isOnWatchlist = uiState.isOnWatchlist,
                isRefreshing = uiState.isRefreshing,
                onToggleWatchlist = onToggleWatchlist,
                downloadUi = downloadUi,
            )

            SeerrOverviewBlock(details = details, mediaType = mediaType)

            SeerrDetailSections(
                uiState = uiState,
                onItemClick = onItemClick,
                onNavigateToFilteredMedia = onNavigateToFilteredMedia,
                onNavigateToSeerrMedia = onNavigateToSeerrMedia,
                widthSizeClass = widthSizeClass,
                downloadUi = downloadUi,
            )
        },
        items = {},
    )
}

@Composable
private fun SeerrLandscapeContent(
    uiState: SeerrMediaDetailUiState,
    mediaType: MediaType,
    tmdbId: Int,
    onItemClick: (String, String?) -> Unit,
    onNavigateToFilteredMedia: (FilterParams) -> Unit,
    onNavigateToSeerrMedia: (SearchResultItem) -> Unit,
    onToggleWatchlist: () -> Unit,
    requestDialogViewModel: SeerrRequestDialogViewModel,
    widthSizeClass: WindowWidthSizeClass,
    lazyListState: LazyListState,
    downloadUi: SeerrDownloadUi,
) {
    val details = uiState.details ?: return

    LandscapeDetailLayout(
        backdropStyle = BackdropStyle.Cinematic,
        backdrop = backdropChainOf(details.getBackdropUrl() ?: details.getPosterUrl()),
        listState = lazyListState,
        arrangement = LandscapeDetailArrangement.Single,
        items = {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SeerrTitleHeader(
                        title = details.title ?: details.name ?: "",
                        logoUrl = uiState.logoUrl,
                        isLandscape = true,
                    )

                    SeerrMetadataRow(details = details, mediaType = mediaType, centered = false)

                    Box(modifier = Modifier.widthIn(max = 296.dp)) {
                        SeerrRequestActionButton(
                            details = details,
                            mediaType = mediaType,
                            tmdbId = tmdbId,
                            onItemClick = onItemClick,
                            requestDialogViewModel = requestDialogViewModel,
                            isOnWatchlist = uiState.isOnWatchlist,
                            isRefreshing = uiState.isRefreshing,
                            onToggleWatchlist = onToggleWatchlist,
                            downloadUi = downloadUi,
                        )
                    }

                    SeerrOverviewBlock(details = details, mediaType = mediaType)

                    SeerrDetailSections(
                        uiState = uiState,
                        onItemClick = onItemClick,
                        onNavigateToFilteredMedia = onNavigateToFilteredMedia,
                        onNavigateToSeerrMedia = onNavigateToSeerrMedia,
                        widthSizeClass = widthSizeClass,
                        downloadUi = downloadUi,
                    )
                }
            }
        },
    )
}

@Composable
internal fun ColumnScope.SeerrTitleHeader(
    title: String,
    logoUrl: String?,
    isLandscape: Boolean,
    logoHeight: Dp = if (isLandscape) 150.dp else 120.dp,
    logoMaxWidth: Dp? = null,
) {
    if (logoUrl != null) {
        val screenWidthDp = windowWidthDp()
        AsyncImage(
            imageUrl = logoUrl,
            contentDescription = title,
            blurHash = null,
            targetWidth = logoMaxWidth ?: if (isLandscape) 300.dp else screenWidthDp * 0.8f,
            targetHeight = logoHeight,
            modifier =
                (if (logoMaxWidth != null) Modifier.widthIn(max = logoMaxWidth)
                    else Modifier.fillMaxWidth(0.8f))
                    .height(logoHeight)
                    .align(if (isLandscape) Alignment.Start else Alignment.CenterHorizontally),
            contentScale = ContentScale.Fit,
            alignment = if (isLandscape) Alignment.CenterStart else Alignment.Center,
        )
    } else {
        Text(
            text = title,
            style =
                MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (!isLandscape) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SeerrOverviewBlock(
    details: com.makd.afinity.data.models.jellyseerr.MediaDetails,
    mediaType: MediaType,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        details.tagline
            ?.takeIf { it.isNotBlank() }
            ?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

        details.overview
            ?.takeIf { it.isNotBlank() }
            ?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

        details.getDirector()?.let { director -> SeerrFactRow("Director", director) }

        SeerrDetailsCard(details = details, mediaType = mediaType)
    }
}

@Composable
private fun SeerrFactRow(label: String, value: String) {
    Text(
        text =
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("$label: ") }
                append(value)
            },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface.copy(0.9f),
    )
}

@Composable
internal fun SeerrMetadataRow(
    details: com.makd.afinity.data.models.jellyseerr.MediaDetails,
    mediaType: MediaType,
    centered: Boolean = true,
) {
    val year = (details.releaseDate ?: details.firstAirDate)?.take(4)?.takeIf { it.isNotBlank() }
    val runtime = details.runtime?.takeIf { it > 0 }?.let { formatRuntimeMinutes(it) }
    val seasonCount =
        if (mediaType == MediaType.TV) details.getSeasonCount().takeIf { it > 0 } else null
    val certification = details.getCertification()?.takeIf { it.isNotBlank() }
    val genres = details.getGenreNames().take(2)

    SeparatedFlowRow(
        modifier = Modifier.fillMaxWidth(),
        centerLines = centered,
        separator = {
            Text(
                text = "•",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        },
    ) {
        year?.let { MetaText(it) }
        seasonCount?.let { MetaText(pluralStringResource(R.plurals.season_count_fmt, it, it)) }
        runtime?.let { MetaText(it) }
        certification?.let { MetaText(it) }
        if (genres.isNotEmpty()) MetaText(genres.joinToString(", "))
    }
}

@Composable
private fun MetaText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface.copy(0.9f),
    )
}

internal data class SeerrDetailRowData(
    val label: String,
    val value: String,
    val isStatus: Boolean = false,
    val flagLanguageCode: String? = null,
)

internal fun buildSeerrDetailRows(
    context: android.content.Context,
    details: com.makd.afinity.data.models.jellyseerr.MediaDetails,
    mediaType: MediaType,
): List<SeerrDetailRowData> = buildList {
    val displayTitle = details.title ?: details.name
    val originalTitle =
        (details.originalTitle ?: details.originalName)?.takeIf {
            it.isNotBlank() && it != displayTitle
        }
    val language =
        details.spokenLanguages?.firstOrNull()?.let { it.englishName ?: it.name }
            ?: details.originalLanguage
                ?.takeIf { it.isNotBlank() }
                ?.let { code -> Locale.forLanguageTag(code).displayLanguage.ifBlank { code } }
    val countries =
        details.productionCountries
            ?.mapNotNull { it.name ?: it.iso_3166_1 }
            ?.takeIf { it.isNotEmpty() }

    originalTitle?.let {
        add(SeerrDetailRowData(context.getString(R.string.seerr_detail_original_title), it))
    }
    details.status
        ?.takeIf { it.isNotBlank() }
        ?.let {
            add(
                SeerrDetailRowData(
                    context.getString(R.string.seerr_detail_status),
                    it,
                    isStatus = true,
                ),
            )
        }

    if (mediaType == MediaType.TV) {
        details.seriesType
            ?.takeIf { it.isNotBlank() }
            ?.let {
                add(SeerrDetailRowData(context.getString(R.string.seerr_detail_series_type), it))
            }
        details.firstAirDate?.let { date ->
            formatSeerrDate(date)?.let {
                add(SeerrDetailRowData(context.getString(R.string.seerr_detail_first_air_date), it))
            }
        }
        details.nextEpisodeToAir?.airDate?.let { date ->
            formatSeerrDate(date)?.let {
                add(SeerrDetailRowData(context.getString(R.string.seerr_detail_next_air_date), it))
            }
        }
        details.episodeRunTime
            ?.firstOrNull()
            ?.takeIf { it > 0 }
            ?.let {
                add(
                    SeerrDetailRowData(
                        context.getString(R.string.seerr_detail_episode_runtime),
                        formatRuntime(context, it),
                    ),
                )
            }
        details.networks
            ?.mapNotNull { it.name }
            ?.takeIf { it.isNotEmpty() }
            ?.let {
                add(
                    SeerrDetailRowData(
                        context.getString(R.string.seerr_detail_networks),
                        it.joinToString(", "),
                    ),
                )
            }
    } else {
        val usReleases =
            details.releases?.results?.firstOrNull { it.iso_3166_1 == "US" }?.release_dates
        usReleases
            ?.firstOrNull { it.type == 3 && !it.release_date.isNullOrBlank() }
            ?.release_date
            ?.let { date ->
                formatSeerrDate(date.take(10))?.let {
                    add(
                        SeerrDetailRowData(
                            context.getString(R.string.seerr_detail_release_theatrical),
                            it,
                        ),
                    )
                }
            }
        usReleases
            ?.firstOrNull { it.type == 4 && !it.release_date.isNullOrBlank() }
            ?.release_date
            ?.let { date ->
                formatSeerrDate(date.take(10))?.let {
                    add(
                        SeerrDetailRowData(
                            context.getString(R.string.seerr_detail_release_digital),
                            it,
                        ),
                    )
                }
            }
        if (usReleases == null) {
            details.releaseDate?.let { date ->
                formatSeerrDate(date)?.let {
                    add(
                        SeerrDetailRowData(
                            context.getString(R.string.seerr_detail_release_date),
                            it,
                        ),
                    )
                }
            }
        }
        details.budget
            ?.takeIf { it > 0 }
            ?.let {
                add(
                    SeerrDetailRowData(
                        context.getString(R.string.seerr_detail_budget),
                        String.format(Locale.US, "$%,d", it),
                    ),
                )
            }
        details.revenue
            ?.takeIf { it > 0 }
            ?.let {
                add(
                    SeerrDetailRowData(
                        context.getString(R.string.seerr_detail_revenue),
                        String.format(Locale.US, "$%,d", it),
                    ),
                )
            }
    }

    language
        ?.takeIf { it.isNotBlank() }
        ?.let {
            add(
                SeerrDetailRowData(
                    "Original Language",
                    it,
                    flagLanguageCode = details.originalLanguage,
                ),
            )
        }
    countries?.let {
        add(
            SeerrDetailRowData(
                context.getString(R.string.seerr_detail_production_country),
                it.joinToString(", "),
            ),
        )
    }
}

private fun formatSeerrDate(dateString: String): String? {
    if (dateString.isBlank()) return null
    return try {
        java.time.LocalDate.parse(dateString)
            .format(localizedDateFormatter(Locale.getDefault(), DateSkeleton.MONTH_DAY_YEAR))
    } catch (e: Exception) {
        dateString
    }
}

internal class SeerrRating(
    val sourceName: String,
    val iconRes: Int,
    val score: String,
    val subtext: String,
)

@Composable
internal fun seerrRatings(uiState: SeerrMediaDetailUiState): List<SeerrRating> {
    val ratings = uiState.ratings ?: uiState.details?.ratingsCombined
    return buildList {
        ratings?.imdb?.criticsScore?.let {
            add(
                SeerrRating(
                    sourceName = "IMDb",
                    iconRes = R.drawable.ic_imdb_logo,
                    score = String.format(Locale.US, "%.1f", it),
                    subtext = "/ 10",
                ),
            )
        }
        ratings?.rt?.criticsScore?.let {
            add(
                SeerrRating(
                    sourceName = stringResource(R.string.rating_tomatometer),
                    iconRes =
                        if (it > 60) R.drawable.ic_rotten_tomato_fresh
                        else R.drawable.ic_rotten_tomato_rotten,
                    score = "$it%",
                    subtext =
                        stringResource(
                            if (it > 60) R.string.rating_fresh else R.string.rating_rotten,
                        ),
                ),
            )
        }
        ratings?.rt?.audienceScore?.let {
            add(
                SeerrRating(
                    sourceName = stringResource(R.string.rating_popcornmeter),
                    iconRes =
                        if (it >= 60) R.drawable.ic_rt_fresh_popcorn
                        else R.drawable.ic_rt_stale_popcorn,
                    score = "$it%",
                    subtext =
                        stringResource(
                            if (it >= 60) R.string.rating_hot else R.string.rating_stale,
                        ),
                ),
            )
        }
        uiState.details
            ?.voteAverage
            ?.takeIf { it > 0 }
            ?.let {
                add(
                    SeerrRating(
                        sourceName = "TMDB",
                        iconRes = R.drawable.ic_tmdb,
                        score = "${(it * 10).toInt()}%",
                        subtext = "Score",
                    ),
                )
            }
    }
}

@Composable
private fun SeerrRatingsSection(ratings: List<SeerrRating>) {
    if (ratings.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap)) {
        Text(
            text = stringResource(R.string.seerr_ratings),
            style = afinitySectionTitleStyle(),
            color = MaterialTheme.colorScheme.onBackground,
        )

        CardRow(modifier = Modifier.fillMaxWidth()) {
            items(ratings) { rating -> SeerrScorecard(rating) }
        }
    }
}

@Composable
private fun SeerrScorecard(rating: SeerrRating) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)),
        modifier =
            Modifier.width(CardDimensions.ratingTileWidth).height(CardDimensions.ratingTileHeight),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    painter = painterResource(id = rating.iconRes),
                    contentDescription = rating.sourceName,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = rating.sourceName,
                    style =
                        MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = rating.score,
                    style =
                        MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = rating.subtext,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SeerrLoadingPreview(title: String?, imageUrl: String?) {
    val isLandscape = isLandscapeWindow()
    val listState = rememberLazyListState()
    val backdrop = backdropChainOf(imageUrl)
    val header: @Composable ColumnScope.() -> Unit = {
        title?.let { SeerrTitleHeader(title = it, logoUrl = null, isLandscape = isLandscape) }

        Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
            contentAlignment = if (isLandscape) Alignment.CenterStart else Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }

    if (isLandscape) {
        LandscapeDetailLayout(
            backdropStyle = BackdropStyle.Cinematic,
            backdrop = backdrop,
            listState = listState,
            arrangement = LandscapeDetailArrangement.Single,
            items = {
                item { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { header() } }
            },
        )
    } else {
        PortraitDetailLayout(
            hero = PortraitHero.Image(kind = ImageHeroKind.Backdrop, backdrop = backdrop),
            listState = listState,
            header = header,
            items = {},
        )
    }
}

@Composable
private fun SeerrDetailsCard(
    details: com.makd.afinity.data.models.jellyseerr.MediaDetails,
    mediaType: MediaType,
) {
    val context = LocalContext.current
    val rows = remember(details, mediaType) { buildSeerrDetailRows(context, details, mediaType) }
    if (rows.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.seerr_details_title),
            style = afinitySectionTitleStyle(),
            color = MaterialTheme.colorScheme.onBackground,
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)),
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
        ) {
            Column {
                rows.forEachIndexed { index, row ->
                    SeerrDetailLedgerRow(row)
                    if (index < rows.lastIndex) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeerrDetailLedgerRow(row: SeerrDetailRowData) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = row.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.weight(1f).padding(start = 16.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                row.isStatus -> {
                    val active = row.value.lowercase() !in listOf("ended", "canceled", "cancelled")
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color =
                            if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                    ) {
                        Text(
                            text = row.value,
                            style =
                                MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                            color =
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                row.flagLanguageCode != null -> {
                    getAutoFlagUrl(row.flagLanguageCode)?.let { url ->
                        CircleFlagIcon(url = url)
                        Box(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = row.value,
                        style =
                            MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                    )
                }
                else -> {
                    Text(
                        text = row.value,
                        style =
                            MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
    }
}
