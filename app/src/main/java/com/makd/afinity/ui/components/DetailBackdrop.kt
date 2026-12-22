package com.makd.afinity.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.utils.blurSupported
import com.makd.afinity.ui.utils.softwareBlurFraction

enum class BackdropStyle {
    Cinematic,
    BlurredCover,
    BlurredPhoto,
}

val LocalHeroImageLoaded = staticCompositionLocalOf<(() -> Unit)?> { null }

fun backdropChainOf(imageUrl: String?, blurHash: String? = null): List<Pair<String, String?>> =
    listOfNotNull(imageUrl?.let { it to blurHash })

@Composable
fun DetailBackdrop(
    style: BackdropStyle,
    imageUrl: String?,
    blurHash: String? = null,
    contentDescription: String? = null,
) {
    DetailBackdrop(style, backdropChainOf(imageUrl, blurHash), contentDescription)
}

@Composable
fun DetailBackdrop(
    style: BackdropStyle,
    fallbackChain: List<Pair<String, String?>>,
    contentDescription: String? = null,
) {
    var backdropIndex by remember(fallbackChain) { mutableIntStateOf(0) }
    val backdrop = fallbackChain.getOrNull(backdropIndex)
    val onError = {
        if (backdropIndex < fallbackChain.lastIndex) {
            backdropIndex++
        }
    }

    when (style) {
        BackdropStyle.Cinematic -> CinematicBackdrop(backdrop, contentDescription, onError)
        BackdropStyle.BlurredCover -> BlurredCoverBackdrop(backdrop, contentDescription, onError)
        BackdropStyle.BlurredPhoto -> BlurredPhotoBackdrop(backdrop, contentDescription, onError)
    }
}

@Composable
private fun CinematicBackdrop(
    backdrop: Pair<String, String?>?,
    contentDescription: String?,
    onError: () -> Unit,
) {
    val screenWidthDp = windowWidthDp()
    val screenHeightDp = windowHeightDp()

    if (backdrop != null) {
        AsyncImage(
            imageUrl = backdrop.first,
            contentDescription = contentDescription,
            blurHash = backdrop.second,
            targetWidth = screenWidthDp,
            targetHeight = screenHeightDp,
            useLowResPlaceholder = true,
            onSuccess = LocalHeroImageLoaded.current,
            onError = onError,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))

    Box(
        modifier =
            Modifier.fillMaxSize().drawWithCache {
                val stops = if (layoutDirection == LayoutDirection.Ltr) TextScrim else TextScrimRtl
                val gradient = Brush.horizontalGradient(*stops)
                onDrawBehind { drawRect(gradient) }
            },
    )

    Image(
        painter = painterResource(id = R.drawable.mask),
        contentDescription = stringResource(R.string.cd_mask_overlay),
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        alignment = Alignment.Center,
    )
}

private val TextScrim =
    arrayOf(
        0f to Color.Black.copy(alpha = 0.55f),
        0.55f to Color.Black.copy(alpha = 0.4f),
        1f to Color.Black.copy(alpha = 0.15f),
    )
private val TextScrimRtl =
    TextScrim.map { (pos, color) -> 1f - pos to color }.reversed().toTypedArray()

private const val BLURRED_COVER_SCALE = 0.25f

@Composable
private fun BlurredCoverBackdrop(
    backdrop: Pair<String, String?>?,
    contentDescription: String?,
    onError: () -> Unit,
) {
    if (backdrop != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                imageUrl = backdrop.first,
                contentDescription = contentDescription,
                onSuccess = LocalHeroImageLoaded.current,
                onError = onError,
                targetWidth = windowWidthDp(),
                targetHeight = windowHeightDp(),
                scaleFactor = BLURRED_COVER_SCALE,
                modifier = Modifier.fillMaxSize().blur(radius = 30.dp).background(Color.Black),
                alpha = 0.6f,
                contentScale = ContentScale.Crop,
                softwareBlurFraction = softwareBlurFraction(30.dp, windowWidthDp()),
            )
            val surfaceColor = MaterialTheme.colorScheme.surface
            val surfaceHalfAlpha = surfaceColor.copy(alpha = 0.5f)
            Box(
                modifier =
                    Modifier.fillMaxSize().drawWithCache {
                        val gradient =
                            Brush.verticalGradient(
                                colors =
                                    listOf(
                                        Color.Transparent,
                                        surfaceHalfAlpha,
                                        surfaceColor,
                                    ),
                                startY = size.height * 0.25f,
                                endY = size.height,
                            )
                        onDrawBehind { drawRect(gradient) }
                    },
            )
        }
    } else {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
    }
}

@Composable
private fun BlurredPhotoBackdrop(
    backdrop: Pair<String, String?>?,
    contentDescription: String?,
    onError: () -> Unit,
) {
    val backdropWidth = windowWidthDp()

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (backdrop != null) {
            AsyncImage(
                imageUrl = backdrop.first,
                contentDescription = contentDescription,
                blurHash = backdrop.second,
                onSuccess = LocalHeroImageLoaded.current,
                onError = onError,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(radius = 20.dp).alpha(0.6f),
                targetWidth = backdropWidth,
                targetHeight = backdropWidth,
                scaleFactor = if (blurSupported) 1f else BLURRED_COVER_SCALE,
                softwareBlurFraction = softwareBlurFraction(20.dp, backdropWidth),
            )
        }
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)))
    }
}
