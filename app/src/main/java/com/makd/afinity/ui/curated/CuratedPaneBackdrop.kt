package com.makd.afinity.ui.curated

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.makd.afinity.data.models.curated.CuratedList
import com.makd.afinity.data.models.extensions.backdropBlurHash
import com.makd.afinity.data.models.extensions.backdropImageUrl
import com.makd.afinity.data.models.extensions.logoImageUrlWithTransparency
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.formatRuntimeTicks
import com.makd.afinity.ui.components.windowHeightDp
import com.makd.afinity.ui.components.windowWidthDp

internal data class CuratedSpotlight(val item: AfinityItem, val rank: Int?, val year: Int?)

@Composable
internal fun CuratedPaneBackdrop(
    list: CuratedList,
    spotlight: CuratedSpotlight?,
    paneEnd: Dp,
    detailsStart: Dp,
    detailsTop: Dp,
) {
    Crossfade(
        targetState = spotlight,
        animationSpec = tween(SPOTLIGHT_FADE_MILLIS),
        label = "curated_spotlight",
    ) { shown ->
        Box(modifier = Modifier.fillMaxSize()) {
            val backdropUrl = shown?.item?.images?.backdropImageUrl
            if (shown != null && backdropUrl != null) {
                val width = windowWidthDp() * BACKDROP_WIDTH_FRACTION
                PaneArt(width = width) {
                    AsyncImage(
                        imageUrl = backdropUrl,
                        contentDescription = null,
                        blurHash = shown.item.images.backdropBlurHash,
                        targetWidth = width,
                        targetHeight = windowHeightDp(),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                PaneArt(width = paneEnd * COVER_OVERLAP) {
                    CuratedListArtwork(list = list, modifier = Modifier.fillMaxSize())
                }
            }
            if (shown != null) {
                SpotlightDetails(
                    spotlight = shown,
                    accent = list.style.accent,
                    logoWidth = paneEnd * LOGO_WIDTH_FRACTION,
                    modifier =
                        Modifier.width(paneEnd)
                            .padding(start = detailsStart, top = detailsTop, end = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun PaneArt(width: Dp, artwork: @Composable () -> Unit) {
    val background = MaterialTheme.colorScheme.background
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fromStart =
        listOf(
            background.copy(alpha = 0.15f),
            background.copy(alpha = 0.3f),
            background.copy(alpha = 0.7f),
            background,
        )
    Box(modifier = Modifier.fillMaxHeight().width(width)) {
        artwork()
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .background(
                        Brush.horizontalGradient(if (isRtl) fromStart.reversed() else fromStart),
                    )
                    .background(
                        Brush.verticalGradient(
                            0.35f to Color.Transparent,
                            0.9f to background.copy(alpha = 0.88f),
                        ),
                    ),
        )
    }
}

@Composable
private fun SpotlightDetails(
    spotlight: CuratedSpotlight,
    accent: Color,
    logoWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val item = spotlight.item
    val logoUrl = item.images.logoImageUrlWithTransparency()
    var logoFailed by remember(logoUrl) { mutableStateOf(logoUrl == null) }
    val runtime = if (item.runtimeTicks > 0L) formatRuntimeTicks(item.runtimeTicks) else null
    val metadata = listOfNotNull(spotlight.year?.toString(), runtime).joinToString("  •  ")

    Row(
        modifier = modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        if (spotlight.rank != null) {
            RankNumber(rank = spotlight.rank, color = accent, size = SpotlightRankSize)
        }
        Column(modifier = Modifier.weight(1f)) {
            if (logoUrl != null && !logoFailed) {
                val logoHeight = logoWidth * LOGO_HEIGHT_RATIO
                AsyncImage(
                    imageUrl = logoUrl,
                    contentDescription = null,
                    targetWidth = logoWidth,
                    targetHeight = logoHeight,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart,
                    onError = { logoFailed = true },
                    modifier = Modifier.size(logoWidth, logoHeight),
                )
            } else {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (metadata.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = metadata,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private const val SPOTLIGHT_FADE_MILLIS = 400
private const val BACKDROP_WIDTH_FRACTION = 0.8f
private const val COVER_OVERLAP = 1.35f
private const val LOGO_WIDTH_FRACTION = 0.5f
private const val LOGO_HEIGHT_RATIO = 0.38f
private val SpotlightRankSize = 92.dp
