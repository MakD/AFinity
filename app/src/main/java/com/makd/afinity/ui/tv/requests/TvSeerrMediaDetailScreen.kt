package com.makd.afinity.ui.tv.requests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.makd.afinity.R
import com.makd.afinity.data.models.jellyseerr.MediaDetails
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.BackdropStyle
import com.makd.afinity.ui.components.LandscapeDetailArrangement
import com.makd.afinity.ui.components.LandscapeDetailLayout
import com.makd.afinity.ui.components.WatchlistToggleButton
import com.makd.afinity.ui.components.backdropChainOf
import com.makd.afinity.ui.item.components.shared.OverviewSection
import com.makd.afinity.ui.item.components.shared.RatingChip
import com.makd.afinity.ui.requests.FilterParams
import com.makd.afinity.ui.requests.SeerrDetailRowData
import com.makd.afinity.ui.requests.SeerrDetailSections
import com.makd.afinity.ui.requests.SeerrDownloadUi
import com.makd.afinity.ui.requests.SeerrMainAction
import com.makd.afinity.ui.requests.SeerrMediaDetailHost
import com.makd.afinity.ui.requests.SeerrMediaDetailUiState
import com.makd.afinity.ui.requests.SeerrMediaDetailViewModel
import com.makd.afinity.ui.requests.SeerrMetadataRow
import com.makd.afinity.ui.requests.SeerrRequestDialogViewModel
import com.makd.afinity.ui.requests.SeerrTitleActions
import com.makd.afinity.ui.requests.SeerrTitleHeader
import com.makd.afinity.ui.requests.buildSeerrDetailRows
import com.makd.afinity.ui.requests.seerrDownloadHeadline
import com.makd.afinity.ui.requests.seerrRatings
import com.makd.afinity.ui.requests.seerrTitleActions
import com.makd.afinity.ui.tv.components.TvButton
import com.makd.afinity.ui.tv.components.TvButtonStyle
import com.makd.afinity.ui.utils.bringIntoViewFromTopOnTv
import com.makd.afinity.ui.utils.forgetRowOnTvFocus
import com.makd.afinity.ui.utils.rememberTopBarOpacity

private const val OVERVIEW_LINES = 5
private const val FACTS_PER_ROW = 2
private val LogoHeight = 100.dp

@Composable
fun TvSeerrMediaDetailScreen(
    onItemClick: (jellyfinItemId: String, itemType: String?) -> Unit,
    onNavigateToFilteredMedia: (FilterParams) -> Unit,
    onNavigateToSeerrMedia: (item: SearchResultItem) -> Unit,
    onBackClick: () -> Unit,
    onHomeClick: (() -> Unit)?,
    widthSizeClass: WindowWidthSizeClass,
    viewModel: SeerrMediaDetailViewModel,
    modifier: Modifier = Modifier,
    requestDialogViewModel: SeerrRequestDialogViewModel = hiltViewModel(),
) {
    val listState = rememberLazyListState()
    val topBarOpacity by rememberTopBarOpacity(listState)
    val mainButtonFocus = remember { FocusRequester() }

    SeerrMediaDetailHost(
        viewModel = viewModel,
        requestDialogViewModel = requestDialogViewModel,
        requestDialog = { TvRequestDialog(viewModel = requestDialogViewModel) },
        modifier = modifier,
        onRetry = viewModel::load,
    ) { uiState, downloadUi ->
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
                if (listState.firstVisibleItemIndex == 0) mainButtonFocus else null
            },
        ) {
            TvSeerrTitle(
                uiState = uiState,
                viewModel = viewModel,
                requestDialogViewModel = requestDialogViewModel,
                downloadUi = downloadUi,
                listState = listState,
                mainButtonFocus = mainButtonFocus,
                onItemClick = onItemClick,
                onNavigateToFilteredMedia = onNavigateToFilteredMedia,
                onNavigateToSeerrMedia = onNavigateToSeerrMedia,
                widthSizeClass = widthSizeClass,
            )
        }
    }
}

@Composable
private fun TvSeerrTitle(
    uiState: SeerrMediaDetailUiState,
    viewModel: SeerrMediaDetailViewModel,
    requestDialogViewModel: SeerrRequestDialogViewModel,
    downloadUi: SeerrDownloadUi,
    listState: LazyListState,
    mainButtonFocus: FocusRequester,
    onItemClick: (String, String?) -> Unit,
    onNavigateToFilteredMedia: (FilterParams) -> Unit,
    onNavigateToSeerrMedia: (SearchResultItem) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
) {
    val details = uiState.details ?: return
    val mediaType = viewModel.mediaType

    LandscapeDetailLayout(
        backdropStyle = BackdropStyle.Cinematic,
        backdrop = backdropChainOf(details.getBackdropUrl() ?: details.getPosterUrl()),
        listState = listState,
        arrangement = LandscapeDetailArrangement.Single,
        items = {
            item(key = "header") {
                Column(
                    modifier = Modifier.forgetRowOnTvFocus().bringIntoViewFromTopOnTv(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SeerrTitleHeader(
                        title = details.title ?: details.name ?: "",
                        logoUrl = uiState.logoUrl,
                        isLandscape = true,
                        logoHeight = LogoHeight,
                    )
                    SeerrMetadataRow(details = details, mediaType = mediaType, centered = false)
                    TvSeerrRatings(uiState = uiState)
                    TvSeerrButtons(
                        actions =
                            seerrTitleActions(
                                details = details,
                                mediaType = mediaType,
                                tmdbId = viewModel.tmdbId,
                                requestDialogViewModel = requestDialogViewModel,
                                downloadUi = downloadUi,
                            ),
                        isRefreshing = uiState.isRefreshing,
                        isOnWatchlist = uiState.isOnWatchlist,
                        onToggleWatchlist = viewModel::toggleWatchlist,
                        onOpenDownloads = { downloadUi.onOpenDownloads(null) },
                        onItemClick = onItemClick,
                        mainButtonFocus = mainButtonFocus,
                    )
                    TvSeerrAbout(details = details, mediaType = mediaType)
                }
            }
            item(key = "sections") {
                Column(
                    modifier = Modifier.padding(top = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SeerrDetailSections(
                        uiState = uiState,
                        onItemClick = onItemClick,
                        onNavigateToFilteredMedia = onNavigateToFilteredMedia,
                        onNavigateToSeerrMedia = onNavigateToSeerrMedia,
                        widthSizeClass = widthSizeClass,
                        downloadUi = downloadUi,
                        showRatings = false,
                    )
                }
            }
        },
    )
}

@Composable
private fun TvSeerrRatings(uiState: SeerrMediaDetailUiState) {
    val ratings = seerrRatings(uiState)
    if (ratings.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ratings.forEach { rating ->
            RatingChip(
                iconRes = rating.iconRes,
                contentDescription = rating.sourceName,
                value = rating.score,
                subtext = rating.subtext,
            )
        }
    }
}

@Composable
private fun TvSeerrButtons(
    actions: SeerrTitleActions,
    isRefreshing: Boolean,
    isOnWatchlist: Boolean,
    onToggleWatchlist: () -> Unit,
    onOpenDownloads: () -> Unit,
    onItemClick: (String, String?) -> Unit,
    mainButtonFocus: FocusRequester,
) {
    val mainDownload = actions.mainDownload
    val extraDownload = actions.extraDownload
    val jellyfinId4k = actions.jellyfinId4k
    val isMainActive =
        when (actions.main) {
            SeerrMainAction.OPEN_IN_LIBRARY -> true
            SeerrMainAction.BLOCKED -> false
            SeerrMainAction.WAITING -> mainDownload != null
            SeerrMainAction.REQUEST -> actions.canRequest
        }

    fun onMainClick() {
        if (!isMainActive) return
        when (actions.main) {
            SeerrMainAction.OPEN_IN_LIBRARY ->
                actions.jellyfinId?.let { onItemClick(it, actions.jellyfinType) }
            SeerrMainAction.REQUEST -> if (!isRefreshing) actions.openRequest(false)
            SeerrMainAction.WAITING -> onOpenDownloads()
            SeerrMainAction.BLOCKED -> Unit
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvButton(
            text =
                when {
                    actions.main == SeerrMainAction.OPEN_IN_LIBRARY ->
                        stringResource(R.string.seerr_detail_open_library)
                    actions.main == SeerrMainAction.REQUEST ->
                        stringResource(R.string.seerr_detail_request)
                    mainDownload != null -> seerrDownloadHeadline(mainDownload.summary)
                    else -> MediaStatus.getDisplayName(actions.status)
                },
            onClick = { onMainClick() },
            modifier = Modifier.focusRequester(mainButtonFocus),
            iconRes =
                when {
                    actions.main == SeerrMainAction.REQUEST -> R.drawable.ic_download_arrow
                    mainDownload != null -> R.drawable.ic_download
                    else -> null
                },
            style = if (isMainActive) TvButtonStyle.Primary else TvButtonStyle.Muted,
        )
        if (jellyfinId4k != null) {
            TvButton(
                text = stringResource(R.string.seerr_detail_open_library_4k),
                onClick = { onItemClick(jellyfinId4k, actions.jellyfinType) },
                iconRes = R.drawable.ic_4k,
            )
        }
        if (extraDownload != null) {
            TvButton(
                text =
                    stringResource(
                        R.string.seerr_download_4k_fmt,
                        seerrDownloadHeadline(extraDownload.summary),
                    ),
                onClick = onOpenDownloads,
                iconRes = R.drawable.ic_download,
            )
        }
        if (actions.canRequest4k) {
            TvButton(
                text = stringResource(R.string.request_4k_title),
                onClick = { if (!isRefreshing) actions.openRequest(true) },
                iconRes = R.drawable.ic_4k,
            )
        }
        if (actions.canUseWatchlist) {
            WatchlistToggleButton(isInWatchlist = isOnWatchlist, onClick = onToggleWatchlist)
        }
    }
}

@Composable
private fun TvSeerrAbout(details: MediaDetails, mediaType: MediaType) {
    val context = LocalContext.current
    val directorLabel = stringResource(R.string.admin_person_type_director)
    val facts =
        remember(details, mediaType, directorLabel) {
            listOfNotNull(
                details
                    .getDirector()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { SeerrDetailRowData(directorLabel, it) },
            ) + buildSeerrDetailRows(context, details, mediaType)
        }

    Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
        Column(
            modifier = Modifier.weight(0.55f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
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
            OverviewSection(
                overview = details.overview.orEmpty(),
                collapsedLines = OVERVIEW_LINES,
            )
        }
        Column(
            modifier = Modifier.weight(0.45f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            facts.chunked(FACTS_PER_ROW).forEach { rowFacts ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    rowFacts.forEach { fact ->
                        TvSeerrFact(fact = fact, modifier = Modifier.weight(1f))
                    }
                    repeat(FACTS_PER_ROW - rowFacts.size) {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TvSeerrFact(fact: SeerrDetailRowData, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = fact.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = fact.value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
