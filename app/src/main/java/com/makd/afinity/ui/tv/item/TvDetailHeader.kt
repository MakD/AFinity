package com.makd.afinity.ui.tv.item

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.models.mdblist.MdbListRatingBadges
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.components.DetailHeader
import com.makd.afinity.ui.components.formatRuntimeTicks
import com.makd.afinity.ui.components.ratings.MdbListRatingDisplay
import com.makd.afinity.ui.components.ratings.toDisplay
import com.makd.afinity.ui.item.ItemDetailUiState
import com.makd.afinity.ui.item.components.shared.MediaLogoHeader
import com.makd.afinity.ui.item.components.shared.MediaStreamBadges
import com.makd.afinity.ui.item.components.shared.MetadataDot
import com.makd.afinity.ui.item.components.shared.MetadataFlowRow
import com.makd.afinity.ui.item.components.shared.MetadataRow
import com.makd.afinity.ui.item.components.shared.MetadataText
import com.makd.afinity.ui.item.components.shared.MetadataTimeLeft
import com.makd.afinity.ui.item.components.shared.TaglineSection
import com.makd.afinity.ui.item.components.shared.getFormattedEndTime
import com.makd.afinity.ui.item.components.shared.orderedRatingsFor
import com.makd.afinity.ui.utils.episodeDesignatorWithTitle
import com.makd.afinity.ui.utils.htmlToAnnotatedString
import com.makd.afinity.ui.utils.tvFocusFill
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

internal val TvDetailHeaderTop = 24.dp

internal val TvDetailHeaderSpacing = 10.dp
internal val TvDetailLogoSize = DpSize(width = 460.dp, height = 110.dp)
private val SeasonLogoSize = DpSize(width = 300.dp, height = 72.dp)
private val OverviewMaxWidth = 560.dp
private val OverviewShape = RoundedCornerShape(8.dp)
private val EpisodeMetadataHeight = 24.dp
private const val OVERVIEW_LINES = 3
private const val TICKS_PER_MILLISECOND = 10_000L
private const val ELLIPSIS = "… "
private val HtmlTag = Regex("<(a |/a>|br|p|i>|b>)", RegexOption.IGNORE_CASE)

@Composable
internal fun TvDetailHeader(
    item: AfinityItem,
    uiState: ItemDetailUiState,
    selectedSourceId: String?,
    focusedEpisode: () -> AfinityEpisode?,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit,
) {
    DetailHeader(
        isLoaded = uiState.item != null,
        title = {
            MediaLogoHeader(
                item = item,
                isLandscape = true,
                showSeasonName = false,
                landscapeLogoSize = if (item is AfinitySeason) SeasonLogoSize else TvDetailLogoSize,
            )
        },
        modifier = modifier,
        spacing = TvDetailHeaderSpacing,
    ) {
        if (item is AfinitySeason) {
            SeasonOrEpisodeDetails(
                season = item,
                uiState = uiState,
                selectedSourceId = selectedSourceId,
                focusedEpisode = focusedEpisode,
            )
        } else {
            ItemDetails(item = item, uiState = uiState, selectedSourceId = selectedSourceId)
        }

        actions()
    }
}

@Composable
private fun ItemDetails(item: AfinityItem, uiState: ItemDetailUiState, selectedSourceId: String?) {
    val source =
        if (item is AfinityBoxSet) {
            null
        } else {
            item.sources.find { it.id == selectedSourceId } ?: item.sources.firstOrNull()
        }
    val ratings =
        remember(item, uiState.mdbRatings) {
            orderedRatingsFor(item, uiState.mdbRatings).mapNotNull { it.toDisplay() }
        }
    val badges = uiState.mdbRatingBadges
    val hasRatings = LocalShowRatings.current && (ratings.isNotEmpty() || badges.hasAny)

    MetadataRow(
        item = item,
        boxSetItems = uiState.boxSetItems,
        selectedSourceId = selectedSourceId,
        positionTicks = uiState.versionPositions[selectedSourceId] ?: item.playbackPositionTicks,
        resumeEpisode = uiState.nextEpisode,
        showStreamBadges = false,
        endsAtInline = true,
        inlineRatings =
            if (hasRatings && source == null) {
                { Ratings(ratings = ratings, badges = badges) }
            } else {
                null
            },
    )

    if (source != null) {
        MetadataFlowRow {
            if (hasRatings) Ratings(ratings = ratings, badges = badges)
            MediaStreamBadges(source = source)
        }
    }

    TaglineSection(item = item)

    if (item.overview.isNotBlank()) TvOverview(overview = item.overview)
}

@Composable
private fun SeasonOrEpisodeDetails(
    season: AfinitySeason,
    uiState: ItemDetailUiState,
    selectedSourceId: String?,
    focusedEpisode: () -> AfinityEpisode?,
) {
    val episode = focusedEpisode()
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().shownIf(episode == null),
            verticalArrangement = Arrangement.spacedBy(TvDetailHeaderSpacing),
        ) {
            HeaderTitle(text = season.name)
            ItemDetails(item = season, uiState = uiState, selectedSourceId = selectedSourceId)
        }
        EpisodeDetails(episode = episode, modifier = Modifier.shownIf(episode != null))
    }
}

private fun Modifier.shownIf(isShown: Boolean): Modifier =
    if (isShown) this else alpha(0f).clearAndSetSemantics {}

@Composable
private fun HeaderTitle(text: String) {
    Text(
        text = text,
        style =
            MaterialTheme.typography.titleLarge.copy(
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun EpisodeDetails(episode: AfinityEpisode?, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TvDetailHeaderSpacing),
    ) {
        HeaderTitle(
            text = if (episode == null) "" else episodeDesignatorWithTitle(episode, episode.name),
        )
        Row(
            modifier = Modifier.heightIn(min = EpisodeMetadataHeight),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (episode != null) EpisodeMetadata(episode)
        }
        Text(
            text = plainOverview(episode?.overview.orEmpty()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
            minLines = OVERVIEW_LINES,
            maxLines = OVERVIEW_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = OverviewMaxWidth),
        )
    }
}

@Composable
private fun EpisodeMetadata(episode: AfinityEpisode) {
    val context = LocalContext.current
    val runtimeTicks = episode.runtimeTicks
    val positionTicks = episode.playbackPositionTicks
    val isUnaired = episode.premiereDate?.isAfter(LocalDateTime.now()) == true
    val rating = episode.communityRating.takeIf { LocalShowRatings.current }
    val date = episode.premiereDate?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    var needsDot = false

    if (date != null) {
        MetadataText(
            if (isUnaired) stringResource(R.string.episode_airs_on_fmt, date) else date,
        )
        needsDot = true
    }
    if (episode.missing && !isUnaired) {
        if (needsDot) MetadataDot()
        MetadataText(stringResource(R.string.episode_missing))
        needsDot = true
    }
    if (runtimeTicks > 0) {
        if (needsDot) MetadataDot()
        MetadataText(formatRuntimeTicks(runtimeTicks))
        needsDot = true
    }
    if (rating != null) {
        if (needsDot) MetadataDot()
        TvRating(
            iconRes = R.drawable.ic_community_rating,
            sourceName = stringResource(R.string.cd_imdb),
            score = String.format(Locale.US, "%.1f", rating),
        )
        needsDot = true
    }
    if (episode.missing || runtimeTicks <= 0) return
    if (needsDot) MetadataDot()
    if (!episode.played && positionTicks in 1..<runtimeTicks) {
        MetadataTimeLeft(
            progress = positionTicks.toFloat() / runtimeTicks,
            remainingTicks = runtimeTicks - positionTicks,
        )
    } else {
        MetadataText(
            stringResource(
                R.string.meta_ends_at,
                getFormattedEndTime(context, runtimeTicks / TICKS_PER_MILLISECOND),
            ),
        )
    }
}

@Composable
private fun Ratings(ratings: List<MdbListRatingDisplay>, badges: MdbListRatingBadges) {
    if (badges.certifiedFresh) {
        TvRating(
            iconRes = R.drawable.ic_certified_fresh,
            sourceName = stringResource(R.string.rating_tomatometer),
            score = stringResource(R.string.rt_certified_fresh),
        )
    }
    if (badges.verifiedHot) {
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
private fun plainOverview(overview: String): String =
    remember(overview) {
        if (HtmlTag.containsMatchIn(overview)) htmlToAnnotatedString(overview).text.trim()
        else overview.trim()
    }

@Composable
internal fun TvOverview(overview: String, modifier: Modifier = Modifier) {
    val fullText = plainOverview(overview)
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
        modifier = modifier.widthIn(max = OverviewMaxWidth).then(expandModifier),
    )
}
