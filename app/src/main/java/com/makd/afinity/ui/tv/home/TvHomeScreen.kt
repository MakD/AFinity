@file:UnstableApi

package com.makd.afinity.ui.tv.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.HomeRow
import com.makd.afinity.navigation.LocalPlayerOffset
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AppBarProfile
import com.makd.afinity.ui.components.afinityTopAppBarHeight
import com.makd.afinity.ui.home.HomeActions
import com.makd.afinity.ui.home.HomeContentState
import com.makd.afinity.ui.home.HomeEpisodeOverlay
import com.makd.afinity.ui.home.HomeScreenEffects
import com.makd.afinity.ui.home.HomeViewModel
import com.makd.afinity.ui.home.homeRows
import com.makd.afinity.ui.home.rememberHomeRowsState
import com.makd.afinity.ui.main.MainUiState
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.rewind.year.YourYearEntryViewModel
import com.makd.afinity.ui.utils.bringIntoViewFromTopOnTv
import com.makd.afinity.ui.utils.forgetRowOnTvFocus
import com.makd.afinity.ui.utils.rememberTopBarOpacity
import kotlinx.coroutines.launch

private const val SMOOTH_SCROLL_ITEMS = 3

@Composable
fun TvHomeScreen(
    mainUiState: MainUiState,
    actions: HomeActions,
    snackbarHostState: SnackbarHostState,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
    playerViewModel: MusicPlayerViewModel = hiltViewModel(),
    yearEntryViewModel: YourYearEntryViewModel = hiltViewModel(),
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
    val isScrolledDown by remember {
        computedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    val topBarOpacity by rememberTopBarOpacity(listState)
    val rows = rememberHomeRowsState(uiState)

    val heroEnabled = !uiState.isOffline && HomeRow.HERO_CAROUSEL !in uiState.hiddenRows
    val showHero = heroEnabled && uiState.heroCarouselItems.isNotEmpty()
    val heroPending = heroEnabled && !uiState.heroLoaded
    val playFocusRequester = remember { FocusRequester() }
    val contentFocusRequester = remember { FocusRequester() }

    HomeScreenEffects(viewModel)

    BackHandler(enabled = isScrolledDown) {
        scope.launch {
            if (listState.firstVisibleItemIndex > SMOOTH_SCROLL_ITEMS) {
                listState.scrollToItem(SMOOTH_SCROLL_ITEMS)
            }
            listState.animateScrollToItem(0)
            if (!playFocusRequester.requestFocus()) contentFocusRequester.requestFocus()
        }
    }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = {},
                onSearchClick = actions.onSearchClick,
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
            )
        },
        modifier = modifier,
        mode = AfinityScreenMode.Immersive,
        scrollOpacity = { topBarOpacity },
        hideTopBarOnTv = { isScrolledDown },
        preferredFocus = {
            if ((showHero || heroPending) && !isScrolledDown) playFocusRequester else null
        },
        contentFocusRequester = contentFocusRequester,
    ) {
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
                            slideSeconds = uiState.heroSettings.slideSeconds,
                            indicator = uiState.heroSettings.indicator,
                            playFocusRequester = playFocusRequester,
                            modifier = Modifier.forgetRowOnTvFocus().bringIntoViewFromTopOnTv(),
                        )
                    } else if (heroPending) {
                        Spacer(modifier = Modifier.fillMaxWidth().height(tvHeroLayoutHeight()))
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
                    baseModifier = Modifier.fillMaxWidth(),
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
