@file:OptIn(UnstableApi::class)

package com.makd.afinity.ui.tv.components

import android.content.Context
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardElevation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.player.PlayerLauncher
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.episodeDesignatorWithTitle
import com.makd.afinity.ui.utils.tvFocusRing
import kotlinx.coroutines.launch

private val MenuWidth = 260.dp
private val MenuGap = 12.dp
private const val TICKS_PER_MILLISECOND = 10_000L

internal class TvCardActions(
    val play: (AfinityItem) -> Unit,
    val toggleWatched: (AfinityItem) -> Unit,
    val toggleFavorite: (AfinityItem) -> Unit,
    val toggleWatchlist: (AfinityItem) -> Unit,
    val openSeries: ((AfinityEpisode) -> Unit)?,
    val canChangeUserData: Boolean,
) {
    fun withoutSeries() =
        TvCardActions(
            play = play,
            toggleWatched = toggleWatched,
            toggleFavorite = toggleFavorite,
            toggleWatchlist = toggleWatchlist,
            openSeries = null,
            canChangeUserData = canChangeUserData,
        )
}

internal val LocalTvCardActions = staticCompositionLocalOf<TvCardActions?> { null }

@Composable
internal fun rememberTvCardActions(onSeriesClick: (seriesId: String) -> Unit): TvCardActions? {
    if (!LocalIsTelevision.current) return null
    val viewModel: TvCardMenuViewModel = hiltViewModel()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nothingToPlay = stringResource(R.string.play_error_missing_source)
    val currentOnSeriesClick by rememberUpdatedState(onSeriesClick)
    return remember(viewModel, isOffline, context, scope, nothingToPlay) {
        TvCardActions(
            play = { item ->
                scope.launch {
                    val playable = viewModel.playableItem(item)
                    if (playable == null) {
                        Toast.makeText(context, nothingToPlay, Toast.LENGTH_SHORT).show()
                    } else {
                        playOnTv(context, playable)
                    }
                }
            },
            toggleWatched = viewModel::toggleWatched,
            toggleFavorite = viewModel::toggleFavorite,
            toggleWatchlist = viewModel::toggleWatchlist,
            openSeries = { episode -> currentOnSeriesClick(episode.seriesId.toString()) },
            canChangeUserData = !isOffline,
        )
    }
}

private fun playOnTv(context: Context, item: AfinityItem) {
    PlayerLauncher.launch(
        context = context,
        itemId = item.id,
        mediaSourceId = item.sources.firstOrNull()?.id ?: "",
        startPositionMs =
            if (item.isInProgress) item.playbackPositionTicks / TICKS_PER_MILLISECOND else 0L,
    )
}

private val AfinityItem.isInProgress: Boolean
    get() = !played && playbackPositionTicks > 0 && runtimeTicks !in 1..playbackPositionTicks

private val AfinityItem.isMissingEpisode: Boolean
    get() = this is AfinityEpisode && missing

internal val AfinityItem.hasTvCardMenu: Boolean
    get() = this is AfinityMovie || this is AfinityShow || this is AfinityEpisode

private class CardPosition {
    var coordinates: LayoutCoordinates? = null
}

@Composable
internal fun TvItemCard(
    item: AfinityItem,
    actions: TvCardActions,
    onDetailsClick: () -> Unit,
    modifier: Modifier,
    shape: Shape,
    colors: CardColors,
    elevation: CardElevation,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val position = remember { CardPosition() }
    var isMenuOpen by remember { mutableStateOf(false) }
    var isMenuBefore by remember { mutableStateOf(false) }
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val menuRoom = with(LocalDensity.current) { (MenuWidth + MenuGap * 2).toPx() }
    val opensPlayer = item is AfinityEpisode && !item.missing

    Box(modifier = modifier.onPlaced { position.coordinates = it }) {
        Card(
            modifier =
                Modifier.fillMaxSize()
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onLongClick = {
                            position.coordinates
                                ?.takeIf { it.isAttached }
                                ?.boundsInWindow()
                                ?.let { bounds ->
                                    val roomAfter =
                                        if (isLtr) windowWidth - bounds.right else bounds.left
                                    isMenuBefore = roomAfter < menuRoom
                                }
                            isMenuOpen = true
                        },
                        onClick = { if (opensPlayer) actions.play(item) else onDetailsClick() },
                    )
                    .tvFocusRing(interactionSource, shape),
            shape = shape,
            colors = colors,
            elevation = elevation,
        ) {
            content()
        }
        Box(
            modifier = Modifier.align(if (isMenuBefore) Alignment.TopStart else Alignment.TopEnd),
        ) {
            if (isMenuOpen) {
                AfinityActionMenu(
                    expanded = true,
                    onDismissRequest = { isMenuOpen = false },
                    actions = cardMenuActions(item, actions, onDetailsClick),
                    modifier = Modifier.width(MenuWidth),
                    offset = DpOffset(if (isMenuBefore) -(MenuWidth + MenuGap) else MenuGap, 0.dp),
                    header = { CardMenuHeader(item) },
                )
            }
        }
    }
}

@Composable
private fun CardMenuHeader(item: AfinityItem) {
    val subtitle =
        when (item) {
            is AfinityEpisode -> episodeDesignatorWithTitle(item, item.seriesName)
            is AfinityMovie -> item.productionYear?.toString()
            is AfinityShow -> item.productionYear?.toString()
            else -> null
        }
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(
            text = item.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun cardMenuActions(
    item: AfinityItem,
    actions: TvCardActions,
    onDetailsClick: () -> Unit,
): List<DetailMenuAction> = buildList {
    if (!item.isMissingEpisode) {
        add(
            DetailMenuAction(
                label =
                    stringResource(
                        if (item.isInProgress) R.string.action_resume else R.string.action_play,
                    ),
                iconRes = R.drawable.ic_player_play_filled,
                onClick = { actions.play(item) },
            ),
        )
    }
    add(
        DetailMenuAction(
            label = stringResource(R.string.watch_path_details),
            iconRes = R.drawable.ic_info,
            onClick = onDetailsClick,
        ),
    )
    val openSeries = actions.openSeries
    if (item is AfinityEpisode && openSeries != null) {
        add(
            DetailMenuAction(
                label = stringResource(R.string.cd_go_to_series),
                iconRes = R.drawable.ic_list_details,
                onClick = { openSeries(item) },
            ),
        )
    }
    if (!actions.canChangeUserData) return@buildList
    if (!item.isMissingEpisode) {
        add(
            DetailMenuAction(
                label =
                    stringResource(
                        if (item.played) R.string.cd_watched_unmark else R.string.cd_watched_mark,
                    ),
                iconRes =
                    if (item.played) R.drawable.ic_circle_check
                    else R.drawable.ic_circle_check_outline,
                onClick = { actions.toggleWatched(item) },
                dividerBefore = true,
            ),
        )
    }
    add(
        DetailMenuAction(
            label =
                stringResource(
                    if (item.favorite) R.string.cd_favorite_remove else R.string.cd_favorite_add,
                ),
            iconRes = if (item.favorite) R.drawable.ic_favorite_filled else R.drawable.ic_favorite,
            onClick = { actions.toggleFavorite(item) },
            dividerBefore = item.isMissingEpisode,
        ),
    )
    add(
        DetailMenuAction(
            label =
                stringResource(
                    if (item.liked) R.string.cd_watchlist_remove else R.string.cd_watchlist_add,
                ),
            iconRes = if (item.liked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
            onClick = { actions.toggleWatchlist(item) },
        ),
    )
}
