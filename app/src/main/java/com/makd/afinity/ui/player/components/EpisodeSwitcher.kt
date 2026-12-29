package com.makd.afinity.ui.player.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.ui.components.EmphasizedEasing
import java.util.UUID

@Composable
fun AnimatedVisibilityScope.EpisodeSwitcher(
    episodes: List<AfinityItem>,
    currentIndex: Int,
    isPlaying: Boolean,
    onEpisodeClick: (UUID) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    collectionName: String? = null,
    currentPositionMs: () -> Long = { 0L },
    currentDurationMs: Long = 0L,
) {
    val displayEpisodes = episodes

    val activeEpisodeIndex = currentIndex.coerceAtLeast(0)

    val partInfoMap =
        remember(displayEpisodes) {
            buildMap<Int, Pair<AfinityItem, Int>> {
                var i = 0
                while (i < displayEpisodes.size) {
                    val current = displayEpisodes[i]
                    val isNamed = current is AfinityEpisode || current is AfinityMovie
                    if (isNamed) {
                        var j = i + 1
                        while (
                            j < displayEpisodes.size &&
                                displayEpisodes[j] !is AfinityEpisode &&
                                displayEpisodes[j] !is AfinityMovie
                        ) j++
                        if (j > i + 1) {
                            for (k in i + 1 until j) {
                                put(k, Pair(current, k - i + 1))
                            }
                        }
                        i = j
                    } else {
                        i++
                    }
                }
            }
        }

    val listState =
        rememberLazyListState(
            initialFirstVisibleItemIndex = (activeEpisodeIndex - 1).coerceAtLeast(0),
        )

    val currentFocus = remember { FocusRequester() }
    val towardsEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1

    LaunchedEffect(activeEpisodeIndex) {
        if (activeEpisodeIndex >= 0) {
            listState.animateScrollToItem((activeEpisodeIndex - 1).coerceAtLeast(0))
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .panelBackdrop(onDismiss),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Surface(
            modifier =
                Modifier.animateEnterExit(
                        enter =
                            slideInHorizontally(
                                tween(DRAWER_ENTER_MILLIS, 0, EmphasizedEasing),
                            ) {
                                it * towardsEnd
                            },
                        exit = slideOutHorizontally(tween(DRAWER_EXIT_MILLIS)) { it * towardsEnd },
                    )
                    .fillMaxHeight()
                    .playerOverlayInsets()
                    .padding(start = 32.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)
                    .widthIn(max = 450.dp)
                    .panelSurface(
                        startFocus =
                            currentFocus.takeIf { activeEpisodeIndex in displayEpisodes.indices },
                    ),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 8.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                val currentSeason =
                    (displayEpisodes.getOrNull(activeEpisodeIndex) as? AfinityEpisode)
                        ?.parentIndexNumber
                PlayerPanelHeader(
                    title =
                        if (collectionName != null) {
                            stringResource(R.string.player_collection_title)
                        } else {
                            stringResource(R.string.player_up_next)
                        },
                    subtitle =
                        collectionName
                            ?: currentSeason?.let {
                                stringResource(R.string.player_season_fmt, it)
                            },
                    onClose = onDismiss,
                    modifier =
                        Modifier.padding(top = 16.dp, start = 24.dp, end = 12.dp, bottom = 8.dp),
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                )
                LazyColumn(
                    state = listState,
                    contentPadding =
                        PaddingValues(top = 16.dp, bottom = 24.dp, start = 12.dp, end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(
                        items = displayEpisodes,
                        key = { index, item -> "$index:${item.id}" },
                    ) { index, item ->
                        PlayerEpisodeRow(
                            item = item,
                            parentItem = partInfoMap[index]?.first,
                            partNumber = partInfoMap[index]?.second,
                            isCurrentlyPlaying = index == activeEpisodeIndex,
                            isPlaying = isPlaying,
                            liveProgress =
                                if (index == activeEpisodeIndex && currentDurationMs > 0L) {
                                    (currentPositionMs().toFloat() / currentDurationMs).coerceIn(
                                        0f,
                                        1f,
                                    )
                                } else null,
                            onClick = { onEpisodeClick(item.id) },
                            modifier =
                                if (index == activeEpisodeIndex)
                                    Modifier.focusRequester(currentFocus)
                                else Modifier,
                        )
                    }
                }
            }
        }
    }
}
