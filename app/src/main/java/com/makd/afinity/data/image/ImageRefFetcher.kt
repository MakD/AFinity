package com.makd.afinity.data.image

import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import java.io.IOException

class ImageRefFetcher(
    private val ref: String,
    private val options: Options,
    private val imageLoader: ImageLoader,
    private val resolve: suspend (String) -> String?,
    private val awaitSettledAddress: suspend () -> Unit,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val diskCacheKey = options.diskCacheKey ?: ref
        val url =
            resolve(ref)
                ?: return cachedResult(diskCacheKey) ?: throw UnresolvedImageRefException(ref)
        return try {
            fetch(url, diskCacheKey)
        } catch (e: IOException) {
            awaitSettledAddress()
            val settledUrl = resolve(ref)
            if (settledUrl == null || settledUrl == url) throw e
            fetch(settledUrl, diskCacheKey)
        }
    }

    private suspend fun fetch(url: String, diskCacheKey: String): FetchResult? {
        val delegateOptions = options.copy(diskCacheKey = diskCacheKey)
        val mapped = imageLoader.components.map(url, delegateOptions)
        val (fetcher, _) =
            imageLoader.components.newFetcher(mapped, delegateOptions, imageLoader)
                ?: throw UnresolvedImageRefException(ref)
        return fetcher.fetch()
    }

    private fun cachedResult(diskCacheKey: String): FetchResult? {
        if (!options.diskCachePolicy.readEnabled) return null
        val diskCache = imageLoader.diskCache ?: return null
        val snapshot = diskCache.openSnapshot(diskCacheKey) ?: return null
        return SourceFetchResult(
            source =
                ImageSource(
                    file = snapshot.data,
                    fileSystem = diskCache.fileSystem,
                    diskCacheKey = diskCacheKey,
                    closeable = snapshot,
                ),
            mimeType = null,
            dataSource = DataSource.DISK,
        )
    }

    class Factory(
        private val resolve: suspend (String) -> String?,
        private val awaitSettledAddress: suspend () -> Unit,
    ) : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.scheme != ImageRef.SCHEME) return null
            return ImageRefFetcher(
                data.toString(),
                options,
                imageLoader,
                resolve,
                awaitSettledAddress,
            )
        }
    }
}

class UnresolvedImageRefException(ref: String) :
    IllegalStateException("No address available for $ref")
