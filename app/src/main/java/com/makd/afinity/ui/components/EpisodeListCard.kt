package com.makd.afinity.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.backdropBlurHash
import com.makd.afinity.data.models.extensions.backdropImageUrl
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.extensions.showBackdropBlurHash
import com.makd.afinity.data.models.extensions.showBackdropImageUrl
import com.makd.afinity.data.models.extensions.showThumbBlurHash
import com.makd.afinity.data.models.extensions.showThumbImageUrl
import com.makd.afinity.data.models.extensions.thumbBlurHash
import com.makd.afinity.data.models.extensions.thumbImageUrl
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.episodeDesignator
import com.makd.afinity.ui.utils.shimmerEffect
import com.makd.afinity.ui.utils.tvFocusRing
import com.makd.afinity.util.DateSkeleton
import com.makd.afinity.util.localizedDateFormatter
import java.time.LocalDateTime
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EpisodeListCard(
    item: AfinityEpisode,
    onClick: () -> Unit,
    thumbnailWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val ratingScale = rememberRatingMetadataScale()

    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val isUpcoming = item.missing && item.premiereDate?.isAfter(LocalDateTime.now()) == true
            val isMissingAndAired = item.missing && !isUpcoming

            Box(
                modifier =
                    Modifier.width(thumbnailWidth)
                        .aspectRatio(CardDimensions.ASPECT_RATIO_LANDSCAPE)
                        .tvFocusRing(interactionSource, MaterialTheme.shapes.medium)
                        .clip(MaterialTheme.shapes.medium)
                        .alpha(if (isMissingAndAired) 0.5f else 1f),
            ) {
                val blurHash =
                    item.images.primaryBlurHash
                        ?: item.images.thumbBlurHash
                        ?: item.images.backdropBlurHash
                        ?: item.images.showThumbBlurHash
                        ?: item.images.showBackdropBlurHash
                val imageUrl =
                    item.images.primaryImageUrl
                        ?: item.images.thumbImageUrl
                        ?: item.images.backdropImageUrl
                        ?: item.images.showThumbImageUrl
                        ?: item.images.showBackdropImageUrl
                val shouldBlur = shouldBlurEpisode(item, imageUrl)
                AsyncImage(
                    imageUrl = imageUrl,
                    blurHash = blurHash,
                    contentDescription = item.name,
                    modifier = Modifier.fillMaxSize().episodeBlur(shouldBlur),
                    contentScale = ContentScale.Crop,
                    targetWidth = thumbnailWidth,
                    targetHeight = thumbnailWidth / CardDimensions.ASPECT_RATIO_LANDSCAPE,
                    softwareBlurFraction = episodeSoftwareBlur(shouldBlur, thumbnailWidth),
                )

                if (item.runtimeTicks > 0) {
                    val progress = item.playbackPositionTicks.toFloat() / item.runtimeTicks
                    if (progress > 0f) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier =
                                Modifier.fillMaxWidth().height(4.dp).align(Alignment.BottomCenter),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = Color.Black.copy(alpha = 0.3f),
                        )
                    }
                }

                if (item.played) {
                    PlayedBadge(modifier = Modifier.align(Alignment.TopEnd))
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = episodeDesignator(item),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )

                    if (isMissingAndAired) {
                        Box(
                            modifier =
                                Modifier.background(
                                        Color.Red.copy(alpha = 0.8f),
                                        RoundedCornerShape(4.dp),
                                    )
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .align(Alignment.CenterVertically),
                        ) {
                            Text(
                                text = stringResource(R.string.episode_missing),
                                color = Color.White,
                                style =
                                    MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp,
                                    ),
                            )
                        }
                    } else if (isUpcoming) {
                        Box(
                            modifier =
                                Modifier.background(
                                        Color(0xFF2E7D32).copy(alpha = 0.9f),
                                        RoundedCornerShape(4.dp),
                                    )
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .align(Alignment.CenterVertically),
                        ) {
                            Text(
                                text = stringResource(R.string.episode_upcoming),
                                color = Color.White,
                                style =
                                    MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp,
                                    ),
                            )
                        }
                    }

                    if (LocalShowRatings.current) {
                        item.communityRating?.let { rating ->
                            MetadataDot(modifier = Modifier.align(Alignment.CenterVertically))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.align(Alignment.CenterVertically),
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_community_rating),
                                    contentDescription = stringResource(R.string.cd_imdb),
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(ratingScale.rtIconSize),
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1f", rating),
                                    style =
                                        MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = item.name.ifBlank { stringResource(R.string.unknown_episode) },
                    style =
                        MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (item.runtimeTicks > 0) {
                        Text(
                            text = formatRuntimeTicks(item.runtimeTicks),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                    }

                    item.premiereDate?.let { date ->
                        if (item.runtimeTicks > 0) {
                            MetadataDot(modifier = Modifier.align(Alignment.CenterVertically))
                        }
                        Text(
                            text = formatDate(date),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EpisodeListCardSkeleton(thumbnailWidth: Dp, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier.width(thumbnailWidth)
                    .aspectRatio(CardDimensions.ASPECT_RATIO_LANDSCAPE)
                    .clip(MaterialTheme.shapes.medium)
                    .shimmerEffect(),
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SkeletonLine(
                lineHeight = CardDimensions.textHeight(MaterialTheme.typography.labelMedium),
                barHeight = 12.dp,
                widthFraction = 0.3f,
            )
            SkeletonLine(
                lineHeight = CardDimensions.textHeight(MaterialTheme.typography.titleSmall),
                barHeight = 14.dp,
                widthFraction = 0.75f,
            )
            SkeletonLine(
                lineHeight = CardDimensions.textHeight(MaterialTheme.typography.bodySmall),
                barHeight = 12.dp,
                widthFraction = 0.45f,
            )
        }
    }
}

@Composable
private fun SkeletonLine(lineHeight: Dp, barHeight: Dp, widthFraction: Float) {
    Box(
        modifier = Modifier.fillMaxWidth().height(lineHeight),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier =
                Modifier.fillMaxWidth(widthFraction)
                    .height(barHeight)
                    .clip(RoundedCornerShape(4.dp))
                    .shimmerEffect(),
        )
    }
}

@Composable
private fun MetadataDot(modifier: Modifier = Modifier) {
    Text(
        text = "•",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

private fun formatDate(date: LocalDateTime): String {
    return try {
        val locale = Locale.getDefault()
        date.format(localizedDateFormatter(locale, DateSkeleton.MONTH_DAY_YEAR))
    } catch (_: Exception) {
        date.toString().take(10)
    }
}
