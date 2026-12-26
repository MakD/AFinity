package com.makd.afinity.ui.audiobookshelf.libraries

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AppBarProfile
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.ServiceUnreachableBanner
import com.makd.afinity.ui.components.loadingFade
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberAfinitySheetState
import com.makd.afinity.ui.main.MainUiState
import com.makd.afinity.ui.settings.AudiobookshelfBottomSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudiobookshelfLibrariesScreen(
    onNavigateToItem: (String) -> Unit,
    onNavigateToPlayer: (itemId: String, episodeId: String) -> Unit,
    onNavigateToSeries: (seriesId: String, libraryId: String, seriesName: String) -> Unit,
    onNavigateToSeriesList: () -> Unit,
    onNavigateToLibrary: (libraryId: String, libraryName: String) -> Unit,
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    mainUiState: MainUiState,
    widthSizeClass: WindowWidthSizeClass,
    viewModel: AudiobookshelfLibrariesViewModel = hiltViewModel(),
    onMenuClick: (() -> Unit)? = null,
    onShowSnackbar: (message: String, actionLabel: String?, onAction: () -> Unit) -> Unit =
        { _, _, _ ->
        },
    onNavigateToRewind: (year: Int) -> Unit = {},
) {
    val removedMessage = stringResource(R.string.abs_removed_from_continue_listening)
    val seriesHiddenMessage = stringResource(R.string.abs_series_hidden_from_continue)
    val updateFailedMessage = stringResource(R.string.abs_continue_listening_update_failed)
    val undoLabel = stringResource(R.string.action_undo)
    val currentOnShowSnackbar by rememberUpdatedState(onShowSnackbar)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AbsHomeEvent.RemovedFromContinueListening ->
                    currentOnShowSnackbar(removedMessage, undoLabel, event.undo)
                is AbsHomeEvent.SeriesHidden ->
                    currentOnShowSnackbar(seriesHiddenMessage, undoLabel, event.undo)
                AbsHomeEvent.UpdateFailed -> currentOnShowSnackbar(updateFailedMessage, null) {}
            }
        }
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val libraries by viewModel.libraries.collectAsStateWithLifecycle()
    val isAuthenticated by viewModel.isAuthenticated.collectAsStateWithLifecycle()
    val isReachable by viewModel.isReachable.collectAsStateWithLifecycle()
    val personalizedSections by viewModel.personalizedSections.collectAsStateWithLifecycle()
    val config by viewModel.currentConfig.collectAsStateWithLifecycle()
    val rewindBanner by viewModel.rewindBanner.collectAsStateWithLifecycle()
    val playerClearance = playerClearance()

    if (!isAuthenticated) {
        var showLoginSheet by remember { mutableStateOf(true) }
        val loginSheetState = rememberAfinitySheetState()

        if (showLoginSheet) {
            AudiobookshelfBottomSheet(
                onDismiss = { showLoginSheet = false },
                sheetState = loginSheetState,
            )
        }

        AfinityScreen(
            topBar = { backgroundOpacity ->
                AfinityTopAppBar(
                    title = { AfinityTopAppBarTitle(stringResource(R.string.nav_audiobooks)) },
                    backgroundOpacity = backgroundOpacity,
                    onMenuClick = onMenuClick,
                    onSearchClick = onSearchClick,
                    profile =
                        AppBarProfile(
                            onClick = onProfileClick,
                            name = mainUiState.userName,
                            imageUrl = mainUiState.userProfileImageUrl,
                        ),
                    isTopLevel = true,
                )
            },
        ) { paddingValues ->
            Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.abs_connect_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.size(12.dp))
                    Button(onClick = { showLoginSheet = true }) {
                        Text(stringResource(R.string.abs_connect_button))
                    }
                }
            }
        }
        return
    }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = { AfinityTopAppBarTitle(stringResource(R.string.nav_audiobooks)) },
                backgroundOpacity = backgroundOpacity,
                onMenuClick = onMenuClick,
                onSearchClick = onSearchClick,
                profile =
                    AppBarProfile(
                        onClick = onProfileClick,
                        name = mainUiState.userName,
                        imageUrl = mainUiState.userProfileImageUrl,
                    ),
                isTopLevel = true,
            )
        },
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (!isReachable) {
                    ServiceUnreachableBanner(
                        serviceName = stringResource(R.string.service_name_audiobookshelf),
                        onRetry = viewModel::retryConnection,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                Box(modifier = Modifier.weight(1f).loadingFade()) {
                    if (libraries.isEmpty() && uiState.isRefreshing) {
                        FullScreenLoading()
                    } else if (libraries.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.abs_no_libraries_found),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    } else {
                        AudiobookshelfHomeTab(
                            sections = personalizedSections,
                            libraries = libraries,
                            imageBase = config?.imageBase,
                            onItemClick = { item ->
                                val episodeId = item.recentEpisode?.id
                                if (episodeId != null) {
                                    onNavigateToPlayer(item.id, episodeId)
                                } else {
                                    onNavigateToItem(item.id)
                                }
                            },
                            onSeriesClick = { series ->
                                val libraryId =
                                    series.libraryId ?: series.books.firstOrNull()?.libraryId
                                if (libraryId != null) {
                                    onNavigateToSeries(series.id, libraryId, series.name)
                                }
                            },
                            onBrowseSeries = onNavigateToSeriesList,
                            onBrowseLibrary = { library ->
                                onNavigateToLibrary(library.id, library.name)
                            },
                            isLoading = uiState.isRefreshing && personalizedSections.isEmpty(),
                            widthSizeClass = widthSizeClass,
                            onSectionVisible = viewModel::onGenreRowVisible,
                            onRemoveFromContinueListening = viewModel::removeFromContinueListening,
                            onHideSeries = viewModel::hideSeriesFromContinueSeries,
                            rewindBanner = rewindBanner,
                            onOpenRewind = onNavigateToRewind,
                            onDismissRewind = viewModel::dismissRewindBanner,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState.error != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Card(
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 16.dp,
                                bottom = 16.dp + playerClearance,
                            ),
                    colors =
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                ) {
                    Text(
                        text = uiState.error ?: "",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
    }
}
