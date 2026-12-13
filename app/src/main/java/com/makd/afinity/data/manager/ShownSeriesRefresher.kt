package com.makd.afinity.data.manager

import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.di.ApplicationScope
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import timber.log.Timber

@Singleton
class ShownSeriesRefresher
@Inject
constructor(
    private val mediaChangeManager: MediaChangeManager,
    private val mediaRepository: MediaRepository,
    private val itemStore: ItemStore,
    @param:ApplicationScope private val scope: CoroutineScope,
) {

    private val started = AtomicBoolean(false)

    @OptIn(FlowPreview::class)
    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            mediaChangeManager.batches
                .filter { batch -> batch.changes.any { it.isUnmatchedSeriesChange() } }
                .debounce(DEBOUNCE_MS)
                .collect { batch -> refresh(batch.itemIds) }
        }
    }

    private fun MediaChangeEvent.isUnmatchedSeriesChange(): Boolean {
        if (!isUserDataChange) return false
        val series = seriesId ?: return false
        return !itemStore.isRetained(series) || seasonId?.let { !itemStore.isRetained(it) } == true
    }

    private suspend fun refresh(batchIds: Set<UUID>) {
        try {
            val ids = itemStore.retainedShowsAndSeasons().map { it.id }.filterNot { it in batchIds }
            if (ids.isEmpty()) return
            ids.chunked(CHUNK).forEach { chunk ->
                val fresh = mediaRepository.getItemsByIds(chunk, FieldSets.REFRESH_USER_DATA)
                if (fresh.isNotEmpty()) itemStore.putUserDataFrom(fresh)
            }
            Timber.d("Refreshed ${ids.size} shown shows and seasons after an unmatched change")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to refresh shown shows and seasons")
        }
    }

    private companion object {
        const val DEBOUNCE_MS = 500L
        const val CHUNK = 100
    }
}
