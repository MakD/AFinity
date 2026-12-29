package com.makd.afinity.ui.player.cast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.ui.components.AfinityModalBottomSheet
import com.makd.afinity.ui.components.rememberAfinitySheetState
import com.makd.afinity.ui.player.components.PlayerEpisodeRow
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastEpisodeListSheet(
    episodes: List<AfinityItem>,
    currentItemId: UUID?,
    isPlaying: Boolean,
    onEpisodeClick: (AfinityItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberAfinitySheetState()
    val currentIndex = episodes.indexOfFirst { it.id == currentItemId }.coerceAtLeast(0)
    val listState =
        rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex - 1).coerceAtLeast(0))

    LaunchedEffect(currentItemId) {
        val idx = episodes.indexOfFirst { it.id == currentItemId }
        if (idx >= 0) listState.animateScrollToItem((idx - 1).coerceAtLeast(0))
    }

    AfinityModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.cd_episodes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
            )

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(episodes) { episode ->
                    PlayerEpisodeRow(
                        item = episode,
                        isCurrentlyPlaying = episode.id == currentItemId,
                        isPlaying = isPlaying,
                        onClick = {
                            onEpisodeClick(episode)
                            onDismiss()
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
