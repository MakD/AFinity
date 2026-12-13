package com.makd.afinity.data.repository.home

import com.makd.afinity.data.database.AfinityTypeConverters
import com.makd.afinity.data.database.dao.HomeCacheDao
import com.makd.afinity.data.database.entities.HomeCacheEntity
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.withBaseUrl
import com.makd.afinity.data.repository.DeletedItemsRepository
import com.makd.afinity.data.store.ItemStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber

@Serializable private data class StringList(val items: List<String>)

@Singleton
class HomeCacheRepository
@Inject
constructor(
    private val dao: HomeCacheDao,
    private val deletedItemsRepository: DeletedItemsRepository,
    private val itemStore: ItemStore,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val converters = AfinityTypeConverters()

    private fun AfinityItem.rebase(baseUrl: String?): AfinityItem {
        if (baseUrl.isNullOrBlank()) return this
        return when (this) {
            is AfinityMovie -> copy(images = images.withBaseUrl(baseUrl))
            is AfinityShow -> copy(images = images.withBaseUrl(baseUrl))
            is AfinityEpisode -> copy(images = images.withBaseUrl(baseUrl))
            is AfinityBoxSet -> copy(images = images.withBaseUrl(baseUrl))
            else -> this
        }
    }

    suspend fun getItems(
        key: String,
        baseUrl: String? = null,
        maxAgeMs: Long? = null,
    ): List<AfinityItem>? {
        val entity = dao.get(key) ?: return null
        if (maxAgeMs != null && System.currentTimeMillis() - entity.updatedAt > maxAgeMs) {
            return null
        }
        return decodeItems(entity, baseUrl)
    }

    suspend fun getItemsStamped(
        key: String,
        baseUrl: String? = null,
    ): Pair<List<AfinityItem>, Long>? {
        val entity = dao.get(key) ?: return null
        val items = decodeItems(entity, baseUrl) ?: return null
        return items to entity.updatedAt
    }

    private suspend fun decodeItems(entity: HomeCacheEntity, baseUrl: String?): List<AfinityItem>? =
        try {
            val wrapper = json.decodeFromString<StringList>(entity.json)
            val items = wrapper.items.mapNotNull { converters.toAfinityItem(it)?.rebase(baseUrl) }
            deletedItemsRepository
                .retainAlive(items) { it.id.toString() }
                .also(itemStore::putCached)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to deserialize AfinityItem list for key=${entity.key}")
            null
        }

    suspend fun putItems(key: String, items: List<AfinityItem>) {
        if (items.isEmpty()) return
        try {
            deletedItemsRepository.unmark(items.map { it.id.toString() })
            val strings = items.mapNotNull { converters.fromAfinityItem(it) }
            val jsonStr = json.encodeToString(StringList(strings))
            dao.upsert(HomeCacheEntity(key, jsonStr, System.currentTimeMillis()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to cache AfinityItem list for key=$key")
        }
    }

    suspend fun getLatestMovies(key: String, baseUrl: String? = null): List<AfinityMovie>? {
        val entity = dao.get(key) ?: return null
        return try {
            val wrapper = json.decodeFromString<StringList>(entity.json)
            val movies =
                wrapper.items.mapNotNull {
                    converters.toAfinityMovie(it)?.rebase(baseUrl) as? AfinityMovie
                }
            deletedItemsRepository
                .retainAlive(movies) { it.id.toString() }
                .also(itemStore::putCached)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to deserialize AfinityMovie list for key=$key")
            null
        }
    }

    suspend fun putLatestMovies(key: String, movies: List<AfinityMovie>) {
        if (movies.isEmpty()) return
        try {
            deletedItemsRepository.unmark(movies.map { it.id.toString() })
            val strings = movies.mapNotNull { converters.fromAfinityMovie(it) }
            val jsonStr = json.encodeToString(StringList(strings))
            dao.upsert(HomeCacheEntity(key, jsonStr, System.currentTimeMillis()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to cache AfinityMovie list for key=$key")
        }
    }

    suspend fun getLatestShows(key: String, baseUrl: String? = null): List<AfinityShow>? {
        val entity = dao.get(key) ?: return null
        return try {
            val wrapper = json.decodeFromString<StringList>(entity.json)
            val shows =
                wrapper.items.mapNotNull {
                    converters.toAfinityShow(it)?.rebase(baseUrl) as? AfinityShow
                }
            deletedItemsRepository
                .retainAlive(shows) { it.id.toString() }
                .also(itemStore::putCached)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to deserialize AfinityShow list for key=$key")
            null
        }
    }

    suspend fun putLatestShows(key: String, shows: List<AfinityShow>) {
        if (shows.isEmpty()) return
        try {
            deletedItemsRepository.unmark(shows.map { it.id.toString() })
            val strings = shows.mapNotNull { converters.fromAfinityShow(it) }
            val jsonStr = json.encodeToString(StringList(strings))
            dao.upsert(HomeCacheEntity(key, jsonStr, System.currentTimeMillis()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to cache AfinityShow list for key=$key")
        }
    }

    suspend fun getRaw(key: String, maxAgeMs: Long? = null): String? {
        val entity = dao.get(key) ?: return null
        if (maxAgeMs != null && System.currentTimeMillis() - entity.updatedAt > maxAgeMs) {
            return null
        }
        return entity.json
    }

    suspend fun getRawStamped(key: String): Pair<String, Long>? =
        dao.get(key)?.let { it.json to it.updatedAt }

    suspend fun putRaw(key: String, value: String) {
        dao.upsert(HomeCacheEntity(key, value, System.currentTimeMillis()))
    }

    suspend fun patchItem(sessionKey: String, updatedItem: AfinityItem) =
        withContext(Dispatchers.IO) {
            val itemId = updatedItem.id.toString()

            when (updatedItem) {
                is AfinityMovie ->
                    dao.get("latest_movies_$sessionKey")?.let { entity ->
                        patchEntity(
                            entity = entity,
                            itemId = itemId,
                            decodeId = { converters.toAfinityMovie(it)?.id?.toString() },
                            encoded = converters.fromAfinityMovie(updatedItem),
                        )
                    }
                is AfinityShow ->
                    dao.get("latest_shows_$sessionKey")?.let { entity ->
                        patchEntity(
                            entity = entity,
                            itemId = itemId,
                            decodeId = { converters.toAfinityShow(it)?.id?.toString() },
                            encoded = converters.fromAfinityShow(updatedItem),
                        )
                    }
                else -> Unit
            }

            val encodedItem = converters.fromAfinityItem(updatedItem) ?: return@withContext
            dao.getByPrefix("home_sec_${sessionKey}_").forEach { entity ->
                patchEntity(
                    entity = entity,
                    itemId = itemId,
                    decodeId = { converters.toAfinityItem(it)?.id?.toString() },
                    encoded = encodedItem,
                )
            }
        }

    private suspend fun patchEntity(
        entity: HomeCacheEntity,
        itemId: String,
        decodeId: (String) -> String?,
        encoded: String?,
    ) {
        if (encoded == null) return
        if (!entity.json.contains(itemId)) return
        val wrapper =
            try {
                json.decodeFromString<StringList>(entity.json)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to decode home cache row for patch: key=${entity.key}")
                return
            }
        var changed = false
        val patched =
            wrapper.items.map { raw ->
                if (decodeId(raw) == itemId) {
                    changed = true
                    encoded
                } else raw
            }
        if (!changed) return
        try {
            dao.upsert(entity.copy(json = json.encodeToString(StringList(patched))))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to persist patched home cache row: key=${entity.key}")
        }
    }

    suspend fun invalidate(key: String) = dao.delete(key)

    suspend fun invalidateAll() = dao.deleteAll()
}
