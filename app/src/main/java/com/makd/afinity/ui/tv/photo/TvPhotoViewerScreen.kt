package com.makd.afinity.ui.tv.photo

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPhoto
import com.makd.afinity.ui.components.AFinitySnackbar
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.components.windowHeightDp
import com.makd.afinity.ui.photo.PhotoInfo
import com.makd.afinity.ui.photo.PhotoViewerEvents
import com.makd.afinity.ui.photo.PhotoViewerViewModel
import com.makd.afinity.ui.photo.SLIDESHOW_INTERVAL_MS
import com.makd.afinity.ui.photo.screenUrl
import com.makd.afinity.ui.player.utils.KeepScreenOn
import com.makd.afinity.ui.tv.components.TvActionButton
import com.makd.afinity.ui.tv.components.TvActionButtonSize
import com.makd.afinity.ui.tv.components.TvActionRow
import com.makd.afinity.ui.tv.components.TvActionSpacing
import com.makd.afinity.ui.tv.components.TvFavoriteButton
import com.makd.afinity.ui.utils.requestFocusWhenReady
import com.makd.afinity.ui.utils.scrollTextOnTv
import com.makd.afinity.ui.utils.takeFocusOnTv
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val INFO_HEIGHT_FRACTION = 0.85f
private val InfoMaxWidth = 520.dp
private val EdgeInset = 24.dp
private val OkKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)
private val SlideshowKeys = setOf(Key.MediaPlay, Key.MediaPause, Key.MediaPlayPause)

@Composable
fun TvPhotoViewerScreen(viewModel: PhotoViewerViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    PhotoViewerEvents(viewModel, snackbarHostState)

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        when {
            uiState.isLoading -> FullScreenLoading()
            uiState.error || uiState.items.isEmpty() ->
                FullScreenError(
                    message = stringResource(R.string.photo_viewer_load_failed),
                    modifier = Modifier.takeFocusOnTv(enabled = true),
                    actionText = stringResource(R.string.action_retry),
                    onActionClick = viewModel::load,
                )
            else ->
                TvPhotoPager(
                    items = uiState.items,
                    startIndex = uiState.startIndex,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onPlayVideo = viewModel::playVideo,
                )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            snackbar = { AFinitySnackbar(it) },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp),
        )
    }
}

@Composable
private fun TvPhotoPager(
    items: List<AfinityItem>,
    startIndex: Int,
    onToggleFavorite: (AfinityItem) -> Unit,
    onPlayVideo: (AfinityItem) -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = startIndex) { items.size }
    val scope = rememberCoroutineScope()
    val photoFocus = remember { FocusRequester() }
    val buttonsFocus = remember { FocusRequester() }
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val screenPx = LocalWindowInfo.current.containerSize.width
    var showButtons by rememberSaveable { mutableStateOf(false) }
    var slideshow by rememberSaveable { mutableStateOf(false) }
    var infoFor by remember { mutableStateOf<AfinityPhoto?>(null) }
    val current = items.getOrNull(pagerState.currentPage)

    val toggleSlideshow: () -> Unit = {
        slideshow = !slideshow
        if (slideshow) showButtons = false
    }
    val playVideo: (AfinityItem) -> Unit = { video ->
        slideshow = false
        onPlayVideo(video)
    }
    val onPhotoKey: (Key) -> Boolean = { key ->
        when (key) {
            in OkKeys -> {
                if (current != null && current !is AfinityPhoto) playVideo(current)
                else showButtons = true
                true
            }
            Key.DirectionUp,
            Key.DirectionDown -> {
                showButtons = true
                true
            }
            else -> false
        }
    }

    KeepScreenOn(slideshow)
    TvSlideshow(
        isRunning = slideshow,
        pagerState = pagerState,
        pageCount = items.size,
        onFinished = { slideshow = false },
    )
    BackHandler(enabled = showButtons) { showButtons = false }
    LaunchedEffect(showButtons) {
        (if (showButtons) buttonsFocus else photoFocus).requestFocusWhenReady()
    }

    Box(
        modifier =
            Modifier.fillMaxSize().onPreviewKeyEvent { event ->
                val isSlideshowKey = event.key in SlideshowKeys
                if (isSlideshowKey && event.isNewPress()) toggleSlideshow()
                isSlideshowKey
            },
    ) {
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .onPreviewKeyEvent { event ->
                        val steps = event.key.photoSteps(isLtr)
                        if (steps != 0 && event.type == KeyEventType.KeyDown) {
                            scope.launch { pagerState.moveBy(steps, items.lastIndex) }
                        }
                        steps != 0 || (event.isNewPress() && onPhotoKey(event.key))
                    }
                    .focusRequester(photoFocus)
                    .focusProperties { canFocus = !showButtons }
                    .focusable(),
        ) {
            HorizontalPager(
                state = pagerState,
                key = { items[it].id },
                beyondViewportPageCount = 1,
                userScrollEnabled = false,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                TvPhotoPage(item = items[page], imageUrl = items[page].screenUrl(screenPx))
            }
        }

        TvPhotoButtons(visible = showButtons) {
            if (current != null) {
                TvPhotoOverlay(
                    item = current,
                    position =
                        stringResource(
                            R.string.photo_position_fmt,
                            pagerState.currentPage + 1,
                            items.size,
                        ),
                    slideshow = slideshow,
                    buttonsFocus = buttonsFocus,
                    onToggleSlideshow = toggleSlideshow,
                    onToggleFavorite = { onToggleFavorite(current) },
                    onShowInfo = { infoFor = current as? AfinityPhoto },
                )
            }
        }
    }

    infoFor?.let { photo -> TvPhotoInfoWindow(photo = photo, onDismiss = { infoFor = null }) }
}

@Composable
private fun TvPhotoButtons(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) { content() }
}

private fun KeyEvent.isNewPress(): Boolean =
    type == KeyEventType.KeyDown && nativeKeyEvent.repeatCount == 0

private fun Key.photoSteps(isLtr: Boolean): Int =
    when (this) {
        Key.DirectionLeft -> if (isLtr) -1 else 1
        Key.DirectionRight -> if (isLtr) 1 else -1
        Key.MediaPrevious,
        Key.PageUp -> -1
        Key.MediaNext,
        Key.PageDown -> 1
        else -> 0
    }

private suspend fun PagerState.moveBy(steps: Int, lastPage: Int) {
    if (isScrollInProgress) return
    val target = (currentPage + steps).coerceIn(0, lastPage)
    if (target != currentPage) animateScrollToPage(target)
}

@Composable
private fun TvSlideshow(
    isRunning: Boolean,
    pagerState: PagerState,
    pageCount: Int,
    onFinished: () -> Unit,
) {
    LaunchedEffect(isRunning, pagerState.settledPage) {
        if (!isRunning) return@LaunchedEffect
        delay(SLIDESHOW_INTERVAL_MS)
        val next = pagerState.settledPage + 1
        if (next < pageCount) pagerState.animateScrollToPage(next) else onFinished()
    }
}

@Composable
private fun TvPhotoPage(item: AfinityItem, imageUrl: String?) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = imageUrl,
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        if (item !is AfinityPhoto) {
            Icon(
                painter = painterResource(R.drawable.ic_player_play_filled),
                contentDescription = stringResource(R.string.photo_action_play),
                tint = Color.White,
                modifier =
                    Modifier.background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        .padding(18.dp)
                        .size(32.dp),
            )
        }
    }
}

@Composable
private fun TvPhotoOverlay(
    item: AfinityItem,
    position: String,
    slideshow: Boolean,
    buttonsFocus: FocusRequester,
    onToggleSlideshow: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShowInfo: () -> Unit,
) {
    Box(
        modifier =
            Modifier.fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.6f),
                        0.25f to Color.Transparent,
                        0.7f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.75f),
                    ),
                )
                .padding(EdgeInset),
    ) {
        Column(modifier = Modifier.align(Alignment.TopStart)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = position,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f),
            )
        }
        TvActionRow(
            spacing = TvActionSpacing,
            modifier = Modifier.align(Alignment.BottomStart).focusRequester(buttonsFocus),
        ) {
            TvActionButton(
                iconRes =
                    if (slideshow) R.drawable.ic_player_pause_filled
                    else R.drawable.ic_player_play_filled,
                label = stringResource(R.string.tv_photo_slideshow),
                onClick = onToggleSlideshow,
                size = TvActionButtonSize,
                description =
                    stringResource(
                        if (slideshow) R.string.photo_action_slideshow_stop
                        else R.string.photo_action_slideshow_start,
                    ),
            )
            TvFavoriteButton(
                isFavorite = item.favorite,
                onClick = onToggleFavorite,
                size = TvActionButtonSize,
            )
            if (item is AfinityPhoto) {
                TvActionButton(
                    iconRes = R.drawable.ic_info_outlined,
                    label = stringResource(R.string.photo_action_info),
                    onClick = onShowInfo,
                    size = TvActionButtonSize,
                )
            }
        }
    }
}

@Composable
private fun TvPhotoInfoWindow(photo: AfinityPhoto, onDismiss: () -> Unit) {
    val scrollState = rememberScrollState()
    Dialog(
        onDismissRequest = onDismiss,
        properties = afinityDialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                modifier =
                    Modifier.widthIn(max = InfoMaxWidth)
                        .fillMaxWidth()
                        .heightIn(max = windowHeightDp() * INFO_HEIGHT_FRACTION),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(
                    modifier =
                        Modifier.padding(8.dp)
                            .takeFocusOnTv(enabled = true)
                            .scrollTextOnTv(scrollState, RoundedCornerShape(20.dp))
                            .verticalScroll(scrollState)
                            .padding(top = 20.dp),
                    verticalArrangement = Arrangement.Top,
                ) {
                    PhotoInfo(photo = photo)
                }
            }
        }
    }
}
