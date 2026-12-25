package com.makd.afinity.ui.curated

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.curated.CuratedListEntry
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.MediaItemGridCard
import com.makd.afinity.ui.components.coverTextStyle
import com.makd.afinity.ui.theme.CardDimensions

@Composable
internal fun OwnedTitleCard(
    item: AfinityItem,
    rank: Int?,
    accent: Color,
    artworkWidth: Dp,
    onClick: () -> Unit,
) {
    Box {
        MediaItemGridCard(item = item, onClick = onClick, artworkWidth = artworkWidth)
        if (rank != null) {
            PosterRank(rank = rank, color = accent, artworkWidth = artworkWidth)
        }
    }
}

@Composable
internal fun MissingTitleCard(
    entry: CuratedListEntry,
    rank: Int?,
    artworkWidth: Dp,
    showCaption: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val posterUrl =
        entry.posterPath?.let { "https://image.tmdb.org/t/p/w342$it" }
            ?: entry.imdbId?.let { "https://images.metahub.space/poster/medium/$it/img" }
    val description = stringResource(R.string.curated_missing_cd_fmt, entry.title)
    var imageFailed by remember(posterUrl) { mutableStateOf(posterUrl == null) }

    Column(modifier = modifier.fillMaxWidth()) {
        Box {
            Card(
                onClick = onClick,
                modifier =
                    Modifier.fillMaxWidth()
                        .aspectRatio(CardDimensions.ASPECT_RATIO_PORTRAIT)
                        .semantics { contentDescription = description },
                shape = CardShape,
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (posterUrl != null) {
                        AsyncImage(
                            imageUrl = posterUrl,
                            contentDescription = null,
                            targetWidth = artworkWidth,
                            targetHeight = artworkWidth / CardDimensions.ASPECT_RATIO_PORTRAIT,
                            colorFilter = GreyFilter,
                            alpha = MISSING_POSTER_ALPHA,
                            onSuccess = { imageFailed = false },
                            onError = { imageFailed = true },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (imageFailed) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.Center).padding(8.dp),
                        )
                    }
                }
            }
            if (rank != null) {
                PosterRank(
                    rank = rank,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    artworkWidth = artworkWidth,
                )
            }
        }

        if (showCaption) {
            Spacer(modifier = Modifier.height(CardDimensions.CardTextSpacing))
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.year?.toString().orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PosterRank(rank: Int, color: Color, artworkWidth: Dp) {
    Box(
        modifier =
            Modifier.fillMaxWidth()
                .aspectRatio(CardDimensions.ASPECT_RATIO_PORTRAIT)
                .clip(CardShape)
                .background(PosterFade),
    ) {
        RankNumber(
            rank = rank,
            color = color,
            size = artworkWidth * POSTER_RANK_FRACTION,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 8.dp),
        )
    }
}

@Composable
internal fun RankNumber(rank: Int, color: Color, size: Dp, modifier: Modifier = Modifier) {
    Text(
        text = rank.toString(),
        style = coverTextStyle(size = size, line = size),
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
    )
}

private const val POSTER_RANK_FRACTION = 0.34f
private const val MISSING_POSTER_ALPHA = 0.45f

private val CardShape = RoundedCornerShape(12.dp)
private val GreyFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
private val PosterFade =
    Brush.verticalGradient(
        0.55f to Color.Transparent,
        1f to Color.Black.copy(alpha = 0.75f),
    )
