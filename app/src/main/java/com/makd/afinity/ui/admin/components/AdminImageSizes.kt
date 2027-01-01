package com.makd.afinity.ui.admin.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.SuccessResult
import com.makd.afinity.data.repository.admin.imageBounds
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class AdminImageSize(val width: Int, val height: Int, val sizeBytes: Long) {
    val resolution: String?
        get() = imageResolutionText(width, height)

    val ratio: Float?
        get() = if (width > 0 && height > 0) width.toFloat() / height else null
}

@Stable
internal class AdminImageSizes(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val sizes = mutableStateMapOf<String, AdminImageSize>()

    operator fun get(address: String?): AdminImageSize? = address?.let { sizes[it] }

    fun measure(address: String, result: SuccessResult) {
        if (address in sizes) return
        scope.launch {
            val size =
                withContext(Dispatchers.IO) { result.diskCacheKey?.let(::readDownloaded) }
                    ?: result.shownSize()
            if (size != null) sizes[address] = size
        }
    }

    private fun readDownloaded(diskCacheKey: String): AdminImageSize? =
        try {
            val diskCache = SingletonImageLoader.get(context).diskCache
            diskCache?.openSnapshot(diskCacheKey)?.use {
                val file = it.data.toFile()
                val bounds = imageBounds { options -> BitmapFactory.decodeFile(file.path, options) }
                bounds?.let { AdminImageSize(bounds.width, bounds.height, file.length()) }
            }
        } catch (_: IOException) {
            null
        }

    private fun SuccessResult.shownSize(): AdminImageSize? =
        if (isSampled) null
        else AdminImageSize(width = image.width, height = image.height, sizeBytes = 0)
}

@Composable
internal fun rememberAdminImageSizes(): AdminImageSizes {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    return remember(context, scope) { AdminImageSizes(context, scope) }
}
