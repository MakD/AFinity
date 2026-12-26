package com.makd.afinity.ui.tv.item

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.item.components.shared.PlaybackSelection
import com.makd.afinity.ui.item.components.shared.PlaybackSelectionButton
import com.makd.afinity.ui.tv.components.TvActionButton
import com.makd.afinity.ui.tv.components.TvActionRow
import com.makd.afinity.ui.tv.components.TvFavoriteButton
import com.makd.afinity.ui.tv.components.TvMoreButton
import com.makd.afinity.ui.tv.components.TvWatchedButton
import com.makd.afinity.ui.tv.components.TvWatchlistButton

private val ButtonSize = 40.dp
private val ButtonSpacing = 6.dp

@Composable
internal fun TvEpisodeActions(
    episode: AfinityEpisode,
    isInWatchlist: Boolean,
    showUserDataToggles: Boolean,
    menuActions: List<DetailMenuAction>,
    onPlayClick: (PlaybackSelection) -> Unit,
    onGoToSeries: (() -> Unit)?,
    onToggleWatchlist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatched: () -> Unit,
) {
    TvActionRow(spacing = ButtonSpacing, modifier = Modifier.fillMaxWidth()) {
        if (!episode.missing) {
            PlaybackSelectionButton(
                item = episode,
                buttonText =
                    stringResource(
                        if (episode.playbackPositionTicks > 0) R.string.action_resume
                        else R.string.action_play,
                    ),
                buttonIcon = painterResource(id = R.drawable.ic_player_play_filled),
                onPlayClick = onPlayClick,
                compactHeight = ButtonSize,
                tvSpacing = ButtonSpacing,
            )
        }
        if (onGoToSeries != null) {
            TvActionButton(
                iconRes = R.drawable.ic_list_details,
                label = stringResource(R.string.livetv_series),
                onClick = onGoToSeries,
                size = ButtonSize,
                description = stringResource(R.string.cd_go_to_series),
            )
        }
        if (showUserDataToggles) {
            TvWatchlistButton(
                isInWatchlist = isInWatchlist,
                onClick = onToggleWatchlist,
                size = ButtonSize,
            )
            TvFavoriteButton(
                isFavorite = episode.favorite,
                onClick = onToggleFavorite,
                size = ButtonSize,
            )
            if (!episode.missing) {
                TvWatchedButton(
                    isPlayed = episode.played,
                    onClick = onToggleWatched,
                    size = ButtonSize,
                )
            }
        }
        TvMoreButton(actions = menuActions, size = ButtonSize)
    }
}
