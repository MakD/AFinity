package com.makd.afinity.ui.tv.requests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.components.formatRuntimeMinutes
import com.makd.afinity.ui.components.windowHeightDp

private const val MAX_HEIGHT_FRACTION = 0.88f
private const val TILES_PER_ROW = 2
private const val OVERVIEW_LINES = 5
private val WindowMaxWidth = 800.dp
private val PosterWidth = 132.dp
private val PosterHeight = 198.dp

@Composable
internal fun TvRequestWindow(
    heading: String,
    title: String,
    posterUrl: String?,
    facts: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    buttons: @Composable RowScope.() -> Unit,
    overview: String? = null,
    errorMessage: String? = null,
    options: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = afinityDialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                modifier =
                    Modifier.widthIn(max = WindowMaxWidth)
                        .fillMaxWidth()
                        .heightIn(max = windowHeightDp() * MAX_HEIGHT_FRACTION),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Row(
                    modifier = Modifier.padding(24.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    TvRequestedTitle(
                        title = title,
                        posterUrl = posterUrl,
                        facts = facts,
                        overview = overview,
                        modifier = Modifier.width(220.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        AfinityDialogTitle(text = heading)
                        Column(
                            modifier =
                                Modifier.weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            content = options,
                        )
                        if (errorMessage != null) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            content = buttons,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvRequestedTitle(
    title: String,
    posterUrl: String?,
    facts: String,
    overview: String?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (posterUrl != null) {
            AsyncImage(
                imageUrl = posterUrl,
                contentDescription = null,
                blurHash = null,
                targetWidth = PosterWidth,
                targetHeight = PosterHeight,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier.padding(bottom = 8.dp)
                        .size(width = PosterWidth, height = PosterHeight)
                        .clip(RoundedCornerShape(12.dp)),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (facts.isNotEmpty()) {
            Text(
                text = facts,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!overview.isNullOrBlank()) {
            Text(
                text = overview,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = OVERVIEW_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
internal fun TvTileGrid(tiles: List<@Composable () -> Unit>) {
    tiles.chunked(TILES_PER_ROW).forEach { rowTiles ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            rowTiles.forEach { tile -> Box(modifier = Modifier.weight(1f)) { tile() } }
            repeat(TILES_PER_ROW - rowTiles.size) { Box(modifier = Modifier.weight(1f)) }
        }
    }
}

@Composable
internal fun TvOptionsLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
internal fun requestFacts(date: String?, runtimeMinutes: Int?, certification: String?): String =
    listOfNotNull(
            date?.take(4)?.takeIf { it.isNotBlank() },
            runtimeMinutes?.takeIf { it > 0 }?.let { formatRuntimeMinutes(it) },
            certification?.takeIf { it.isNotBlank() },
        )
        .joinToString(" • ")
