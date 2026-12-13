package com.makd.afinity.ui.watchpath

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.watchpath.WatchPathNode
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.theme.CardDimensions

@Composable
fun WatchPathCharactersScreen(
    onBackClick: () -> Unit,
    onItemClick: (AfinityItem) -> Unit,
    onRequestClick: (WatchPathNode) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WatchPathCharactersViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val seerrAvailable by viewModel.seerrAvailable.collectAsStateWithLifecycle()
    val playerClearance = playerClearance()
    val grayscale = rememberGrayscale()
    val layoutDirection = LocalLayoutDirection.current

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = {
                    AfinityTopAppBarTitle(stringResource(R.string.watch_path_characters_title))
                },
                onBackClick = onBackClick,
                backgroundOpacity = backgroundOpacity,
            )
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        when {
            uiState.isLoading -> FullScreenLoading(modifier = Modifier.padding(innerPadding))
            uiState.hasError || uiState.pack == null ->
                FullScreenError(
                    message = stringResource(R.string.watch_path_load_failed),
                    actionText = stringResource(R.string.action_retry),
                    onActionClick = viewModel::load,
                    modifier = Modifier.padding(innerPadding),
                )
            else -> {
                val pack = uiState.pack
                val stops = uiState.view?.stops.orEmpty()
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 84.dp),
                    contentPadding =
                        PaddingValues(
                            start =
                                innerPadding.calculateStartPadding(layoutDirection) +
                                    CardDimensions.RowGutter,
                            end =
                                innerPadding.calculateEndPadding(layoutDirection) +
                                    CardDimensions.RowGutter,
                            top = innerPadding.calculateTopPadding() + 8.dp,
                            bottom =
                                innerPadding.calculateBottomPadding() + playerClearance + 24.dp,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text =
                                    listOfNotNull(
                                            pack?.name,
                                            pack?.routes?.get(uiState.routeId)?.name,
                                        )
                                        .joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text =
                                    stringResource(
                                        R.string.watch_path_characters_met,
                                        uiState.metCount,
                                        uiState.totalCount,
                                    ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            LinearProgressIndicator(
                                progress = {
                                    uiState.metCount.toFloat() / uiState.totalCount.coerceAtLeast(1)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                drawStopIndicator = {},
                            )
                        }
                    }
                    uiState.groups.forEachIndexed { groupIndex, group ->
                        item(key = "group_$groupIndex", span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = group.name.orEmpty(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text =
                                        stringResource(
                                            R.string.watch_path_phase_met,
                                            group.metCount,
                                            group.characters.size,
                                        ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(
                            items = group.characters,
                            key = { "${groupIndex}_${it.stopIndex}_${it.character.name}" },
                        ) { character ->
                            val stop = stops.getOrNull(character.stopIndex)
                            val item = stop?.playableItem
                            val portrait =
                                uiState.cast.portraitFor(
                                    stop?.item?.id,
                                    character.character.actor,
                                    uiState.actorPortraits,
                                )
                            val canOpen = item != null || (stop != null && seerrAvailable)
                            CharacterBubble(
                                name = character.character.name,
                                imageUrl = portrait?.uri?.toString(),
                                blurHash = portrait?.blurHash,
                                met = character.met,
                                missing = character.missing,
                                grayscale = grayscale,
                                modifier =
                                    if (canOpen)
                                        Modifier.clickable {
                                            if (item != null) onItemClick(item)
                                            else onRequestClick(stop.node)
                                        }
                                    else Modifier,
                            )
                        }
                    }
                }
            }
        }
    }
}
