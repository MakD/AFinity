package com.makd.afinity.data.repository.curated

import com.makd.afinity.data.manager.BackgroundWorkQueue
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.curated.CuratedList
import com.makd.afinity.data.models.curated.CuratedListEntry
import com.makd.afinity.data.models.curated.CuratedListPage
import com.makd.afinity.data.models.curated.CuratedListSource
import com.makd.afinity.data.models.curated.CuratedListTitle
import com.makd.afinity.data.models.curated.CuratedPlacement
import com.makd.afinity.data.models.extensions.toAfinityItem
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.LibraryIndexEntry
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.home.HomeCacheRepository
import com.makd.afinity.data.repository.media.LibraryIndexRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.di.ApplicationScope
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jellyfin.sdk.model.api.BaseItemKind
import timber.log.Timber

@Singleton
class CuratedListRepository
@Inject
constructor(
    private val okHttpClient: OkHttpClient,
    private val homeCacheRepository: HomeCacheRepository,
    private val libraryIndexRepository: LibraryIndexRepository,
    private val backgroundWorkQueue: BackgroundWorkQueue,
    private val mediaRepository: MediaRepository,
    private val sessionManager: SessionManager,
    private val preferencesRepository: PreferencesRepository,
    private val tmdbListFetcher: TmdbListFetcher,
    private val wikidataListFetcher: WikidataListFetcher,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val sourceLocks = ConcurrentHashMap<String, Mutex>()
    private val storedLists = ConcurrentHashMap<String, StoredList>()
    private val pageLocks = ConcurrentHashMap<CuratedList, Mutex>()
    private val refreshMutex = Mutex()
    private val ownedRefreshMutex = Mutex()
    private val ownedWriteMutex = Mutex()
    private val placementIndex = MutableStateFlow<PlacementIndex?>(null)
    private var nextRefreshAt = 0L
    private var refreshedAccess: ListAccess? = null
    private var ownedRetryAt = 0L

    @Volatile private var ownedTitles: OwnedTitles? = null

    fun prepare() {
        scope.launch(Dispatchers.IO) {
            if (!preferencesRepository.getShowCuratedLists()) return@launch
            refreshIfNeeded()
            refreshOwnedIfNeeded()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun placements(
        imdbId: String?,
        tmdbId: String?,
        isSeries: Boolean,
    ): Flow<List<CuratedPlacement>> =
        preferencesRepository
            .getShowCuratedListsFlow()
            .distinctUntilChanged()
            .flatMapLatest { isShown ->
                if (isShown) placementIndex.filterNotNull().take(1).onStart { prepare() }
                else flowOf(null)
            }
            .map { it?.find(imdbId, tmdbId, isSeries).orEmpty() }
            .distinctUntilChanged()

    suspend fun entries(source: CuratedListSource): List<CuratedListEntry>? =
        sourceLocks
            .getOrPut(source.key) { Mutex() }
            .withLock {
                val stored = readStored(source)
                if (stored?.isFresh == true) return@withLock stored.entries
                val downloaded = download(source)
                if (downloaded.isNullOrEmpty()) return@withLock stored?.entries
                store(source, downloaded)
                downloaded
            }

    suspend fun ownedIds(entries: List<CuratedListEntry>): Result<List<UUID>> =
        libraryLookup(entries).map { lookup -> entries.mapNotNull(lookup::find).distinct() }

    suspend fun ownedCount(list: CuratedList): Int? {
        val titles = savedTitles(list) ?: titlesResult(list).getOrNull() ?: return null
        return titles.mapNotNull { it.itemId }.distinct().size
    }

    suspend fun savedPage(list: CuratedList): CuratedListPage? =
        withContext(Dispatchers.Default) {
            val sessionKey = sessionKey() ?: return@withContext null
            val titles = savedTitles(list) ?: return@withContext null
            val items =
                homeCacheRepository.getItems(itemsCacheKey(sessionKey, list))
                    ?: if (titles.none { it.itemId != null }) emptyList()
                    else return@withContext null
            CuratedListPage(titles, items)
        }

    suspend fun loadPage(list: CuratedList): CuratedListPage {
        val requestedAt = System.currentTimeMillis()
        return pageLocks
            .getOrPut(list) { Mutex() }
            .withLock {
                val savedAt =
                    sessionKey()?.let {
                        homeCacheRepository.cachedAt(itemsCacheKey(it, list))
                    }
                val justSaved =
                    if (savedAt != null && savedAt >= requestedAt) savedPage(list) else null
                justSaved ?: fetchPage(list)
            }
    }

    suspend fun preparePages(lists: List<CuratedList>) {
        val sessionKey = sessionKey() ?: return
        lists.forEach { list ->
            val savedAt = homeCacheRepository.cachedAt(itemsCacheKey(sessionKey, list)) ?: 0L
            if (System.currentTimeMillis() - savedAt in 0 until PAGE_TTL_MS) return@forEach
            try {
                backgroundWorkQueue.run("curated page ${list.id}") { loadPage(list) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to prepare list ${list.id}")
            }
        }
    }

    private suspend fun fetchPage(list: CuratedList): CuratedListPage {
        val sessionKey = sessionKey()
        val titles = titlesResult(list).getOrThrow()
        val items = fetchItems(titles.mapNotNull { it.itemId }.distinct())
        if (sessionKey != null && sessionKey == sessionKey()) {
            updateOwned(sessionKey, titles)
            val key = itemsCacheKey(sessionKey, list)
            if (items.isEmpty()) homeCacheRepository.invalidate(key)
            else homeCacheRepository.putItems(key, items)
        }
        return CuratedListPage(titles, items)
    }

    private suspend fun fetchItems(ids: List<UUID>): List<AfinityItem> {
        val baseUrl = mediaRepository.getBaseUrl()
        val permits = Semaphore(PARALLEL_PAGES)
        return coroutineScope {
            ids.chunked(PAGE_SIZE)
                .map { page ->
                    async {
                        permits.withPermit {
                            mediaRepository
                                .getItemsByIdsResult(
                                    ids = page,
                                    fields = FieldSets.MEDIA_ITEM_CARDS,
                                    enableUserData = true,
                                )
                                .getOrThrow()
                                .mapNotNull { it.toAfinityItem(baseUrl) }
                        }
                    }
                }
                .awaitAll()
                .flatten()
        }
    }

    private suspend fun titlesResult(list: CuratedList): Result<List<CuratedListTitle>> {
        val entries =
            entries(list.source)
                ?: return Result.failure(IOException("List ${list.id} is not available"))
        return libraryLookup(entries).map { lookup -> entries.toTitles(lookup::find) }
    }

    private suspend fun savedTitles(list: CuratedList): List<CuratedListTitle>? {
        val sessionKey = sessionKey() ?: return null
        val entries = readStored(list.source)?.entries ?: return null
        val owned = readOwned(sessionKey) ?: return null
        return entries.toTitles { owned.idsByKey[it.key] }
    }

    private fun List<CuratedListEntry>.toTitles(
        findItem: (CuratedListEntry) -> UUID?,
    ): List<CuratedListTitle> = mapIndexed { index, entry ->
        CuratedListTitle(position = index + 1, entry = entry, itemId = findItem(entry))
    }

    private suspend fun refreshOwnedIfNeeded() {
        ownedRefreshMutex.withLock {
            val sessionKey = sessionKey() ?: return
            val stored = CuratedList.entries.mapNotNull { readStored(it.source) }
            if (stored.isEmpty()) return

            val now = System.currentTimeMillis()
            val owned = readOwned(sessionKey)
            val isFresh =
                owned != null &&
                    now - owned.savedAt in 0 until OWNED_TTL_MS &&
                    stored.all { it.savedAt <= owned.savedAt }
            if (isFresh || now < ownedRetryAt) return

            val entries = stored.flatMap { it.entries }.distinctBy { it.key }
            backgroundWorkQueue
                .run("curated owned titles") { libraryLookup(entries) }
                .fold(
                    onSuccess = { lookup ->
                        if (sessionKey != sessionKey()) return
                        val idsByKey = HashMap<String, UUID>()
                        entries.forEach { entry ->
                            lookup.find(entry)?.let { idsByKey[entry.key] = it }
                        }
                        ownedWriteMutex.withLock {
                            saveOwned(OwnedTitles(sessionKey, now, idsByKey))
                        }
                    },
                    onFailure = { e ->
                        Timber.w(e, "Failed to match lists with the library")
                        ownedRetryAt = now + RETRY_INTERVAL_MS
                    },
                )
        }
    }

    private suspend fun updateOwned(sessionKey: String, titles: List<CuratedListTitle>) {
        ownedWriteMutex.withLock {
            val current = readOwned(sessionKey) ?: return
            val idsByKey = HashMap(current.idsByKey)
            titles.forEach { title ->
                val key = title.entry.key
                if (title.itemId != null) idsByKey[key] = title.itemId else idsByKey.remove(key)
            }
            if (idsByKey == current.idsByKey) return
            saveOwned(OwnedTitles(sessionKey, current.savedAt, idsByKey))
        }
    }

    private suspend fun readOwned(sessionKey: String): OwnedTitles? {
        ownedTitles
            ?.takeIf { it.sessionKey == sessionKey }
            ?.let {
                return it
            }
        val raw = homeCacheRepository.getRaw(ownedCacheKey(sessionKey)) ?: return null
        return try {
            val stored = json.decodeFromString<StoredOwnedTitles>(raw)
            OwnedTitles(
                    sessionKey = sessionKey,
                    savedAt = stored.savedAt,
                    idsByKey = stored.ids.mapValues { UUID.fromString(it.value) },
                )
                .also { ownedTitles = it }
        } catch (e: IllegalArgumentException) {
            Timber.w(e, "Failed to read stored owned titles")
            null
        }
    }

    private suspend fun saveOwned(owned: OwnedTitles) {
        ownedTitles = owned
        try {
            val ids = owned.idsByKey.mapValues { it.value.toString() }
            homeCacheRepository.putRaw(
                ownedCacheKey(owned.sessionKey),
                json.encodeToString(StoredOwnedTitles(owned.savedAt, ids)),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to store owned titles")
        }
    }

    private val CuratedListEntry.key: String
        get() = imdbId ?: CuratedListParser.tmdbKey(tmdbId, isSeries).orEmpty()

    private fun sessionKey(): String? {
        val session = sessionManager.currentSession.value ?: return null
        if (session.serverId.isBlank()) return null
        return "${session.serverId}_${session.userId}"
    }

    private fun itemsCacheKey(sessionKey: String, list: CuratedList) =
        "curated_items_${sessionKey}_${list.id}"

    private fun ownedCacheKey(sessionKey: String) = "curated_owned_$sessionKey"

    private suspend fun refreshIfNeeded() {
        refreshMutex.withLock {
            val access = ListAccess(tmdbListFetcher.access(), wikidataListFetcher.isAvailable())
            val now = System.currentTimeMillis()
            if (now < nextRefreshAt && access == refreshedAccess) return

            val available =
                CuratedList.entries.filter { list ->
                    when (list.source) {
                        is CuratedListSource.Web -> true
                        is CuratedListSource.Tmdb -> access.tmdb.isAvailable
                        is CuratedListSource.Wikidata -> access.hasWikidata
                    }
                }
            val loaded = ConcurrentHashMap<CuratedList, List<CuratedListEntry>>()
            val expired = mutableListOf<CuratedList>()
            available.forEach { list ->
                val stored = readStored(list.source)
                if (stored != null) loaded[list] = stored.entries
                if (stored?.isFresh != true) expired += list
            }
            val (slow, fast) = expired.partition { it.source is CuratedListSource.Wikidata }
            if (fast.all { loaded.containsKey(it) }) publish(loaded)

            coroutineScope {
                val downloads = launch { downloadInto(loaded, fast) }
                if (withTimeoutOrNull(FIRST_SHOW_WAIT_MS) { downloads.join() } == null) {
                    publish(loaded)
                }
                downloads.join()
            }
            publish(loaded)

            if (slow.isNotEmpty()) {
                downloadInto(loaded, slow)
                publish(loaded)
            }

            val complete = expired.all { readStored(it.source)?.isFresh == true }
            refreshedAccess = access
            nextRefreshAt =
                System.currentTimeMillis() + if (complete) CHECK_INTERVAL_MS else RETRY_INTERVAL_MS
        }
    }

    private suspend fun downloadInto(
        loaded: ConcurrentHashMap<CuratedList, List<CuratedListEntry>>,
        lists: List<CuratedList>,
    ) {
        val webPermits = Semaphore(PARALLEL_WEB_DOWNLOADS)
        coroutineScope {
            lists.forEach { list ->
                launch {
                    val titles =
                        if (list.source is CuratedListSource.Web) {
                            webPermits.withPermit { entries(list.source) }
                        } else {
                            entries(list.source)
                        }
                    if (titles != null) loaded[list] = titles
                }
            }
        }
    }

    private suspend fun publish(loaded: Map<CuratedList, List<CuratedListEntry>>) {
        if (loaded.isEmpty()) return
        val shown =
            if (CuratedList.TOP_RATED_HORROR in loaded) loaded - CuratedList.TOP_HORROR
            else loaded.toMap()
        placementIndex.value = withContext(Dispatchers.Default) { PlacementIndex.build(shown) }
    }

    private suspend fun readStored(source: CuratedListSource): StoredList? {
        storedLists[source.key]?.let {
            return it
        }
        val (raw, savedAt) = homeCacheRepository.getRawStamped(cacheKey(source)) ?: return null
        val entries =
            withContext(Dispatchers.Default) { CuratedListParser.decode(raw) } ?: return null
        val stored = StoredList(entries, savedAt, source.ttl.inWholeMilliseconds)
        return storedLists.putIfAbsent(source.key, stored) ?: stored
    }

    private suspend fun store(source: CuratedListSource, entries: List<CuratedListEntry>) {
        storedLists[source.key] =
            StoredList(entries, System.currentTimeMillis(), source.ttl.inWholeMilliseconds)
        try {
            homeCacheRepository.putRaw(cacheKey(source), CuratedListParser.encode(entries))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to store list ${source.key}")
        }
    }

    private suspend fun download(source: CuratedListSource): List<CuratedListEntry>? =
        when (source) {
            is CuratedListSource.Web -> downloadWeb(source)
            is CuratedListSource.Tmdb -> tmdbListFetcher.fetch(source.query)
            is CuratedListSource.Wikidata -> wikidataListFetcher.fetch(source.awards)
        }

    private suspend fun downloadWeb(source: CuratedListSource.Web): List<CuratedListEntry>? =
        withContext(Dispatchers.IO) {
            try {
                okHttpClient.newCall(Request.Builder().url(source.url).build()).execute().use {
                    response ->
                    if (response.isSuccessful) {
                        CuratedListParser.parse(source.format, response.body.string())
                    } else {
                        Timber.w("List ${source.key} returned HTTP ${response.code}")
                        null
                    }
                }
            } catch (e: IOException) {
                Timber.w(e, "Failed to download list ${source.key}")
                null
            }
        }

    private suspend fun libraryLookup(entries: List<CuratedListEntry>): Result<LibraryLookup> {
        val types = buildList {
            if (entries.any { !it.isSeries }) add(BaseItemKind.MOVIE)
            if (entries.any { it.isSeries }) add(BaseItemKind.SERIES)
        }
        val owned = mutableListOf<LibraryIndexEntry>()
        types.forEach { type ->
            libraryIndexRepository
                .index(type)
                .fold(
                    onSuccess = { owned += it },
                    onFailure = { e ->
                        if (e is CancellationException) throw e
                        return Result.failure(e)
                    },
                )
        }
        return Result.success(withContext(Dispatchers.Default) { LibraryLookup.build(owned) })
    }

    private fun cacheKey(source: CuratedListSource) =
        "${HomeCacheRepository.PUBLIC_LIST_PREFIX}${source.key}"

    private data class ListAccess(val tmdb: TmdbListAccess, val hasWikidata: Boolean)

    private class StoredList(
        val entries: List<CuratedListEntry>,
        val savedAt: Long,
        private val ttlMs: Long,
    ) {
        val isFresh: Boolean
            get() = System.currentTimeMillis() - savedAt in 0 until ttlMs
    }

    private class OwnedTitles(
        val sessionKey: String,
        val savedAt: Long,
        val idsByKey: Map<String, UUID>,
    )

    private class LibraryLookup(
        private val byImdbId: Map<String, UUID>,
        private val byTmdbKey: Map<String, UUID>,
    ) {
        fun find(entry: CuratedListEntry): UUID? =
            entry.imdbId?.let { byImdbId[it] }
                ?: CuratedListParser.tmdbKey(entry.tmdbId, entry.isSeries)?.let { byTmdbKey[it] }

        companion object {
            fun build(owned: List<LibraryIndexEntry>): LibraryLookup {
                val byImdbId = HashMap<String, UUID>(owned.size)
                val byTmdbKey = HashMap<String, UUID>(owned.size)
                owned.forEach { item ->
                    item.imdbId?.let {
                        byImdbId.putIfAbsent(CuratedListParser.normalizeImdbId(it), item.id)
                    }
                    CuratedListParser.tmdbKey(item.tmdbId?.trim()?.toIntOrNull(), item.isSeries)
                        ?.let { byTmdbKey.putIfAbsent(it, item.id) }
                }
                return LibraryLookup(byImdbId, byTmdbKey)
            }
        }
    }

    private class PlacementIndex(
        private val byImdbId: Map<String, List<CuratedPlacement>>,
        private val byTmdbKey: Map<String, List<CuratedPlacement>>,
    ) {
        fun find(imdbId: String?, tmdbId: String?, isSeries: Boolean): List<CuratedPlacement> {
            val imdbMatches =
                imdbId
                    ?.takeIf { it.isNotBlank() }
                    ?.let { byImdbId[CuratedListParser.normalizeImdbId(it)] }
                    .orEmpty()
            val tmdbMatches =
                CuratedListParser.tmdbKey(tmdbId?.trim()?.toIntOrNull(), isSeries)
                    ?.let { byTmdbKey[it] }
                    .orEmpty()
            return (imdbMatches + tmdbMatches).distinctBy { it.list }.sortedBy { it.list.ordinal }
        }

        companion object {
            fun build(loaded: Map<CuratedList, List<CuratedListEntry>>): PlacementIndex {
                val byImdbId = HashMap<String, MutableList<CuratedPlacement>>()
                val byTmdbKey = HashMap<String, MutableList<CuratedPlacement>>()
                loaded.forEach { (list, entries) ->
                    entries.forEachIndexed { index, entry ->
                        val placement = CuratedPlacement(list, index + 1, entries.size)
                        entry.imdbId?.let { byImdbId.getOrPut(it) { mutableListOf() } += placement }
                        CuratedListParser.tmdbKey(entry.tmdbId, entry.isSeries)?.let {
                            byTmdbKey.getOrPut(it) { mutableListOf() } += placement
                        }
                    }
                }
                return PlacementIndex(byImdbId, byTmdbKey)
            }
        }
    }

    private companion object {
        const val PARALLEL_WEB_DOWNLOADS = 6
        const val FIRST_SHOW_WAIT_MS = 10_000L
        const val PARALLEL_PAGES = 3
        const val PAGE_SIZE = 100
        val CHECK_INTERVAL_MS = 6.hours.inWholeMilliseconds
        val RETRY_INTERVAL_MS = 10.minutes.inWholeMilliseconds
        val OWNED_TTL_MS = 24.hours.inWholeMilliseconds
        val PAGE_TTL_MS = 24.hours.inWholeMilliseconds
    }
}

@Serializable private data class StoredOwnedTitles(val savedAt: Long, val ids: Map<String, String>)
