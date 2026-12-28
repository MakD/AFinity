package com.makd.afinity.ui.item.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.makd.afinity.R
import com.makd.afinity.data.models.common.DetailLayout
import com.makd.afinity.data.models.curated.CuratedList
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.extensions.showPrimaryImageUrl
import com.makd.afinity.data.models.jellyseerr.SeerrSeasonEntry
import com.makd.afinity.data.models.mdblist.MdbListRating
import com.makd.afinity.data.models.mdblist.MdbListRatingBadges
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.tmdb.TmdbRegionProviders
import com.makd.afinity.data.models.tmdb.TmdbReview
import com.makd.afinity.data.models.wikidata.WikidataAwards
import com.makd.afinity.navigation.LocalShowEpisodeCounts
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.MediaCountBadge
import com.makd.afinity.ui.components.PlayedBadge
import com.makd.afinity.ui.curated.CuratedListCardState
import com.makd.afinity.ui.item.MissingSeasons
import com.makd.afinity.ui.item.SeasonRowEntry
import com.makd.afinity.ui.item.components.shared.DetailSectionTitle
import com.makd.afinity.ui.item.components.shared.NextUpSection
import com.makd.afinity.ui.item.components.shared.SeasonPosterCard
import com.makd.afinity.ui.item.components.shared.baseMediaDetailItems
import com.makd.afinity.ui.item.components.shared.detailItem
import com.makd.afinity.ui.item.seasonRowEntries
import com.makd.afinity.ui.requests.SeerrSeasonPill
import com.makd.afinity.ui.requests.posterUrl
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.portraitWidth
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

fun LazyListScope.seriesDetailItems(
    item: AfinityShow,
    seasons: List<AfinitySeason>,
    missingSeasons: MissingSeasons?,
    nextEpisode: AfinityEpisode?,
    specialFeatures: List<AfinityItem>,
    containingBoxSets: List<AfinityBoxSet>,
    curatedLists: List<CuratedListCardState>,
    onCuratedListClick: (CuratedList) -> Unit,
    tmdbReviews: List<TmdbReview> = emptyList(),
    mdbRatings: List<MdbListRating> = emptyList(),
    mdbRatingBadges: MdbListRatingBadges = MdbListRatingBadges(),
    omdbAwards: String? = null,
    wikidataAwards: WikidataAwards? = null,
    isRatingsFromCache: Boolean = false,
    onEpisodeClick: (AfinityEpisode) -> Unit,
    onEpisodeMoreClick: (AfinityEpisode) -> Unit,
    onSpecialFeatureClick: (AfinityItem) -> Unit,
    onItemClick: (AfinityItem) -> Unit,
    onSeasonClick: (AfinitySeason) -> Unit,
    onPersonClick: ((AfinityPerson) -> Unit)?,
    widthSizeClass: WindowWidthSizeClass,
    horizontalPadding: Dp,
    detailLayout: DetailLayout,
    watchProviders: TmdbRegionProviders? = null,
    showExternalLinks: Boolean = true,
) {
    baseMediaDetailItems(
        item = item,
        watchProviders = watchProviders,
        showExternalLinks = showExternalLinks,
        specialFeatures = specialFeatures,
        containingBoxSets = containingBoxSets,
        curatedLists = curatedLists,
        onCuratedListClick = onCuratedListClick,
        tmdbReviews = tmdbReviews,
        mdbRatings = mdbRatings,
        mdbRatingBadges = mdbRatingBadges,
        omdbAwards = omdbAwards,
        wikidataAwards = wikidataAwards,
        isRatingsFromCache = isRatingsFromCache,
        onSpecialFeatureClick = onSpecialFeatureClick,
        onBoxSetClick = onItemClick,
        onPersonClick = onPersonClick,
        widthSizeClass = widthSizeClass,
        horizontalPadding = horizontalPadding,
        detailLayout = detailLayout,
    ) {
        if (nextEpisode != null) {
            detailItem("next_up", horizontalPadding) {
                NextUpSection(
                    episode = nextEpisode,
                    onEpisodeClick = onEpisodeClick,
                    widthSizeClass = widthSizeClass,
                    onEpisodeMoreClick = onEpisodeMoreClick,
                )
            }
        }

        if (seasons.isNotEmpty()) {
            detailItem("seasons", horizontalPadding) {
                SeasonsSection(
                    seasons = seasons,
                    missingSeasons = missingSeasons,
                    onSeasonClick = onSeasonClick,
                    widthSizeClass = widthSizeClass,
                )
            }
        }
    }
}

@Composable
internal fun SeasonsSection(
    seasons: List<AfinitySeason>,
    missingSeasons: MissingSeasons?,
    onSeasonClick: (AfinitySeason) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
) {
    val entries =
        remember(seasons, missingSeasons?.seasons) {
            seasonRowEntries(seasons, missingSeasons?.seasons.orEmpty())
        }

    Column(verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap)) {
        DetailSectionTitle(text = stringResource(R.string.seasons_title))

        val cardWidth = widthSizeClass.portraitWidth
        val fixedRowHeight =
            CardDimensions.rowHeight(
                cardWidth,
                CardDimensions.ASPECT_RATIO_PORTRAIT,
                titleHeight = CardDimensions.textHeight(MaterialTheme.typography.bodySmall),
            )

        CardRow(modifier = Modifier.height(fixedRowHeight)) {
            items(entries, key = { it.key }) { entry ->
                when (entry) {
                    is SeasonRowEntry.Library ->
                        SeasonCard(
                            season = entry.season,
                            onClick = { onSeasonClick(entry.season) },
                            cardWidth = cardWidth,
                        )
                    is SeasonRowEntry.Seerr ->
                        MissingSeasonCard(
                            season = entry.season,
                            showPosterUrl = missingSeasons?.showPosterUrl,
                            onClick = { missingSeasons?.onClick?.invoke(entry.season) },
                            cardWidth = cardWidth,
                        )
                }
            }
        }
    }
}

@Composable
internal fun SeasonCard(season: AfinitySeason, onClick: () -> Unit, cardWidth: Dp) {
    SeasonPosterCard(
        name = season.name,
        imageUrl = season.images.primaryImageUrl ?: season.images.showPrimaryImageUrl,
        blurHash = season.images.primaryBlurHash ?: season.images.showPrimaryImageBlurHash,
        subtitle =
            if (season.missing) {
                seasonDateText(season.premiereDate?.toLocalDate(), season.productionYear)
            } else {
                season.productionYear?.toString()
            },
        cardWidth = cardWidth,
        onClick = onClick,
        isMissing = season.missing,
    ) {
        if (season.missing) return@SeasonPosterCard
        if (season.played) {
            PlayedBadge(modifier = Modifier.align(Alignment.TopEnd))
        } else if (LocalShowEpisodeCounts.current) {
            season.unplayedItemCount?.let { unwatchedCount ->
                if (unwatchedCount > 0) {
                    MediaCountBadge(
                        text =
                            if (unwatchedCount > 99)
                                stringResource(R.string.home_episode_count_plus)
                            else
                                stringResource(
                                    R.string.home_episode_count_fmt,
                                    unwatchedCount,
                                ),
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
            }
        }
    }
}

@Composable
private fun MissingSeasonCard(
    season: SeerrSeasonEntry,
    showPosterUrl: String?,
    onClick: () -> Unit,
    cardWidth: Dp,
) {
    val airDate =
        remember(season.airDate) {
            season.airDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        }
    SeasonPosterCard(
        name =
            season.name?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.seerr_season_fmt, season.seasonNumber),
        imageUrl = season.posterUrl(showPosterUrl),
        blurHash = null,
        subtitle = seasonDateText(airDate, airDate?.year),
        cardWidth = cardWidth,
        onClick = onClick,
        isMissing = true,
    ) {
        SeerrSeasonPill(season = season, modifier = Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun seasonDateText(date: LocalDate?, year: Int?): String? =
    if (date != null && date.isAfter(LocalDate.now())) {
        stringResource(
            R.string.season_starts_fmt,
            date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
        )
    } else {
        year?.toString()
    }
