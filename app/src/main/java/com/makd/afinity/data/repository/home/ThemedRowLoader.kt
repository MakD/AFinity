package com.makd.afinity.data.repository.home

import com.makd.afinity.data.manager.BackgroundWorkQueue
import com.makd.afinity.data.models.HomeTheme
import com.makd.afinity.data.models.curated.CuratedListEntry
import com.makd.afinity.data.models.extensions.toAfinityItem
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.ItemFilterCriteria
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.curated.CuratedListRepository
import com.makd.afinity.data.repository.media.MediaRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import timber.log.Timber

internal fun <T> List<T>.inRandomOrder(seed: Long, id: (T) -> UUID): List<T> = map { item ->
    item to Random(seed xor id(item).mostSignificantBits).nextLong()
}
    .sortedBy { (_, rank) -> rank }
    .map { (item, _) -> item }

@Singleton
class ThemedRowLoader
@Inject
constructor(
    private val curatedListRepository: CuratedListRepository,
    private val mediaRepository: MediaRepository,
    private val homeCacheRepository: HomeCacheRepository,
    private val backgroundWorkQueue: BackgroundWorkQueue,
) {
    class CachedRow(val items: List<AfinityItem>, val isFresh: Boolean)

    suspend fun cached(sessionKey: String, theme: HomeTheme, date: LocalDate): CachedRow? {
        val (items, savedAt) =
            homeCacheRepository.getItemsStamped(cacheKey(sessionKey, theme)) ?: return null
        if (items.isEmpty()) return null
        val savedOn = Instant.ofEpochMilli(savedAt).atZone(ZoneId.systemDefault()).toLocalDate()
        val isRecent = System.currentTimeMillis() - savedAt in 0 until CACHE_TTL
        return CachedRow(items, isFresh = isRecent && savedOn == date)
    }

    suspend fun load(
        sessionKey: String,
        theme: HomeTheme,
        date: LocalDate,
    ): List<AfinityItem>? {
        val lists = coroutineScope {
            theme.lists.map { async { curatedListRepository.entries(it) } }.awaitAll()
        }
        return backgroundWorkQueue.run("themed row ${theme.name}") {
            val listed = listedIds(lists.filterNotNull().flatten())
            val tagged = taggedIds(theme.tags)
            val isComplete = listed != null && tagged != null && lists.none { it == null }
            val picked = pick(listed.orEmpty() + tagged.orEmpty(), theme, date)
            when {
                picked.isNotEmpty() ->
                    fetch(picked)?.also {
                        homeCacheRepository.putItems(cacheKey(sessionKey, theme), it)
                    }
                isComplete -> emptyList()
                else -> null
            }
        }
    }

    private suspend fun listedIds(entries: List<CuratedListEntry>): List<UUID>? =
        curatedListRepository.ownedIds(entries).getOrElse { e ->
            if (e is CancellationException) throw e
            Timber.w(e, "Failed to match a themed row with the library")
            null
        }

    private suspend fun taggedIds(tags: List<String>): List<UUID>? {
        if (tags.isEmpty()) return emptyList()
        return mediaRepository
            .getItemsResult(
                includeItemTypes = ITEM_TYPES,
                fields = emptyList(),
                criteria = ItemFilterCriteria(tags = tags),
                enableImages = false,
                enableUserData = false,
            )
            .getOrElse { e ->
                if (e is CancellationException) throw e
                Timber.w(e, "Failed to load tagged titles for a themed row")
                return null
            }
            .items
            .map { it.id }
    }

    private suspend fun fetch(ids: List<UUID>): List<AfinityItem>? {
        val baseUrl = mediaRepository.getBaseUrl()
        val order = ids.withIndex().associate { (index, id) -> id to index }
        return mediaRepository
            .getItemsByIdsResult(
                ids = ids,
                fields = FieldSets.MEDIA_ITEM_CARDS,
                enableUserData = true,
            )
            .getOrElse { e ->
                if (e is CancellationException) throw e
                Timber.w(e, "Failed to load the titles of a themed row")
                return null
            }
            .mapNotNull { it.toAfinityItem(baseUrl) }
            .sortedBy { order[it.id] ?: Int.MAX_VALUE }
    }

    private fun pick(ids: List<UUID>, theme: HomeTheme, date: LocalDate): List<UUID> {
        val seed = date.toEpochDay() * HomeTheme.entries.size + theme.ordinal
        return ids.distinct().inRandomOrder(seed) { it }.take(ROW_SIZE)
    }

    private fun cacheKey(sessionKey: String, theme: HomeTheme) =
        "home_sec_${sessionKey}_theme_${theme.name.lowercase()}"

    private companion object {
        const val ROW_SIZE = 20
        val ITEM_TYPES = listOf("MOVIE", "SERIES")
        val CACHE_TTL = 6.hours.inWholeMilliseconds
    }
}
