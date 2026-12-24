package com.makd.afinity.ui.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.backdropBlurHash
import com.makd.afinity.data.models.extensions.backdropImageUrl
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.repository.watchpath.WatchPathCard
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.landscapeWidth
import com.makd.afinity.ui.watchpath.watchPathAccentOnArtwork
import com.makd.afinity.ui.watchpath.watchPathEmblemRes
import com.makd.afinity.ui.watchpath.watchPathTitle

@Composable
fun WatchPathsSection(
    cards: List<WatchPathCard>,
    onCardClick: (WatchPathCard) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
) {
    val cardWidth = widthSizeClass.landscapeWidth
    val fixedRowHeight = CardDimensions.rowHeight(cardWidth, CardDimensions.ASPECT_RATIO_LANDSCAPE)

    Column(modifier = Modifier.padding(horizontal = CardDimensions.RowGutter)) {
        HomeSectionHeader(title = stringResource(R.string.watch_paths_title))

        CardRow(modifier = Modifier.height(fixedRowHeight)) {
            items(items = cards, key = { it.packId }) { card ->
                WatchPathCardItem(
                    card = card,
                    onClick = { onCardClick(card) },
                    cardWidth = cardWidth,
                )
            }
        }
    }
}

@Composable
private fun WatchPathCardItem(card: WatchPathCard, onClick: () -> Unit, cardWidth: Dp) {
    val images = card.backdropItem?.images
    val imageUrl = images?.backdropImageUrl ?: images?.primaryImageUrl
    val blurHash =
        if (images?.backdropImageUrl != null) images.backdropBlurHash else images?.primaryBlurHash
    val progress = card.watched.toFloat() / card.total.coerceAtLeast(1)
    val background = MaterialTheme.colorScheme.background
    val accent =
        remember(card.accent, background) { watchPathAccentOnArtwork(card.accent, background) }
            ?: MaterialTheme.colorScheme.primary
    val emblem = watchPathEmblemRes(card.emblem)

    Column(modifier = Modifier.width(cardWidth)) {
        Card(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().aspectRatio(CardDimensions.ASPECT_RATIO_LANDSCAPE),
            colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (imageUrl != null) {
                    AsyncImage(
                        imageUrl = imageUrl,
                        contentDescription = null,
                        blurHash = blurHash,
                        targetWidth = cardWidth,
                        targetHeight = cardWidth / CardDimensions.ASPECT_RATIO_LANDSCAPE,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier =
                        Modifier.fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.35f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.75f),
                                ),
                            ),
                )
                if (emblem != null) {
                    Box(
                        modifier =
                            Modifier.align(Alignment.TopStart)
                                .padding(10.dp)
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(emblem),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Text(
                    text = card.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier.align(Alignment.BottomStart)
                            .padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
                )
                Box(
                    modifier =
                        Modifier.align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(Color.Black.copy(alpha = 0.6f)),
                ) {
                    Box(
                        modifier =
                            Modifier.fillMaxWidth(progress.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .background(accent),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(CardDimensions.CardTextSpacing))
        Text(
            text =
                card.nextTitle?.let {
                    stringResource(
                        R.string.watch_path_up_next_title,
                        watchPathTitle(it, card.nextPart),
                    )
                } ?: stringResource(R.string.watch_path_caught_up),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(R.string.watch_path_progress, card.watched, card.total),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
