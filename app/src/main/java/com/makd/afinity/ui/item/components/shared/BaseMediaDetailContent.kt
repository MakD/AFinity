package com.makd.afinity.ui.item.components.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.models.common.DetailLayout
import com.makd.afinity.data.models.curated.CuratedList
import com.makd.afinity.data.models.mdblist.MdbListRating
import com.makd.afinity.data.models.mdblist.MdbListRatingBadges
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.tmdb.TmdbRegionProviders
import com.makd.afinity.data.models.tmdb.TmdbReview
import com.makd.afinity.data.models.wikidata.WikidataAwards
import com.makd.afinity.navigation.LocalShowAwards
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.ratings.communityRatingOf
import com.makd.afinity.ui.components.ratings.criticRatingOf
import com.makd.afinity.ui.components.ratings.displayPriority
import com.makd.afinity.ui.components.ratings.excludingSupersededBy
import com.makd.afinity.ui.components.ratings.toDisplay
import com.makd.afinity.ui.curated.CuratedListCardState
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.isDarkSurface

fun LazyListScope.baseMediaDetailItems(
    item: AfinityItem,
    specialFeatures: List<AfinityItem>,
    containingBoxSets: List<AfinityBoxSet>,
    curatedLists: List<CuratedListCardState> = emptyList(),
    onCuratedListClick: (CuratedList) -> Unit = {},
    tmdbReviews: List<TmdbReview>,
    mdbRatings: List<MdbListRating> = emptyList(),
    mdbRatingBadges: MdbListRatingBadges = MdbListRatingBadges(),
    omdbAwards: String? = null,
    wikidataAwards: WikidataAwards? = null,
    isRatingsFromCache: Boolean = false,
    onSpecialFeatureClick: (AfinityItem) -> Unit,
    onBoxSetClick: (AfinityBoxSet) -> Unit,
    onPersonClick: ((AfinityPerson) -> Unit)?,
    widthSizeClass: WindowWidthSizeClass,
    horizontalPadding: Dp,
    detailLayout: DetailLayout,
    selectedSourceId: String? = null,
    watchProviders: TmdbRegionProviders? = null,
    showExternalLinks: Boolean = true,
    typeSpecificItems: LazyListScope.() -> Unit,
) {
    detailItem("tagline", horizontalPadding) { TaglineSection(item = item) }
    detailItem("overview", horizontalPadding) { OverviewSection(item = item) }

    when (detailLayout) {
        DetailLayout.CLASSIC -> {
            if (showExternalLinks) {
                detailItem("external_links", horizontalPadding) {
                    ExternalLinksSection(item = item)
                }
            }

            detailItem("director", horizontalPadding) { DirectorSection(item = item) }
            detailItem("writer", horizontalPadding) { WriterSection(item = item) }
            detailItem("producer", horizontalPadding) { ProducerSection(item = item) }

            detailItem("language_flags", horizontalPadding) {
                MediaLanguageFlagsSection(item = item, selectedSourceId = selectedSourceId)
            }

            typeSpecificItems()
        }

        DetailLayout.MODERN -> {
            typeSpecificItems()

            detailItem("facts", horizontalPadding) {
                DetailFactsPanel(
                    item = item,
                    selectedSourceId = selectedSourceId,
                    showExternalLinks = showExternalLinks,
                )
            }
        }
    }

    detailItem("cast", horizontalPadding) {
        CastSection(item = item, onPersonClick = onPersonClick, widthSizeClass = widthSizeClass)
    }

    detailItem("guest_stars", horizontalPadding) {
        GuestStarSection(
            item = item,
            onPersonClick = onPersonClick,
            widthSizeClass = widthSizeClass,
        )
    }

    when (detailLayout) {
        DetailLayout.CLASSIC -> {
            detailItem("awards", horizontalPadding) {
                if (LocalShowAwards.current) {
                    val headline = awardsHeadlineFor(omdbAwards, wikidataAwards)

                    Column(verticalArrangement = Arrangement.spacedBy(DetailSectionGap)) {
                        if (headline != null) {
                            AwardBanner(headline = headline, isFromCache = isRatingsFromCache)
                        }

                        if (wikidataAwards != null) {
                            WikidataAwardsSection(
                                awards = wikidataAwards,
                                style = AwardsSectionStyle.COLLAPSED_BAR,
                            )
                        }
                    }
                }
            }

            if (watchProviders != null && watchProviders.hasAny) {
                detailItem("where_to_watch", horizontalPadding) {
                    WhereToWatchSection(providers = watchProviders)
                }
            }

            detailItem("ratings", horizontalPadding) {
                if (LocalShowRatings.current) {
                    RatingsAndReviews(
                        item = item,
                        mdbRatings = mdbRatings,
                        mdbRatingBadges = mdbRatingBadges,
                        tmdbReviews = tmdbReviews,
                        isRatingsFromCache = isRatingsFromCache,
                    )
                }
            }
        }

        DetailLayout.MODERN -> {
            detailItem("awards", horizontalPadding) {
                if (LocalShowAwards.current) {
                    AwardsHeadlineBar(
                        headline = awardsHeadlineFor(omdbAwards, wikidataAwards),
                        awards = wikidataAwards,
                    )
                }
            }

            detailItem("reviews", horizontalPadding) {
                if (LocalShowRatings.current && tmdbReviews.isNotEmpty()) {
                    ReviewsSection(reviews = tmdbReviews)
                }
            }
        }
    }

    detailItem("special_features", horizontalPadding) {
        SpecialFeaturesSection(
            specialFeatures = specialFeatures,
            onItemClick = onSpecialFeatureClick,
            widthSizeClass = widthSizeClass,
        )
    }

    detailItem("in_collections", horizontalPadding) {
        InCollectionsSection(
            boxSets = containingBoxSets,
            onBoxSetClick = onBoxSetClick,
            curatedLists = curatedLists,
            onCuratedListClick = onCuratedListClick,
            widthSizeClass = widthSizeClass,
        )
    }
}

@Composable
internal fun awardsHeadlineFor(omdbAwards: String?, wikidataAwards: WikidataAwards?): String? {
    val omdbHeadline = omdbAwardsHeadline(omdbAwards)
    return if (omdbHeadline == null && wikidataAwards != null) {
        derivedAwardsHeadline(wikidataAwards)
    } else {
        omdbHeadline
    }
}

internal fun orderedRatingsFor(
    item: AfinityItem,
    mdbRatings: List<MdbListRating>,
): List<MdbListRating> {
    val communityRating =
        when (item) {
            is AfinityMovie -> item.communityRating
            is AfinityShow -> item.communityRating
            is AfinityBoxSet -> item.communityRating
            is AfinityMusicVideo -> item.communityRating
            else -> null
        }

    val criticRating =
        when (item) {
            is AfinityMovie -> item.criticRating
            is AfinityMusicVideo -> item.criticRating
            else -> null
        }

    return listOfNotNull(communityRatingOf(communityRating), criticRatingOf(criticRating)) +
        mdbRatings.excludingSupersededBy(criticRating).sortedBy { it.displayPriority() }
}

@Composable
private fun RatingsAndReviews(
    item: AfinityItem,
    mdbRatings: List<MdbListRating>,
    mdbRatingBadges: MdbListRatingBadges,
    tmdbReviews: List<TmdbReview>,
    isRatingsFromCache: Boolean,
) {
    RatingsAndReviews(
        orderedRatings = orderedRatingsFor(item, mdbRatings),
        mdbRatingBadges = mdbRatingBadges,
        tmdbReviews = tmdbReviews,
        isRatingsFromCache = isRatingsFromCache,
    )
}

@Composable
fun RatingsAndReviews(
    orderedRatings: List<MdbListRating>,
    mdbRatingBadges: MdbListRatingBadges = MdbListRatingBadges(),
    tmdbReviews: List<TmdbReview> = emptyList(),
    isRatingsFromCache: Boolean = false,
) {
    val hasRatings = mdbRatingBadges.hasAny || orderedRatings.isNotEmpty()
    val hasReviews = tmdbReviews.isNotEmpty()

    if (!hasRatings && !hasReviews) return

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(DetailSectionGap),
    ) {
        if (hasRatings) {
            Column(verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap)) {
                DetailSectionTitle(text = stringResource(R.string.section_ratings))

                AnimatedVisibility(
                    visible = true,
                    enter = if (isRatingsFromCache) EnterTransition.None else fadeIn(tween(500)),
                ) {
                    CardRow(modifier = Modifier.fillMaxWidth()) {
                        if (mdbRatingBadges.certifiedFresh) {
                            item {
                                BadgeCard(
                                    sourceName = stringResource(R.string.rating_tomatometer),
                                    iconRes = R.drawable.ic_certified_fresh,
                                    label = stringResource(R.string.rt_certified_fresh),
                                    stampColors = CertifiedFreshStamp,
                                )
                            }
                        }

                        if (mdbRatingBadges.verifiedHot) {
                            item {
                                BadgeCard(
                                    sourceName = stringResource(R.string.rating_popcornmeter),
                                    iconRes = R.drawable.ic_verified_hot,
                                    label = stringResource(R.string.rt_verified_hot),
                                    stampColors = VerifiedHotStamp,
                                )
                            }
                        }

                        items(orderedRatings) { rating ->
                            val display = rating.toDisplay() ?: return@items

                            Scorecard(
                                sourceName = display.sourceName,
                                iconRes = display.iconRes,
                                score = display.score,
                                subtext = display.resolvedSubtext(),
                            )
                        }
                    }
                }
            }
        }
        if (hasReviews) {
            ReviewsSection(reviews = tmdbReviews)
        }
    }
}

@Composable
private fun AwardBanner(headline: String, isFromCache: Boolean) {
    val mainHighlight = headline
    val goldAccent = AwardGold

    AnimatedVisibility(
        visible = true,
        enter = if (isFromCache) EnterTransition.None else fadeIn(tween(500)),
        modifier = Modifier.padding(vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_laurel),
                contentDescription = null,
                tint = goldAccent,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = mainHighlight.uppercase(),
                style =
                    MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                    ),
                color = goldAccent,
                modifier = Modifier.padding(horizontal = 16.dp).weight(1f, fill = false),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                painter = painterResource(id = R.drawable.ic_laurel),
                contentDescription = null,
                tint = goldAccent,
                modifier = Modifier.size(36.dp),
            )
        }
    }
}

@Composable
private fun BadgeCard(
    sourceName: String,
    iconRes: Int,
    label: String,
    stampColors: RatingStampColors,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = stampColors.fill.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, stampColors.fill.copy(alpha = 0.35f)),
        modifier =
            Modifier.width(CardDimensions.ratingTileWidth).height(CardDimensions.ratingTileHeight),
    ) {
        val parts = label.split(" ", limit = 2)
        val status = if (parts.size > 1) parts[0] else ""
        val rating = if (parts.size > 1) parts[1] else label
        val isDark = isDarkSurface()
        val labelColor =
            if (isDark) stampColors.tileLabel else MaterialTheme.colorScheme.onSurfaceVariant
        val valueColor = if (isDark) Color.White else MaterialTheme.colorScheme.onBackground

        Box {
            if (status.isNotEmpty()) {
                RatingStamp(
                    text = status,
                    colors = stampColors,
                    modifier =
                        Modifier.align(Alignment.CenterEnd)
                            .offset(x = 28.dp, y = 6.dp)
                            .size(118.dp)
                            .graphicsLayer {
                                rotationZ = -14f
                                alpha = 0.32f
                            },
                )
            }

            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = sourceName,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = sourceName,
                        style =
                            MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = rating,
                    style =
                        MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = valueColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.semantics { contentDescription = label },
                )
            }
        }
    }
}

@Composable
private fun Scorecard(sourceName: String, iconRes: Int?, score: String, subtext: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)),
        modifier =
            Modifier.width(CardDimensions.ratingTileWidth).height(CardDimensions.ratingTileHeight),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (iconRes != null) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = sourceName,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = sourceName,
                    style =
                        MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = score,
                    style =
                        MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = subtext,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
