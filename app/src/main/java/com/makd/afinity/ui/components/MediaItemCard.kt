package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.common.CardSize
import com.makd.afinity.data.models.extensions.backdropBlurHash
import com.makd.afinity.data.models.extensions.backdropImageUrl
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideoPlaylist
import com.makd.afinity.navigation.LocalShowEpisodeCounts
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.preview.CardSizePreviewProvider
import com.makd.afinity.ui.preview.FontScalePreviews
import com.makd.afinity.ui.preview.PreviewCardRow
import com.makd.afinity.ui.preview.PreviewData
import com.makd.afinity.ui.preview.PreviewHost
import com.makd.afinity.ui.preview.StressPreviews
import com.makd.afinity.ui.preview.WidthPreviews
import com.makd.afinity.ui.theme.CardDimensions

fun AfinityItem.hasCardMetadata(showRatings: Boolean): Boolean {
    val year =
        when (this) {
            is AfinityMovie -> productionYear
            is AfinityShow -> productionYear
            else -> null
        }
    if (year != null) return true
    if (!showRatings) return false
    val communityRating =
        when (this) {
            is AfinityMovie -> communityRating
            is AfinityShow -> communityRating
            else -> null
        }
    if (communityRating != null) return true
    return this is AfinityMovie && criticRating != null
}

@Composable
@ReadOnlyComposable
fun mediaItemRowHeight(items: List<AfinityItem>, cardWidth: Dp, aspectRatio: Float): Dp {
    val hasSecondLine = items.any {
        it is AfinityMovie || it is AfinityShow || it is AfinityEpisode
    }
    return CardDimensions.rowHeight(
        cardWidth,
        aspectRatio,
        metadataHeight = if (hasSecondLine) CardDimensions.metadataLine else 0.dp,
    )
}

@Composable
fun MediaItemCard(
    item: AfinityItem,
    onClick: () -> Unit,
    cardWidth: Dp,
    modifier: Modifier = Modifier,
    isUnavailable: Boolean = false,
    aspectRatio: Float = CardDimensions.ASPECT_RATIO_PORTRAIT,
    subtitle: String? = null,
) {
    val effectiveAspectRatio =
        if (item is AfinityVideoPlaylist) CardDimensions.ASPECT_RATIO_SQUARE else aspectRatio

    val badgeWidth = cardWidth.takeIf { modifier === Modifier }

    Column(modifier = modifier.width(cardWidth)) {
        ItemCard(
            item = item,
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().aspectRatio(effectiveAspectRatio),
            colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val imageUrl = item.images.primaryImageUrl ?: item.images.backdropImageUrl
                val shouldBlur = shouldBlurEpisode(item, imageUrl)
                AsyncImage(
                    imageUrl = imageUrl,
                    contentDescription = item.name,
                    blurHash = item.images.primaryBlurHash ?: item.images.backdropBlurHash,
                    targetWidth = cardWidth,
                    targetHeight = cardWidth / effectiveAspectRatio,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier.fillMaxSize()
                            .episodeBlur(shouldBlur)
                            .alpha(if (isUnavailable) 0.4f else 1f),
                    softwareBlurFraction = episodeSoftwareBlur(shouldBlur, cardWidth),
                )

                if (isUnavailable) {
                    UnavailableBadge(
                        modifier = Modifier.align(Alignment.TopStart),
                        cardWidth = badgeWidth,
                    )
                }

                val visuallyPlayed = item.played
                val showEpisodeCounts = LocalShowEpisodeCounts.current

                when {
                    visuallyPlayed -> {
                        PlayedBadge(
                            modifier = Modifier.align(Alignment.TopEnd),
                            cardWidth = badgeWidth,
                        )
                    }

                    showEpisodeCounts && (item is AfinityShow || item is AfinitySeason) -> {
                        val displayCount =
                            when (item) {
                                is AfinityShow -> item.unplayedItemCount ?: item.episodeCount
                                is AfinitySeason -> item.unplayedItemCount ?: item.episodeCount
                                else -> 0
                            }

                        displayCount?.let { count ->
                            if (count > 0) {
                                MediaCountBadge(
                                    text =
                                        if (count > 99)
                                            stringResource(R.string.home_episode_count_plus)
                                        else stringResource(R.string.home_episode_count_fmt, count),
                                    modifier = Modifier.align(Alignment.TopEnd),
                                    cardWidth = badgeWidth,
                                )
                            }
                        }
                    }

                    item is AfinityVideoPlaylist -> {
                        val displayCount = item.itemCount
                        displayCount?.let { count ->
                            if (count > 0) {
                                MediaCountBadge(
                                    text = "$count",
                                    modifier = Modifier.align(Alignment.TopEnd),
                                    cardWidth = badgeWidth,
                                )
                            }
                        }
                    }

                    item is AfinityBoxSet -> {
                        val displayCount = item.unplayedItemCount ?: item.itemCount
                        displayCount?.let { count ->
                            if (count > 0) {
                                MediaCountBadge(
                                    text = "$count",
                                    modifier = Modifier.align(Alignment.TopEnd),
                                    cardWidth = badgeWidth,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = item.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            return@Column
        }

        val showRatings = LocalShowRatings.current
        when (item) {
            is AfinityMovie ->
                CardMetadataLine(
                    year = item.productionYear,
                    communityRating = item.communityRating.takeIf { showRatings },
                    criticRating = item.criticRating.takeIf { showRatings },
                )
            is AfinityShow ->
                CardMetadataLine(
                    year = item.productionYear,
                    communityRating = item.communityRating.takeIf { showRatings },
                    criticRating = null,
                )
            else -> Unit
        }
    }
}

@Composable
private fun MediaItemCardRowPreviewContent(cardSize: CardSize) {
    PreviewHost(cardSize = cardSize) {
        PreviewCardRow { cardWidth ->
            PreviewData.posterRow.forEach { item ->
                MediaItemCard(item = item, onClick = {}, cardWidth = cardWidth)
            }
        }
    }
}

@WidthPreviews
@Composable
private fun MediaItemCardWidthPreview(
    @PreviewParameter(CardSizePreviewProvider::class) cardSize: CardSize,
) {
    MediaItemCardRowPreviewContent(cardSize)
}

@FontScalePreviews
@Composable
private fun MediaItemCardFontScalePreview(
    @PreviewParameter(CardSizePreviewProvider::class) cardSize: CardSize,
) {
    MediaItemCardRowPreviewContent(cardSize)
}

@StressPreviews
@Composable
private fun MediaItemCardStressPreview(
    @PreviewParameter(CardSizePreviewProvider::class) cardSize: CardSize,
) {
    MediaItemCardRowPreviewContent(cardSize)
}
