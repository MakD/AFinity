package com.makd.afinity.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityFolder
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideoPlaylist
import com.makd.afinity.navigation.LocalShowEpisodeCounts

private const val BADGE_WIDTH_FRACTION = 0.22f
private const val BADGE_INSET_FRACTION = 0.07f
private const val BADGE_ICON_FRACTION = 2f / 3f
private const val COUNT_TEXT_FRACTION = 11f / 24f
private const val COUNT_LINE_HEIGHT_RATIO = 16f / 11f
private const val COUNT_HORIZONTAL_PADDING_FRACTION = 6f / 24f
private const val COUNT_VERTICAL_PADDING_FRACTION = 2f / 24f
private const val COUNT_CORNER_FRACTION = 4f / 24f
private const val COUNT_DOT_FRACTION = 2f / 3f
private const val COUNT_CONTAINER_ALPHA = 0.9f
private const val STATUS_LETTER_SPACING = 0.5f
private const val OUTLINED_ALPHA = 0.7f
private const val MAX_SHOWN_COUNT = 99

private val BadgeMinSize = 12.dp
private val BadgeMaxSize = 24.dp
private val BadgeMinInset = 3.dp
private val BadgeMaxInset = 8.dp
private val CountMinCardWidth = 66.dp
private val CountMinTextSize = 8.dp

@Immutable
private class CardBadgeMetrics(cardWidth: Dp) {
    val size: Dp = (cardWidth * BADGE_WIDTH_FRACTION).coerceIn(BadgeMinSize, BadgeMaxSize)
    val inset: Dp = (cardWidth * BADGE_INSET_FRACTION).coerceIn(BadgeMinInset, BadgeMaxInset)
    val showCount: Boolean = cardWidth >= CountMinCardWidth
    val maxPillWidth: Dp = (cardWidth - inset * 2).coerceAtLeast(size)
}

@Composable
private fun CardBadgeSlot(
    modifier: Modifier,
    cardWidth: Dp? = null,
    content: @Composable (CardBadgeMetrics) -> Unit,
) {
    if (cardWidth != null) {
        val metrics = CardBadgeMetrics(with(LocalDensity.current) { cardWidth.roundToPx().toDp() })
        Box(modifier = modifier.padding(metrics.inset)) { content(metrics) }
        return
    }
    BoxWithConstraints(modifier = modifier) {
        val metrics = CardBadgeMetrics(maxWidth)
        Box(modifier = Modifier.padding(metrics.inset)) { content(metrics) }
    }
}

@Composable
private fun CardIconBadge(
    painter: Painter,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    metrics: CardBadgeMetrics,
    borderColor: Color? = null,
) {
    Box(
        modifier =
            Modifier.size(metrics.size)
                .background(containerColor, CircleShape)
                .then(
                    if (borderColor != null) Modifier.border(2.dp, borderColor, CircleShape)
                    else Modifier,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(metrics.size * BADGE_ICON_FRACTION),
        )
    }
}

@Composable
fun PlayedBadge(
    modifier: Modifier = Modifier,
    contentDescription: String = stringResource(R.string.cd_watched),
    color: Color = MaterialTheme.colorScheme.primary,
    onColor: Color = MaterialTheme.colorScheme.onPrimary,
    outlined: Boolean = false,
    cardWidth: Dp? = null,
) {
    CardBadgeSlot(modifier = modifier, cardWidth = cardWidth) { metrics ->
        CardIconBadge(
            painter = painterResource(id = R.drawable.ic_check),
            contentDescription = contentDescription,
            containerColor =
                if (outlined) MaterialTheme.colorScheme.background.copy(alpha = OUTLINED_ALPHA)
                else color,
            contentColor = if (outlined) color else onColor,
            metrics = metrics,
            borderColor = color.takeIf { outlined },
        )
    }
}

@Composable
fun AudiobookBadge(modifier: Modifier = Modifier, cardWidth: Dp? = null) {
    CardBadgeSlot(modifier = modifier, cardWidth = cardWidth) { metrics ->
        CardIconBadge(
            painter = painterResource(id = R.drawable.ic_headphones),
            contentDescription = stringResource(R.string.cd_audiobook),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            metrics = metrics,
        )
    }
}

@Composable
fun FourKBadge(modifier: Modifier = Modifier) {
    CardBadgeSlot(modifier = modifier) { metrics ->
        CardIconBadge(
            painter = painterResource(id = R.drawable.ic_4k),
            contentDescription = stringResource(R.string.meta_res_4k),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            metrics = metrics,
        )
    }
}

@Composable
fun UnavailableBadge(modifier: Modifier = Modifier, cardWidth: Dp? = null) {
    CardBadgeSlot(modifier = modifier, cardWidth = cardWidth) { metrics ->
        CardIconBadge(
            painter = painterResource(id = R.drawable.ic_cloud_off),
            contentDescription = stringResource(R.string.download_unavailable_indicator),
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            metrics = metrics,
        )
    }
}

@Composable
fun ItemCornerBadge(item: AfinityItem, modifier: Modifier = Modifier, cardWidth: Dp? = null) {
    if (item.played) {
        PlayedBadge(modifier = modifier, cardWidth = cardWidth)
        return
    }
    val countsEpisodes = item is AfinityShow || item is AfinitySeason
    if (countsEpisodes && !LocalShowEpisodeCounts.current) return
    val count =
        when (item) {
            is AfinityShow -> item.unplayedItemCount ?: item.episodeCount
            is AfinitySeason -> item.unplayedItemCount ?: item.episodeCount
            is AfinityBoxSet -> item.unplayedItemCount ?: item.itemCount
            is AfinityFolder -> item.unplayedItemCount
            is AfinityVideoPlaylist -> item.itemCount
            is AfinityMusicVideo -> item.mediaSourceCount?.takeIf { it > 1 }
            else -> null
        }
    MediaCountBadge(
        count = count,
        modifier = modifier,
        cardWidth = cardWidth,
        episodes = countsEpisodes,
    )
}

@Composable
fun MediaCountBadge(
    count: Int?,
    modifier: Modifier = Modifier,
    cardWidth: Dp? = null,
    episodes: Boolean = false,
) {
    if (count == null || count <= 0) return
    val isCapped = count > MAX_SHOWN_COUNT
    MediaCountBadge(
        text =
            when {
                episodes && isCapped -> stringResource(R.string.home_episode_count_plus)
                episodes -> stringResource(R.string.home_episode_count_fmt, count)
                isCapped -> "$MAX_SHOWN_COUNT+"
                else -> "$count"
            },
        modifier = modifier,
        cardWidth = cardWidth,
    )
}

@Composable
fun MediaCountBadge(text: String, modifier: Modifier = Modifier, cardWidth: Dp? = null) {
    CardPill(
        text = text,
        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = COUNT_CONTAINER_ALPHA),
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier,
        cardWidth = cardWidth,
    )
}

@Composable
fun MediaStatusBadge(
    text: String,
    containerColor: Color,
    modifier: Modifier = Modifier,
    cardWidth: Dp? = null,
) {
    CardPill(
        text = text,
        containerColor = containerColor,
        contentColor = Color.White,
        modifier = modifier,
        letterSpacing = STATUS_LETTER_SPACING.sp,
        cardWidth = cardWidth,
    )
}

@Composable
fun CardPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    cardWidth: Dp? = null,
) {
    CardBadgeSlot(modifier = modifier, cardWidth = cardWidth) { metrics ->
        if (metrics.showCount) {
            val textSize = max(metrics.size * COUNT_TEXT_FRACTION, CountMinTextSize)
            val density = LocalDensity.current
            Surface(
                shape = RoundedCornerShape(metrics.size * COUNT_CORNER_FRACTION),
                color = containerColor,
                modifier = Modifier.widthIn(max = metrics.maxPillWidth),
            ) {
                Text(
                    text = text,
                    style =
                        MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = with(density) { textSize.toSp() },
                            lineHeight =
                                with(density) { (textSize * COUNT_LINE_HEIGHT_RATIO).toSp() },
                            letterSpacing = letterSpacing,
                        ),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier.padding(
                            horizontal = metrics.size * COUNT_HORIZONTAL_PADDING_FRACTION,
                            vertical = metrics.size * COUNT_VERTICAL_PADDING_FRACTION,
                        ),
                )
            }
        } else {
            Box(
                modifier =
                    Modifier.size(metrics.size * COUNT_DOT_FRACTION)
                        .background(containerColor, CircleShape)
                        .semantics { contentDescription = text },
            )
        }
    }
}
