package com.makd.afinity.ui.audiobookshelf.genre

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.ui.audiobookshelf.libraries.components.AudiobookCard
import com.makd.afinity.ui.components.AfinityBackButton
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AfinityTopBar
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.TvGridCard
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberTvGridFocus
import com.makd.afinity.ui.components.tvGridFocus
import com.makd.afinity.ui.theme.CardDimensions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudiobookshelfGenreResultsScreen(
    genre: String,
    onBackClick: () -> Unit,
    onItemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AudiobookshelfGenreResultsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(genre) { viewModel.loadGenreResults(genre) }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopBar(
                title = { AfinityTopAppBarTitle(genre) },
                navigationIcon = { AfinityBackButton(onClick = onBackClick) },
                backgroundOpacity = backgroundOpacity,
            )
        },
        modifier = modifier,
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when {
                uiState.isLoading -> {
                    FullScreenLoading()
                }

                uiState.error != null -> {
                    FullScreenError(
                        title = stringResource(R.string.error_something_went_wrong),
                        message = uiState.error ?: stringResource(R.string.error_unknown),
                    )
                }

                else -> {
                    AudiobookshelfGenreResultsContent(
                        audiobooks = uiState.audiobooks,
                        podcasts = uiState.podcasts,
                        imageBase = uiState.imageBase,
                        onItemClick = onItemClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun AudiobookshelfGenreResultsContent(
    audiobooks: List<LibraryItem>,
    podcasts: List<LibraryItem>,
    imageBase: String?,
    onItemClick: (String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs =
        listOf(
            stringResource(R.string.filter_audiobooks),
            stringResource(R.string.media_type_podcast),
        )

    Column {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                tonalElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    tabs.forEachIndexed { index, title ->
                        val isSelected = selectedTab == index
                        val count = if (index == 0) audiobooks.size else podcasts.size

                        Surface(
                            onClick = { selectedTab = index },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            color =
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Transparent
                                },
                            tonalElevation = if (isSelected) 4.dp else 0.dp,
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = title,
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            fontWeight =
                                                if (isSelected) FontWeight.SemiBold
                                                else FontWeight.Medium,
                                        ),
                                    color =
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                )

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color =
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
                                        } else {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                        },
                                ) {
                                    Text(
                                        text = count.toString(),
                                        modifier =
                                            Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style =
                                            MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Medium,
                                            ),
                                        color =
                                            if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                if (audiobooks.isEmpty()) {
                    EmptyStateMessage(stringResource(R.string.empty_genre_audiobooks))
                } else {
                    AudiobookshelfItemGrid(
                        items = audiobooks,
                        imageBase = imageBase,
                        onItemClick = onItemClick,
                    )
                }
            }

            1 -> {
                if (podcasts.isEmpty()) {
                    EmptyStateMessage(stringResource(R.string.empty_genre_podcasts))
                } else {
                    AudiobookshelfItemGrid(
                        items = podcasts,
                        imageBase = imageBase,
                        onItemClick = onItemClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun AudiobookshelfItemGrid(
    items: List<LibraryItem>,
    imageBase: String?,
    onItemClick: (String) -> Unit,
) {
    val playerClearance = playerClearance()
    val gridState = rememberLazyGridState()
    val tvFocus = rememberTvGridFocus(gridState)
    LazyVerticalGrid(
        columns = CardDimensions.gridCells(),
        state = gridState,
        modifier = Modifier.fillMaxSize().tvGridFocus(tvFocus),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 16.dp + playerClearance,
            ),
        horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.GridRowGap),
    ) {
        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
            TvGridCard(tvFocus, index) {
                AudiobookCard(
                    item = item,
                    imageBase = imageBase,
                    onClick = { onItemClick(item.id) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun EmptyStateMessage(message: String) {
    Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
