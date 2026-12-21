package com.makd.afinity.ui.tv.item

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.components.ratings.toDisplay
import com.makd.afinity.ui.item.ItemDetailUiState
import com.makd.afinity.ui.item.components.shared.MediaLogoHeader
import com.makd.afinity.ui.item.components.shared.MediaStreamBadges
import com.makd.afinity.ui.item.components.shared.MetadataFlowRow
import com.makd.afinity.ui.item.components.shared.MetadataRow
import com.makd.afinity.ui.item.components.shared.TaglineSection
import com.makd.afinity.ui.item.components.shared.orderedRatingsFor
import com.makd.afinity.ui.utils.htmlToAnnotatedString
import com.makd.afinity.ui.utils.tvFocusFill

internal val TvDetailHeaderTop = 24.dp

internal val TvDetailHeaderSpacing = 10.dp
internal val TvDetailLogoSize = DpSize(width = 300.dp, height = 72.dp)
private val OverviewMaxWidth = 560.dp
private val OverviewShape = RoundedCornerShape(8.dp)
private const val OVERVIEW_LINES = 3
private const val ELLIPSIS = "… "
private val HtmlTag = Regex("<(a |/a>|br|p|i>|b>)", RegexOption.IGNORE_CASE)

@Composable
internal fun TvDetailHeader(
    item: AfinityItem,
    uiState: ItemDetailUiState,
    selectedSourceId: String?,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TvDetailHeaderSpacing),
    ) {
        MediaLogoHeader(
            item = item,
            isLandscape = true,
            showSeasonName = false,
            landscapeLogoSize = TvDetailLogoSize,
        )

        if (item is AfinitySeason) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        MetadataRow(
            item = item,
            boxSetItems = uiState.boxSetItems,
            selectedSourceId = selectedSourceId,
            positionTicks =
                uiState.versionPositions[selectedSourceId] ?: item.playbackPositionTicks,
            resumeEpisode = uiState.nextEpisode,
            showStreamBadges = false,
            endsAtInline = true,
        )

        RatingsAndBadges(item = item, uiState = uiState, selectedSourceId = selectedSourceId)

        TaglineSection(item = item)

        if (item.overview.isNotBlank()) TvOverview(overview = item.overview)

        actions()
    }
}

@Composable
private fun RatingsAndBadges(
    item: AfinityItem,
    uiState: ItemDetailUiState,
    selectedSourceId: String?,
) {
    val showsRatings = LocalShowRatings.current
    val ratings =
        remember(item, uiState.mdbRatings) {
            orderedRatingsFor(item, uiState.mdbRatings).mapNotNull { it.toDisplay() }
        }
    val awardBadges = uiState.mdbRatingBadges
    val source =
        if (item is AfinityBoxSet) {
            null
        } else {
            item.sources.find { it.id == selectedSourceId } ?: item.sources.firstOrNull()
        }
    val hasRatings = showsRatings && (ratings.isNotEmpty() || awardBadges.hasAny)
    if (!hasRatings && source == null) return

    MetadataFlowRow {
        if (hasRatings) {
            if (awardBadges.certifiedFresh) {
                TvRating(
                    iconRes = R.drawable.ic_certified_fresh,
                    sourceName = stringResource(R.string.rating_tomatometer),
                    score = stringResource(R.string.rt_certified_fresh),
                )
            }
            if (awardBadges.verifiedHot) {
                TvRating(
                    iconRes = R.drawable.ic_verified_hot,
                    sourceName = stringResource(R.string.rating_popcornmeter),
                    score = stringResource(R.string.rt_verified_hot),
                )
            }
            ratings.forEach { rating ->
                TvRating(
                    iconRes = rating.iconRes,
                    sourceName = rating.sourceName,
                    score = rating.score,
                )
            }
        }
        if (source != null) MediaStreamBadges(source = source)
    }
}

@Composable
internal fun TvRating(@DrawableRes iconRes: Int?, sourceName: String, score: String) {
    Row(
        modifier = Modifier.padding(end = 6.dp, top = 2.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = sourceName,
                tint = Color.Unspecified,
                modifier = Modifier.size(16.dp),
            )
        } else {
            Text(
                text = sourceName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = score,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
        )
    }
}

@Composable
internal fun TvOverview(overview: String) {
    val fullText =
        remember(overview) {
            if (HtmlTag.containsMatchIn(overview)) htmlToAnnotatedString(overview).text.trim()
            else overview.trim()
        }
    val seeMore = stringResource(R.string.action_see_more)
    val seeLess = stringResource(R.string.action_see_less)
    val linkColor = MaterialTheme.colorScheme.primary
    var isExpanded by remember(fullText) { mutableStateOf(false) }
    var cutAt by remember(fullText, seeMore) { mutableStateOf<Int?>(null) }
    val cut = cutAt

    val shownText =
        remember(fullText, cut, isExpanded, seeMore, seeLess, linkColor) {
            buildAnnotatedString {
                val linkStyle = SpanStyle(color = linkColor, fontWeight = FontWeight.SemiBold)
                when {
                    cut == null -> append(fullText)
                    isExpanded -> {
                        append(fullText)
                        append(' ')
                        withStyle(linkStyle) { append(seeLess) }
                    }
                    else -> {
                        append(fullText.take(cut).trimEnd())
                        append(ELLIPSIS)
                        withStyle(linkStyle) { append(seeMore) }
                    }
                }
            }
        }
    val onTextLayout: (TextLayoutResult) -> Unit = { result ->
        if (cut == null && result.hasVisualOverflow) {
            val visibleEnd = result.getLineEnd(OVERVIEW_LINES - 1, visibleEnd = true)
            val reserved = (ELLIPSIS.length + seeMore.length) * 3 / 2
            cutAt = (visibleEnd - reserved).coerceIn(0, fullText.length)
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val expandModifier =
        if (cut == null) {
            Modifier
        } else {
            Modifier.tvFocusFill(
                    interactionSource = interactionSource,
                    shape = OverviewShape,
                    horizontalOutset = 8.dp,
                    verticalOutset = 4.dp,
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = { isExpanded = !isExpanded },
                )
        }

    Text(
        text = shownText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
        maxLines = if (isExpanded) Int.MAX_VALUE else OVERVIEW_LINES,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = onTextLayout,
        modifier = Modifier.widthIn(max = OverviewMaxWidth).then(expandModifier),
    )
}
