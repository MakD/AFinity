package com.makd.afinity.ui.item.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.common.DetailLayout
import com.makd.afinity.data.models.curated.CuratedList
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.extensions.thumbBlurHash
import com.makd.afinity.data.models.extensions.thumbImageUrl
import com.makd.afinity.data.models.mdblist.MdbListRating
import com.makd.afinity.data.models.mdblist.MdbListRatingBadges
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityChapter
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.getChapterImageUrl
import com.makd.afinity.data.models.tmdb.TmdbRegionProviders
import com.makd.afinity.data.models.tmdb.TmdbReview
import com.makd.afinity.data.models.wikidata.WikidataAwards
import com.makd.afinity.navigation.LocalShowChapters
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.formatClock
import com.makd.afinity.ui.components.formatClockTicks
import com.makd.afinity.ui.curated.CuratedListCardState
import com.makd.afinity.ui.item.components.shared.DetailSectionTitle
import com.makd.afinity.ui.item.components.shared.PlaybackSelection
import com.makd.afinity.ui.item.components.shared.baseMediaDetailItems
import com.makd.afinity.ui.item.components.shared.detailItem
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.landscapeWidth
import java.util.UUID

fun LazyListScope.movieDetailItems(
    item: AfinityMovie,
    chapters: List<AfinityChapter>,
    imageBase: String,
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
    parts: List<AfinityItem> = emptyList(),
    onSpecialFeatureClick: (AfinityItem) -> Unit,
    onPlayClick: (AfinityMovie, PlaybackSelection) -> Unit,
    onPartClick: (AfinityItem) -> Unit = {},
    onItemClick: (AfinityItem) -> Unit,
    onPersonClick: ((AfinityPerson) -> Unit)?,
    widthSizeClass: WindowWidthSizeClass,
    horizontalPadding: Dp,
    detailLayout: DetailLayout,
    selectedSourceId: String? = null,
    watchProviders: TmdbRegionProviders? = null,
    showExternalLinks: Boolean = true,
) {
    baseMediaDetailItems(
        item = item,
        selectedSourceId = selectedSourceId,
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
        if (parts.isNotEmpty()) {
            detailItem("parts", horizontalPadding) {
                PartsSection(
                    parts = parts,
                    onPartClick = onPartClick,
                    widthSizeClass = widthSizeClass,
                )
            }
        }

        if (chapters.isNotEmpty()) {
            detailItem("chapters", horizontalPadding) {
                ChaptersSection(
                    chapters = chapters,
                    itemId = item.id,
                    imageBase = imageBase,
                    onChapterClick = { startPositionMs ->
                        val source =
                            item.sources.firstOrNull { it.id == selectedSourceId }
                                ?: item.sources.firstOrNull()
                        onPlayClick(
                            item,
                            PlaybackSelection(
                                mediaSourceId = source?.id ?: "",
                                audioStreamIndex = null,
                                subtitleStreamIndex = null,
                                videoStreamIndex =
                                    source
                                        ?.mediaStreams
                                        ?.firstOrNull {
                                            it.type ==
                                                org.jellyfin.sdk.model.api.MediaStreamType.VIDEO
                                        }
                                        ?.index ?: 0,
                                startPositionMs = startPositionMs,
                                explicitStart = true,
                            ),
                        )
                    },
                    widthSizeClass = widthSizeClass,
                )
            }
        }
    }
}

@Composable
internal fun PartsSection(
    parts: List<AfinityItem>,
    onPartClick: (AfinityItem) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
) {
    val cardWidth = widthSizeClass.landscapeWidth
    val fixedRowHeight =
        CardDimensions.rowHeight(
            cardWidth,
            CardDimensions.ASPECT_RATIO_LANDSCAPE,
            titleHeight = CardDimensions.titleLines(2),
            metadataHeight = 0.dp,
        )

    Column(verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap)) {
        DetailSectionTitle(text = stringResource(R.string.parts_title))

        CardRow(modifier = Modifier.height(fixedRowHeight)) {
            itemsIndexed(parts, key = { _, part -> part.id }) { index, part ->
                PartCard(
                    part = part,
                    partNumber = index + 1,
                    totalParts = parts.size,
                    onClick = { onPartClick(part) },
                    cardWidth = cardWidth,
                )
            }
        }
    }
}

@Composable
private fun PartCard(
    part: AfinityItem,
    partNumber: Int,
    totalParts: Int,
    onClick: () -> Unit,
    cardWidth: Dp,
) {
    MediaThumbnailCard(
        imageUrl = part.images.thumbImageUrl ?: part.images.primaryImageUrl,
        contentDescription = part.name,
        title = part.name,
        onClick = onClick,
        cardWidth = cardWidth,
        blurHash = part.images.thumbBlurHash ?: part.images.primaryBlurHash,
    ) {
        Surface(
            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
            color = Color.Black.copy(alpha = 0.75f),
            shape = RoundedCornerShape(4.dp),
        ) {
            Text(
                text = stringResource(R.string.meta_part_of_fmt, partNumber, totalParts),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }

        if (part.runtimeTicks > 0) {
            Surface(
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                color = Color.Black.copy(alpha = 0.75f),
                shape = RoundedCornerShape(4.dp),
            ) {
                Text(
                    text = formatClockTicks(part.runtimeTicks),
                    style =
                        MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun MediaThumbnailCard(
    imageUrl: String?,
    contentDescription: String?,
    title: String,
    onClick: () -> Unit,
    cardWidth: Dp,
    blurHash: String? = null,
    badges: @Composable BoxScope.() -> Unit = {},
) {
    Column(modifier = Modifier.width(cardWidth), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            shape = RoundedCornerShape(8.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            Box(
                modifier =
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                AsyncImage(
                    imageUrl = imageUrl,
                    contentDescription = contentDescription,
                    targetWidth = cardWidth,
                    targetHeight = cardWidth * 9f / 16f,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    blurHash = blurHash,
                )
                badges()
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ChaptersSection(
    chapters: List<AfinityChapter>,
    itemId: UUID,
    imageBase: String,
    onChapterClick: (Long) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
) {
    if (!LocalShowChapters.current) return

    val cardWidth = widthSizeClass.landscapeWidth
    val fixedRowHeight =
        CardDimensions.rowHeight(
            cardWidth,
            CardDimensions.ASPECT_RATIO_LANDSCAPE,
            titleHeight = CardDimensions.titleLines(2),
            metadataHeight = 0.dp,
        )

    Column(verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap)) {
        DetailSectionTitle(text = stringResource(R.string.chapters_title))

        CardRow(modifier = Modifier.height(fixedRowHeight)) {
            itemsIndexed(chapters, key = { index, chapter -> "${chapter.startPosition}_$index" }) {
                index,
                chapter ->
                ChapterCard(
                    chapter = chapter,
                    index = index,
                    itemId = itemId,
                    imageBase = imageBase,
                    onClick = { onChapterClick(chapter.startPosition) },
                    cardWidth = cardWidth,
                )
            }
        }
    }
}

@Composable
internal fun ChapterCard(
    chapter: AfinityChapter,
    index: Int,
    itemId: UUID,
    imageBase: String,
    onClick: () -> Unit,
    cardWidth: Dp,
) {
    val title = chapter.name ?: stringResource(R.string.chapter_number_fmt, index + 1)
    MediaThumbnailCard(
        imageUrl = chapter.getChapterImageUrl(imageBase, itemId),
        contentDescription = title,
        title = title,
        onClick = onClick,
        cardWidth = cardWidth,
    ) {
        Surface(
            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
            color = Color.Black.copy(alpha = 0.75f),
            shape = RoundedCornerShape(4.dp),
        ) {
            Text(
                text = formatClock(chapter.startPosition),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }
    }
}
