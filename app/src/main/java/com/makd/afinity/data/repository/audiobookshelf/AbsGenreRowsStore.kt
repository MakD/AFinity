package com.makd.afinity.data.repository.audiobookshelf

import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.home.HomeCacheRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import timber.log.Timber

@Serializable private data class AbsGenreLayout(val genres: List<String>)

data class AbsGenreScope(val absUserId: String, val libraryIds: List<String>) {
    val key: String = "${absUserId}_${libraryIds.sorted().joinToString(",").hashCode()}"
}

@Singleton
class AbsGenreRowsStore
@Inject
constructor(
    private val homeCache: HomeCacheRepository,
    private val repository: AudiobookshelfRepository,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val itemsSerializer = ListSerializer(LibraryItem.serializer())

    private val _cleared = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val cleared: SharedFlow<Unit> = _cleared.asSharedFlow()

    suspend fun clear() {
        homeCache.invalidateByPrefix(KEY_PREFIX)
        _cleared.tryEmit(Unit)
    }

    suspend fun cachedLayout(scope: AbsGenreScope): List<String>? {
        val raw = homeCache.getRaw(layoutKey(scope), TTL_MS) ?: return null
        return decode(raw, AbsGenreLayout.serializer())?.genres
    }

    suspend fun buildLayout(scope: AbsGenreScope): List<String>? {
        val genres = repository.getGenres(scope.libraryIds).getOrNull() ?: return null
        val picked = genres.shuffled().take(GENRE_ROW_COUNT)
        if (picked.isNotEmpty()) saveLayout(scope, picked)
        return picked
    }

    suspend fun removeGenre(scope: AbsGenreScope, genre: String) {
        val current = cachedLayout(scope) ?: return
        if (genre in current) saveLayout(scope, current - genre)
    }

    suspend fun items(scope: AbsGenreScope, genre: String): List<LibraryItem>? {
        homeCache.getRaw(itemsKey(scope, genre), TTL_MS)?.let { raw ->
            decode(raw, itemsSerializer)?.let {
                return it
            }
        }
        val results = coroutineScope {
            scope.libraryIds
                .map { libraryId ->
                    async { repository.getGenreItemsLimited(libraryId, genre, ITEMS_PER_ROW) }
                }
                .awaitAll()
        }
        if (results.all { it.isFailure }) return null
        val items =
            results
                .flatMap { it.getOrNull().orEmpty() }
                .distinctBy { it.id }
                .shuffled()
                .take(ITEMS_PER_ROW)
        if (results.any { it.isFailure }) return items.ifEmpty { null }
        homeCache.putRaw(itemsKey(scope, genre), json.encodeToString(itemsSerializer, items))
        return items
    }

    private suspend fun saveLayout(scope: AbsGenreScope, genres: List<String>) {
        homeCache.putRaw(
            layoutKey(scope),
            json.encodeToString(AbsGenreLayout.serializer(), AbsGenreLayout(genres)),
        )
    }

    private fun <T> decode(raw: String, serializer: KSerializer<T>): T? =
        try {
            json.decodeFromString(serializer, raw)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Ignoring unreadable Audiobookshelf genre cache entry")
            null
        }

    private fun layoutKey(scope: AbsGenreScope) = "${KEY_PREFIX}layout_${scope.key}"

    private fun itemsKey(scope: AbsGenreScope, genre: String) =
        "${KEY_PREFIX}items_${scope.key}_$genre"

    private companion object {
        const val KEY_PREFIX = "abs_genre_"
        const val TTL_MS = 24 * 60 * 60 * 1000L
        const val GENRE_ROW_COUNT = 15
        const val ITEMS_PER_ROW = 15
    }
}
