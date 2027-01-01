package com.makd.afinity.data.repository.admin

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

private const val DEFAULT_MIME_TYPE = "image/jpeg"

class PickedImage(val bytes: ByteArray, val mimeType: String)

data class ImageBounds(val width: Int, val height: Int, val mimeType: String?)

internal suspend fun ContentResolver.readPickedImage(uri: Uri): PickedImage? =
    withContext(Dispatchers.IO) {
        try {
            val bytes = openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
            PickedImage(bytes, getType(uri) ?: DEFAULT_MIME_TYPE)
        } catch (e: IOException) {
            Timber.e(e, "Failed to read picked image")
            null
        } catch (e: SecurityException) {
            Timber.e(e, "No access to picked image")
            null
        }
    }

internal fun imageBounds(decode: (BitmapFactory.Options) -> Unit): ImageBounds? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(options)
    return if (options.outWidth > 0 && options.outHeight > 0) {
        ImageBounds(options.outWidth, options.outHeight, options.outMimeType)
    } else {
        null
    }
}
