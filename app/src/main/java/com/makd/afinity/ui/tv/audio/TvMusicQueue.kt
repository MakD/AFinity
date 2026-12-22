package com.makd.afinity.ui.tv.audio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.ModalSideSheet
import com.makd.afinity.ui.components.formatClockTicks
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.utils.rowClickWithTvMenu
import com.makd.afinity.ui.utils.takeFocusOnTv
import java.util.UUID

private val CoverSize = 44.dp

private class QueuedTrack(val key: String, val track: AfinityTrack)

@Composable
internal fun TvMusicQueue(viewModel: MusicPlayerViewModel, onDismiss: () -> Unit) {
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val currentIndex by viewModel.currentIndex.collectAsStateWithLifecycle()
    val upcoming = remember(queue, currentIndex) { queue.drop(currentIndex + 1).withUniqueKeys() }
    val currentTrack = queue.getOrNull(currentIndex)

    ModalSideSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.music_queue_title),
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(top = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.music_queue_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(
                    onClick = {
                        viewModel.clearQueue()
                        onDismiss()
                    },
                ) {
                    Text(stringResource(R.string.music_filter_clear))
                }
            }
            QueueList(
                currentTrack = currentTrack,
                upcoming = upcoming,
                onCurrentClick = onDismiss,
                onPlay = { index ->
                    viewModel.skipToIndex(currentIndex + 1 + index)
                    onDismiss()
                },
                onMove = { index, steps ->
                    val from = currentIndex + 1 + index
                    viewModel.moveInQueue(from, from + steps)
                },
                onRemove = { index -> viewModel.removeFromQueue(currentIndex + 1 + index) },
            )
        }
    }
}

@Composable
private fun QueueList(
    currentTrack: AfinityTrack?,
    upcoming: List<QueuedTrack>,
    onCurrentClick: () -> Unit,
    onPlay: (Int) -> Unit,
    onMove: (index: Int, steps: Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().takeFocusOnTv(enabled = true),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp),
    ) {
        if (currentTrack != null) {
            item(key = "now_playing") {
                Column {
                    QueueHeading(stringResource(R.string.music_queue_now_playing))
                    QueueRow(track = currentTrack, isCurrent = true, onClick = onCurrentClick)
                }
            }
        }
        if (upcoming.isNotEmpty()) {
            item(key = "next") { QueueHeading(stringResource(R.string.music_queue_next)) }
        }
        itemsIndexed(upcoming, key = { _, entry -> entry.key }) { index, entry ->
            QueueRow(
                track = entry.track,
                isCurrent = false,
                onClick = { onPlay(index) },
                actions =
                    queueActions(
                        onMoveUp = { onMove(index, -1) }.takeIf { index > 0 },
                        onMoveDown = { onMove(index, 1) }.takeIf { index < upcoming.lastIndex },
                        onRemove = {
                            if (!focusManager.moveFocus(FocusDirection.Down)) {
                                focusManager.moveFocus(FocusDirection.Up)
                            }
                            onRemove(index)
                        },
                    ),
            )
        }
    }
}

@Composable
private fun queueActions(
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onRemove: () -> Unit,
): List<DetailMenuAction> =
    listOfNotNull(
        onMoveUp?.let {
            DetailMenuAction(
                label = stringResource(R.string.tv_playlist_move_up),
                iconRes = R.drawable.ic_keyboard_arrow_up,
                onClick = it,
            )
        },
        onMoveDown?.let {
            DetailMenuAction(
                label = stringResource(R.string.tv_playlist_move_down),
                iconRes = R.drawable.ic_keyboard_arrow_down,
                onClick = it,
            )
        },
        DetailMenuAction(
            label = stringResource(R.string.cd_music_remove),
            iconRes = R.drawable.ic_delete,
            onClick = onRemove,
            destructive = true,
        ),
    )

@Composable
private fun QueueHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 6.dp),
    )
}

@Composable
private fun QueueRow(
    track: AfinityTrack,
    isCurrent: Boolean,
    onClick: () -> Unit,
    actions: List<DetailMenuAction> = emptyList(),
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .rowClickWithTvMenu(
                    onClick = onClick,
                    onOpenMenu = { isMenuOpen = true }.takeIf { actions.isNotEmpty() },
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            imageUrl = track.images.primary?.toString(),
            contentDescription = null,
            blurHash = track.images.primaryImageBlurHash,
            contentScale = ContentScale.Crop,
            targetWidth = CoverSize,
            targetHeight = CoverSize,
            modifier = Modifier.size(CoverSize).clip(RoundedCornerShape(6.dp)),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color =
                    if (isCurrent) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = (track.artist ?: track.artists.firstOrNull()).orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = formatClockTicks(track.runtimeTicks),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box {
            AfinityActionMenu(
                expanded = isMenuOpen,
                onDismissRequest = { isMenuOpen = false },
                actions = actions,
            )
        }
    }
}

private fun List<AfinityTrack>.withUniqueKeys(): List<QueuedTrack> {
    val timesSeen = HashMap<UUID, Int>()
    return map { track ->
        val count = timesSeen.getOrDefault(track.id, 0)
        timesSeen[track.id] = count + 1
        QueuedTrack(key = "${track.id}#$count", track = track)
    }
}
