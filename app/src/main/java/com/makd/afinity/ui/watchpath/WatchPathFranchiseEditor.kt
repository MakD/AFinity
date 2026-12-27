package com.makd.afinity.ui.watchpath

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.repository.watchpath.WatchPathFranchise
import com.makd.afinity.ui.components.AfinitySwitchRow

@Composable
fun ColumnScope.WatchPathFranchiseEditor(viewModel: WatchPathsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    when {
        uiState.isLoading ->
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        uiState.hasError ->
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.watch_path_load_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = viewModel::load) {
                    Text(stringResource(R.string.action_retry))
                }
            }
        else ->
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                item(key = "intro") {
                    Text(
                        text = stringResource(R.string.watch_path_all_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp).padding(bottom = 4.dp),
                    )
                }
                uiState.shelves.forEach { shelf ->
                    item(key = "shelf_${shelf.id}") {
                        val allShown = shelf.franchises.none { it.hidden }
                        ShelfHeader(
                            title = stringResource(shelfLabel(shelf.id)),
                            count = shelf.franchises.size,
                            allShown = allShown,
                            onToggleAll = {
                                viewModel.setHidden(
                                    shelf.franchises.map { it.pack.id }.toSet(),
                                    hidden = allShown,
                                )
                            },
                        )
                    }
                    item(key = "packs_${shelf.id}") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                shelf.franchises.forEachIndexed { index, franchise ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        )
                                    }
                                    FranchiseRow(
                                        franchise = franchise,
                                        onShownChange = { shown ->
                                            viewModel.setHidden(
                                                setOf(franchise.pack.id),
                                                hidden = !shown,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                item(key = "footer") {
                    Text(
                        text = stringResource(R.string.watch_path_all_footer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp).padding(top = 12.dp),
                    )
                }
            }
    }
}

@Composable
private fun ShelfHeader(title: String, count: Int, allShown: Boolean, onToggleAll: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (count > 1) {
            TextButton(onClick = onToggleAll) {
                Text(
                    stringResource(
                        if (allShown) R.string.watch_path_hide_all
                        else R.string.watch_path_show_all,
                    ),
                )
            }
        }
    }
}

@Composable
private fun FranchiseRow(franchise: WatchPathFranchise, onShownChange: (Boolean) -> Unit) {
    val pack = franchise.pack
    val background = MaterialTheme.colorScheme.background
    val accent =
        remember(pack.theme?.accent, background) {
            watchPathAccentColor(pack.theme?.accent, background)
        } ?: MaterialTheme.colorScheme.primary
    val emblem = watchPathEmblemRes(pack.theme?.emblem)
    AfinitySwitchRow(
        checked = !franchise.hidden,
        onCheckedChange = onShownChange,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Box(
            modifier =
                Modifier.size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (emblem != null) {
                Icon(
                    painter = painterResource(emblem),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = pack.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color =
                    if (franchise.hidden) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    stringResource(
                        R.string.watch_path_in_library_of,
                        franchise.owned,
                        franchise.total,
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinearProgressIndicator(
                progress = { franchise.owned.toFloat() / franchise.total.coerceAtLeast(1) },
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
                modifier = Modifier.fillMaxWidth().height(4.dp),
            )
        }
    }
}

@StringRes
private fun shelfLabel(id: String): Int =
    when (id) {
        "superheroes" -> R.string.watch_path_shelf_superheroes
        "sci-fi" -> R.string.watch_path_shelf_scifi
        "fantasy" -> R.string.watch_path_shelf_fantasy
        "horror" -> R.string.watch_path_shelf_horror
        else -> R.string.watch_path_shelf_other
    }
