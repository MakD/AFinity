package com.makd.afinity.ui.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.backdropBlurHash
import com.makd.afinity.data.models.extensions.backdropImageUrl
import com.makd.afinity.data.models.extensions.logoImageUrlWithTransparency
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.extensions.showLogoImageUrl
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.carouselItemClick
import com.makd.afinity.ui.components.focalAlpha
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.rememberRatingMetadataScale
import com.makd.afinity.ui.components.windowHeightDp
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.LocalIsTelevision
import java.util.Locale

data class SpotlightSlideDetail(
    val chip: String,
    val chipEmphasis: String,
    val label: String,
    val text: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotlightCarousel(
    title: String,
    items: List<AfinityItem>,
    onItemClick: (AfinityItem) -> Unit,
    onPlayClick: (AfinityItem) -> Unit,
    modifier: Modifier = Modifier,
    slideDetail: (AfinityItem) -> SpotlightSlideDetail? = { null },
) {
    if (items.isEmpty()) return

    val isLandscape = isLandscapeWindow()
    val windowWidth = windowWidthDp()
    val windowHeight = windowHeightDp()
    val state = rememberCarouselState { items.size }
    val ratingScale = rememberRatingMetadataScale()

    Column(modifier = modifier) {
        HomeSectionHeader(title = title, startPadding = CardDimensions.RowGutter)
        BoxWithConstraints(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(horizontal = CardDimensions.RowGutter)
                    .padding(bottom = CardDimensions.PictureRowBottomGap),
        ) {
            val itemSize =
                CardDimensions.carouselItemSize(
                    availableWidth = maxWidth,
                    windowHeight = windowHeight,
                    isLandscape = isLandscape,
                    widthFraction = CardDimensions.spotlightWidthFraction(isLandscape),
                    aspectRatio = CardDimensions.spotlightAspectRatio(isLandscape),
                    maxHeight = CardDimensions.spotlightMaxHeight(windowWidth),
                )

            HorizontalMultiBrowseCarousel(
                state = state,
                preferredItemWidth = itemSize.width,
                modifier = Modifier.height(itemSize.height),
                itemSpacing = 12.dp,
                maxSmallItemWidth = CardDimensions.spotlightMaxSmallItemWidth,
            ) { index ->
                val item = items[index]

                Box(
                    modifier =
                        Modifier.height(itemSize.height)
                            .maskClip(MaterialTheme.shapes.extraLarge)
                            .carouselItemClick(
                                drawInfo = carouselItemDrawInfo,
                                shape = MaterialTheme.shapes.extraLarge,
                                onClick = { onItemClick(item) },
                            ),
                ) {
                    AsyncImage(
                        imageUrl = item.images.backdropImageUrl ?: item.images.primaryImageUrl,
                        contentDescription = item.name,
                        blurHash = item.images.backdropBlurHash ?: item.images.primaryBlurHash,
                        targetWidth = itemSize.width,
                        targetHeight = itemSize.height,
                        modifier =
                            Modifier.fillMaxSize()
                                .clip(MaterialTheme.shapes.extraLarge)
                                .drawWithCache {
                                    val gradient =
                                        Brush.verticalGradient(
                                            colors =
                                                listOf(
                                                    Color.Transparent,
                                                    Color.Black.copy(alpha = 0.72f),
                                                ),
                                            startY = size.height * 0.45f,
                                            endY = size.height,
                                        )
                                    onDrawWithContent {
                                        drawContent()
                                        drawRect(Color.Black.copy(alpha = 0.4f))
                                        drawRect(gradient)
                                    }
                                },
                        contentScale = ContentScale.Crop,
                    )

                    Row(
                        modifier =
                            Modifier.align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .graphicsLayer { alpha = carouselItemDrawInfo.focalAlpha }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val logoUrl =
                            item.images.logoImageUrlWithTransparency()
                                ?: item.images.showLogoImageUrl
                        val imdbRating =
                            when (item) {
                                is AfinityMovie -> item.communityRating
                                is AfinityShow -> item.communityRating
                                else -> null
                            }
                        val rtRating = (item as? AfinityMovie)?.criticRating
                        val detail = slideDetail(item)

                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (detail != null) {
                                SlideDetailChip(detail)
                            }

                            if (logoUrl != null) {
                                AsyncImage(
                                    imageUrl = logoUrl,
                                    contentDescription = item.name,
                                    blurHash = null,
                                    modifier = Modifier.fillMaxWidth().height(56.dp),
                                    contentScale = ContentScale.Fit,
                                    alignment = Alignment.CenterStart,
                                    targetWidth = itemSize.width,
                                    targetHeight = 56.dp,
                                )
                            } else {
                                Text(
                                    text = item.name,
                                    style =
                                        MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            if (
                                LocalShowRatings.current && (imdbRating != null || rtRating != null)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    imdbRating?.let { rating ->
                                        Icon(
                                            painter =
                                                painterResource(R.drawable.ic_community_rating),
                                            contentDescription = null,
                                            tint = Color.Unspecified,
                                            modifier = Modifier.size(ratingScale.rtIconSize),
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.1f", rating),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                        )
                                    }
                                    if (imdbRating != null && rtRating != null) {
                                        Text(
                                            text = "•",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.6f),
                                        )
                                    }
                                    rtRating?.let { rt ->
                                        Icon(
                                            painter =
                                                painterResource(
                                                    if (rt > 60) R.drawable.ic_rotten_tomato_fresh
                                                    else R.drawable.ic_rotten_tomato_rotten,
                                                ),
                                            contentDescription = null,
                                            tint = Color.Unspecified,
                                            modifier = Modifier.size(ratingScale.rtIconSize),
                                        )
                                        Text(
                                            text = "${rt.toInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }

                            if (detail != null) {
                                SlideDetailLabel(detail)
                            }
                        }

                        if (!LocalIsTelevision.current) {
                            Box(
                                modifier =
                                    Modifier.size(40.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                                        .clickable(role = Role.Button) { onPlayClick(item) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_player_play_filled),
                                    contentDescription =
                                        stringResource(R.string.hero_btn_play_media),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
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
private fun SlideDetailChip(detail: SpotlightSlideDetail) {
    val text =
        remember(detail.chip, detail.chipEmphasis) {
            buildAnnotatedString {
                append(detail.chip)
                val start = detail.chip.indexOf(detail.chipEmphasis)
                if (detail.chipEmphasis.isNotEmpty() && start >= 0) {
                    addStyle(
                        SpanStyle(color = Color.White, fontWeight = FontWeight.Bold),
                        start,
                        start + detail.chipEmphasis.length,
                    )
                }
            }
        }
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
        color = Color.White.copy(alpha = 0.85f),
        maxLines = 1,
        modifier =
            Modifier.clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f))
                .padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

@Composable
private fun SlideDetailLabel(detail: SpotlightSlideDetail) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = detail.label.uppercase(Locale.getDefault()),
            style =
                MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
            color = MaterialTheme.colorScheme.primaryFixedDim,
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = detail.text,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.alignByBaseline(),
        )
    }
}
