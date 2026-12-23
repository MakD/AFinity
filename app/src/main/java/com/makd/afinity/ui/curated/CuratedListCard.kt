package com.makd.afinity.ui.curated

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.makd.afinity.R
import com.makd.afinity.data.models.curated.CuratedList
import com.makd.afinity.data.models.curated.CuratedPlacement
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.IBMPlexSansCondensed

data class CuratedListCardState(val placement: CuratedPlacement, val ownedCount: Int? = null)

@Composable
fun CuratedListCard(
    state: CuratedListCardState,
    onClick: () -> Unit,
    cardWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val placement = state.placement
    val name = placement.list.style.name
    val caption =
        when {
            placement.list.isRanked ->
                stringResource(
                    R.string.curated_rank_of_fmt,
                    placement.position,
                    placement.total,
                )
            state.ownedCount != null ->
                stringResource(R.string.watch_path_in_library, state.ownedCount)
            else -> ""
        }

    Column(modifier = modifier.width(cardWidth)) {
        Card(
            onClick = onClick,
            modifier =
                Modifier.fillMaxWidth()
                    .aspectRatio(CardDimensions.ASPECT_RATIO_PORTRAIT)
                    .semantics { contentDescription = name },
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        ) {
            CuratedListCover(
                list = placement.list,
                modifier = Modifier.fillMaxSize().clearAndSetSemantics {},
            )
        }

        Spacer(modifier = Modifier.height(CardDimensions.CardTextSpacing))

        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun CuratedListCover(list: CuratedList, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        CuratedListArtwork(list = list, modifier = Modifier.fillMaxSize())

        val scale = maxWidth / ReferenceWidth
        Box(modifier = Modifier.fillMaxSize().background(TitleFade))
        CuratedListLettering(
            list = list,
            smallSize = 13.dp * scale,
            bigSize = 24.dp * scale,
            modifier =
                Modifier.align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(
                        start = 12.dp * scale,
                        end = 12.dp * scale,
                        bottom = 11.dp * scale,
                    ),
        )
    }
}

@Composable
fun CuratedListLettering(
    list: CuratedList,
    smallSize: Dp,
    bigSize: Dp,
    modifier: Modifier = Modifier,
) {
    val style = list.style
    Column(modifier = modifier) {
        Text(
            text = style.smallText,
            style = coverTextStyle(size = smallSize, line = smallSize * SMALL_LINE_HEIGHT),
            color = style.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        style.bigText.lines().take(MAX_TITLE_LINES).forEach { line ->
            Text(
                text = line,
                style = coverTextStyle(size = bigSize, line = bigSize),
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.narrowToFit(),
            )
        }
    }
}

@Composable
fun CuratedListArtwork(list: CuratedList, modifier: Modifier = Modifier) {
    val style = list.style
    if (style.cover != null) {
        AsyncImage(
            model = style.cover,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(
            modifier =
                modifier.background(
                    Brush.verticalGradient(
                        listOf(lerp(Color.Black, style.accent, 0.45f), Color(0xFF0E0D12)),
                    ),
                ),
        )
    }
}

@Composable
internal fun coverTextStyle(size: Dp, line: Dp): TextStyle =
    with(LocalDensity.current) {
        MaterialTheme.typography.titleMedium.copy(
            fontFamily = IBMPlexSansCondensed,
            fontWeight = FontWeight.Bold,
            fontSize = size.toSp(),
            lineHeight = line.toSp(),
            letterSpacing = 0.dp.toSp(),
        )
    }

private fun Modifier.narrowToFit(): Modifier = layout { measurable, constraints ->
    val placeable =
        measurable.measure(
            Constraints(minHeight = constraints.minHeight, maxHeight = constraints.maxHeight),
        )
    val available = constraints.maxWidth
    val squeeze = if (placeable.width > available) available / placeable.width.toFloat() else 1f
    layout(minOf(placeable.width, available), placeable.height) {
        placeable.placeWithLayer(0, 0) {
            scaleX = squeeze
            transformOrigin = TransformOrigin(0f, 0.5f)
        }
    }
}

private const val MAX_TITLE_LINES = 2
private const val SMALL_LINE_HEIGHT = 1.3f
private val ReferenceWidth = 140.dp
private val TitleFade =
    Brush.verticalGradient(
        0.45f to Color.Transparent,
        0.88f to Color.Black.copy(alpha = 0.8f),
    )
