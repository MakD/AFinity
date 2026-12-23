package com.makd.afinity.ui.home.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.backdropBlurHash
import com.makd.afinity.data.models.extensions.backdropImageUrl
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.navigation.LocalShowEpisodeCounts
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.CardMetadataLine
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.ItemCard
import com.makd.afinity.ui.components.MediaCountBadge
import com.makd.afinity.ui.components.PlayedBadge
import com.makd.afinity.ui.components.RankedCardFrame
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.portraitWidth

@Composable
fun HighestRatedSection(
    items: List<AfinityItem>,
    onItemClick: (AfinityItem) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    title: String = stringResource(R.string.home_critics_choice),
) {
    val cardWidth = widthSizeClass.portraitWidth
    val fixedRowHeight = CardDimensions.rowHeight(cardWidth, CardDimensions.ASPECT_RATIO_PORTRAIT)

    Column(modifier = Modifier.padding(horizontal = CardDimensions.RowGutter)) {
        HomeSectionHeader(title = title)

        val uniqueItems = items.distinctBy { it.id }

        CardRow(modifier = Modifier.height(fixedRowHeight)) {
            itemsIndexed(items = uniqueItems, key = { _, item -> item.id }) { index, item ->
                HighestRatedCard(
                    item = item,
                    ranking = index + 1,
                    onClick = { onItemClick(item) },
                    cardWidth = cardWidth,
                )
            }
        }
    }
}

@Composable
fun HighestRatedCard(item: AfinityItem, ranking: Int, onClick: () -> Unit, cardWidth: Dp) {
    RankedCardFrame(
        ranking = ranking,
        cardWidth = cardWidth,
        aspectRatio = CardDimensions.ASPECT_RATIO_PORTRAIT,
        details = { HighestRatedDetails(item = item) },
    ) {
        ItemCard(
            item = item,
            onClick = onClick,
            modifier = Modifier.fillMaxSize(),
            colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    imageUrl = item.images.primaryImageUrl ?: item.images.backdropImageUrl,
                    contentDescription = item.name,
                    blurHash = item.images.primaryBlurHash ?: item.images.backdropBlurHash,
                    targetWidth = cardWidth,
                    targetHeight = cardWidth * 3f / 2f,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )

                val showEpisodeCounts = LocalShowEpisodeCounts.current

                when {
                    item.played -> {
                        PlayedBadge(
                            modifier = Modifier.align(Alignment.TopEnd),
                            cardWidth = cardWidth,
                        )
                    }

                    item is AfinityShow && showEpisodeCounts -> {
                        val displayCount = item.unplayedItemCount ?: item.episodeCount
                        displayCount?.let { count ->
                            if (count > 0) {
                                MediaCountBadge(
                                    text =
                                        if (count > 99)
                                            stringResource(R.string.home_episode_count_plus)
                                        else
                                            stringResource(
                                                R.string.home_episode_count_fmt,
                                                count,
                                            ),
                                    modifier = Modifier.align(Alignment.TopEnd),
                                    cardWidth = cardWidth,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HighestRatedDetails(item: AfinityItem) {
    Column {
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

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
