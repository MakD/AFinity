package com.makd.afinity.ui.rewind.year

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.RequestDarkNavigationBar
import com.makd.afinity.ui.components.RequestDarkStatusBar
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.rewind.RewindBrandLabel
import com.makd.afinity.ui.rewind.RewindChromeSidePadding
import com.makd.afinity.ui.rewind.RewindCloseButton
import com.makd.afinity.ui.rewind.RewindStoryBackground
import com.makd.afinity.ui.rewind.RewindStoryPager
import com.makd.afinity.ui.rewind.rewindFileName
import com.makd.afinity.ui.rewind.saveRewindImage
import com.makd.afinity.ui.rewind.shareRewindImage
import kotlinx.coroutines.launch

@Composable
fun YourYearScreen(
    onClose: () -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenAudiobooks: ((year: Int) -> Unit)?,
    viewModel: YourYearViewModel,
    playerViewModel: MusicPlayerViewModel = hiltViewModel(),
) {
    RequestDarkStatusBar(enabled = true)
    RequestDarkNavigationBar(enabled = true)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shareCovers by viewModel.shareCovers.collectAsStateWithLifecycle()
    Box(modifier = Modifier.fillMaxSize().background(RewindStoryBackground)) {
        val current = state
        if (current is YourYearUiState.Ready) {
            YearStory(
                year = current.year,
                shareCovers = shareCovers,
                onClose = onClose,
                onStarted = viewModel::onStoryStarted,
                onShowMessage = onShowMessage,
                onOpenAudiobooks =
                    onOpenAudiobooks?.let { open -> { open(current.year.recap.year) } },
                onPlayForgotten = {
                    viewModel.playForgotten { tracks -> playerViewModel.playQueue(tracks) }
                },
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                when (current) {
                    YourYearUiState.Error ->
                        FullScreenError(
                            message = stringResource(R.string.rewind_error),
                            actionText = stringResource(R.string.action_retry),
                            onActionClick = viewModel::load,
                        )
                    is YourYearUiState.Empty ->
                        FullScreenError(
                            title = stringResource(R.string.rewind_empty_title),
                            message =
                                stringResource(
                                    R.string.year_empty_body_fmt,
                                    current.serverName,
                                    current.year,
                                ),
                            actionText = stringResource(R.string.action_close),
                            onActionClick = onClose,
                        )
                    else -> FullScreenLoading()
                }
                RewindBrandLabel(
                    year = viewModel.year,
                    yearColor = YearCard.INTRO.accent(),
                    modifier =
                        Modifier.align(Alignment.TopStart)
                            .padding(start = RewindChromeSidePadding + 4.dp, top = 22.dp),
                )
                RewindCloseButton(
                    onClose = onClose,
                    modifier =
                        Modifier.align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = RewindChromeSidePadding),
                )
            }
        }
    }
}

@Composable
private fun YearStory(
    year: YourYear,
    shareCovers: Map<String, ImageBitmap>?,
    onClose: () -> Unit,
    onStarted: () -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenAudiobooks: (() -> Unit)?,
    onPlayForgotten: () -> Unit,
) {
    val cards = year.cards
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val shareFailed = stringResource(R.string.rewind_share_failed)
    val saved = stringResource(R.string.rewind_saved)
    val saveFailed = stringResource(R.string.rewind_save_failed)
    val fileName = rewindFileName(year.recap.year, year.serverName)

    RewindStoryPager(
        cardCount = cards.size,
        year = year.recap.year,
        onClose = onClose,
        onStarted = onStarted,
        labelAccent = { cards[it].accent() },
    ) { cardIndex, goTo ->
        YearCardContent(
            card = cards[cardIndex],
            year = year,
            onStart = { goTo(1) },
            onWatchAgain = { goTo(1) },
            shareCovers = shareCovers,
            onShare = { layer ->
                scope.launch {
                    val shared = shareRewindImage(context, layer, fileName)
                    if (!shared) onShowMessage(shareFailed)
                }
            },
            onSave = { layer ->
                scope.launch {
                    val ok = saveRewindImage(context, layer, fileName)
                    onShowMessage(if (ok) saved else saveFailed)
                }
            },
            onOpenAudiobooks = onOpenAudiobooks,
            onPlayForgotten = onPlayForgotten,
        )
    }
}
