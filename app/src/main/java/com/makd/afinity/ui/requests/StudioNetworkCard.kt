package com.makd.afinity.ui.requests

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.data.models.jellyseerr.GenreSliderItem
import com.makd.afinity.data.models.jellyseerr.Network
import com.makd.afinity.data.models.jellyseerr.Studio
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.theme.CardDimensions

@Composable
fun StudioCard(studio: Studio, onClick: () -> Unit, cardWidth: Dp, modifier: Modifier = Modifier) {
    MediaLogoCard(
        imageUrl = studio.getImageUrl(),
        contentDescription = studio.name,
        onClick = onClick,
        cardWidth = cardWidth,
        modifier = modifier,
    )
}

@Composable
fun NetworkCard(
    network: Network,
    onClick: () -> Unit,
    cardWidth: Dp,
    modifier: Modifier = Modifier,
) {
    MediaLogoCard(
        imageUrl = network.getImageUrl(),
        contentDescription = network.name,
        onClick = onClick,
        cardWidth = cardWidth,
        modifier = modifier,
    )
}

@Composable
private fun MediaLogoCard(
    imageUrl: String?,
    contentDescription: String,
    onClick: () -> Unit,
    cardWidth: Dp,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.width(cardWidth)) {
        Card(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().aspectRatio(CardDimensions.ASPECT_RATIO_LANDSCAPE),
            colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AsyncImage(
                    imageUrl = imageUrl,
                    contentDescription = contentDescription,
                    blurHash = null,
                    targetWidth = cardWidth,
                    targetHeight = cardWidth * 9f / 16f,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                )
            }
        }
    }
}

@Composable
fun rememberGenreLabelStyle(genres: List<GenreSliderItem>, cardWidth: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val base = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
    return remember(genres, cardWidth, density, base) {
        val lineHeightRatio = base.lineHeight.value / base.fontSize.value
        val cardHeight =
            CardDimensions.calculateHeight(cardWidth, CardDimensions.ASPECT_RATIO_LANDSCAPE)
        val maxWidthPx = with(density) { (cardWidth - GenreLabelPaddingH * 2).roundToPx() }
        val maxHeightPx = with(density) { (cardHeight - GenreLabelPaddingV * 2).roundToPx() }
        val names = genres.map { it.name }
        val styleAt = { size: Float ->
            base.copy(fontSize = size.sp, lineHeight = (size * lineHeightRatio).sp)
        }
        val fits = { style: TextStyle ->
            names.all { name ->
                val layout =
                    measurer.measure(
                        text = name,
                        style = style,
                        constraints = Constraints(maxWidth = maxWidthPx),
                    )
                layout.lineCount <= GENRE_LABEL_MAX_LINES &&
                    layout.size.height <= maxHeightPx &&
                    name.split(' ').all { word ->
                        measurer.measure(text = word, style = style, softWrap = false).size.width <=
                            maxWidthPx
                    }
            }
        }
        var size = (cardWidth.value * GENRE_LABEL_WIDTH_FRACTION).coerceAtLeast(GENRE_LABEL_MIN_SP)
        while (size > GENRE_LABEL_MIN_SP && !fits(styleAt(size))) {
            size = (size - 1f).coerceAtLeast(GENRE_LABEL_MIN_SP)
        }
        styleAt(size)
    }
}

private val GenreLabelPaddingH = 12.dp
private val GenreLabelPaddingV = 8.dp
private const val GENRE_LABEL_WIDTH_FRACTION = 0.11f
private const val GENRE_LABEL_MIN_SP = 14f
private const val GENRE_LABEL_MAX_LINES = 2

@Composable
fun GenreCard(
    genre: GenreSliderItem,
    onClick: () -> Unit,
    cardWidth: Dp,
    labelStyle: TextStyle,
    modifier: Modifier = Modifier,
    backdropUrl: String? = null,
) {

    Column(modifier = modifier.width(cardWidth)) {
        Card(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().aspectRatio(CardDimensions.ASPECT_RATIO_LANDSCAPE),
            colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                backdropUrl?.let { backdropUrl ->
                    AsyncImage(
                        imageUrl = backdropUrl,
                        contentDescription = genre.name,
                        blurHash = null,
                        targetWidth = cardWidth,
                        targetHeight = cardWidth * 9f / 16f,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Box(
                    modifier =
                        Modifier.fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors =
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)),
                                    startY = 0f,
                                    endY = Float.POSITIVE_INFINITY,
                                ),
                            ),
                )

                Text(
                    text = genre.name,
                    style = labelStyle,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = GENRE_LABEL_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier.align(Alignment.Center)
                            .padding(
                                horizontal = GenreLabelPaddingH,
                                vertical = GenreLabelPaddingV,
                            ),
                )
            }
        }
    }
}
