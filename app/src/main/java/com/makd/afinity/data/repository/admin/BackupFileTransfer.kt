package com.makd.afinity.data.repository.admin

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okio.BufferedSink
import okio.buffer
import okio.source
import timber.log.Timber

private const val UNKNOWN_SIZE = -1L
private const val FULL_PERCENT = 100
private const val WRITE_TRUNCATING = "wt"
private const val MAX_TEXT_BYTES = 5 * 1024 * 1024L

internal class PickedFile(val name: String, val size: Long?)

internal fun ContentResolver.describe(uri: Uri): PickedFile? =
    try {
        query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val name = cursor.getString(0) ?: return null
                PickedFile(name = name, size = if (cursor.isNull(1)) null else cursor.getLong(1))
            }
    } catch (e: SecurityException) {
        Timber.w(e, "Cannot read the picked file")
        null
    }

internal fun ContentResolver.readSmallText(uri: Uri): String? =
    try {
        openInputStream(uri)?.source()?.buffer()?.use { source ->
            if (source.request(MAX_TEXT_BYTES + 1)) null else source.readUtf8()
        }
    } catch (e: SecurityException) {
        Timber.w(e, "Cannot read the picked file")
        null
    } catch (e: IOException) {
        Timber.w(e, "Cannot read the picked file")
        null
    }

internal class PickedFileBody(
    private val resolver: ContentResolver,
    private val uri: Uri,
    private val size: Long?,
    private val onProgress: (percent: Int?) -> Unit,
) : RequestBody() {

    override fun contentType(): MediaType = "application/octet-stream".toMediaType()

    override fun contentLength(): Long = size ?: UNKNOWN_SIZE

    override fun writeTo(sink: BufferedSink) {
        val source =
            try {
                resolver.openInputStream(uri)
            } catch (e: SecurityException) {
                throw IOException("Cannot read the picked file", e)
            }
        (source ?: throw FileNotFoundException("The picked file cannot be opened")).use { input ->
            input.forEachChunk(size, onProgress) { buffer, count -> sink.write(buffer, 0, count) }
        }
    }
}

internal suspend fun ResponseBody.saveTo(
    resolver: ContentResolver,
    target: Uri,
    size: Long?,
    onProgress: (percent: Int?) -> Unit,
) {
    val context = currentCoroutineContext()
    use { body ->
        val output: OutputStream =
            resolver.openOutputStream(target, WRITE_TRUNCATING)
                ?: throw FileNotFoundException("The chosen file cannot be opened")
        output.use {
            body.byteStream().forEachChunk(size, onProgress) { buffer, count ->
                context.ensureActive()
                it.write(buffer, 0, count)
            }
        }
    }
}

internal fun ContentResolver.deleteQuietly(uri: Uri) {
    runCatching { DocumentsContract.deleteDocument(this, uri) }
        .onFailure { Timber.w(it, "Failed to remove an unfinished file") }
}

private inline fun InputStream.forEachChunk(
    size: Long?,
    onProgress: (percent: Int?) -> Unit,
    onChunk: (buffer: ByteArray, count: Int) -> Unit,
) {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    val total = size?.takeIf { it > 0 }
    var done = 0L
    var lastPercent: Int? = null
    while (true) {
        val count = read(buffer)
        if (count < 0) return
        onChunk(buffer, count)
        done += count
        val percent = total?.let { (done * FULL_PERCENT / it).toInt().coerceIn(0, FULL_PERCENT) }
        if (percent != lastPercent) {
            lastPercent = percent
            onProgress(percent)
        }
    }
}
