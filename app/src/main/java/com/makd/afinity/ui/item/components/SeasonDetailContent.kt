package com.makd.afinity.ui.item.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import com.makd.afinity.R
import com.makd.afinity.data.models.common.DetailLayout
import com.makd.afinity.data.models.common.EpisodeLayout
import com.makd.afinity.data.models.mdblist.MdbListRating
import com.makd.afinity.data.models.mdblist.MdbListRatingBadges
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.tmdb.TmdbReview
import com.makd.afinity.data.models.wikidata.WikidataAwards
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.ContinueWatchingCard
import com.makd.afinity.ui.components.EpisodeListCard
import com.makd.afinity.ui.components.EpisodeListCardSkeleton
import com.makd.afinity.ui.home.components.MediaRowSkeleton
import com.makd.afinity.ui.item.components.shared.DetailItemBox
import com.makd.afinity.ui.item.components.shared.DetailSectionTitle
import com.makd.afinity.ui.item.components.shared.baseMediaDetailItems
import com.makd.afinity.ui.item.components.shared.detailItem
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.landscapeWidth
import com.makd.afinity.ui.theme.CardDimensions.scaledLandscapeWidth
import java.util.UUID

fun LazyListScope.seasonDetailItems(
    season: AfinitySeason,
    lazyEpisodeItems: LazyPagingItems<AfinityEpisode>?,
    episodeLayout: EpisodeLayout,
    specialFeatures: List<AfinityItem>,
    containingBoxSets: List<AfinityBoxSet>,
    tmdbReviews: List<TmdbReview> = emptyList(),
    mdbRatings: List<MdbListRating> = emptyList(),
    mdbRatingBadges: MdbListRatingBadges = MdbListRatingBadges(),
    wikidataAwards: WikidataAwards? = null,
    isRatingsFromCache: Boolean = false,
    onEpisodeClick: (AfinityEpisode) -> Unit,
    onSpecialFeatureClick: (AfinityItem) -> Unit,
    onItemClick: (AfinityItem) -> Unit,
    onPersonClick: ((String) -> Unit)?,
    widthSizeClass: WindowWidthSizeClass,
    horizontalPadding: Dp,
    detailLayout: DetailLayout,
    showExternalLinks: Boolean = true,
) {
    baseMediaDetailItems(
        item = season,
        showExternalLinks = showExternalLinks,
        specialFeatures = specialFeatures,
        containingBoxSets = containingBoxSets,
        tmdbReviews = tmdbReviews,
        mdbRatings = mdbRatings,
        mdbRatingBadges = mdbRatingBadges,
        wikidataAwards = wikidataAwards,
        isRatingsFromCache = isRatingsFromCache,
        onSpecialFeatureClick = onSpecialFeatureClick,
        onBoxSetClick = onItemClick,
        onPersonClick =
            onPersonClick?.let { click -> { personId: UUID -> click(personId.toString()) } },
        widthSizeClass = widthSizeClass,
        horizontalPadding = horizontalPadding,
        detailLayout = detailLayout,
    ) {
        if (lazyEpisodeItems != null) {
            episodesItems(
                lazyEpisodeItems = lazyEpisodeItems,
                skeletonCount = season.episodeSkeletonCount(),
                onEpisodeClick = onEpisodeClick,
                layout = episodeLayout,
                widthSizeClass = widthSizeClass,
                horizontalPadding = horizontalPadding,
            )
        }
    }
}

private val EpisodesInnerGap = 12.dp
private const val MaxEpisodeSkeletons = 10
private const val DefaultEpisodeSkeletons = 6

internal fun AfinitySeason.episodeSkeletonCount(): Int =
    episodeCount?.coerceIn(1, MaxEpisodeSkeletons) ?: DefaultEpisodeSkeletons

internal fun LazyListScope.episodesItems(
    lazyEpisodeItems: LazyPagingItems<AfinityEpisode>,
    skeletonCount: Int,
    onEpisodeClick: (AfinityEpisode) -> Unit,
    layout: EpisodeLayout,
    widthSizeClass: WindowWidthSizeClass,
    horizontalPadding: Dp,
    startEpisodeId: UUID? = null,
) {
    detailItem("episodes_header", horizontalPadding) {
        DetailSectionTitle(text = stringResource(R.string.season_episodes_title))
    }

    val showSkeleton =
        lazyEpisodeItems.loadState.refresh is LoadState.Loading && lazyEpisodeItems.itemCount == 0

    when (layout) {
        EpisodeLayout.HORIZONTAL -> {
            detailItem("episodes_row", horizontalPadding, gap = EpisodesInnerGap) {
                val cardWidth = widthSizeClass.landscapeWidth
                if (showSkeleton) {
                    MediaRowSkeleton(
                        cardWidth = cardWidth,
                        height =
                            CardDimensions.rowHeight(
                                cardWidth,
                                CardDimensions.ASPECT_RATIO_LANDSCAPE,
                            ),
                        itemCount = skeletonCount,
                        aspectRatio = CardDimensions.ASPECT_RATIO_LANDSCAPE,
                    )
                } else {
                    HorizontalEpisodesList(
                        lazyEpisodeItems = lazyEpisodeItems,
                        onEpisodeClick = onEpisodeClick,
                        cardWidth = cardWidth,
                        startEpisodeId = startEpisodeId,
                    )
                }
            }
        }

        EpisodeLayout.VERTICAL -> {
            if (showSkeleton) {
                items(
                    count = skeletonCount,
                    key = { "episode_skeleton_$it" },
                    contentType = { "episode_skeleton" },
                ) { index ->
                    DetailItemBox(
                        horizontalPadding = horizontalPadding,
                        gap = if (index == 0) EpisodesInnerGap else 0.dp,
                    ) {
                        EpisodeListCardSkeleton(
                            thumbnailWidth = widthSizeClass.scaledLandscapeWidth,
                        )
                    }
                }
            }
            items(
                count = lazyEpisodeItems.itemCount,
                key = lazyEpisodeItems.itemKey { "episode_${it.id}" },
                contentType = lazyEpisodeItems.itemContentType { "episode" },
            ) { index ->
                DetailItemBox(
                    horizontalPadding = horizontalPadding,
                    gap = if (index == 0) EpisodesInnerGap else 0.dp,
                ) {
                    lazyEpisodeItems[index]?.let { episode ->
                        EpisodeListCard(
                            item = episode,
                            onClick = { onEpisodeClick(episode) },
                            thumbnailWidth = widthSizeClass.scaledLandscapeWidth,
                        )
                    }
                }
            }
        }
    }

    if (lazyEpisodeItems.loadState.append is LoadState.Loading) {
        detailItem("episodes_loading", horizontalPadding, gap = EpisodesInnerGap) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(32.dp))
            }
        }
    }
}

@Composable
private fun HorizontalEpisodesList(
    lazyEpisodeItems: LazyPagingItems<AfinityEpisode>,
    onEpisodeClick: (AfinityEpisode) -> Unit,
    cardWidth: Dp,
    startEpisodeId: UUID?,
) {
    val fixedRowHeight = CardDimensions.rowHeight(cardWidth, CardDimensions.ASPECT_RATIO_LANDSCAPE)
    val rowState = rememberLazyListState()
    var isAtStartEpisode by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(startEpisodeId, lazyEpisodeItems.itemCount) {
        if (isAtStartEpisode || startEpisodeId == null) return@LaunchedEffect
        val index = lazyEpisodeItems.itemSnapshotList.indexOfFirst { it?.id == startEpisodeId }
        if (index < 0) return@LaunchedEffect
        if (!rowState.canScrollBackward) rowState.scrollToItem(index)
        isAtStartEpisode = true
    }

    CardRow(modifier = Modifier.height(fixedRowHeight), state = rowState) {
        items(
            count = lazyEpisodeItems.itemCount,
            key = lazyEpisodeItems.itemKey { it.id },
        ) { index ->
            lazyEpisodeItems[index]?.let { episode ->
                ContinueWatchingCard(
                    item = episode,
                    onClick = { onEpisodeClick(episode) },
                    modifier = Modifier.width(cardWidth),
                    cardWidth = cardWidth,
                )
            }
        }
    }
}
