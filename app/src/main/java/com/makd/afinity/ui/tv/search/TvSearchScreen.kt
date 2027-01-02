@file:androidx.annotation.OptIn(UnstableApi::class)

package com.makd.afinity.ui.tv.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.EpisodeOverlayHandler
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.loadingFade
import com.makd.afinity.ui.components.rememberSyncedTextFieldState
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.search.RecentSearches
import com.makd.afinity.ui.search.SearchActions
import com.makd.afinity.ui.search.SearchFilterRow
import com.makd.afinity.ui.search.SearchHomeContent
import com.makd.afinity.ui.search.SearchUiState
import com.makd.afinity.ui.search.SearchViewModel
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.forgetRowOnTvFocus
import com.makd.afinity.ui.utils.rememberHideKeyboard
import com.makd.afinity.ui.utils.rememberTvTextEditing
import com.makd.afinity.ui.utils.requestFocusWhenReady
import com.makd.afinity.ui.utils.tvFocusRing
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val MIN_QUERY_LENGTH = 2

@Composable
fun TvSearchScreen(
    actions: SearchActions,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
    musicPlayerViewModel: MusicPlayerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isJellyseerrAuthenticated by
        viewModel.isJellyseerrAuthenticated.collectAsStateWithLifecycle()
    val isAudiobookshelfAuthenticated by
        viewModel.isAudiobookshelfAuthenticated.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val fieldFocus = remember { FocusRequester() }
    val resultsFocus = remember { FocusRequester() }
    val hideKeyboard = rememberHideKeyboard()
    var isFieldFocused by remember { mutableStateOf(false) }
    var areResultsFocused by remember { mutableStateOf(false) }
    var isJumpPending by remember { mutableStateOf(false) }
    var searchRun by rememberSaveable { mutableIntStateOf(0) }

    LifecycleResumeEffect(viewModel) {
        viewModel.onScreenResumed()
        onPauseOrDispose {}
    }

    LaunchedEffect(isJumpPending) {
        if (!isJumpPending) return@LaunchedEffect
        val settled = viewModel.uiState.first { it.isReadyForJump() }
        if (isFieldFocused && !settled.tvSearchResults().isEmpty) {
            resultsFocus.requestFocusWhenReady()
        }
        isJumpPending = false
    }

    BackHandler(enabled = areResultsFocused) {
        scope.launch {
            if (listState.layoutInfo.totalItemsCount > 0) listState.scrollToItem(0)
            fieldFocus.requestFocusWhenReady()
        }
    }

    val voiceSearch =
        rememberTvVoiceSearch(
            onHearing = viewModel::updateSearchQuery,
            onHeard = { heard ->
                viewModel.updateSearchQuery(heard)
                if (heard.length >= MIN_QUERY_LENGTH) {
                    scope.launch {
                        fieldFocus.requestFocusWhenReady()
                        viewModel.submitSearch()
                        searchRun++
                        isJumpPending = true
                    }
                }
            },
        )

    val recentQueries by viewModel.recentSearches.collectAsStateWithLifecycle()
    val recentSearches =
        RecentSearches(
            queries = recentQueries,
            onOpen = { query ->
                scope.launch {
                    fieldFocus.requestFocusWhenReady()
                    viewModel.openRecentSearch(query)
                    searchRun++
                    isJumpPending = true
                }
            },
            onRemove = viewModel::removeRecentSearch,
            onClear = {
                scope.launch {
                    fieldFocus.requestFocusWhenReady()
                    viewModel.clearRecentSearches()
                }
            },
        )
    val resultActions =
        remember(actions, viewModel) { actions.rememberingSearch(viewModel::rememberSearch) }

    AfinityScreen(
        topBar = {},
        modifier = modifier,
        mode = AfinityScreenMode.Immersive,
        preferredFocus = { fieldFocus },
    ) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            TvSearchField(
                query = uiState.searchQuery,
                onQueryChange = viewModel::updateSearchQuery,
                onSearch = {
                    hideKeyboard()
                    if (viewModel.uiState.value.hasSearchableQuery()) {
                        viewModel.submitSearch()
                        searchRun++
                        isJumpPending = true
                    }
                },
                voiceSearch = voiceSearch,
                isSearching = uiState.isAnySearchRunning,
                fieldFocus = fieldFocus,
                onFieldFocusChange = { isFieldFocused = it },
            )

            if (
                uiState.libraries.isNotEmpty() ||
                    isJellyseerrAuthenticated ||
                    isAudiobookshelfAuthenticated
            ) {
                SearchFilterRow(
                    libraries = uiState.libraries,
                    selectedLibrary = uiState.selectedLibrary,
                    selectedFilter = uiState.selectedFilter,
                    audiobookshelfLibraries = uiState.audiobookshelfLibraries,
                    selectedAudiobookshelfLibraryId = uiState.selectedAudiobookshelfLibraryId,
                    isJellyseerrAuthenticated = isJellyseerrAuthenticated,
                    isAudiobookshelfAuthenticated = isAudiobookshelfAuthenticated,
                    onLibrarySelected = viewModel::selectLibrary,
                    onAudiobookshelfLibrarySelected = viewModel::selectAudiobookshelfLibrary,
                    onFilterSelected = viewModel::selectFilter,
                )
            }

            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .loadingFade()
                        .onFocusChanged { areResultsFocused = it.hasFocus }
                        .focusRequester(resultsFocus)
                        .focusGroup(),
            ) {
                val results = remember(uiState) { uiState.tvSearchResults() }
                when {
                    !uiState.hasSearchableQuery() ->
                        TvSearchHome(
                            uiState = uiState,
                            recentSearches = recentSearches,
                            actions = actions,
                        )

                    !results.isEmpty ->
                        TvSearchRows(
                            results = results,
                            listState = listState,
                            searchRun = searchRun,
                            otherTitle = uiState.selectedLibrary?.name.orEmpty(),
                            imageBase = uiState.audiobookshelfImageBase,
                            actions = resultActions,
                            onEpisodeClick = viewModel::selectEpisode,
                            onTrackPlay = viewModel::rememberSearch,
                            onTrackFavorite = viewModel::toggleTrackFavorite,
                            playerViewModel = musicPlayerViewModel,
                        )

                    uiState.isAnySearchRunning -> FullScreenLoading()

                    uiState.searchError != null ->
                        FullScreenError(
                            message = uiState.searchError,
                            actionText = stringResource(R.string.action_retry),
                            onActionClick = viewModel::performSearch,
                        )

                    else ->
                        FullScreenEmpty(
                            message =
                                stringResource(
                                    R.string.search_no_results_body_fmt,
                                    uiState.searchQuery,
                                ),
                            title = stringResource(R.string.search_no_results),
                            icon = painterResource(id = R.drawable.ic_search),
                        )
                }
            }
        }

        TvSearchEpisodeOverlay(viewModel = viewModel, actions = actions)
    }
}

private fun SearchUiState.hasSearchableQuery(): Boolean =
    searchQuery.trim().length >= MIN_QUERY_LENGTH

private fun SearchUiState.isReadyForJump(): Boolean =
    !isAnySearchRunning || (!isSearching && searchResults.isNotEmpty())

@Composable
private fun TvSearchHome(
    uiState: SearchUiState,
    recentSearches: RecentSearches,
    actions: SearchActions,
) {
    val isAudiobookshelf = uiState.isAudiobookshelfSearchMode
    SearchHomeContent(
        recentSearches = recentSearches,
        genres =
            when {
                uiState.isJellyseerrSearchMode -> emptyList()
                isAudiobookshelf -> uiState.audiobookshelfGenres
                else -> uiState.genres
            },
        onGenreClick =
            if (isAudiobookshelf) actions.onAudiobookshelfGenreClick else actions.onGenreClick,
        isAudiobookshelf = isAudiobookshelf,
    )
}

@Composable
private fun TvSearchEpisodeOverlay(viewModel: SearchViewModel, actions: SearchActions) {
    val selectedEpisode by viewModel.selectedEpisode.collectAsStateWithLifecycle()
    val watchlistStatus by viewModel.selectedEpisodeWatchlistStatus.collectAsStateWithLifecycle()

    EpisodeOverlayHandler(
        selectedEpisode = selectedEpisode,
        watchlistStatus = watchlistStatus,
        downloadInfo = null,
        isDownloadAllowedByServer = false,
        onClearSelection = viewModel::clearSelectedEpisode,
        onToggleFavorite = viewModel::toggleEpisodeFavorite,
        onToggleWatchlist = viewModel::toggleEpisodeWatchlist,
        onToggleWatched = viewModel::toggleEpisodeWatched,
        onNavigateToSeries = actions.onSeriesClick,
        onNavigateToPerson = actions.onPersonClick,
    )
}

@Composable
private fun TvSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    voiceSearch: TvVoiceSearchState?,
    isSearching: Boolean,
    fieldFocus: FocusRequester,
    onFieldFocusChange: (Boolean) -> Unit,
) {
    val queryState = rememberSyncedTextFieldState(query, onQueryChange)
    val tvEditing = rememberTvTextEditing()
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(24.dp)
    val colors = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.bodyLarge
    val hasText = queryState.text.isNotEmpty()

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = CardDimensions.RowGutter)
                .padding(vertical = 12.dp)
                .height(48.dp)
                .forgetRowOnTvFocus()
                .focusProperties {
                    onEnter = {
                        if (requestedFocusDirection == FocusDirection.Up) fieldFocus.requestFocus()
                    }
                }
                .focusGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (voiceSearch != null) TvVoiceSearchButton(state = voiceSearch)

        BasicTextField(
            state = queryState,
            modifier =
                Modifier.weight(1f)
                    .fillMaxHeight()
                    .focusRequester(fieldFocus)
                    .onFocusChanged { onFieldFocusChange(it.isFocused) }
                    .then(tvEditing.modifier),
            textStyle = textStyle.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions =
                tvEditing.keyboardOptions(KeyboardOptions(imeAction = ImeAction.Search)),
            onKeyboardAction = { onSearch() },
            interactionSource = interactionSource,
            decorator = { innerTextField ->
                Row(
                    modifier =
                        Modifier.fillMaxSize()
                            .tvFocusRing(interactionSource, shape)
                            .background(colors.surfaceVariant, shape)
                            .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_search),
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (!hasText) {
                            Text(
                                text =
                                    stringResource(
                                        if (voiceSearch?.isListening == true) {
                                            R.string.voice_search_listening
                                        } else {
                                            R.string.search_placeholder
                                        },
                                    ),
                                style = textStyle,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                    if (isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                }
            },
        )

        if (hasText) {
            IconButton(
                onClick = {
                    queryState.clearText()
                    fieldFocus.requestFocus()
                },
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_clear),
                    contentDescription = stringResource(R.string.cd_clear),
                    tint = colors.onSurfaceVariant,
                )
            }
        }
    }
}
