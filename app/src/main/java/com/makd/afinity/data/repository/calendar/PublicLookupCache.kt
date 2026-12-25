package com.makd.afinity.data.repository.calendar

import com.makd.afinity.data.repository.home.HomeCacheRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import timber.log.Timber

internal class PublicLookupCache<V>(
    private val homeCacheRepository: HomeCacheRepository,
    name: String,
    valueSerializer: KSerializer<V>,
) {
    private val key = "${HomeCacheRepository.PUBLIC_LIST_PREFIX}$name"
    private val serializer = MapSerializer(String.serializer(), valueSerializer)
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private var entries: Map<String, V>? = null

    suspend fun read(): Map<String, V> = mutex.withLock { loaded() }

    suspend fun putAll(values: Map<String, V>, keep: (V) -> Boolean): Map<String, V> =
        mutex.withLock {
            val updated = loaded().filterValues(keep) + values
            entries = updated
            try {
                homeCacheRepository.putRaw(key, json.encodeToString(serializer, updated))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to save $key")
            }
            updated
        }

    private suspend fun loaded(): Map<String, V> {
        entries?.let {
            return it
        }
        val stored =
            try {
                homeCacheRepository.getRaw(key)?.let { json.decodeFromString(serializer, it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to read $key")
                null
            }
        return stored.orEmpty().also { entries = it }
    }
}
