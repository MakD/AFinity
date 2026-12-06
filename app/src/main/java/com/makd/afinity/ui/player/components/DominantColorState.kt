package com.makd.afinity.ui.player.components

import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.asDrawable
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val LOCAL_COVER_SAMPLE_SIZE = 256

private val dominantColorCache = LruCache<String, Color>(64)

@Composable
fun rememberDominantColor(url: String?, defaultColor: Color): Color {
    var dominantColor by remember {
        mutableStateOf(
            url?.let { dominantColorCache.get(it) }?.takeIf { it != Color.Unspecified }
                ?: defaultColor,
        )
    }
    val context = LocalPlatformContext.current

    LaunchedEffect(url) {
        if (url == null) return@LaunchedEffect

        dominantColorCache.get(url)?.let { cached ->
            if (cached != Color.Unspecified) dominantColor = cached
            return@LaunchedEffect
        }

        withContext(Dispatchers.IO) {
            val loader = SingletonImageLoader.get(context)
            val isLocal = url.startsWith("file://")
            val sizedUrl =
                if (isLocal) url
                else {
                    val sep = if ('?' in url) "&" else "?"
                    "${url}${sep}width=256"
                }
            val request =
                ImageRequest.Builder(context)
                    .data(sizedUrl)
                    .allowHardware(false)
                    .apply { if (isLocal) size(LOCAL_COVER_SAMPLE_SIZE) }
                    .build()

            val result = loader.execute(request)

            if (result is SuccessResult) {
                val image = result.image
                val drawable = image.asDrawable(context.resources)
                val bitmap = drawable.toBitmap()

                val palette = Palette.from(bitmap).generate()
                val swatch =
                    palette.vibrantSwatch
                        ?: palette.darkVibrantSwatch
                        ?: palette.mutedSwatch
                        ?: palette.dominantSwatch

                val color = swatch?.let { Color(it.rgb) }
                dominantColorCache.put(url, color ?: Color.Unspecified)
                color?.let { dominantColor = it }
            }
        }
    }
    return dominantColor
}
