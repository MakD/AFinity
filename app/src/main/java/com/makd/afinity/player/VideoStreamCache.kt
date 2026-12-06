package com.makd.afinity.player

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.makd.afinity.data.repository.PreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

@UnstableApi
@Singleton
class VideoStreamCache
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val databaseProvider: DatabaseProvider,
    private val preferencesRepository: PreferencesRepository,
) {
    private val mutex = Mutex()
    @Volatile private var cache: SimpleCache? = null

    suspend fun get(): SimpleCache =
        cache
            ?: mutex.withLock {
                cache ?: withContext(Dispatchers.IO) { open() }.also { cache = it }
            }

    fun getIfOpen(): SimpleCache? = cache

    private suspend fun open(): SimpleCache {
        val sizeMb =
            try {
                preferencesRepository.getVideoCacheSizeMb()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to read video cache size, using default")
                DEFAULT_SIZE_MB
            }
        val evictor = LeastRecentlyUsedCacheEvictor(sizeMb * 1024L * 1024L)
        return SimpleCache(File(context.cacheDir, CACHE_DIR), evictor, databaseProvider)
    }

    private companion object {
        const val CACHE_DIR = "exo_media_cache"
        const val DEFAULT_SIZE_MB = 1024
    }
}
