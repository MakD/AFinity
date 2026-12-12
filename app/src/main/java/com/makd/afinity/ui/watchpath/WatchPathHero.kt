package com.makd.afinity.ui.watchpath

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.backdropBlurHash
import com.makd.afinity.data.models.extensions.backdropImageUrl
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.watchpath.WatchPathNode
import com.makd.afinity.data.models.watchpath.WatchPathNodeType
import com.makd.afinity.data.models.watchpath.WatchPathStatus
import com.makd.afinity.data.repository.watchpath.WatchPathStop
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.formatTimeLeftTicks
import com.makd.afinity.ui.theme.CardDimensions

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WatchPathHero(
    state: WatchPathUiState,
    seerrAvailable: Boolean,
    wide: Boolean,
    onPlay: (Int) -> Unit,
    onItemClick: (AfinityItem) -> Unit,
    onRequestClick: (WatchPathNode) -> Unit,
    extraButtons: @Composable () -> Unit = {},
    sidePanel: (@Composable () -> Unit)? = null,
) {
    val entry = state.selected
    val stopIndex = (entry as? WatchPathEntry.Stop)?.index
    val stop = stopIndex?.let { state.stops.getOrNull(it) }
    val phase =
        (entry as? WatchPathEntry.Divider)?.let { state.phases.getOrNull(it.phaseIndex) }
            ?: stopIndex?.let { state.phases.getOrNull(state.phaseOfStop(it)) }
    val backdropItem =
        stop?.item
            ?: phase?.let { p ->
                state.stops.subList(p.start, p.end + 1).firstNotNullOfOrNull { it.item }
            }
    val imageUrl = backdropItem?.images?.backdropImageUrl ?: backdropItem?.images?.primaryImageUrl
    val blurHash =
        if (backdropItem?.images?.backdropImageUrl != null) backdropItem.images.backdropBlurHash
        else backdropItem?.images?.primaryBlurHash
    val background = MaterialTheme.colorScheme.background

    Box(modifier = Modifier.fillMaxWidth().height(if (wide) 470.dp else 340.dp)) {
        if (imageUrl != null) {
            AsyncImage(
                imageUrl = imageUrl,
                contentDescription = null,
                blurHash = blurHash,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier.fillMaxSize()
                        .alpha(if (stop?.status == WatchPathStatus.MISSING) 0.4f else 1f),
            )
        } else {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh))
        }
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.45f to background.copy(alpha = 0.35f),
                            1f to background,
                        ),
                    ),
        )
        if (wide) {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0f to background.copy(alpha = 0.92f),
                                0.55f to background.copy(alpha = 0.35f),
                                1f to background.copy(alpha = 0.55f),
                            ),
                        ),
            )
        }
        Row(
            modifier =
                Modifier.align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = CardDimensions.RowGutter),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (stop != null && stopIndex != null) {
                    StopHeroText(state = state, stop = stop, stopIndex = stopIndex)
                    val item = stop.item
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (item != null) {
                            Button(
                                onClick = { onPlay(stopIndex) },
                                enabled = !state.isStartingPlayback,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_player_play_filled),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    stringResource(
                                        if (stop.status == WatchPathStatus.IN_PROGRESS)
                                            R.string.action_resume
                                        else R.string.action_play,
                                    ),
                                )
                            }
                            FilledTonalButton(onClick = { onItemClick(item) }) {
                                Text(stringResource(R.string.watch_path_details))
                            }
                        } else if (seerrAvailable) {
                            Button(onClick = { onRequestClick(stop.node) }) {
                                Text(stringResource(R.string.watch_path_request))
                            }
                        }
                        extraButtons()
                    }
                } else if (phase != null) {
                    Text(
                        text =
                            stringResource(
                                R.string.watch_path_years,
                                phase.firstYear,
                                phase.lastYear,
                            ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = phase.name.orEmpty(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    val phaseStops = state.stops.subList(phase.start, phase.end + 1)
                    Text(
                        text =
                            stringResource(
                                R.string.watch_path_phase_titles,
                                phaseStops.size,
                                phaseStops.count { it.status == WatchPathStatus.WATCHED },
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (wide) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            extraButtons()
                        }
                    }
                }
            }
            sidePanel?.invoke()
        }
    }
}

@Composable
private fun StopHeroText(state: WatchPathUiState, stop: WatchPathStop, stopIndex: Int) {
    val kicker = buildList {
        add(stringResource(R.string.watch_path_position, stopIndex + 1, state.stops.size))
        stop.node.group?.let { add(it) }
        if (stopIndex == state.nextIndex) add(stringResource(R.string.watch_path_up_next))
    }
    Text(
        text = kicker.joinToString(" · ").uppercase(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = stop.node.title,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Black,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = listOf(stop.node.year.toString(), watchPathStatusText(stop)).joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val item = stop.item
    val fraction =
        when {
            stop.node.type == WatchPathNodeType.TV && stop.progress.ownedEpisodes > 0 ->
                stop.progress.watchedEpisodes.toFloat() / stop.progress.ownedEpisodes
            stop.status == WatchPathStatus.IN_PROGRESS && item != null && item.runtimeTicks > 0 ->
                item.playbackPositionTicks.toFloat() / item.runtimeTicks
            else -> null
        }
    if (fraction != null && stop.status == WatchPathStatus.IN_PROGRESS) {
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            drawStopIndicator = {},
        )
    }
}

@Composable
internal fun watchPathStatusText(stop: WatchPathStop): String {
    val item = stop.item
    return when {
        stop.status == WatchPathStatus.MISSING -> stringResource(R.string.watch_path_status_missing)
        stop.node.type == WatchPathNodeType.TV && stop.progress.ownedEpisodes > 0 ->
            stringResource(
                R.string.watch_path_episodes,
                stop.progress.watchedEpisodes,
                stop.progress.ownedEpisodes,
            )
        stop.status == WatchPathStatus.WATCHED -> stringResource(R.string.watch_path_status_watched)
        stop.status == WatchPathStatus.IN_PROGRESS && item != null ->
            formatTimeLeftTicks(item.runtimeTicks - item.playbackPositionTicks)
        else -> stringResource(R.string.watch_path_status_ready)
    }
}
