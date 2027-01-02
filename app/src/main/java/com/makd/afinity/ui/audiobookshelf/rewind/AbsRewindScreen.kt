package com.makd.afinity.ui.audiobookshelf.rewind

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.RequestDarkNavigationBar
import com.makd.afinity.ui.components.RequestDarkStatusBar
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
fun AbsRewindScreen(
    onClose: () -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenYourYear: ((year: Int) -> Unit)? = null,
    viewModel: AbsRewindViewModel,
) {
    RequestDarkStatusBar(enabled = true)
    RequestDarkNavigationBar(enabled = true)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shareCovers by viewModel.shareCovers.collectAsStateWithLifecycle()
    val yourYearServerName by viewModel.yourYearServerName.collectAsStateWithLifecycle()
    Box(modifier = Modifier.fillMaxSize().background(RewindStoryBackground)) {
        val current = state
        if (current is AbsRewindUiState.Ready) {
            RewindStory(
                rewind = current.rewind,
                shareCovers = shareCovers,
                onClose = onClose,
                onStarted = viewModel::onStoryStarted,
                onShowMessage = onShowMessage,
                yourYearServerName = yourYearServerName,
                onOpenYourYear =
                    onOpenYourYear
                        ?.takeIf { yourYearServerName != null }
                        ?.let { open -> { open(current.rewind.year) } },
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                when (current) {
                    AbsRewindUiState.Error ->
                        FullScreenError(
                            message = stringResource(R.string.rewind_error),
                            actionText = stringResource(R.string.action_retry),
                            onActionClick = viewModel::load,
                        )
                    is AbsRewindUiState.Empty ->
                        FullScreenError(
                            title = stringResource(R.string.rewind_empty_title),
                            message = stringResource(R.string.rewind_empty_body, current.year),
                            actionText = stringResource(R.string.action_close),
                            onActionClick = onClose,
                        )
                    else -> FullScreenLoading()
                }
                RewindBrandLabel(
                    year = viewModel.year,
                    yearColor = RewindCard.INTRO.accent(),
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
private fun RewindStory(
    rewind: AbsRewind,
    shareCovers: Map<String, ImageBitmap>?,
    onClose: () -> Unit,
    onStarted: () -> Unit,
    onShowMessage: (String) -> Unit,
    yourYearServerName: String?,
    onOpenYourYear: (() -> Unit)?,
) {
    val cards = rewind.cards
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val shareFailed = stringResource(R.string.rewind_share_failed)
    val saved = stringResource(R.string.rewind_saved)
    val saveFailed = stringResource(R.string.rewind_save_failed)
    val fileName = rewindFileName(rewind.year, stringResource(R.string.service_name_audiobookshelf))

    RewindStoryPager(
        cardCount = cards.size,
        year = rewind.year,
        onClose = onClose,
        onStarted = onStarted,
        labelAccent = { cards[it].accent() },
    ) { cardIndex, goTo ->
        RewindCardContent(
            card = cards[cardIndex],
            rewind = rewind,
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
            yourYearServerName = yourYearServerName,
            onOpenYourYear = onOpenYourYear,
        )
    }
}
