package com.makd.afinity.ui.music.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.data.models.music.MusicFilters
import com.makd.afinity.ui.components.DetailActionIcon
import com.makd.afinity.ui.components.DetailCoverTitle
import com.makd.afinity.ui.music.library.MusicSortField

private const val TITLE_SHADE_ALPHA = 0.55f

@Composable
fun TracksHeaderTitle(title: String, subtitle: String?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().shadeBehind(MaterialTheme.colorScheme.surface),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DetailCoverTitle(title = title, subtitle = subtitle)
    }
}

private fun Modifier.shadeBehind(color: Color): Modifier = drawBehind {
    val radius = size.width / 2f
    if (radius <= 0f) return@drawBehind
    val shade =
        Brush.radialGradient(
            0f to color.copy(alpha = TITLE_SHADE_ALPHA),
            0.5f to color.copy(alpha = TITLE_SHADE_ALPHA * 0.7f),
            1f to color.copy(alpha = 0f),
            center = center,
            radius = radius,
        )
    scale(scaleX = 1f, scaleY = size.height / radius) { drawCircle(shade, radius) }
}

@Composable
fun SortFilterHeaderActions(
    onSortClick: () -> Unit,
    onFilterClick: () -> Unit,
    filterActive: Boolean,
) {
    DetailActionIcon(
        iconRes = R.drawable.ic_arrows_sort,
        contentDescription = stringResource(R.string.cd_sort_fab),
        onClick = onSortClick,
    )
    DetailActionIcon(
        iconRes = if (filterActive) R.drawable.ic_filter_active else R.drawable.ic_filter,
        contentDescription = stringResource(R.string.cd_filter_fab),
        onClick = onFilterClick,
        tint =
            if (filterActive) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun musicSortSummary(field: MusicSortField, descending: Boolean): String {
    val label = stringResource(field.labelRes)
    if (field == MusicSortField.Random) return label
    val direction =
        stringResource(if (descending) R.string.sort_descending else R.string.sort_ascending)
    return "$label · $direction"
}

@Composable
fun musicFiltersSummary(filters: MusicFilters): String? {
    if (!filters.isActive) return null
    val parts = buildList {
        if (filters.favoritesOnly) add(stringResource(R.string.filter_favorites))
        if (filters.unplayedOnly) add(stringResource(R.string.filter_unplayed))
        if (filters.playedOnly) add(stringResource(R.string.filter_played))
        addAll(filters.genres.sorted())
        addAll(filters.years.sortedDescending().map { it.toString() })
    }
    return parts.joinToString(", ")
}
