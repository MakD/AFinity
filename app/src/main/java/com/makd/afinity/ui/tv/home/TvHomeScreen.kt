@file:UnstableApi

package com.makd.afinity.ui.tv.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.HomeRow
import com.makd.afinity.navigation.LocalPlayerOffset
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AppBarProfile
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.LoadingArea
import com.makd.afinity.ui.components.LocalHeroPictureShown
import com.makd.afinity.ui.components.LocalTvTopTabs
import com.makd.afinity.ui.components.afinityTopAppBarHeight
import com.makd.afinity.ui.components.loadingFade
import com.makd.afinity.ui.home.HomeActions
import com.makd.afinity.ui.home.HomeContentState
import com.makd.afinity.ui.home.HomeEpisodeOverlay
import com.makd.afinity.ui.home.HomeScreenEffects
import com.makd.afinity.ui.home.HomeViewModel
import com.makd.afinity.ui.home.homeRows
import com.makd.afinity.ui.home.rememberHomeReadiness
import com.makd.afinity.ui.home.rememberHomeRowsState
import com.makd.afinity.ui.main.MainUiState
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.rewind.year.YourYearEntryViewModel
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.tv.apps.LocalIsTvHomeScreen
import com.makd.afinity.ui.tv.apps.TvAppsRow
import com.makd.afinity.ui.tv.homebutton.TvHomeButtonViewModel
import com.makd.afinity.ui.utils.bringIntoViewFromTopOnTv
import com.makd.afinity.ui.utils.forgetRowOnTvFocus
import com.makd.afinity.ui.utils.rememberTopBarOpacity
import com.makd.afinity.ui.utils.requestFocusWhenReady
import kotlinx.coroutines.launch

private const val SMOOTH_SCROLL_ITEMS = 3

@Composable
fun TvHomeScreen(
    mainUiState: MainUiState,
    actions: HomeActions,
    onAllAppsClick: () -> Unit,
    snackbarHostState: SnackbarHostState,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
    playerViewModel: MusicPlayerViewModel = hiltViewModel(),
    yearEntryViewModel: YourYearEntryViewModel = hiltViewModel(),
    homeButtonViewModel: TvHomeButtonViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val yearBanner by yearEntryViewModel.banner.collectAsStateWithLifecycle()
    val isFetchingRandom by viewModel.isFetchingRandomItem.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val playerOffset = LocalPlayerOffset.current
    val randomNoneMessage = stringResource(R.string.random_item_none)

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val isListScrolled by remember {
        computedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    val isScrolledDown = isListScrolled && !uiState.isOffline
    val topBarOpacity by rememberTopBarOpacity(listState)
    val rows = rememberHomeRowsState(uiState)

    val heroEnabled = !uiState.isOffline && HomeRow.HERO_CAROUSEL !in uiState.hiddenRows
    val showHero = heroEnabled && uiState.heroCarouselItems.isNotEmpty()
    val heroPending = heroEnabled && !uiState.heroLoaded
    val playFocusRequester = remember { FocusRequester() }
    val contentFocusRequester = remember { FocusRequester() }
    val tabs = LocalTvTopTabs.current
    var topBarHasFocus by remember { mutableStateOf(tabs?.isFocusPending == true) }
    var isGoingToTop by remember { mutableStateOf(false) }
    val appsRow: (@Composable () -> Unit)? =
        if (LocalIsTvHomeScreen.current) {
            { TvAppsRow(onAllAppsClick = onAllAppsClick) }
        } else {
            null
        }

    HomeScreenEffects(viewModel)
    val onHeroShown = rememberHomeReadiness(uiState)

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.checkHomeLayoutWhileShown()
        }
    }

    val goToTop: () -> Unit = {
        if (!isGoingToTop) {
            isGoingToTop = true
            scope.launch {
                try {
                    val tabFocused = tabs != null && tabs.selectedFocus.requestFocusWhenReady()
                    if (listState.firstVisibleItemIndex > SMOOTH_SCROLL_ITEMS) {
                        listState.scrollToItem(SMOOTH_SCROLL_ITEMS)
                    }
                    listState.animateScrollToItem(0)
                    if (!tabFocused && !playFocusRequester.requestFocus()) {
                        contentFocusRequester.requestFocus()
                    }
                } finally {
                    isGoingToTop = false
                }
            }
        }
    }

    BackHandler(
        enabled = isScrolledDown || (tabs != null && !topBarHasFocus),
        onBack = goToTop,
    )

    val currentGoToTop by rememberUpdatedState(goToTop)
    LaunchedEffect(lifecycleOwner, homeButtonViewModel) {
        homeButtonViewModel.pressesInAfinity.collect {
            val isShown = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            if (isShown) currentGoToTop()
        }
    }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = {},
                onSearchClick = actions.onSearchClick,
                onCalendarClick = actions.onCalendarClick,
                onRandomClick = {
                    scope.launch {
                        val item = viewModel.getRandomUnwatchedItem()
                        if (item != null) {
                            actions.onItemClick(item)
                        } else {
                            snackbarHostState.showSnackbar(randomNoneMessage)
                        }
                    }
                },
                profile =
                    AppBarProfile(
                        onClick = actions.onProfileClick,
                        name = mainUiState.userName,
                        imageUrl = mainUiState.userProfileImageUrl,
                    ),
                backgroundOpacity = backgroundOpacity,
                isFetchingRandom = isFetchingRandom,
                isTopLevel = true,
                modifier =
                    Modifier.onFocusChanged {
                        val isWaiting = !it.hasFocus && tabs?.isFocusPending == true
                        if (!isWaiting) topBarHasFocus = it.hasFocus
                    },
            )
        },
        modifier = modifier,
        mode = AfinityScreenMode.Immersive,
        scrollOpacity = { topBarOpacity },
        hideTopBarOnTv = { isScrolledDown && !isGoingToTop },
        intendsTopBarFocusOnTv = { isGoingToTop },
        preferredFocus = {
            if ((showHero || heroPending) && !isScrolledDown) playFocusRequester else null
        },
        contentFocusRequester = contentFocusRequester,
    ) {
        if (uiState.isOffline) {
            MessageWithApps(appsRow = appsRow) {
                TvServerUnreachable(
                    reason = uiState.offlineReason,
                    onManageServersClick = actions.onServerManagementClick,
                )
            }
            return@AfinityScreen
        }
        uiState.error?.let { error ->
            MessageWithApps(appsRow = appsRow) {
                FullScreenError(
                    message = error,
                    actionText = stringResource(R.string.action_retry),
                    onActionClick = { viewModel.retryInitialLoad() },
                )
            }
            return@AfinityScreen
        }

        HomeContentState(
            uiState = uiState,
            onRetry = { viewModel.retryInitialLoad() },
            onServerManagementClick = actions.onServerManagementClick,
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        top = if (heroEnabled) 0.dp else afinityTopAppBarHeight(),
                        bottom = playerOffset + 16.dp,
                    ),
            ) {
                item(key = "hero_carousel") {
                    if (showHero) {
                        CompositionLocalProvider(LocalHeroPictureShown provides onHeroShown) {
                            TvHeroCarousel(
                                items = uiState.heroCarouselItems,
                                onPlayClick = actions.onPlayClick,
                                onPlayTrailerClick = { item ->
                                    viewModel.onPlayTrailerClick(context, item) { messageRes ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                resources.getString(messageRes),
                                            )
                                        }
                                    }
                                },
                                onMoreInformationClick = actions.onItemClick,
                                isScrolling = { listState.isScrollInProgress },
                                isCalm = { topBarHasFocus },
                                slideSeconds = uiState.heroSettings.slideSeconds,
                                indicator = uiState.heroSettings.indicator,
                                playFocusRequester = playFocusRequester,
                                modifier = Modifier.forgetRowOnTvFocus().bringIntoViewFromTopOnTv(),
                            )
                        }
                    } else if (heroPending) {
                        Spacer(modifier = Modifier.fillMaxWidth().height(tvHeroLayoutHeight()))
                    }
                }

                if (appsRow != null) {
                    item(key = "tv_apps") {
                        Box(modifier = Modifier.padding(top = CardDimensions.RowSectionGap)) {
                            appsRow()
                        }
                    }
                }

                homeRows(
                    uiState = uiState,
                    rows = rows,
                    actions = actions,
                    viewModel = viewModel,
                    playerViewModel = playerViewModel,
                    yearBanner = yearBanner,
                    yearEntryViewModel = yearEntryViewModel,
                    widthSizeClass = widthSizeClass,
                    context = context,
                    baseModifier = Modifier.fillMaxWidth().loadingFade(LoadingArea.ROW),
                )
            }
        }

        HomeEpisodeOverlay(
            viewModel = viewModel,
            actions = actions,
            isOffline = uiState.isOffline,
            allowDownloads = false,
        )
    }
}

@Composable
private fun MessageWithApps(
    appsRow: (@Composable () -> Unit)?,
    message: @Composable () -> Unit,
) {
    if (appsRow == null) {
        message()
        return
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(top = afinityTopAppBarHeight(), bottom = 24.dp),
    ) {
        Box(modifier = Modifier.weight(1f)) { message() }
        appsRow()
    }
}
