package com.makd.afinity.ui.player.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.extensions.thumbBlurHash
import com.makd.afinity.data.models.extensions.thumbImageUrl
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.CardProgressBar
import com.makd.afinity.ui.components.PlayedBadge
import com.makd.afinity.ui.components.episodeBlur
import com.makd.afinity.ui.components.episodeSoftwareBlur
import com.makd.afinity.ui.components.formatRuntimeTicks
import com.makd.afinity.ui.components.rememberRatingMetadataScale
import com.makd.afinity.ui.components.shouldBlurEpisode
import com.makd.afinity.ui.utils.episodeDesignator
import java.util.Locale

private const val PLAYED_FRACTION = 0.9f

@Composable
internal fun PlayerEpisodeRow(
    item: AfinityItem,
    isCurrentlyPlaying: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    liveProgress: Float? = null,
    parentItem: AfinityItem? = null,
    partNumber: Int? = null,
) {
    val displayItem = parentItem ?: item
    val episode = displayItem as? AfinityEpisode
    val movie = displayItem as? AfinityMovie
    val primaryImageUrl = item.images.primaryImageUrl
    val primaryBlurHash = item.images.primaryBlurHash
    val isMovie = item is AfinityMovie
    val imageUrl = if (isMovie) item.images.thumbImageUrl ?: primaryImageUrl else primaryImageUrl
    val blurHash = if (isMovie) item.images.thumbBlurHash ?: primaryBlurHash else primaryBlurHash
    val isWatched = item.played || (liveProgress != null && liveProgress >= PLAYED_FRACTION)
    val isImageBlurred =
        !isCurrentlyPlaying &&
            shouldBlurEpisode(
                item = item,
                imageUrl = imageUrl,
                watched = isWatched,
                started = item.playbackPositionTicks > 0L || (liveProgress ?: 0f) > 0f,
            )
    val storedProgress =
        if (item.playbackPositionTicks > 0 && item.runtimeTicks > 0) {
            item.playbackPositionTicks.toFloat() / item.runtimeTicks.toFloat()
        } else null
    val progress = if (isWatched) null else liveProgress ?: storedProgress
    val backgroundColor =
        if (isCurrentlyPlaying) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        else Color.Transparent
    val borderColor =
        if (isCurrentlyPlaying) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
        else Color.Transparent

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(backgroundColor)
                .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier.width(140.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            AsyncImage(
                imageUrl = imageUrl,
                contentDescription = displayItem.name,
                modifier = Modifier.fillMaxSize().episodeBlur(isImageBlurred),
                contentScale = ContentScale.Crop,
                blurHash = blurHash,
                targetWidth = 140.dp,
                targetHeight = 79.dp,
                softwareBlurFraction = episodeSoftwareBlur(isImageBlurred, 140.dp),
            )

            Box(
                modifier =
                    Modifier.fillMaxSize().drawWithCache {
                        val gradient =
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)),
                                startY = size.height * 0.4f,
                                endY = size.height,
                            )
                        onDrawBehind { drawRect(gradient) }
                    },
            )

            if (isWatched) {
                PlayedBadge(modifier = Modifier.align(Alignment.TopEnd), cardWidth = 140.dp)
            }

            val showProgress = progress != null && progress > 0f && progress < 0.95f
            if (showProgress) CardProgressBar(progress = progress)

            if (item.runtimeTicks > 0) {
                RuntimeBadge(
                    runtimeTicks = item.runtimeTicks,
                    modifier =
                        Modifier.align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = if (showProgress) 10.dp else 6.dp),
                )
            }

            if (isCurrentlyPlaying) PlayingEqualizer(isPlaying)
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            EpisodeFacts(
                episode = episode,
                rating = episode?.communityRating ?: movie?.communityRating,
                partNumber = partNumber,
                partCount = episode?.partCount ?: movie?.partCount,
                isCurrentlyPlaying = isCurrentlyPlaying,
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = displayItem.name,
                style = MaterialTheme.typography.titleMedium,
                color =
                    if (isCurrentlyPlaying) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontSize = 15.sp,
                fontWeight = if (isCurrentlyPlaying) FontWeight.Bold else FontWeight.SemiBold,
                lineHeight = 20.sp,
            )

            if (displayItem.overview.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = displayItem.overview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun RuntimeBadge(runtimeTicks: Long, modifier: Modifier = Modifier) {
    Surface(
        color = Color.Black.copy(alpha = 0.75f),
        shape = RoundedCornerShape(4.dp),
        modifier = modifier,
    ) {
        Text(
            text = formatRuntimeTicks(runtimeTicks),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun PlayingEqualizer(isPlaying: Boolean) {
    val composition by
        rememberLottieComposition(LottieCompositionSpec.Asset("anim_equalizer.lottie"))
    val dynamicProperties =
        rememberLottieDynamicProperties(
            rememberLottieDynamicProperty(
                property = LottieProperty.COLOR,
                value = MaterialTheme.colorScheme.primary.toArgb(),
                keyPath = arrayOf("**"),
            ),
            rememberLottieDynamicProperty(
                property = LottieProperty.STROKE_COLOR,
                value = MaterialTheme.colorScheme.primary.toArgb(),
                keyPath = arrayOf("**"),
            ),
        )
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)),
        contentAlignment = Alignment.Center,
    ) {
        LottieAnimation(
            composition = composition,
            iterations = LottieConstants.IterateForever,
            isPlaying = isPlaying,
            dynamicProperties = dynamicProperties,
            modifier = Modifier.size(120.dp),
        )
    }
}

@Composable
private fun EpisodeFacts(
    episode: AfinityEpisode?,
    rating: Float?,
    partNumber: Int?,
    partCount: Int?,
    isCurrentlyPlaying: Boolean,
) {
    val shownRating = rating?.takeIf { LocalShowRatings.current && it > 0f }
    if (episode == null && shownRating == null && partNumber == null) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (episode != null) {
            Text(
                text = episodeDesignator(episode),
                style = MaterialTheme.typography.labelSmall,
                color =
                    if (isCurrentlyPlaying) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
            )
        }

        if (shownRating != null) {
            if (episode != null) FactSeparator()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_community_rating),
                    contentDescription = stringResource(R.string.cd_imdb),
                    tint = Color.Unspecified,
                    modifier = Modifier.size(rememberRatingMetadataScale().rtIconSize),
                )
                Text(
                    text = String.format(Locale.US, "%.1f", shownRating),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        if (partNumber != null) {
            if (episode != null || shownRating != null) FactSeparator()
            Text(
                text =
                    stringResource(R.string.meta_part_of_fmt, partNumber, partCount ?: partNumber),
                style = MaterialTheme.typography.labelSmall,
                color =
                    if (isCurrentlyPlaying) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
            )
        }
    }
}

@Composable
private fun FactSeparator() {
    Text(
        text = "•",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
    )
}
