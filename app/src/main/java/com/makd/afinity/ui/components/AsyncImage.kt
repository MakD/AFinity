package com.makd.afinity.ui.components

import android.content.Context
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.DefaultAlpha
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import coil3.compose.asPainter
import coil3.gif.repeatCount
import coil3.imageLoader
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Size
import com.vanniktech.blurhash.BlurHash
import java.util.concurrent.Executors
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

internal const val IMAGE_CROSSFADE_MILLIS = 80

val LocalImageUrlRewriter = staticCompositionLocalOf<((String) -> String)?> { null }

val LocalOriginalImages = compositionLocalOf { false }

private const val BLUR_HASH_BASE_SIZE = 32
private const val BLUR_HASH_MIN_SIZE = 25
private const val BLUR_HASH_CACHE_ENTRIES = 256

private val blurHashBitmapCache = LruCache<String, ImageBitmap>(BLUR_HASH_CACHE_ENTRIES)

private val blurHashDispatcher =
    Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "blurhash-decode").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY
            }
        }
        .asCoroutineDispatcher()

private const val IMAGE_QUALITY = 80

private val FILL_WIDTH_BUCKETS = intArrayOf(160, 240, 320, 480, 640, 960, 1280, 1920)

private val SIZE_PARAMS = listOf("fillWidth", "fillHeight", "maxWidth", "maxHeight")

private const val FORMAT_PARAM = "format"

private fun bucketedFillWidth(widthPx: Int): Int =
    FILL_WIDTH_BUCKETS.firstOrNull { it >= widthPx } ?: FILL_WIDTH_BUCKETS.last()

private fun String.isResizableItemImage(): Boolean =
    contains("/Items/") && contains("/Images/") && SIZE_PARAMS.none { contains(it) }

private fun String.isLogoImage(): Boolean = contains("/Images/Logo")

internal fun cachedImageKey(context: Context, imageUrl: String?): String? {
    if (imageUrl == null) return null
    val memoryCache = context.imageLoader.memoryCache ?: return null
    val candidates = buildList {
        originalImageUrl(imageUrl)?.let(::add)
        add(imageUrl)
        FILL_WIDTH_BUCKETS.reversed().forEach { bucket ->
            optimizedImageUrl(imageUrl, bucket)?.let(::add)
        }
    }
    return candidates.distinct().firstOrNull { memoryCache[MemoryCache.Key(it)] != null }
}

internal fun originalImageUrl(imageUrl: String?): String? {
    if (imageUrl == null || !imageUrl.contains("/Items/") || !imageUrl.contains("/Images/")) {
        return imageUrl
    }
    val uri = imageUrl.toUri()
    if (uri.getQueryParameter(FORMAT_PARAM) == null) return imageUrl
    val builder = uri.buildUpon().clearQuery()
    uri.queryParameterNames
        .filter { it != FORMAT_PARAM }
        .forEach { name ->
            uri.getQueryParameters(name).forEach { value ->
                builder.appendQueryParameter(name, value)
            }
        }
    return builder.build().toString()
}

internal fun optimizedImageUrl(
    imageUrl: String?,
    widthPx: Int,
    heightPx: Int? = null,
): String? {
    if (imageUrl == null) return imageUrl
    if (!imageUrl.isResizableItemImage()) return imageUrl

    val separator = if ('?' in imageUrl) "&" else "?"
    val quality = if (imageUrl.contains("quality=")) "" else "&quality=$IMAGE_QUALITY"
    val fillHeight =
        if (heightPx != null && imageUrl.isLogoImage()) {
            "&fillHeight=${bucketedFillWidth(heightPx.coerceAtLeast(50))}"
        } else {
            ""
        }
    val fillWidth = bucketedFillWidth(widthPx.coerceAtLeast(50))
    return "${imageUrl}${separator}fillWidth=$fillWidth$fillHeight$quality"
}

internal data class ImageRequestSize(val widthPx: Int, val heightPx: Int?)

internal fun effectiveImageRequestSize(
    widthPx: Int?,
    heightPx: Int?,
    maxWidthPx: Int?,
    originalImages: Boolean,
): ImageRequestSize? {
    if (widthPx == null) return null
    val effectiveWidthPx =
        if (!originalImages && maxWidthPx != null) minOf(widthPx, maxWidthPx) else widthPx
    val effectiveHeightPx =
        when {
            heightPx == null -> null
            effectiveWidthPx == widthPx -> heightPx
            widthPx == 0 -> heightPx
            else -> (heightPx.toLong() * effectiveWidthPx / widthPx).toInt()
        }
    return ImageRequestSize(effectiveWidthPx, effectiveHeightPx)
}

private fun snapBlurHashDimension(value: Int): Int =
    if (value >= (BLUR_HASH_MIN_SIZE + BLUR_HASH_BASE_SIZE) / 2) BLUR_HASH_BASE_SIZE
    else BLUR_HASH_MIN_SIZE

private fun decodeBlurHashBitmap(blurHash: String, width: Int, height: Int): ImageBitmap? =
    try {
        BlurHash.decode(blurHash = blurHash, width = width, height = height)?.asImageBitmap()
    } catch (e: Exception) {
        Timber.w("Failed to decode blur hash: ${e.message}")
        null
    }

private class BlurHashPainter(initial: ImageBitmap?) : Painter() {
    var bitmap by mutableStateOf(initial)

    override val intrinsicSize: androidx.compose.ui.geometry.Size
        get() = androidx.compose.ui.geometry.Size.Unspecified

    override fun DrawScope.onDraw() {
        val image = bitmap ?: return
        drawImage(
            image = image,
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        )
    }
}

private val brokenImageEvictionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private fun evictBrokenImage(context: Context, url: String) {
    val loader = context.imageLoader
    brokenImageEvictionScope.launch { runCatching { loader.diskCache?.remove(url) } }
}

@Composable
private fun rememberBlurHashPainter(
    blurHash: String?,
    targetWidth: Dp?,
    targetHeight: Dp?,
): Painter? {
    val decodeSize =
        remember(targetWidth, targetHeight) {
            val ratio =
                if (targetWidth != null && targetHeight != null && targetHeight.value > 0f) {
                    targetWidth.value / targetHeight.value
                } else {
                    1f
                }
            val width =
                if (ratio > 1) BLUR_HASH_BASE_SIZE
                else snapBlurHashDimension((BLUR_HASH_BASE_SIZE * ratio).toInt())
            val height =
                if (ratio < 1) BLUR_HASH_BASE_SIZE
                else snapBlurHashDimension((BLUR_HASH_BASE_SIZE / ratio).toInt())
            width to height
        }

    val cacheKey =
        remember(blurHash, decodeSize) {
            if (blurHash.isNullOrBlank()) null
            else "$blurHash|${decodeSize.first}x${decodeSize.second}"
        }

    val painter =
        remember(cacheKey) { cacheKey?.let { BlurHashPainter(blurHashBitmapCache.get(it)) } }

    LaunchedEffect(cacheKey) {
        if (cacheKey == null || blurHash == null || painter == null) return@LaunchedEffect
        if (painter.bitmap != null) return@LaunchedEffect

        val bitmap =
            withContext(blurHashDispatcher) {
                decodeBlurHashBitmap(blurHash, decodeSize.first, decodeSize.second)
            }
        if (bitmap != null) {
            blurHashBitmapCache.put(cacheKey, bitmap)
            painter.bitmap = bitmap
        }
    }

    return painter
}

@Immutable private class LowResPlaceholder(val memoryCacheKey: String, val painter: Painter)

private fun placeholderUrls(
    imageUrl: String,
    targetWidthPx: Int,
    originalImages: Boolean,
): List<String> {
    if (originalImages) return listOfNotNull(originalImageUrl(imageUrl))
    val targetBucket = bucketedFillWidth(targetWidthPx.coerceAtLeast(50))
    val (smaller, others) = FILL_WIDTH_BUCKETS.partition { it < targetBucket }
    val larger = others.filter { it > targetBucket }
    return (smaller.reversed() + larger).mapNotNull { optimizedImageUrl(imageUrl, it) }
}

@Composable
private fun rememberCachedLowResPlaceholder(
    enabled: Boolean,
    imageUrl: String?,
    targetWidthPx: Int?,
    originalImages: Boolean,
    filterQuality: FilterQuality,
): LowResPlaceholder? {
    val context = LocalContext.current

    return remember(enabled, imageUrl, targetWidthPx, originalImages, filterQuality) {
        if (!enabled || imageUrl == null || targetWidthPx == null) return@remember null
        if (!imageUrl.isResizableItemImage()) return@remember null

        val memoryCache = context.imageLoader.memoryCache ?: return@remember null

        for (candidate in placeholderUrls(imageUrl, targetWidthPx, originalImages)) {
            val cached = memoryCache[MemoryCache.Key(candidate)] ?: continue
            return@remember LowResPlaceholder(
                memoryCacheKey = candidate,
                painter = cached.image.asPainter(context, filterQuality),
            )
        }
        null
    }
}

@Composable
internal fun rememberCachedImage(imageUrl: String?): Painter? {
    val context = LocalContext.current
    return remember(imageUrl) {
        imageUrl
            ?.let { context.imageLoader.memoryCache?.get(MemoryCache.Key(it)) }
            ?.image
            ?.asPainter(context)
    }
}

@Composable
fun AsyncImage(
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    placeholder: Painter? = null,
    error: Painter? = null,
    onLoading: ((Boolean) -> Unit)? = null,
    onSuccess: (() -> Unit)? = null,
    onError: (() -> Unit)? = null,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Crop,
    alpha: Float = DefaultAlpha,
    colorFilter: ColorFilter? = null,
    filterQuality: FilterQuality = FilterQuality.Low,
    blurHash: String? = null,
    targetWidth: Dp? = null,
    targetHeight: Dp? = null,
    maxWidthPx: Int? = null,
    scaleFactor: Float = 1.0f,
    useLowResPlaceholder: Boolean = false,
    crossfadeMillis: Int = IMAGE_CROSSFADE_MILLIS,
    animationRepeatCount: Int? = null,
) {
    val urlRewriter = LocalImageUrlRewriter.current
    if (urlRewriter == null || imageUrl == null) {
        AsyncImageContent(
            imageUrl = imageUrl,
            contentDescription = contentDescription,
            modifier = modifier,
            placeholder = placeholder,
            error = error,
            onLoading = onLoading,
            onSuccess = onSuccess,
            onError = onError,
            alignment = alignment,
            contentScale = contentScale,
            alpha = alpha,
            colorFilter = colorFilter,
            filterQuality = filterQuality,
            blurHash = blurHash,
            targetWidth = targetWidth,
            targetHeight = targetHeight,
            maxWidthPx = maxWidthPx,
            scaleFactor = scaleFactor,
            useLowResPlaceholder = useLowResPlaceholder,
            crossfadeMillis = crossfadeMillis,
            animationRepeatCount = animationRepeatCount,
        )
        return
    }
    var rewriteFailed by remember(imageUrl) { mutableStateOf(false) }
    val rewrittenUrl =
        remember(imageUrl, urlRewriter, rewriteFailed) {
            if (rewriteFailed) imageUrl else urlRewriter(imageUrl)
        }
    AsyncImageContent(
        imageUrl = rewrittenUrl,
        contentDescription = contentDescription,
        modifier = modifier,
        placeholder = placeholder,
        error = error,
        onLoading = onLoading,
        onSuccess = onSuccess,
        onError = { if (rewrittenUrl != imageUrl) rewriteFailed = true else onError?.invoke() },
        alignment = alignment,
        contentScale = contentScale,
        alpha = alpha,
        colorFilter = colorFilter,
        filterQuality = filterQuality,
        blurHash = blurHash,
        targetWidth = targetWidth,
        targetHeight = targetHeight,
        maxWidthPx = maxWidthPx,
        scaleFactor = scaleFactor,
        useLowResPlaceholder = useLowResPlaceholder,
        crossfadeMillis = crossfadeMillis,
        animationRepeatCount = animationRepeatCount,
    )
}

@Composable
private fun AsyncImageContent(
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier,
    placeholder: Painter?,
    error: Painter?,
    onLoading: ((Boolean) -> Unit)?,
    onSuccess: (() -> Unit)?,
    onError: (() -> Unit)?,
    alignment: Alignment,
    contentScale: ContentScale,
    alpha: Float,
    colorFilter: ColorFilter?,
    filterQuality: FilterQuality,
    blurHash: String?,
    targetWidth: Dp?,
    targetHeight: Dp?,
    maxWidthPx: Int?,
    scaleFactor: Float,
    useLowResPlaceholder: Boolean,
    crossfadeMillis: Int,
    animationRepeatCount: Int?,
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val targetWidthPx =
        remember(targetWidth, density, scaleFactor) {
            targetWidth?.let { with(density) { (it.toPx() * scaleFactor).toInt() } }
        }

    val targetHeightPx =
        remember(targetHeight, density, scaleFactor) {
            targetHeight?.let { with(density) { (it.toPx() * scaleFactor).toInt() } }
        }

    val originalImages = LocalOriginalImages.current
    val requestSize =
        remember(targetWidthPx, targetHeightPx, maxWidthPx, originalImages) {
            effectiveImageRequestSize(targetWidthPx, targetHeightPx, maxWidthPx, originalImages)
        }
    val effectiveWidthPx = requestSize?.widthPx
    val effectiveHeightPx = requestSize?.heightPx

    val imageSize =
        remember(effectiveWidthPx, effectiveHeightPx) {
            if (effectiveWidthPx != null && effectiveHeightPx != null) {
                Size(width = effectiveWidthPx, height = effectiveHeightPx)
            } else {
                null
            }
        }

    val optimizedUrl =
        remember(imageUrl, effectiveWidthPx, effectiveHeightPx, originalImages) {
            when {
                originalImages -> originalImageUrl(imageUrl)
                effectiveWidthPx == null -> imageUrl
                else -> optimizedImageUrl(imageUrl, effectiveWidthPx, heightPx = effectiveHeightPx)
            }
        }

    val blurHashPlaceholder = rememberBlurHashPainter(blurHash, targetWidth, targetHeight)
    val lowResPlaceholder =
        rememberCachedLowResPlaceholder(
            enabled = useLowResPlaceholder,
            imageUrl = imageUrl,
            targetWidthPx = effectiveWidthPx,
            originalImages = originalImages,
            filterQuality = filterQuality,
        )
    val loadingPlaceholder = lowResPlaceholder?.painter ?: blurHashPlaceholder ?: placeholder

    AsyncImage(
        model =
            ImageRequest.Builder(context)
                .data(optimizedUrl)
                .apply {
                    imageSize?.let {
                        size(it)
                        precision(Precision.INEXACT)
                    }
                }
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(
                    if (imageUrl?.startsWith("file://") == true) CachePolicy.DISABLED
                    else CachePolicy.ENABLED,
                )
                .crossfade(crossfadeMillis)
                .apply { animationRepeatCount?.let { repeatCount(it) } }
                .placeholderMemoryCacheKey(lowResPlaceholder?.memoryCacheKey)
                .listener(
                    onStart = { onLoading?.invoke(true) },
                    onSuccess = { _, _ ->
                        onLoading?.invoke(false)
                        onSuccess?.invoke()
                    },
                    onCancel = { onLoading?.invoke(false) },
                    onError = { request, _ ->
                        val failedUrl = request.data as? String
                        if (failedUrl != null && !failedUrl.startsWith("file://")) {
                            evictBrokenImage(context, failedUrl)
                        }
                        onLoading?.invoke(false)
                        onError?.invoke()
                    },
                )
                .build(),
        contentDescription = contentDescription,
        modifier = modifier,
        placeholder = loadingPlaceholder,
        error = error,
        fallback = loadingPlaceholder ?: error,
        alignment = alignment,
        contentScale = contentScale,
        alpha = alpha,
        colorFilter = colorFilter,
        filterQuality = filterQuality,
    )
}
