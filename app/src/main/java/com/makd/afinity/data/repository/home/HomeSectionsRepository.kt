package com.makd.afinity.data.repository.home

import android.content.Context
import com.makd.afinity.R
import com.makd.afinity.data.database.AfinityTypeConverters
import com.makd.afinity.data.manager.BackgroundWorkQueue
import com.makd.afinity.data.manager.MediaChangeBatch
import com.makd.afinity.data.manager.MediaChangeManager
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.CollectionSlide
import com.makd.afinity.data.models.CustomHomeSection
import com.makd.afinity.data.models.CustomSectionSourceType
import com.makd.afinity.data.models.DiscoveryConfig
import com.makd.afinity.data.models.DiscoverySection
import com.makd.afinity.data.models.GenreType
import com.makd.afinity.data.models.HomeRow
import com.makd.afinity.data.models.HomeSectionContent
import com.makd.afinity.data.models.HomeSectionDescriptor
import com.makd.afinity.data.models.HomeSectionType
import com.makd.afinity.data.models.MovieSection
import com.makd.afinity.data.models.MovieSectionType
import com.makd.afinity.data.models.PersonFromMovieSection
import com.makd.afinity.data.models.PersonSectionType
import com.makd.afinity.data.models.PersonWithCount
import com.makd.afinity.data.models.common.SortBy
import com.makd.afinity.data.models.extensions.toAfinityItem
import com.makd.afinity.data.models.franchise.FranchiseCard
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityStudio
import com.makd.afinity.data.models.media.ItemFilterCriteria
import com.makd.afinity.data.models.media.toItemFilterCriteria
import com.makd.afinity.data.models.watchpath.WatchPathPart
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.GenreRepository
import com.makd.afinity.data.repository.PeopleRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.franchise.FranchiseRepository
import com.makd.afinity.data.repository.media.LibraryIndexRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.watchpath.WatchPathCard
import com.makd.afinity.data.repository.watchpath.WatchPathRepository
import com.makd.afinity.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.PersonKind
import timber.log.Timber

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class HomeSectionsRepository
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val mediaRepository: MediaRepository,
    private val peopleRepository: PeopleRepository,
    private val genreRepository: GenreRepository,
    private val sessionManager: SessionManager,
    private val homeCacheRepository: HomeCacheRepository,
    private val customHomeSectionsRepository: CustomHomeSectionsRepository,
    private val homeLayoutPreferencesRepository: HomeLayoutPreferencesRepository,
    private val backgroundWorkQueue: BackgroundWorkQueue,
    private val franchiseRepository: FranchiseRepository,
    private val watchPathRepository: WatchPathRepository,
    private val mediaChangeManager: MediaChangeManager,
    private val libraryIndexRepository: LibraryIndexRepository,
    private val preferencesRepository: PreferencesRepository,
    private val okHttpClient: OkHttpClient,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val layoutTTL = 24.hours.inWholeMilliseconds
    private val recentCacheTTL = 6.hours.inWholeMilliseconds
    private val studiosTTL = 24.hours.inWholeMilliseconds
    private val boxSetsTTL = 24.hours.inWholeMilliseconds

    private val json = Json { ignoreUnknownKeys = true }
    private val converters = AfinityTypeConverters()

    private val _layout = MutableStateFlow<List<HomeSectionDescriptor>>(emptyList())
    val layout: StateFlow<List<HomeSectionDescriptor>> = _layout.asStateFlow()

    private val _content = MutableStateFlow<Map<String, HomeSectionContent>>(emptyMap())
    val content: StateFlow<Map<String, HomeSectionContent>> = _content.asStateFlow()

    private val _pinnedLayout = MutableStateFlow<List<HomeSectionDescriptor>>(emptyList())
    val pinnedLayout: StateFlow<List<HomeSectionDescriptor>> = _pinnedLayout.asStateFlow()

    private val _watchAgain = MutableStateFlow<List<AfinityItem>>(emptyList())
    val watchAgain: StateFlow<List<AfinityItem>> = _watchAgain.asStateFlow()

    private val _watchAgainLoaded = MutableStateFlow(false)
    val watchAgainLoaded: StateFlow<Boolean> = _watchAgainLoaded.asStateFlow()

    private val _criticsChoice = MutableStateFlow<List<AfinityItem>>(emptyList())
    val criticsChoice: StateFlow<List<AfinityItem>> = _criticsChoice.asStateFlow()

    private val _criticsChoiceLoaded = MutableStateFlow(false)
    val criticsChoiceLoaded: StateFlow<Boolean> = _criticsChoiceLoaded.asStateFlow()

    private val _popularStudios = MutableStateFlow<List<AfinityStudio>>(emptyList())
    val popularStudios: StateFlow<List<AfinityStudio>> = _popularStudios.asStateFlow()

    private val _popularStudiosLoaded = MutableStateFlow(false)
    val popularStudiosLoaded: StateFlow<Boolean> = _popularStudiosLoaded.asStateFlow()

    private val _franchises = MutableStateFlow<List<FranchiseCard>>(emptyList())
    val franchises: StateFlow<List<FranchiseCard>> = _franchises.asStateFlow()

    private val _franchisesLoaded = MutableStateFlow(false)
    val franchisesLoaded: StateFlow<Boolean> = _franchisesLoaded.asStateFlow()

    private val _watchPaths = MutableStateFlow<List<WatchPathCard>>(emptyList())
    val watchPaths: StateFlow<List<WatchPathCard>> = _watchPaths.asStateFlow()

    private val _watchPathsLoaded = MutableStateFlow(false)
    val watchPathsLoaded: StateFlow<Boolean> = _watchPathsLoaded.asStateFlow()

    private data class FilledRowsRecord(val sessionKey: String?, val rows: Set<HomeRow>)

    private val filledRowsRecord = MutableStateFlow(FilledRowsRecord(null, emptySet()))

    val filledRows: StateFlow<Set<HomeRow>> =
        combine(filledRowsRecord, sessionManager.currentSession) { record, session ->
                val current =
                    session
                        ?.takeIf { it.serverId.isNotBlank() }
                        ?.let { "${it.serverId}_${it.userId}" }
                if (current != null && record.sessionKey == current) record.rows else emptySet()
            }
            .stateIn(scope, SharingStarted.Eagerly, emptySet())

    private val filledRowsMutex = Mutex()

    private var franchisesJob: Job? = null

    private var watchPathsJob: Job? = null

    private var watchPathsRefreshJob: Job? = null

    private var libraryAddedJob: Job? = null

    private val pendingWatchPathPacks = mutableSetOf<String>()

    private var criticsChoiceJob: Job? = null

    private var watchAgainJob: Job? = null

    private var popularStudiosJob: Job? = null

    private var customRefreshJob: Job? = null

    private val customSectionSignatures = mutableMapOf<String, String>()

    private val seasonRecheck = MutableStateFlow(0)

    init {
        scope.launch {
            combine(customHomeSectionsRepository.sections, seasonRecheck) { sections, _ ->
                    sections
                }
                .collect { sections -> applyCustomSections(sections) }
        }

        scope.launch {
            sessionManager.currentSession
                .map { session ->
                    session
                        ?.takeIf { it.serverId.isNotBlank() }
                        ?.let { "${it.serverId}_${it.userId}" }
                }
                .distinctUntilChanged()
                .flatMapLatest { key ->
                    if (key == null) {
                        emptyFlow()
                    } else {
                        var previous: DiscoveryConfig? = null
                        homeLayoutPreferencesRepository.discoveryConfig
                            .distinctUntilChanged()
                            .mapNotNull { config ->
                                val before = previous
                                previous = config
                                before?.let { it to config }
                            }
                    }
                }
                .collect { (before, after) ->
                    if (applyToggleChange(before, after)) return@collect
                    sessionKey()?.let { sk -> homeCacheRepository.invalidate(layoutCacheKey(sk)) }
                    ensureLayout(force = true)
                }
        }

        scope.launch {
            mediaChangeManager.batches
                .filter { batch -> batch.changes.any { it.isUserDataChange } }
                .map { batch ->
                    watchPathRepository.packIdsAffectedBy(batch.itemIds).ifEmpty {
                        val seriesChange =
                            batch.changes.any { it.isUserDataChange && it.seriesId != null }
                        if (seriesChange && _watchPathsLoaded.value) {
                            watchPathRepository.packIdsWithChangedSeries()
                        } else {
                            emptySet()
                        }
                    }
                }
                .filter { it.isNotEmpty() }
                .collect { packIds -> scheduleWatchPathRefresh(packIds) }
        }

        scope.launch(Dispatchers.IO) {
            mediaChangeManager.batches
                .filter { batch -> batch.changes.any { it.isUserDataChange } }
                .collect { batch ->
                    try {
                        refreshCollectionSlides(batch.itemIds)
                        addStartedCollections(batch)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to update collection progress")
                    }
                }
        }

        scope.launch {
            merge(
                    watchPathRepository.routeChanges.map {},
                    watchPathRepository.hiddenChanges,
                    watchPathRepository.markChanges,
                    watchPathRepository.playedOrderChanges,
                )
                .collect {
                    if (!_watchPathsLoaded.value || isRowHidden(HomeRow.WATCH_PATHS)) {
                        return@collect
                    }
                    try {
                        publishWatchPaths(watchPathRepository.cards { false })
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to recompute watch paths")
                    }
                }
        }

        scope.launch {
            mediaChangeManager.itemsAdded.collect {
                libraryIndexRepository.clear()
                libraryAddedJob?.cancel()
                libraryAddedJob = scope.launch {
                    delay(LIBRARY_ADDED_SETTLE)
                    if (_watchPathsLoaded.value) {
                        scheduleWatchPathRefresh(
                            watchPathRepository.packs().map { pack -> pack.id }.toSet(),
                        )
                    }
                }
            }
        }

        scope.launch {
            var previousHidden: Set<HomeRow>? = null
            homeLayoutPreferencesRepository.hiddenRows.distinctUntilChanged().collect { hidden ->
                val before = previousHidden
                previousHidden = hidden
                if (before == null) return@collect
                val shown = before - hidden
                if (HomeRow.WATCH_AGAIN in shown) ensureWatchAgain(force = false)
                if (HomeRow.CRITICS_CHOICE in shown) ensureCriticsChoice(force = false)
                if (HomeRow.FRANCHISES in shown) ensureFranchises(force = false)
                if (HomeRow.WATCH_PATHS in shown) ensureWatchPaths(force = false)
                if (HomeRow.POPULAR_STUDIOS in shown) ensurePopularStudios(force = false)
            }
        }

        scope.launch {
            sessionManager.currentSession
                .map { session ->
                    session
                        ?.takeIf { it.serverId.isNotBlank() }
                        ?.let { it.serverId to it.userId.toString() }
                }
                .distinctUntilChanged()
                .flatMapLatest { scopeIds ->
                    if (scopeIds == null) emptyFlow()
                    else
                        preferencesRepository
                            .getWikidataEnabledFlow(scopeIds.first, scopeIds.second)
                            .distinctUntilChanged()
                            .drop(1)
                }
                .collect { enabled ->
                    if (enabled) {
                        ensureFranchises(force = false)
                    } else {
                        franchisesJob?.cancel()
                        _franchises.value = emptyList()
                        _franchisesLoaded.value = true
                        recordRowFilled(HomeRow.FRANCHISES, filled = false)
                    }
                }
        }

        scope.launch(Dispatchers.IO) {
            sessionManager.currentSession
                .map { session ->
                    session
                        ?.takeIf { it.serverId.isNotBlank() }
                        ?.let { "${it.serverId}_${it.userId}" }
                }
                .distinctUntilChanged()
                .collect { sk ->
                    if (sk != null) filledRowsMutex.withLock { restoreFilledRowsLocked(sk) }
                }
        }
    }

    private fun filledRowsCacheKey(sessionKey: String) = "home_filled_rows_$sessionKey"

    private suspend fun restoreFilledRowsLocked(sk: String) {
        if (filledRowsRecord.value.sessionKey == sk) return
        val keys =
            homeCacheRepository
                .getRaw(filledRowsCacheKey(sk))
                ?.let { raw ->
                    runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
                }
                .orEmpty()
                .toSet()
        filledRowsRecord.value =
            FilledRowsRecord(sk, HomeRow.entries.filter { it.key in keys }.toSet())
    }

    fun recordRowFilled(row: HomeRow, filled: Boolean) {
        val sk = sessionKey() ?: return
        scope.launch(Dispatchers.IO) {
            filledRowsMutex.withLock {
                if (sessionKey() != sk) return@withLock
                restoreFilledRowsLocked(sk)
                val current = filledRowsRecord.value.rows
                val next = if (filled) current + row else current - row
                if (next != current) filledRowsRecord.value = FilledRowsRecord(sk, next)
                homeCacheRepository.putRaw(
                    filledRowsCacheKey(sk),
                    json.encodeToString(next.map { it.key }),
                )
            }
        }
    }

    private suspend fun applyCustomSections(sections: List<CustomHomeSection>) {
        val visible = sections.filter { it.enabled && CustomHomeSectionsRepository.isInSeason(it) }

        val sk = sessionKey()
        val staleKeys = mutableListOf<String>()
        val nextSignatures = mutableMapOf<String, String>()
        visible.forEach { section ->
            val signature = section.signature()
            nextSignatures[section.id] = signature
            val previous = customSectionSignatures[section.id]
            if (previous != null && previous != signature) {
                staleKeys.add(customDescriptorKey(section.id))
            }
        }
        customSectionSignatures.keys.retainAll(nextSignatures.keys)
        customSectionSignatures.putAll(nextSignatures)

        if (staleKeys.isNotEmpty()) {
            if (sk != null) {
                staleKeys.forEach { homeCacheRepository.invalidate(contentCacheKey(sk, it)) }
            }
            _content.update { map -> map - staleKeys.toSet() }
        }

        _pinnedLayout.value =
            visible
                .sortedWith(
                    compareByDescending<CustomHomeSection> { it.isSeasonal }.thenBy { it.position },
                )
                .map { section ->
                    HomeSectionDescriptor(
                        key = customDescriptorKey(section.id),
                        type = HomeSectionType.CUSTOM,
                        title = section.title,
                        customSectionId = section.id,
                        cardStyle = section.effectiveCardStyle.name,
                        supportsFullList = section.sourceType.supportsFullList,
                    )
                }
    }

    private fun customDescriptorKey(sectionId: String) = "custom_$sectionId"

    private fun CustomHomeSection.signature(): String =
        listOf(
                sourceType.name,
                sourceValues.joinToString("|"),
                includeItemTypes.joinToString("|"),
                itemLimit.toString(),
                sortBy.name,
                sortDescending.toString(),
                randomOrder.toString(),
                if (filters.isEmpty) "" else json.encodeToString(filters),
            )
            .joinToString(";")

    private val hydrationMutex = Mutex()
    private val visibleSectionKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val hydrationQueue = LinkedHashSet<String>()
    private val hydrationRefreshKeys = mutableSetOf<String>()
    private var activeHydrations = 0
    private val inFlightKeys = mutableSetOf<String>()
    private val staleRefreshKeys = mutableSetOf<String>()
    private var hydrationGeneration = 0
    private val renderedItemIds = mutableSetOf<UUID>()
    private val spotlightSeenIds = mutableSetOf<UUID>()

    private var presentationSeed = System.currentTimeMillis()

    fun <T> presentationOrder(key: String, items: List<T>): List<T> =
        if (items.size < 2) items else items.shuffled(Random(presentationSeed + key.hashCode()))

    private fun <T> presentationSample(key: String, items: List<T>, size: Int): List<T> =
        presentationOrder(key, items).take(size)

    private var buildJob: Job? = null
    private var restoreJob: Job? = null
    private var layoutSessionKey: String? = null
    @Volatile private var staleLayoutShown = false
    @Volatile private var nextLayout: List<HomeSectionDescriptor>? = null
    private var recentWatchedCache: Pair<Long, List<AfinityMovie>>? = null
    private var favoriteMoviesCache: Pair<Long, List<AfinityMovie>>? = null

    private fun sessionKey(): String? {
        val session = sessionManager.currentSession.value ?: return null
        if (session.serverId.isBlank()) return null
        return "${session.serverId}_${session.userId}"
    }

    private fun layoutCacheKey(sessionKey: String) = "home_layout_$sessionKey"

    private fun studiosCacheKey(sessionKey: String) = "home_studios_$sessionKey"

    private fun boxSetsCacheKey(sessionKey: String) = "home_boxsets_$sessionKey"

    private val studiosMutex = Mutex()
    private var cachedStudios: List<AfinityStudio>? = null
    private var studiosFetchedAt = 0L
    private var studiosFailedAt = 0L
    private var studiosRefreshJob: Job? = null

    private val boxSetsMutex = Mutex()
    private var cachedBoxSets: List<AfinityBoxSet>? = null
    private val notInAnyCollection: MutableSet<UUID> = ConcurrentHashMap.newKeySet()
    private val collectionsByTitle = ConcurrentHashMap<UUID, Set<UUID>>()
    private var boxSetsFetchedAt = 0L
    private var boxSetsFailedAt = 0L
    private var boxSetsRefreshJob: Job? = null

    private suspend fun studiosPool(force: Boolean): List<AfinityStudio> {
        val cached = studiosMutex.withLock {
            if (cachedStudios == null) restoreStudios()
            cachedStudios
        }
        if (!force && cached != null) {
            if (System.currentTimeMillis() - studiosFetchedAt >= studiosTTL) {
                if (studiosRefreshJob?.isActive != true) {
                    studiosRefreshJob = scope.launch(Dispatchers.IO) { fetchStudios(force = false) }
                }
            }
            return cached
        }
        return fetchStudios(force) ?: cached.orEmpty()
    }

    private suspend fun restoreStudios() {
        val sk = sessionKey() ?: return
        val (raw, updatedAt) = homeCacheRepository.getRawStamped(studiosCacheKey(sk)) ?: return
        val restored = runCatching {
            json.decodeFromString<List<CachedStudio>>(raw)
        }
            .getOrNull()
            ?.mapNotNull { it.toStudio() }
        if (!restored.isNullOrEmpty()) {
            cachedStudios = restored
            studiosFetchedAt = updatedAt
        }
    }

    private suspend fun fetchStudios(force: Boolean): List<AfinityStudio>? = studiosMutex.withLock {
        val now = System.currentTimeMillis()
        if (!force) {
            cachedStudios
                ?.takeIf { now - studiosFetchedAt < studiosTTL }
                ?.let {
                    return it
                }
            if (now - studiosFailedAt < POOL_FAILURE_BACKOFF_MS) return null
        }
        val sk = sessionKey()
        val (studiosResult, titleCounts) =
            coroutineScope {
                val counts = async { studioTitleCounts(force) }
                val studios =
                    backgroundWorkQueue.run("studios pool") {
                        mediaRepository.getStudiosResult(
                            limit = Int.MAX_VALUE,
                            minItemCount = 0,
                            includeItemTypes = POPULAR_STUDIOS_TYPES,
                        )
                    }
                studios to counts.await()
            }
        val studios = studiosResult.getOrElse { e ->
            if (e is CancellationException) throw e
            Timber.w(e, "Failed to load studios")
            studiosFailedAt = now
            return null
        }
        val fetched =
            if (titleCounts == null) {
                studios.filter { it.itemCount >= MIN_STUDIO_TITLES }.take(STUDIOS_POOL)
            } else {
                studios
                    .mapNotNull { studio ->
                        titleCounts[studio.id]
                            ?.takeIf { it >= MIN_STUDIO_TITLES }
                            ?.let { studio.copy(itemCount = it) }
                    }
                    .sortedByDescending { it.itemCount }
                    .take(STUDIOS_POOL)
            }
        if (fetched.isEmpty()) {
            studiosFailedAt = now
            return null
        }
        cachedStudios = fetched
        studiosFetchedAt = now
        if (sk != null) {
            try {
                homeCacheRepository.putRaw(
                    studiosCacheKey(sk),
                    json.encodeToString(fetched.map { CachedStudio.from(it) }),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to cache studios")
            }
        }
        fetched
    }

    private suspend fun studioTitleCounts(force: Boolean): Map<UUID, Int>? = coroutineScope {
        val results =
            listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES)
                .map { type ->
                    async {
                        backgroundWorkQueue.run("studio counts ${type.name}") {
                            libraryIndexRepository.index(type, force)
                        }
                    }
                }
                .map { it.await() }
        val counts = HashMap<UUID, Int>()
        for (result in results) {
            val entries = result.getOrElse { e ->
                if (e is CancellationException) throw e
                Timber.w(e, "Failed to count studio titles, ranking by server counts")
                return@coroutineScope null
            }
            entries.forEach { entry ->
                entry.studioIds.distinct().forEach { counts.merge(it, 1, Int::plus) }
            }
        }
        counts
    }

    private suspend fun boxSetPool(): List<AfinityBoxSet> {
        val cached = boxSetsMutex.withLock {
            if (cachedBoxSets == null) restoreBoxSets()
            cachedBoxSets
        }
        if (cached != null) {
            if (System.currentTimeMillis() - boxSetsFetchedAt >= boxSetsTTL) {
                if (boxSetsRefreshJob?.isActive != true) {
                    boxSetsRefreshJob = scope.launch(Dispatchers.IO) { fetchBoxSets() }
                }
            }
            return cached
        }
        return fetchBoxSets().orEmpty()
    }

    private suspend fun restoreBoxSets() {
        val sk = sessionKey() ?: return
        val (items, updatedAt) = homeCacheRepository.getItemsStamped(boxSetsCacheKey(sk)) ?: return
        val restored = items.filterIsInstance<AfinityBoxSet>()
        if (restored.isNotEmpty()) {
            cachedBoxSets = restored
            boxSetsFetchedAt = updatedAt
        }
    }

    private suspend fun fetchBoxSets(): List<AfinityBoxSet>? = boxSetsMutex.withLock {
        val now = System.currentTimeMillis()
        cachedBoxSets
            ?.takeIf { now - boxSetsFetchedAt < boxSetsTTL }
            ?.let {
                return it
            }
        if (now - boxSetsFailedAt < POOL_FAILURE_BACKOFF_MS) return null
        val sk = sessionKey()
        val baseUrl = mediaRepository.getBaseUrl()
        val fetched =
            backgroundWorkQueue
                .run("box set pool") {
                    mediaRepository.getItemsResult(
                        includeItemTypes = listOf("BOX_SET"),
                        fields = FieldSets.MEDIA_ITEM_CARDS,
                    )
                }
                .map { result ->
                    result.items
                        .mapNotNull { it.toAfinityItem(baseUrl) }
                        .filterIsInstance<AfinityBoxSet>()
                }
                .getOrElse { e ->
                    if (e is CancellationException) throw e
                    Timber.w(e, "Failed to load box sets")
                    boxSetsFailedAt = now
                    return null
                }
        if (fetched.isEmpty()) {
            boxSetsFailedAt = now
            return null
        }
        cachedBoxSets = fetched
        boxSetsFetchedAt = now
        if (sk != null) homeCacheRepository.putItems(boxSetsCacheKey(sk), fetched)
        fetched
    }

    private fun contentCacheKey(sessionKey: String, descriptorKey: String) =
        "home_sec_${sessionKey}_$descriptorKey"

    fun restoreCachedLayout() {
        val sk = sessionKey() ?: return
        if (!_watchPathsLoaded.value && _watchPaths.value.isEmpty()) {
            scope.launch(Dispatchers.IO) {
                if (!isRowHidden(HomeRow.WATCH_PATHS)) restoreWatchPaths()
            }
        }
        if (sk == layoutSessionKey && _layout.value.isNotEmpty()) return
        if (buildJob?.isActive == true || restoreJob?.isActive == true) return

        restoreJob =
            scope.launch(Dispatchers.IO) {
                try {
                    restoreLayoutFromCache(sk)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to restore cached home layout")
                }
            }
    }

    private suspend fun restoreLayoutFromCache(sk: String): Boolean {
        val (raw, savedAt) = homeCacheRepository.getRawStamped(layoutCacheKey(sk)) ?: return false
        val cachedLayout =
            try {
                json.decodeFromString<List<HomeSectionDescriptor>>(raw)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to decode cached home layout")
                null
            }
        if (cachedLayout.isNullOrEmpty()) return false
        hydrationMutex.withLock {
            renderedItemIds.clear()
            spotlightSeenIds.clear()
        }
        layoutSessionKey = sk
        staleLayoutShown = System.currentTimeMillis() - savedAt > layoutTTL
        nextLayout = null
        retainPinnedContent()
        val restored = reinterleave(cachedLayout.distinctBy { it.key })
        _layout.value = restored
        prefetchCachedRows(restored)
        Timber.d("Home layout restored (${cachedLayout.size} sections, stale=$staleLayoutShown)")
        return true
    }

    fun ensureLayout(force: Boolean = false) {
        seasonRecheck.update { it + 1 }
        ensureWatchAgain(force)
        ensureCriticsChoice(force)
        ensureFranchises(force)
        ensureWatchPaths(force)
        ensurePopularStudios(force)
        val sk = sessionKey() ?: return
        if (!force && sk == layoutSessionKey && _layout.value.isNotEmpty() && !staleLayoutShown) {
            return
        }
        if (!force && buildJob?.isActive == true) return

        buildJob?.cancel()
        val pendingRestore = restoreJob
        buildJob =
            scope.launch(Dispatchers.IO) {
                try {
                    pendingRestore?.join()
                    if (!force) {
                        if (sk != layoutSessionKey || _layout.value.isEmpty()) {
                            restoreLayoutFromCache(sk)
                        }
                        if (
                            sk == layoutSessionKey &&
                                _layout.value.isNotEmpty() &&
                                !staleLayoutShown
                        ) {
                            return@launch
                        }
                    }

                    val keepShown = !force && sk == layoutSessionKey && _layout.value.isNotEmpty()
                    val oldKeys = _layout.value.map { it.key }
                    val discovery = homeLayoutPreferencesRepository.getDiscoveryConfig()
                    val fresh =
                        if (discovery.isDiscoveryOff) emptyList()
                        else buildLayoutWithRetry(discovery)
                    if (fresh.isEmpty() && !discovery.isDiscoveryOff) {
                        Timber.d("Home layout build produced no sections, keeping current state")
                        return@launch
                    }
                    if (keepShown) {
                        val freshKeys = fresh.mapTo(HashSet()) { it.key }
                        oldKeys
                            .filterNot { it in freshKeys }
                            .forEach { homeCacheRepository.invalidate(contentCacheKey(sk, it)) }
                        nextLayout = fresh
                        staleLayoutShown = false
                        homeCacheRepository.putRaw(layoutCacheKey(sk), json.encodeToString(fresh))
                        Timber.d("Saved rebuilt home layout for next open (${fresh.size} sections)")
                        return@launch
                    }
                    hydrationMutex.withLock {
                        renderedItemIds.clear()
                        spotlightSeenIds.clear()
                    }
                    layoutSessionKey = sk
                    staleLayoutShown = false
                    nextLayout = null
                    retainPinnedContent()
                    oldKeys.forEach { homeCacheRepository.invalidate(contentCacheKey(sk, it)) }
                    _layout.value = fresh
                    homeCacheRepository.putRaw(layoutCacheKey(sk), json.encodeToString(fresh))
                    if (force) refreshPinnedSections("home layout rebuild")
                    Timber.d("Built fresh home layout (${fresh.size} sections)")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to build home layout")
                }
            }
    }

    private fun ensureCriticsChoice(force: Boolean) {
        if (sessionKey() == null) return
        if (!force && _criticsChoice.value.isNotEmpty()) return
        if (!force && criticsChoiceJob?.isActive == true) return

        criticsChoiceJob?.cancel()
        criticsChoiceJob =
            scope.launch(Dispatchers.IO) {
                try {
                    if (isRowHidden(HomeRow.CRITICS_CHOICE)) {
                        _criticsChoiceLoaded.value = true
                        return@launch
                    }
                    val items = loadCriticsChoiceItems(bypassCache = force)
                    if (items.isNotEmpty()) {
                        hydrationMutex.withLock { renderedItemIds.addAll(items.map { it.id }) }
                    }
                    _criticsChoice.value = items
                    _criticsChoiceLoaded.value = true
                    recordRowFilled(HomeRow.CRITICS_CHOICE, items.isNotEmpty())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to load critics choice")
                    _criticsChoiceLoaded.value = true
                }
            }
    }

    private fun ensureWatchAgain(force: Boolean) {
        if (sessionKey() == null) return
        if (!force && _watchAgain.value.isNotEmpty()) return
        if (!force && watchAgainJob?.isActive == true) return

        watchAgainJob?.cancel()
        watchAgainJob =
            scope.launch(Dispatchers.IO) {
                try {
                    if (isRowHidden(HomeRow.WATCH_AGAIN)) {
                        _watchAgainLoaded.value = true
                        return@launch
                    }
                    val items =
                        presentationSample(
                            WATCH_AGAIN_KEY,
                            loadWatchAgainItems(bypassCache = force),
                            ROW_SIZE,
                        )
                    if (items.isNotEmpty()) {
                        hydrationMutex.withLock { renderedItemIds.addAll(items.map { it.id }) }
                    }
                    _watchAgain.value = items
                    _watchAgainLoaded.value = true
                    recordRowFilled(HomeRow.WATCH_AGAIN, items.isNotEmpty())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to load watch again")
                    _watchAgainLoaded.value = true
                }
            }
    }

    private fun ensurePopularStudios(force: Boolean) {
        if (sessionKey() == null) return
        if (!force && _popularStudios.value.isNotEmpty()) return
        if (!force && popularStudiosJob?.isActive == true) return

        popularStudiosJob?.cancel()
        popularStudiosJob =
            scope.launch(Dispatchers.IO) {
                try {
                    if (isRowHidden(HomeRow.POPULAR_STUDIOS)) {
                        _popularStudiosLoaded.value = true
                        return@launch
                    }
                    val studios = studiosPool(force).take(POPULAR_STUDIOS_POOL)
                    val shown =
                        if (studios.size < MIN_POPULAR_STUDIOS) emptyList()
                        else presentationOrder(POPULAR_STUDIOS_KEY, studios)
                    _popularStudios.value = shown
                    _popularStudiosLoaded.value = true
                    recordRowFilled(HomeRow.POPULAR_STUDIOS, shown.isNotEmpty())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to load popular studios")
                    _popularStudiosLoaded.value = true
                }
            }
    }

    private fun ensureWatchPaths(force: Boolean) {
        if (sessionKey() == null) return
        if (!force && _watchPathsLoaded.value && _watchPaths.value.isNotEmpty()) return
        if (!force && watchPathsJob?.isActive == true) return

        watchPathsJob?.cancel()
        watchPathsJob =
            scope.launch(Dispatchers.IO) {
                try {
                    if (isRowHidden(HomeRow.WATCH_PATHS)) {
                        _watchPathsLoaded.value = true
                        return@launch
                    }
                    restoreWatchPaths()
                    val cards =
                        backgroundWorkQueue.run("watch paths") { watchPathRepository.cards() }
                    publishWatchPaths(cards)
                    _watchPathsLoaded.value = true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to load watch paths")
                    _watchPathsLoaded.value = true
                }
            }
    }

    private fun scheduleWatchPathRefresh(packIds: Set<String>) {
        synchronized(pendingWatchPathPacks) { pendingWatchPathPacks += packIds }
        if (watchPathsRefreshJob?.isActive == true) return
        watchPathsRefreshJob =
            scope.launch(Dispatchers.IO) {
                delay(WATCH_PATHS_REFRESH_DELAY)
                val ids =
                    synchronized(pendingWatchPathPacks) {
                        pendingWatchPathPacks.toSet().also { pendingWatchPathPacks.clear() }
                    }
                if (ids.isEmpty() || isRowHidden(HomeRow.WATCH_PATHS)) return@launch
                try {
                    val cards =
                        backgroundWorkQueue.run("watch paths refresh") {
                            watchPathRepository.cards { it.id in ids }
                        }
                    publishWatchPaths(cards)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to refresh watch paths")
                }
            }
    }

    private fun watchPathsCacheKey(sessionKey: String) = "home_watch_paths_$sessionKey"

    private fun watchPathItemsCacheKey(sessionKey: String) = "home_watch_paths_items_$sessionKey"

    private suspend fun publishWatchPaths(cards: List<WatchPathCard>) {
        _watchPaths.value = cards
        recordRowFilled(HomeRow.WATCH_PATHS, cards.isNotEmpty())
        val sk = sessionKey() ?: return
        try {
            homeCacheRepository.putRaw(
                watchPathsCacheKey(sk),
                json.encodeToString(cards.map { CachedWatchPathCard.from(it) }),
            )
            homeCacheRepository.putItems(
                watchPathItemsCacheKey(sk),
                cards.mapNotNull { it.backdropItem }.distinctBy { it.id },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to cache watch path cards")
        }
    }

    private suspend fun restoreWatchPaths() {
        if (_watchPathsLoaded.value || _watchPaths.value.isNotEmpty()) return
        val sk = sessionKey() ?: return
        val cached =
            try {
                homeCacheRepository.getRaw(watchPathsCacheKey(sk))?.let {
                    json.decodeFromString<List<CachedWatchPathCard>>(it)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to restore cached watch path cards")
                null
            }
        if (cached.isNullOrEmpty()) return
        val backdrops =
            homeCacheRepository.getItems(watchPathItemsCacheKey(sk)).orEmpty().associateBy {
                it.id.toString()
            }
        val cards = cached.map { it.toCard(backdrops[it.backdropItemId]) }
        if (sessionKey() == sk && !_watchPathsLoaded.value && _watchPaths.value.isEmpty()) {
            _watchPaths.value = cards
        }
    }

    private fun ensureFranchises(force: Boolean) {
        if (sessionKey() == null) return
        if (!force && _franchises.value.isNotEmpty()) return
        if (!force && franchisesJob?.isActive == true) return

        franchisesJob?.cancel()
        franchisesJob =
            scope.launch(Dispatchers.IO) {
                try {
                    if (isRowHidden(HomeRow.FRANCHISES)) {
                        _franchisesLoaded.value = true
                        return@launch
                    }
                    val all = franchiseRepository.franchisesOrNull()
                    if (all == null) {
                        _franchisesLoaded.value = true
                        if (!isWikidataEnabled()) {
                            recordRowFilled(HomeRow.FRANCHISES, filled = false)
                        }
                        return@launch
                    }
                    val picked = presentationSample(FRANCHISES_KEY, all, FRANCHISES_ROW_SIZE)
                    val cards =
                        if (picked.isEmpty()) emptyList()
                        else franchiseRepository.cards(picked, presentationSeed)
                    _franchises.value = cards
                    _franchisesLoaded.value = true
                    recordRowFilled(HomeRow.FRANCHISES, cards.isNotEmpty())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to load franchises")
                    _franchisesLoaded.value = true
                }
            }
    }

    private suspend fun applyToggleChange(
        before: DiscoveryConfig,
        after: DiscoveryConfig,
    ): Boolean {
        val (toggles, others) =
            DiscoverySection.entries
                .filterNot { it == DiscoverySection.DECADES }
                .partition { it.isToggle }
        if (others.any { before.countFor(it) != after.countFor(it) }) return false
        val sk = sessionKey() ?: return false
        if (sk != layoutSessionKey || buildJob?.isActive == true || restoreJob?.isActive == true) {
            return false
        }

        val decadesChanged =
            before.pickedDecades != after.pickedDecades ||
                before.countFor(DiscoverySection.DECADES) !=
                    after.countFor(DiscoverySection.DECADES)
        val currentDecadeKeys =
            _layout.value.filter { it.type == HomeSectionType.DECADE }.map { it.key }.toSet()
        val freshDecades = if (decadesChanged) decadeDescriptors(after) else emptyList()
        val freshDecadeKeys = freshDecades.map { it.key }.toSet()

        val removedKeys =
            toggles
                .filter { before.countFor(it) > 0 && after.countFor(it) == 0 }
                .mapNotNull { toggleDescriptor(it)?.key }
                .toSet() + if (decadesChanged) currentDecadeKeys - freshDecadeKeys else emptySet()
        val added =
            toggles
                .filter { before.countFor(it) == 0 && after.countFor(it) > 0 }
                .mapNotNull(::toggleDescriptor) +
                freshDecades.filterNot { it.key in currentDecadeKeys }
        if (removedKeys.isEmpty() && added.isEmpty()) return true

        val updated = _layout.updateAndGet { current ->
            val result = current.filterNot { it.key in removedKeys }.toMutableList()
            added
                .filter { descriptor -> result.none { it.key == descriptor.key } }
                .forEach { descriptor ->
                    result.add(insertionIndex(result, descriptor), descriptor)
                }
            result
        }
        if (removedKeys.isNotEmpty()) _content.update { it - removedKeys }
        homeCacheRepository.putRaw(layoutCacheKey(sk), json.encodeToString(updated))
        return true
    }

    private fun insertionIndex(
        layout: List<HomeSectionDescriptor>,
        descriptor: HomeSectionDescriptor,
    ): Int {
        if (!descriptor.isCarousel()) return Random.nextInt(layout.size + 1)
        return (0..layout.size)
            .filter { i ->
                layout.getOrNull(i - 1)?.isCarousel() != true &&
                    layout.getOrNull(i)?.isCarousel() != true
            }
            .randomOrNull() ?: Random.nextInt(layout.size + 1)
    }

    private suspend fun restoreFinishCollectionsRow() {
        val sk = sessionKey() ?: return
        if (sk != layoutSessionKey || _layout.value.isEmpty()) return
        if (_layout.value.any { it.key == FINISH_COLLECTIONS_KEY }) {
            if (_content.value[FINISH_COLLECTIONS_KEY] == HomeSectionContent.Empty) {
                enqueueHydration(listOf(FINISH_COLLECTIONS_KEY), refresh = true)
            }
            return
        }
        val discovery = homeLayoutPreferencesRepository.getDiscoveryConfig()
        if (discovery.countFor(DiscoverySection.FINISH_COLLECTIONS) == 0) return
        val started =
            boxSetPool().count { boxSet ->
                val watched = boxSet.playedPercentage ?: return@count false
                watched > 0.0 && watched < 100.0
            }
        if (started < FINISH_COLLECTIONS_MIN_ITEMS) return
        val descriptor = toggleDescriptor(DiscoverySection.FINISH_COLLECTIONS) ?: return
        _content.update { it - FINISH_COLLECTIONS_KEY }
        val updated = _layout.updateAndGet { current ->
            if (current.any { it.key == descriptor.key }) {
                current
            } else {
                current.toMutableList().apply { add(insertionIndex(this, descriptor), descriptor) }
            }
        }
        homeCacheRepository.putRaw(layoutCacheKey(sk), json.encodeToString(updated))
    }

    private fun toggleDescriptor(section: DiscoverySection): HomeSectionDescriptor? =
        when (section) {
            DiscoverySection.TOP_IMDB_MOVIES ->
                HomeSectionDescriptor(
                    key = TOP_IMDB_MOVIES_KEY,
                    type = HomeSectionType.TOP_IMDB_MOVIES,
                    title = context.getString(R.string.discovery_section_top_imdb_movies),
                )
            DiscoverySection.TOP_IMDB_SHOWS ->
                HomeSectionDescriptor(
                    key = TOP_IMDB_SHOWS_KEY,
                    type = HomeSectionType.TOP_IMDB_SHOWS,
                    title = context.getString(R.string.discovery_section_top_imdb_shows),
                )
            DiscoverySection.TRENDING_MOVIES ->
                HomeSectionDescriptor(
                    key = TRENDING_MOVIES_KEY,
                    type = HomeSectionType.TRENDING_MOVIES,
                    title = context.getString(R.string.discovery_section_trending_movies),
                )
            DiscoverySection.TRENDING_SHOWS ->
                HomeSectionDescriptor(
                    key = TRENDING_SHOWS_KEY,
                    type = HomeSectionType.TRENDING_SHOWS,
                    title = context.getString(R.string.discovery_section_trending_shows),
                )
            DiscoverySection.HIDDEN_GEMS ->
                HomeSectionDescriptor(
                    key = HIDDEN_GEMS_KEY,
                    type = HomeSectionType.HIDDEN_GEMS,
                    title = context.getString(R.string.discovery_section_hidden_gems),
                )
            DiscoverySection.FINISH_COLLECTIONS ->
                HomeSectionDescriptor(
                    key = FINISH_COLLECTIONS_KEY,
                    type = HomeSectionType.FINISH_COLLECTIONS,
                    title = context.getString(R.string.discovery_section_finish_collections),
                )
            else -> null
        }

    private suspend fun isRowHidden(row: HomeRow): Boolean =
        row in homeLayoutPreferencesRepository.getHiddenRows()

    private suspend fun isWikidataEnabled(): Boolean {
        val session = sessionManager.currentSession.value ?: return false
        return preferencesRepository.getWikidataEnabled(session.serverId, session.userId.toString())
    }

    fun onSectionVisible(descriptorKey: String) {
        visibleSectionKeys.add(descriptorKey)
        hydrate(descriptorKey)
    }

    fun onSectionHidden(descriptorKey: String) {
        visibleSectionKeys.remove(descriptorKey)
    }

    private fun hydrate(descriptorKey: String) {
        val layout = _layout.value
        val list = if (layout.any { it.key == descriptorKey }) layout else _pinnedLayout.value
        val index = list.indexOfFirst { it.key == descriptorKey }
        if (index < 0) {
            enqueueHydration(listOf(descriptorKey))
            return
        }
        enqueueHydration(
            list.subList(index, minOf(index + HYDRATE_AHEAD, list.size)).map { it.key },
        )
    }

    private fun enqueueHydration(keys: List<String>, refresh: Boolean = false) {
        scope.launch(Dispatchers.IO) {
            val (generation, claimed) =
                hydrationMutex.withLock {
                    hydrationGeneration to if (refresh) emptyList() else claimForHydration(keys)
                }
            val network = if (refresh) keys else publishCachedRows(claimed, generation)
            val workers = hydrationMutex.withLock {
                if (hydrationGeneration != generation) return@launch
                if (refresh) hydrationRefreshKeys.addAll(network)
                hydrationQueue.addAll(network)
                val count =
                    minOf(HYDRATION_WORKERS - activeHydrations, hydrationQueue.size)
                        .coerceAtLeast(0)
                activeHydrations += count
                count
            }
            repeat(workers) { scope.launch(Dispatchers.IO) { drainHydrationQueue(generation) } }
        }
    }

    private fun prefetchCachedRows(layout: List<HomeSectionDescriptor>) {
        val keys = layout.take(PREFETCH_CACHED_ROWS).map { it.key }
        if (keys.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            val (generation, claimed) =
                hydrationMutex.withLock { hydrationGeneration to claimForHydration(keys) }
            publishCachedRows(claimed, generation)
        }
    }

    private fun claimForHydration(keys: List<String>): List<String> =
        keys
            .filter { key ->
                (!isHydrated(key) || key in staleRefreshKeys) &&
                    key !in inFlightKeys &&
                    key !in hydrationQueue
            }
            .also { inFlightKeys.addAll(it) }

    private suspend fun publishCachedRows(keys: List<String>, generation: Int): List<String> {
        if (keys.isEmpty()) return emptyList()
        val network = mutableListOf<String>()
        try {
            for (key in keys) {
                val pending = hydrationMutex.withLock {
                    if (hydrationGeneration != generation) return emptyList()
                    key in hydrationRefreshKeys || key in staleRefreshKeys
                }
                val descriptor = findDescriptor(key)
                if (pending || descriptor == null || descriptor.isGenre()) {
                    network += key
                    continue
                }
                when (rowCacheState(descriptor)) {
                    RowCacheState.NONE -> network += key
                    RowCacheState.FRESH -> {
                        hydrateAndPublish(descriptor, isRefresh = false, generation = generation)
                        if (!_content.value.containsKey(key)) network += key
                    }
                    RowCacheState.STALE -> {
                        withContext(RowCacheReadMode(RowCacheRead.STALE)) {
                            hydrateAndPublish(descriptor, isRefresh = false, generation)
                        }
                        when (_content.value[key]) {
                            null -> network += key
                            HomeSectionContent.Empty,
                            HomeSectionContent.Unavailable -> Unit
                            else -> {
                                hydrationMutex.withLock {
                                    if (hydrationGeneration == generation) staleRefreshKeys.add(key)
                                }
                                network += key
                            }
                        }
                    }
                }
            }
        } finally {
            hydrationMutex.withLock {
                if (hydrationGeneration == generation) inFlightKeys.removeAll(keys.toSet())
            }
        }
        return network
    }

    private suspend fun rowCacheState(descriptor: HomeSectionDescriptor): RowCacheState {
        val sk = sessionKey() ?: return RowCacheState.NONE
        val fresh =
            when (descriptor.type) {
                HomeSectionType.STARRING,
                HomeSectionType.DIRECTED_BY,
                HomeSectionType.WRITTEN_BY -> {
                    val person = descriptor.person ?: return RowCacheState.NONE
                    peopleRepository.personSectionCacheFresh(
                        person.personName,
                        personSectionType(descriptor.type),
                    )
                }
                HomeSectionType.FINISH_COLLECTIONS,
                HomeSectionType.GENRE_MOVIE,
                HomeSectionType.GENRE_SHOW -> null
                else ->
                    homeCacheRepository.cachedAt(contentCacheKey(sk, descriptor.key))?.let {
                        System.currentTimeMillis() - it <= recentCacheTTL
                    }
            }
        return when (fresh) {
            null -> RowCacheState.NONE
            true -> RowCacheState.FRESH
            false -> RowCacheState.STALE
        }
    }

    private fun findDescriptor(descriptorKey: String): HomeSectionDescriptor? =
        _layout.value.firstOrNull { it.key == descriptorKey }
            ?: _pinnedLayout.value.firstOrNull { it.key == descriptorKey }

    private suspend fun drainHydrationQueue(generation: Int) {
        while (true) {
            val next =
                hydrationMutex.withLock {
                    if (hydrationGeneration != generation) return
                    val ready = hydrationQueue.filterNot { it in inFlightKeys }
                    val key = ready.firstOrNull { it in visibleSectionKeys } ?: ready.firstOrNull()
                    if (key == null) {
                        activeHydrations--
                        null
                    } else {
                        hydrationQueue.remove(key)
                        inFlightKeys.add(key)
                        Triple(key, hydrationRefreshKeys.remove(key), staleRefreshKeys.remove(key))
                    }
                } ?: break
            val (descriptorKey, isRefresh, isStaleRefresh) = next
            try {
                hydrateQueued(descriptorKey, isRefresh, isStaleRefresh, generation)
            } finally {
                hydrationMutex.withLock {
                    if (hydrationGeneration == generation) inFlightKeys.remove(descriptorKey)
                }
            }
        }
    }

    private suspend fun hydrateQueued(
        descriptorKey: String,
        isRefresh: Boolean,
        isStaleRefresh: Boolean,
        generation: Int,
    ) {
        val descriptor = findDescriptor(descriptorKey) ?: return
        if (descriptor.isGenre()) {
            hydrateGenre(descriptor)
            return
        }
        when {
            isRefresh -> hydrateAndPublish(descriptor, isRefresh = true, generation = generation)
            isStaleRefresh ->
                withContext(RowCacheReadMode(RowCacheRead.SKIP)) {
                    hydrateAndPublish(
                        descriptor,
                        isRefresh = false,
                        generation = generation,
                        keepExisting = true,
                    )
                }
            !_content.value.containsKey(descriptorKey) ->
                hydrateAndPublish(descriptor, isRefresh = false, generation = generation)
        }
    }

    private fun HomeSectionDescriptor.isGenre(): Boolean =
        type == HomeSectionType.GENRE_MOVIE || type == HomeSectionType.GENRE_SHOW

    private fun HomeSectionDescriptor.genreKey(): String = genreName ?: title

    private fun genreRows(descriptor: HomeSectionDescriptor): StateFlow<Map<String, List<Any>>> =
        if (descriptor.type == HomeSectionType.GENRE_MOVIE) genreRepository.genreMovies
        else genreRepository.genreShows

    private fun isHydrated(descriptorKey: String): Boolean {
        if (_content.value.containsKey(descriptorKey)) return true
        val descriptor =
            _layout.value.firstOrNull { it.key == descriptorKey }?.takeIf { it.isGenre() }
                ?: return false
        return genreRows(descriptor).value.containsKey(descriptor.genreKey())
    }

    private suspend fun hydrateGenre(descriptor: HomeSectionDescriptor) {
        val genre = descriptor.genreKey()
        val rows = genreRows(descriptor)
        try {
            if (!rows.value.containsKey(genre)) {
                val loader =
                    scope.launch(Dispatchers.IO) {
                        if (descriptor.type == HomeSectionType.GENRE_MOVIE) {
                            genreRepository.loadMoviesForGenre(genre, GENRE_POOL)
                        } else {
                            genreRepository.loadShowsForGenre(genre, GENRE_POOL)
                        }
                    }
                merge(
                        rows.filter { it.containsKey(genre) }.map {},
                        flow {
                            loader.join()
                            emit(Unit)
                        },
                    )
                    .first()
            }
            if (rows.value[genre]?.isEmpty() == true) pruneEmptyDescriptor(descriptor.key)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to hydrate genre section ${descriptor.key}")
        }
    }

    private suspend fun hydrateAndPublish(
        descriptor: HomeSectionDescriptor,
        isRefresh: Boolean,
        generation: Int,
        keepExisting: Boolean = false,
    ) {
        val descriptorKey = descriptor.key
        try {
            val content = hydrateDescriptor(descriptor, bypassCache = isRefresh)
            if (hydrationMutex.withLock { hydrationGeneration != generation }) return
            if (
                keepExisting &&
                    (content == HomeSectionContent.Empty ||
                        content == HomeSectionContent.Unavailable) &&
                    _content.value.containsKey(descriptorKey)
            ) {
                return
            }
            if (content != null) {
                registerRenderedItems(content)
                _content.update { it + (descriptorKey to content) }
                if (content == HomeSectionContent.Empty) pruneEmptyDescriptor(descriptorKey)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to hydrate home section $descriptorKey")
        }
    }

    private suspend fun pruneEmptyDescriptor(descriptorKey: String) {
        val sk = sessionKey() ?: return
        if (_layout.value.none { it.key == descriptorKey }) return
        val pruned = _layout.updateAndGet { current ->
            current.filterNot { it.key == descriptorKey }
        }
        homeCacheRepository.invalidate(contentCacheKey(sk, descriptorKey))
        val saved =
            nextLayout?.filterNot { it.key == descriptorKey }?.also { nextLayout = it } ?: pruned
        homeCacheRepository.putRaw(layoutCacheKey(sk), json.encodeToString(saved))
    }

    private fun retainPinnedContent() {
        val pinnedKeys = _pinnedLayout.value.map { it.key }.toSet()
        _content.update { map ->
            when {
                map.isEmpty() -> map
                pinnedKeys.isEmpty() -> emptyMap()
                map.keys.all { it in pinnedKeys } -> map
                else -> map.filterKeys { it in pinnedKeys }
            }
        }
    }

    fun refreshCustomSections(
        reason: String,
        debounceMs: Long = LIBRARY_REFRESH_DEBOUNCE_MS,
    ) {
        if (_pinnedLayout.value.isEmpty()) return
        customRefreshJob?.cancel()
        customRefreshJob = scope.launch {
            delay(debounceMs.milliseconds)
            if (sessionKey() == null) return@launch
            refreshPinnedSections(reason)
        }
    }

    private fun refreshPinnedSections(reason: String) {
        val keys = _pinnedLayout.value.map { it.key }
        if (keys.isEmpty()) return
        val (rendered, offScreen) = keys.partition { _content.value.containsKey(it) }
        Timber.d(
            "Refreshing pinned home sections ($reason): ${rendered.size} on screen, ${offScreen.size} deferred",
        )
        if (offScreen.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                hydrationMutex.withLock { hydrationRefreshKeys.addAll(offScreen) }
            }
        }
        if (rendered.isNotEmpty()) enqueueHydration(rendered, refresh = true)
    }

    fun refreshContent(reason: String) {
        if (sessionKey() == null) return
        if (_layout.value.isEmpty() && _pinnedLayout.value.isEmpty()) {
            ensureLayout()
            return
        }
        seasonRecheck.update { it + 1 }
        ensureWatchAgain(force = true)
        ensureCriticsChoice(force = true)
        ensureFranchises(force = false)
        ensureWatchPaths(force = false)
        ensurePopularStudios(force = true)
        refreshPinnedSections(reason)
        refreshDiscoverySections(reason)
    }

    private fun refreshDiscoverySections(reason: String) {
        val keys = _layout.value.filterNot { it.isGenre() }.map { it.key }
        if (keys.isEmpty()) return
        val (rendered, offScreen) = keys.partition { _content.value.containsKey(it) }
        Timber.d(
            "Refreshing discovery home sections ($reason): ${rendered.size} on screen, ${offScreen.size} deferred",
        )
        if (offScreen.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                hydrationMutex.withLock { hydrationRefreshKeys.addAll(offScreen) }
            }
        }
        if (rendered.isNotEmpty()) enqueueHydration(rendered, refresh = true)
    }

    fun updateItem(updatedItem: AfinityItem) {
        _watchAgain.update { items ->
            if (items.none { it.id == updatedItem.id }) items
            else if (!updatedItem.played) items.filterNot { it.id == updatedItem.id }
            else items.map { if (it.id == updatedItem.id) updatedItem else it }
        }
        _criticsChoice.update { items ->
            if (items.none { it.id == updatedItem.id }) items
            else items.map { if (it.id == updatedItem.id) updatedItem else it }
        }
        if (updatedItem is AfinityBoxSet) {
            cachedBoxSets?.let { sets ->
                if (sets.any { it.id == updatedItem.id }) {
                    cachedBoxSets = sets.map { if (it.id == updatedItem.id) updatedItem else it }
                }
            }
        }
        _content.update { map ->
            var changed = false
            val patched = map.mapValues { (_, content) ->
                val newContent = patchContent(content, updatedItem)
                if (newContent !== content) changed = true
                newContent
            }
            if (changed) patched else map
        }
    }

    fun removeItem(itemId: String) {
        val uuid =
            try {
                UUID.fromString(itemId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        val matches: (UUID) -> Boolean = { id ->
            id.toString() == itemId || (uuid != null && id == uuid)
        }

        _watchAgain.update { items ->
            if (items.none { matches(it.id) }) items else items.filterNot { matches(it.id) }
        }
        _criticsChoice.update { items ->
            if (items.none { matches(it.id) }) items else items.filterNot { matches(it.id) }
        }
        cachedBoxSets?.let { sets ->
            if (sets.any { matches(it.id) }) cachedBoxSets = sets.filterNot { matches(it.id) }
        }
        _content.update { map ->
            var changed = false
            val patched = map.mapValues { (_, content) ->
                val newContent = removeContent(content, matches)
                if (newContent !== content) changed = true
                newContent
            }
            if (changed) patched else map
        }
    }

    private fun removeContent(
        content: HomeSectionContent,
        matches: (UUID) -> Boolean,
    ): HomeSectionContent {
        fun filterItems(items: List<AfinityItem>): List<AfinityItem>? {
            if (items.none { matches(it.id) }) return null
            return items.filterNot { matches(it.id) }
        }

        return when (content) {
            is HomeSectionContent.Person -> {
                filterItems(content.section.items)?.let {
                    HomeSectionContent.Person(content.section.copy(items = it))
                } ?: content
            }
            is HomeSectionContent.Movie -> {
                if (content.section.recommendedItems.any { matches(it.id) }) {
                    HomeSectionContent.Movie(
                        content.section.copy(
                            recommendedItems =
                                content.section.recommendedItems.filterNot { matches(it.id) },
                        ),
                    )
                } else {
                    content
                }
            }
            is HomeSectionContent.PersonFromMovie -> {
                filterItems(content.section.items)?.let {
                    HomeSectionContent.PersonFromMovie(content.section.copy(items = it))
                } ?: content
            }
            is HomeSectionContent.Spotlight -> {
                filterItems(content.items)?.let { HomeSectionContent.Spotlight(it) } ?: content
            }
            is HomeSectionContent.Items -> {
                filterItems(content.items)?.let { HomeSectionContent.Items(it) } ?: content
            }
            is HomeSectionContent.RankedItems -> {
                filterItems(content.items)?.let { HomeSectionContent.RankedItems(it) } ?: content
            }
            is HomeSectionContent.CollectionProgress -> {
                if (content.slides.none { matches(it.boxSet.id) || matches(it.next.id) }) {
                    content
                } else {
                    HomeSectionContent.CollectionProgress(
                        content.slides.filterNot { matches(it.boxSet.id) || matches(it.next.id) },
                    )
                }
            }
            HomeSectionContent.Empty,
            HomeSectionContent.Unavailable -> content
        }
    }

    suspend fun clearAllData() {
        buildJob?.cancel()
        restoreJob?.cancel()
        customRefreshJob?.cancel()
        layoutSessionKey = null
        staleLayoutShown = false
        nextLayout = null
        recentWatchedCache = null
        favoriteMoviesCache = null
        notInAnyCollection.clear()
        collectionsByTitle.clear()
        hydrationMutex.withLock {
            hydrationGeneration++
            hydrationQueue.clear()
            hydrationRefreshKeys.clear()
            staleRefreshKeys.clear()
            inFlightKeys.clear()
            activeHydrations = 0
            renderedItemIds.clear()
            spotlightSeenIds.clear()
        }
        filledRowsMutex.withLock {
            filledRowsRecord.value = FilledRowsRecord(null, emptySet())
            sessionKey()?.let { restoreFilledRowsLocked(it) }
        }
        _layout.value = emptyList()
        _content.value = emptyMap()
        _pinnedLayout.value = emptyList()
        studiosRefreshJob?.cancel()
        boxSetsRefreshJob?.cancel()
        studiosMutex.withLock {
            cachedStudios = null
            studiosFetchedAt = 0L
            studiosFailedAt = 0L
        }
        boxSetsMutex.withLock {
            cachedBoxSets = null
            boxSetsFetchedAt = 0L
            boxSetsFailedAt = 0L
        }
        customSectionSignatures.clear()
        libraryIndexRepository.clear()
        presentationSeed = System.currentTimeMillis()
        watchAgainJob?.cancel()
        _watchAgain.value = emptyList()
        _watchAgainLoaded.value = false
        criticsChoiceJob?.cancel()
        _criticsChoice.value = emptyList()
        _criticsChoiceLoaded.value = false
        popularStudiosJob?.cancel()
        _popularStudios.value = emptyList()
        _popularStudiosLoaded.value = false
        franchisesJob?.cancel()
        _franchises.value = emptyList()
        _franchisesLoaded.value = false
        franchiseRepository.clear()
        watchPathsJob?.cancel()
        _watchPaths.value = emptyList()
        _watchPathsLoaded.value = false
        watchPathRepository.clear()
    }

    private fun patchContent(
        content: HomeSectionContent,
        updatedItem: AfinityItem,
    ): HomeSectionContent {
        fun patchItems(items: List<AfinityItem>): List<AfinityItem>? {
            if (items.none { it.id == updatedItem.id }) return null
            return items.map { if (it.id == updatedItem.id) updatedItem else it }
        }

        return when (content) {
            is HomeSectionContent.Person -> {
                patchItems(content.section.items)?.let {
                    HomeSectionContent.Person(content.section.copy(items = it))
                } ?: content
            }
            is HomeSectionContent.Movie -> {
                if (
                    updatedItem is AfinityMovie &&
                        content.section.recommendedItems.any { it.id == updatedItem.id }
                ) {
                    HomeSectionContent.Movie(
                        content.section.copy(
                            recommendedItems =
                                content.section.recommendedItems.map {
                                    if (it.id == updatedItem.id) updatedItem else it
                                },
                        ),
                    )
                } else {
                    content
                }
            }
            is HomeSectionContent.PersonFromMovie -> {
                patchItems(content.section.items)?.let {
                    HomeSectionContent.PersonFromMovie(content.section.copy(items = it))
                } ?: content
            }
            is HomeSectionContent.Spotlight -> {
                patchItems(content.items)?.let { HomeSectionContent.Spotlight(it) } ?: content
            }
            is HomeSectionContent.Items -> {
                patchItems(content.items)?.let { HomeSectionContent.Items(it) } ?: content
            }
            is HomeSectionContent.RankedItems -> {
                patchItems(content.items)?.let { HomeSectionContent.RankedItems(it) } ?: content
            }
            is HomeSectionContent.CollectionProgress -> {
                if (
                    content.slides.none {
                        it.boxSet.id == updatedItem.id || it.next.id == updatedItem.id
                    }
                ) {
                    content
                } else {
                    HomeSectionContent.CollectionProgress(
                        content.slides.map { slide ->
                            slide.copy(
                                boxSet =
                                    (updatedItem as? AfinityBoxSet)?.takeIf {
                                        it.id == slide.boxSet.id
                                    } ?: slide.boxSet,
                                next = updatedItem.takeIf { it.id == slide.next.id } ?: slide.next,
                            )
                        },
                    )
                }
            }
            HomeSectionContent.Empty,
            HomeSectionContent.Unavailable -> content
        }
    }

    private suspend fun registerRenderedItems(content: HomeSectionContent) {
        val (ids, isSpotlight) =
            when (content) {
                is HomeSectionContent.Person -> content.section.items.map { it.id } to false
                is HomeSectionContent.Movie ->
                    content.section.recommendedItems.map { it.id } to false
                is HomeSectionContent.PersonFromMovie ->
                    content.section.items.map { it.id } to false
                is HomeSectionContent.Spotlight -> content.items.map { it.id } to true
                is HomeSectionContent.Items -> content.items.map { it.id } to false
                is HomeSectionContent.RankedItems -> content.items.map { it.id } to false
                is HomeSectionContent.CollectionProgress ->
                    content.slides.flatMap { listOf(it.boxSet.id, it.next.id) } to true
                HomeSectionContent.Empty,
                HomeSectionContent.Unavailable -> return
            }
        hydrationMutex.withLock {
            if (isSpotlight) spotlightSeenIds.addAll(ids) else renderedItemIds.addAll(ids)
        }
    }

    private suspend fun hydrateDescriptor(
        descriptor: HomeSectionDescriptor,
        bypassCache: Boolean = false,
    ): HomeSectionContent? {
        return when (descriptor.type) {
            HomeSectionType.STARRING,
            HomeSectionType.DIRECTED_BY,
            HomeSectionType.WRITTEN_BY -> hydratePersonSection(descriptor, bypassCache)
            HomeSectionType.BECAUSE_YOU_WATCHED ->
                hydrateSimilarToReference(
                    descriptor,
                    MovieSectionType.BECAUSE_YOU_WATCHED,
                    bypassCache,
                )
            HomeSectionType.BECAUSE_YOU_LIKED ->
                hydrateSimilarToReference(
                    descriptor,
                    MovieSectionType.BECAUSE_YOU_LIKED,
                    bypassCache,
                )
            HomeSectionType.ACTOR_FROM_MOVIE ->
                hydratePersonFromMovie(
                    descriptor,
                    PersonKind.ACTOR,
                    PersonSectionType.STARRING,
                    bypassCache,
                )
            HomeSectionType.DIRECTOR_FROM_MOVIE ->
                hydratePersonFromMovie(
                    descriptor,
                    PersonKind.DIRECTOR,
                    PersonSectionType.DIRECTED_BY,
                    bypassCache,
                )
            HomeSectionType.WRITER_FROM_MOVIE ->
                hydratePersonFromMovie(
                    descriptor,
                    PersonKind.WRITER,
                    PersonSectionType.WRITTEN_BY,
                    bypassCache,
                )
            HomeSectionType.WATCH_AGAIN -> hydrateWatchAgain(descriptor, bypassCache)
            HomeSectionType.CRITICS_CHOICE -> hydrateCriticsChoice(descriptor, bypassCache)
            HomeSectionType.TOP_IMDB_MOVIES ->
                hydrateRankedList(descriptor, RankedList.IMDB_TOP_MOVIES, bypassCache)
            HomeSectionType.TOP_IMDB_SHOWS ->
                hydrateRankedList(descriptor, RankedList.IMDB_TOP_SHOWS, bypassCache)
            HomeSectionType.TRENDING_MOVIES ->
                hydrateRankedList(descriptor, RankedList.TRENDING_MOVIES, bypassCache)
            HomeSectionType.TRENDING_SHOWS ->
                hydrateRankedList(descriptor, RankedList.TRENDING_SHOWS, bypassCache)
            HomeSectionType.HIDDEN_GEMS -> hydrateHiddenGems(descriptor, bypassCache)
            HomeSectionType.DECADE -> hydrateDecade(descriptor, bypassCache)
            HomeSectionType.FINISH_COLLECTIONS -> hydrateFinishCollections()
            HomeSectionType.CUSTOM -> hydrateCustomSection(descriptor, bypassCache)
            HomeSectionType.SPOTLIGHT_GENRE_MOVIE,
            HomeSectionType.SPOTLIGHT_GENRE_SHOW,
            HomeSectionType.SPOTLIGHT_STUDIO,
            HomeSectionType.SPOTLIGHT_BOXSET -> hydrateSpotlight(descriptor, bypassCache)
            HomeSectionType.GENRE_MOVIE,
            HomeSectionType.GENRE_SHOW -> null
        }
    }

    private suspend fun hydratePersonSection(
        descriptor: HomeSectionDescriptor,
        bypassCache: Boolean = false,
    ): HomeSectionContent {
        val cachedPerson = descriptor.person ?: return HomeSectionContent.Empty
        val personWithCount =
            PersonWithCount.fromCached(cachedPerson, mediaRepository.getImageBase())
        val read = rowCacheRead()
        val section =
            peopleRepository.getPersonSection(
                personWithCount,
                personSectionType(descriptor.type),
                bypassCache = bypassCache || read == RowCacheRead.SKIP,
                allowStale = read == RowCacheRead.STALE,
            ) ?: return HomeSectionContent.Empty
        return HomeSectionContent.Person(
            section.copy(items = presentationOrder(descriptor.key, section.items)),
        )
    }

    private fun personSectionType(type: HomeSectionType): PersonSectionType =
        when (type) {
            HomeSectionType.DIRECTED_BY -> PersonSectionType.DIRECTED_BY
            HomeSectionType.WRITTEN_BY -> PersonSectionType.WRITTEN_BY
            else -> PersonSectionType.STARRING
        }

    private suspend fun rowCacheRead(): RowCacheRead =
        currentCoroutineContext()[RowCacheReadMode]?.read ?: RowCacheRead.FRESH

    private suspend fun cachedRowItems(cacheKey: String, bypassCache: Boolean): List<AfinityItem>? {
        if (bypassCache) return null
        return when (rowCacheRead()) {
            RowCacheRead.FRESH -> homeCacheRepository.getItems(cacheKey, recentCacheTTL)
            RowCacheRead.STALE -> homeCacheRepository.getItems(cacheKey)
            RowCacheRead.SKIP -> null
        }
    }

    private fun decodeReferenceMovie(movieJson: String?): AfinityMovie? {
        return movieJson?.let { converters.toAfinityMovie(it) }
    }

    private suspend fun hydrateSimilarToReference(
        descriptor: HomeSectionDescriptor,
        sectionType: MovieSectionType,
        bypassCache: Boolean = false,
    ): HomeSectionContent {
        val referenceMovie =
            decodeReferenceMovie(descriptor.referenceMovieJson) ?: return HomeSectionContent.Empty

        val sk = sessionKey() ?: return HomeSectionContent.Empty
        val cacheKey = contentCacheKey(sk, descriptor.key)
        val cachedItems = cachedRowItems(cacheKey, bypassCache)?.filterIsInstance<AfinityMovie>()
        if (!cachedItems.isNullOrEmpty()) {
            return HomeSectionContent.Movie(
                MovieSection(
                    referenceMovie = referenceMovie,
                    recommendedItems = presentationSample(descriptor.key, cachedItems, ROW_SIZE),
                    sectionType = sectionType,
                ),
            )
        }

        val excluded = hydrationMutex.withLock { renderedItemIds.toSet() }
        val pool =
            mediaRepository
                .getSimilarMovies(movieId = referenceMovie.id, limit = SIMILAR_POOL)
                .filterNot { it.id in excluded }
        if (pool.size < 5) return HomeSectionContent.Empty

        homeCacheRepository.putItems(cacheKey, pool)
        return HomeSectionContent.Movie(
            MovieSection(
                referenceMovie = referenceMovie,
                recommendedItems = presentationSample(descriptor.key, pool, ROW_SIZE),
                sectionType = sectionType,
            ),
        )
    }

    private suspend fun hydrateWatchAgain(
        descriptor: HomeSectionDescriptor,
        bypassCache: Boolean = false,
    ): HomeSectionContent {
        val items =
            presentationSample(
                descriptor.key,
                loadWatchAgainItems(descriptor.key, bypassCache),
                ROW_SIZE,
            )
        return if (items.isEmpty()) HomeSectionContent.Empty else HomeSectionContent.Items(items)
    }

    private suspend fun loadWatchAgainItems(
        descriptorKey: String = WATCH_AGAIN_KEY,
        bypassCache: Boolean = false,
    ): List<AfinityItem> {
        val sk = sessionKey() ?: return emptyList()
        val cacheKey = contentCacheKey(sk, descriptorKey)
        val baseUrl = mediaRepository.getBaseUrl()
        val cachedItems = cachedRowItems(cacheKey, bypassCache)
        if (!cachedItems.isNullOrEmpty()) {
            val playedOnly = cachedItems.filter { it.played }
            return if (playedOnly.size < WATCH_AGAIN_MIN_ITEMS) emptyList() else playedOnly
        }

        val cutoff = LocalDateTime.now(ZoneOffset.UTC).minusDays(WATCH_AGAIN_GAP_DAYS)
        val (watchedItems, watchedBoxSets) =
            coroutineScope {
                val showsDeferred = async {
                    try {
                        mediaRepository.getShows(
                            sortBy = SortBy.RANDOM,
                            isPlayed = true,
                            limit = WATCH_AGAIN_POOL,
                            fields = FieldSets.MEDIA_ITEM_CARDS,
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to load watched shows for watch again")
                        emptyList()
                    }
                }
                val moviesDeferred = async {
                    playedMovies(SortBy.RANDOM, WATCH_AGAIN_POOL, baseUrl, withCards = true)
                }
                val recentMoviesDeferred = async {
                    playedMovies(SortBy.DATE_PLAYED, RECENT_PLAYED_SCAN, baseUrl, withCards = false)
                        .filter { (_, lastPlayed) -> lastPlayed != null && lastPlayed >= cutoff }
                        .map { (movie, _) -> movie.id }
                }
                val seriesPlayedAtDeferred = async {
                    mediaRepository.getSeriesPlayedAt(refresh = bypassCache)
                }
                val boxSetsDeferred = async {
                    boxSetPool().filter { it.unplayedItemCount == 0 && (it.itemCount ?: 0) >= 2 }
                }

                val seriesPlayedAt = seriesPlayedAtDeferred.await()
                val shows =
                    showsDeferred.await().filter { show ->
                        (show.unplayedItemCount == null || show.unplayedItemCount == 0) &&
                            seriesPlayedAt[show.id]?.let { it < cutoff } != false
                    }
                val movies =
                    moviesDeferred
                        .await()
                        .filter { (_, lastPlayed) -> lastPlayed == null || lastPlayed < cutoff }
                        .map { (movie, _) -> movie }
                val recentTitles =
                    recentMoviesDeferred.await() + seriesPlayedAt.filterValues { it >= cutoff }.keys
                val recentBoxSets = collectionsContaining(recentTitles)
                val boxSets = boxSetsDeferred.await().filterNot { it.id in recentBoxSets }
                (shows + movies) to boxSets
            }

        val candidates =
            buildList<AfinityItem> {
                addAll(watchedItems)
                addAll(watchedBoxSets)
            }
        homeCacheRepository.putItems(cacheKey, candidates)
        return if (candidates.size < WATCH_AGAIN_MIN_ITEMS) emptyList() else candidates
    }

    private suspend fun playedMovies(
        sortBy: SortBy,
        limit: Int,
        baseUrl: String,
        withCards: Boolean,
    ): List<Pair<AfinityItem, LocalDateTime?>> =
        mediaRepository
            .getItemsResult(
                sortBy = sortBy,
                sortDescending = sortBy == SortBy.DATE_PLAYED,
                limit = limit,
                includeItemTypes = listOf("MOVIE"),
                fields = if (withCards) FieldSets.MEDIA_ITEM_CARDS else emptyList(),
                criteria = ItemFilterCriteria(isPlayed = true),
                enableImages = withCards,
            )
            .getOrElse { e ->
                if (e is CancellationException) throw e
                Timber.w(e, "Failed to load watched movies for watch again")
                return emptyList()
            }
            .items
            .mapNotNull { dto ->
                dto.toAfinityItem(baseUrl)?.let { it to dto.userData?.lastPlayedDate }
            }

    private suspend fun collectionsContaining(titleIds: Collection<UUID>): Set<UUID> {
        val lookups =
            titleIds
                .distinct()
                .filterNot { it in notInAnyCollection }
                .take(RECENT_COLLECTION_LOOKUPS)
        if (lookups.isEmpty()) return emptySet()
        val permits = Semaphore(NEXT_IN_COLLECTION_PARALLELISM)
        return coroutineScope {
            lookups
                .map { id ->
                    async {
                        collectionsByTitle[id]
                            ?: permits.withPermit {
                                mediaRepository
                                    .getBoxSetsContaining(id)
                                    .mapTo(HashSet()) { it.id }
                                    .also { ids ->
                                        if (ids.isEmpty()) notInAnyCollection.add(id)
                                        else collectionsByTitle[id] = ids
                                    }
                            }
                    }
                }
                .awaitAll()
                .flatten()
                .toSet()
        }
    }

    private suspend fun hydrateCriticsChoice(
        descriptor: HomeSectionDescriptor,
        bypassCache: Boolean = false,
    ): HomeSectionContent {
        val items = loadCriticsChoiceItems(descriptor.key, bypassCache)
        return if (items.isEmpty()) HomeSectionContent.Empty
        else HomeSectionContent.RankedItems(items)
    }

    private suspend fun loadCriticsChoiceItems(
        descriptorKey: String = CRITICS_CHOICE_KEY,
        bypassCache: Boolean = false,
    ): List<AfinityItem> {
        val sk = sessionKey() ?: return emptyList()
        val cacheKey = contentCacheKey(sk, descriptorKey)
        val cachedItems = cachedRowItems(cacheKey, bypassCache)
        if (!cachedItems.isNullOrEmpty()) {
            return rankByRating(presentationSample(descriptorKey, cachedItems, CRITICS_ROW_SIZE))
        }

        val topMovies =
            try {
                mediaRepository.getMovies(
                    sortBy = SortBy.IMDB_RATING,
                    sortDescending = true,
                    limit = 25,
                    fields = FieldSets.MEDIA_ITEM_CARDS,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to load top rated movies")
                emptyList()
            }

        val topShows =
            try {
                mediaRepository.getShows(
                    sortBy = SortBy.IMDB_RATING,
                    sortDescending = true,
                    limit = 25,
                    fields = FieldSets.MEDIA_ITEM_CARDS,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to load top rated shows")
                emptyList()
            }

        val items =
            buildList<AfinityItem> {
                    addAll(topMovies.filter { (it.communityRating ?: 0f) > MIN_CRITICS_RATING })
                    addAll(topShows.filter { (it.communityRating ?: 0f) > MIN_CRITICS_RATING })
                }
                .distinctBy { it.id }
        if (items.size < 5) return emptyList()

        homeCacheRepository.putItems(cacheKey, items)
        return rankByRating(presentationSample(descriptorKey, items, CRITICS_ROW_SIZE))
    }

    private fun rankByRating(items: List<AfinityItem>): List<AfinityItem> =
        items.sortedByDescending {
            when (it) {
                is AfinityMovie -> it.communityRating ?: 0f
                is AfinityShow -> it.communityRating ?: 0f
                else -> 0f
            }
        }

    private suspend fun hydrateHiddenGems(
        descriptor: HomeSectionDescriptor,
        bypassCache: Boolean = false,
    ): HomeSectionContent =
        hydrateDiscoveryQuery(
            descriptor = descriptor,
            bypassCache = bypassCache,
            criteria =
                ItemFilterCriteria(isPlayed = false, minCommunityRating = HIDDEN_GEMS_MIN_RATING),
            present = { pool ->
                presentationSample(descriptor.key, pool.filterNot { it.played }, ROW_SIZE)
            },
        )

    private suspend fun hydrateDecade(
        descriptor: HomeSectionDescriptor,
        bypassCache: Boolean = false,
    ): HomeSectionContent {
        val decadeStart = descriptor.decadeStart ?: return HomeSectionContent.Empty
        return hydrateDiscoveryQuery(
            descriptor = descriptor,
            bypassCache = bypassCache,
            criteria = ItemFilterCriteria(years = (decadeStart until decadeStart + 10).toList()),
            present = { pool -> rankByRating(presentationSample(descriptor.key, pool, ROW_SIZE)) },
        )
    }

    private suspend fun hydrateDiscoveryQuery(
        descriptor: HomeSectionDescriptor,
        bypassCache: Boolean,
        criteria: ItemFilterCriteria,
        present: (List<AfinityItem>) -> List<AfinityItem>,
    ): HomeSectionContent {
        val sk = sessionKey() ?: return HomeSectionContent.Empty
        val cacheKey = contentCacheKey(sk, descriptor.key)
        val baseUrl = mediaRepository.getBaseUrl()
        val cachedItems = cachedRowItems(cacheKey, bypassCache)
        if (!cachedItems.isNullOrEmpty()) {
            val shown = present(cachedItems)
            if (shown.size >= MIN_DISCOVERY_ITEMS) return HomeSectionContent.Items(shown)
        }

        val excluded = hydrationMutex.withLock { renderedItemIds.toSet() }
        val pool =
            mediaRepository
                .getItems(
                    sortBy = SortBy.RANDOM,
                    limit = DISCOVERY_POOL,
                    includeItemTypes = DISCOVERY_ITEM_TYPES,
                    fields = FieldSets.MEDIA_ITEM_CARDS,
                    criteria = criteria,
                )
                .items
                .mapNotNull { it.toAfinityItem(baseUrl) }
                .filterNot { it.id in excluded }
        val shown = present(pool)
        if (shown.size < MIN_DISCOVERY_ITEMS) return HomeSectionContent.Empty

        homeCacheRepository.putItems(cacheKey, pool)
        return HomeSectionContent.Items(shown)
    }

    private suspend fun hydrateFinishCollections(): HomeSectionContent {
        val started =
            boxSetPool()
                .filter { boxSet ->
                    val watched = boxSet.playedPercentage ?: return@filter false
                    watched > 0.0 && watched < 100.0
                }
                .sortedByDescending { it.playedPercentage }
                .take(SPOTLIGHT_ROW_SIZE)
        if (started.size < FINISH_COLLECTIONS_MIN_ITEMS) return HomeSectionContent.Empty

        val baseUrl = mediaRepository.getBaseUrl()
        val permits = Semaphore(NEXT_IN_COLLECTION_PARALLELISM)
        val slides = coroutineScope {
            started
                .map { boxSet ->
                    async {
                        permits.withPermit {
                            collectionMembers(boxSet, baseUrl)?.let { members ->
                                collectionSlide(boxSet, members)
                            }
                        }
                    }
                }
                .awaitAll()
                .filterNotNull()
        }
        return if (slides.size < FINISH_COLLECTIONS_MIN_ITEMS) HomeSectionContent.Empty
        else HomeSectionContent.CollectionProgress(slides)
    }

    private suspend fun collectionMembers(
        boxSet: AfinityBoxSet,
        baseUrl: String,
    ): List<AfinityItem>? =
        mediaRepository
            .getItemsResult(
                parentId = boxSet.id,
                sortBy = SortBy.RELEASE_DATE,
                includeItemTypes = DISCOVERY_ITEM_TYPES,
                fields = listOf(ItemFields.RECURSIVE_ITEM_COUNT),
                enableImages = false,
            )
            .getOrElse { e ->
                if (e is CancellationException) throw e
                Timber.w(e, "Failed to list collection ${boxSet.id}")
                null
            }
            ?.items
            ?.mapNotNull { it.toAfinityItem(baseUrl) }

    private suspend fun collectionSlide(
        boxSet: AfinityBoxSet,
        members: List<AfinityItem>,
    ): CollectionSlide? {
        val watched = boxSet.playedPercentage ?: return null
        if (watched <= 0.0 || watched >= 100.0) return null
        val unwatched = members.filterNot { it.played }
        val next = unwatched.firstOrNull { it.isMidway() } ?: unwatched.firstOrNull() ?: return null
        val nextEpisode = (next as? AfinityShow)?.let { mediaRepository.getEpisodeToPlay(it.id) }
        val resumeTicks = nextEpisode?.playbackPositionTicks ?: next.playbackPositionTicks
        return CollectionSlide(
            boxSet = boxSet,
            next = next,
            percentWatched = watched.roundToInt().coerceIn(1, 99),
            memberIds = members.mapTo(HashSet()) { it.id },
            resume = resumeTicks > 0,
            nextEpisode = nextEpisode,
        )
    }

    private fun AfinityItem.isMidway(): Boolean =
        when (this) {
            is AfinityShow -> {
                val unplayed = unplayedItemCount
                val total = episodeCount
                unplayed != null && total != null && unplayed < total
            }
            else -> playbackPositionTicks > 0
        }

    private suspend fun refreshCollectionSlides(changed: Set<UUID>) {
        val affected =
            _content.value.values
                .filterIsInstance<HomeSectionContent.CollectionProgress>()
                .flatMap { it.slides }
                .filter { slide ->
                    slide.boxSet.id in changed || slide.memberIds.any { it in changed }
                }
                .map { it.boxSet.id }
                .distinct()
        if (affected.isEmpty()) return

        val baseUrl = mediaRepository.getBaseUrl()
        val freshBoxSets =
            mediaRepository
                .getItemsByIdsResult(affected, FieldSets.MEDIA_ITEM_CARDS, enableUserData = true)
                .getOrElse { e ->
                    if (e is CancellationException) throw e
                    Timber.w(e, "Failed to refresh collection progress")
                    return
                }
                .mapNotNull { it.toAfinityItem(baseUrl) as? AfinityBoxSet }
        val replacements =
            freshBoxSets
                .mapNotNull { boxSet ->
                    val members = collectionMembers(boxSet, baseUrl) ?: return@mapNotNull null
                    boxSet.id to collectionSlide(boxSet, members)
                }
                .toMap()
        if (replacements.isEmpty()) return

        _content.update { map ->
            map.mapValues { (_, content) ->
                if (content !is HomeSectionContent.CollectionProgress) return@mapValues content
                if (content.slides.none { it.boxSet.id in replacements }) return@mapValues content
                val slides =
                    content.slides.mapNotNull { slide ->
                        if (slide.boxSet.id in replacements) replacements[slide.boxSet.id]
                        else slide
                    }
                if (slides.size < FINISH_COLLECTIONS_MIN_ITEMS) HomeSectionContent.Empty
                else HomeSectionContent.CollectionProgress(slides)
            }
        }
        storeFreshBoxSets(freshBoxSets)
    }

    private suspend fun addStartedCollections(batch: MediaChangeBatch) {
        val shownSlides =
            _content.value.values
                .filterIsInstance<HomeSectionContent.CollectionProgress>()
                .flatMap { it.slides }
        val shownBoxSets = shownSlides.mapTo(HashSet()) { it.boxSet.id }
        val shownMembers = shownSlides.flatMapTo(HashSet()) { it.memberIds }
        val candidates =
            batch.changes
                .filter { it.userData?.played == true || it.patch?.played == true }
                .map { it.seriesId ?: it.itemId }
                .distinct()
                .filterNot { it in notInAnyCollection || it in shownMembers || it in shownBoxSets }
                .take(MAX_COLLECTION_LOOKUPS)
        if (candidates.isEmpty()) return

        val started =
            candidates
                .flatMap { id ->
                    mediaRepository.getBoxSetsContaining(id).also { sets ->
                        if (sets.isEmpty()) notInAnyCollection.add(id)
                    }
                }
                .distinctBy { it.id }
                .filter { it.id !in shownBoxSets }
        if (started.isEmpty()) return
        storeFreshBoxSets(started)
        if (shownSlides.isEmpty()) {
            restoreFinishCollectionsRow()
            return
        }

        val baseUrl = mediaRepository.getBaseUrl()
        val newSlides = started.mapNotNull { boxSet ->
            collectionMembers(boxSet, baseUrl)?.let { collectionSlide(boxSet, it) }
        }
        if (newSlides.isEmpty()) return
        _content.update { map ->
            map.mapValues { (_, content) ->
                if (content !is HomeSectionContent.CollectionProgress) return@mapValues content
                val additions = newSlides.filter { slide ->
                    content.slides.none { it.boxSet.id == slide.boxSet.id }
                }
                if (additions.isEmpty()) {
                    content
                } else {
                    HomeSectionContent.CollectionProgress(
                        (content.slides + additions)
                            .sortedByDescending { it.percentWatched }
                            .take(SPOTLIGHT_ROW_SIZE),
                    )
                }
            }
        }
    }

    private suspend fun storeFreshBoxSets(fresh: List<AfinityBoxSet>) {
        if (fresh.isEmpty()) return
        val byId = fresh.associateBy { it.id }
        val updated = boxSetsMutex.withLock {
            val current = cachedBoxSets ?: return@withLock null
            current.map { byId[it.id] ?: it }.also { cachedBoxSets = it }
        }
        val sk = sessionKey() ?: return
        if (updated != null) homeCacheRepository.putItems(boxSetsCacheKey(sk), updated)
    }

    private suspend fun decadeDescriptors(discovery: DiscoveryConfig): List<HomeSectionDescriptor> {
        if (discovery.isDiscoveryOff) return emptyList()
        if (discovery.pickedDecades.isNotEmpty()) {
            return discovery.pickedDecades.sorted().map(::decadeDescriptor)
        }
        val count = discovery.countFor(DiscoverySection.DECADES)
        if (count == 0) return emptyList()
        val scores =
            backgroundWorkQueue
                .run("decade history") {
                    coroutineScope {
                        DISCOVERY_ITEM_TYPES.map { type ->
                                async {
                                    mediaRepository.getItemsResult(
                                        sortBy = SortBy.DATE_PLAYED,
                                        sortDescending = true,
                                        limit = DECADE_PLAYED_SAMPLE,
                                        includeItemTypes = listOf(type),
                                        fields = emptyList(),
                                        criteria = ItemFilterCriteria(isPlayed = true),
                                        enableImages = false,
                                    )
                                }
                            }
                            .awaitAll()
                    }
                }
                .takeIf { results -> results.all { it.isSuccess } }
                ?.flatMap { it.getOrThrow().items }
                .orEmpty()
                .sortedByDescending { it.userData?.lastPlayedDate }
                .take(DECADE_PLAYED_SAMPLE)
                .mapNotNull { it.productionYear?.let { year -> year / 10 * 10 } }
                .groupingBy { it }
                .eachCount()
        val currentDecade = LocalDate.now().year / 10 * 10
        val recentDecades = (0 until FALLBACK_DECADES).map { currentDecade - it * 10 }
        val available = (scores.keys + recentDecades).toSet()

        val picked = mutableListOf<Int>()
        while (picked.size < count) {
            val candidates = available.filterNot { it in picked }
            if (candidates.isEmpty()) break
            val watched = candidates.filter { (scores[it] ?: 0) > 0 }
            picked +=
                if (watched.isEmpty()) {
                    candidates.random()
                } else {
                    var roll = Random.nextInt(watched.sumOf { scores.getValue(it) })
                    watched.first { decade ->
                        roll -= scores.getValue(decade)
                        roll < 0
                    }
                }
        }

        return picked.map(::decadeDescriptor)
    }

    private fun decadeDescriptor(decade: Int): HomeSectionDescriptor =
        HomeSectionDescriptor(
            key = "decade_$decade",
            type = HomeSectionType.DECADE,
            title = context.getString(R.string.home_decade_fmt, decade),
            decadeStart = decade,
        )

    private suspend fun hydrateRankedList(
        descriptor: HomeSectionDescriptor,
        list: RankedList,
        bypassCache: Boolean = false,
    ): HomeSectionContent {
        val sk = sessionKey() ?: return HomeSectionContent.Empty
        val cacheKey = contentCacheKey(sk, descriptor.key)
        cachedRowItems(cacheKey, bypassCache)
            ?.takeIf { it.isNotEmpty() }
            ?.let {
                return HomeSectionContent.RankedItems(it)
            }

        val rankedImdbIds = rankedIds(list)
        val index = imdbIndex(list.itemType, bypassCache)
        if (rankedImdbIds == null || index == null) return staleRankedList(cacheKey)

        val matchedIds = rankedImdbIds.mapNotNull { index[it] }.distinct().take(RANKED_ROW_SIZE)
        if (matchedIds.isEmpty()) return HomeSectionContent.Empty

        val byId =
            mediaRepository.getItemsByIds(matchedIds, FieldSets.MEDIA_ITEM_CARDS).associateBy {
                it.id
            }
        val items = matchedIds.mapNotNull { byId[it] }
        if (items.isEmpty()) return staleRankedList(cacheKey)

        homeCacheRepository.putItems(cacheKey, items)
        return HomeSectionContent.RankedItems(items)
    }

    private suspend fun staleRankedList(cacheKey: String): HomeSectionContent =
        homeCacheRepository
            .getItems(cacheKey)
            ?.takeIf { it.isNotEmpty() }
            ?.let { HomeSectionContent.RankedItems(it) } ?: HomeSectionContent.Unavailable

    private suspend fun imdbIndex(
        itemType: BaseItemKind,
        bypassCache: Boolean,
    ): Map<String, UUID>? {
        val entries =
            libraryIndexRepository.index(itemType, force = bypassCache).getOrElse { e ->
                if (e is CancellationException) throw e
                Timber.w(e, "Failed to load IMDb index for ${itemType.name}")
                return null
            }
        val byImdbId = HashMap<String, UUID>(entries.size)
        entries.forEach { entry ->
            entry.imdbId?.let { byImdbId.putIfAbsent(normalizeImdbId(it), entry.id) }
        }
        return byImdbId
    }

    private suspend fun rankedIds(list: RankedList): List<String>? {
        homeCacheRepository
            .getRaw(list.idsCacheKey, list.ttl.inWholeMilliseconds)
            ?.let(::decodeIdList)
            ?.let {
                return it
            }
        val downloaded = downloadRankedIds(list)
        if (!downloaded.isNullOrEmpty()) {
            homeCacheRepository.putRaw(list.idsCacheKey, json.encodeToString(downloaded))
            return downloaded
        }
        return homeCacheRepository.getRaw(list.idsCacheKey)?.let(::decodeIdList)
    }

    private fun decodeIdList(raw: String): List<String>? = runCatching {
        json.decodeFromString<List<String>>(raw)
    }
        .getOrNull()
        ?.takeIf { it.isNotEmpty() }

    private suspend fun downloadRankedIds(list: RankedList): List<String>? =
        withContext(Dispatchers.IO) {
            try {
                okHttpClient.newCall(Request.Builder().url(list.url).build()).execute().use {
                    response ->
                    if (response.isSuccessful) {
                        val body = response.body.string()
                        when (list.format) {
                            RankedListFormat.MDBLIST -> parseMdbListTopIds(body)
                            RankedListFormat.CINEMETA -> parseCinemetaIds(body)
                        }
                    } else {
                        Timber.w("Ranked list ${list.name} returned HTTP ${response.code}")
                        null
                    }
                }
            } catch (e: IOException) {
                Timber.w(e, "Failed to download ranked list ${list.name}")
                null
            }
        }

    private fun parseCinemetaIds(rawJson: String): List<String>? =
        try {
            json
                .decodeFromString<CinemetaCatalog>(rawJson)
                .metas
                .mapNotNull { meta -> meta.id?.trim()?.lowercase()?.takeIf { it.startsWith("tt") } }
                .distinct()
        } catch (e: IllegalArgumentException) {
            Timber.w(e, "Failed to parse Cinemeta catalog")
            null
        }

    private fun parseMdbListTopIds(rawJson: String): List<String>? =
        try {
            json
                .decodeFromString<List<MdbListTopItem>>(rawJson)
                .sortedBy { it.rank ?: Int.MAX_VALUE }
                .mapNotNull { item ->
                    item.imdbId?.takeIf { it.isNotBlank() }?.let(::normalizeImdbId)
                }
                .distinct()
        } catch (e: IllegalArgumentException) {
            Timber.w(e, "Failed to parse IMDb top list")
            null
        }

    private fun normalizeImdbId(rawId: String): String {
        val trimmed = rawId.trim().lowercase()
        return if (trimmed.startsWith("tt")) trimmed else "tt$trimmed"
    }

    private suspend fun hydrateCustomSection(
        descriptor: HomeSectionDescriptor,
        bypassCache: Boolean = false,
    ): HomeSectionContent {
        val sectionId = descriptor.customSectionId ?: return HomeSectionContent.Empty
        val section = customHomeSectionsRepository.get(sectionId) ?: return HomeSectionContent.Empty

        val sk = sessionKey() ?: return HomeSectionContent.Empty
        val cacheKey = contentCacheKey(sk, descriptor.key)

        if (!section.randomOrder) {
            val cachedItems = cachedRowItems(cacheKey, bypassCache)
            if (!cachedItems.isNullOrEmpty()) {
                return HomeSectionContent.Items(cachedItems.take(section.itemLimit))
            }
        }

        val items =
            try {
                fetchCustomSectionItems(
                    section = section,
                    limit = section.itemLimit,
                    fields = FieldSets.MEDIA_ITEM_CARDS,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load custom home section ${section.id}")
                val stale =
                    if (section.randomOrder) null else homeCacheRepository.getItems(cacheKey)
                return if (stale.isNullOrEmpty()) {
                    HomeSectionContent.Empty
                } else {
                    HomeSectionContent.Items(stale.take(section.itemLimit))
                }
            }

        if (items.isEmpty()) return HomeSectionContent.Empty

        if (!section.randomOrder) {
            homeCacheRepository.putItems(cacheKey, items)
        }
        return HomeSectionContent.Items(items.take(section.itemLimit))
    }

    suspend fun fetchCustomSectionItems(
        section: CustomHomeSection,
        limit: Int,
        fields: List<ItemFields>,
        imageTypes: List<String> = emptyList(),
        maxOfficialRating: String? = null,
    ): List<AfinityItem> {
        val baseUrl = mediaRepository.getBaseUrl()
        val sourceId =
            when (section.sourceType) {
                CustomSectionSourceType.COLLECTION,
                CustomSectionSourceType.PLAYLIST,
                CustomSectionSourceType.LIBRARY ->
                    try {
                        UUID.fromString(section.primarySourceValue.orEmpty())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Custom section ${section.id} has an invalid source id")
                        return emptyList()
                    }
                else -> null
            }

        val refinement =
            section.filters.toItemFilterCriteria().copy(maxOfficialRating = maxOfficialRating)
        val criteria =
            when (section.sourceType) {
                CustomSectionSourceType.GENRE ->
                    refinement.copy(genres = (refinement.genres + section.sourceValues).distinct())
                CustomSectionSourceType.STUDIO -> refinement.copy(studios = section.sourceValues)
                CustomSectionSourceType.TAG ->
                    refinement.copy(tags = (refinement.tags + section.sourceValues).distinct())
                else -> refinement
            }

        return if (section.sourceType == CustomSectionSourceType.PLAYLIST && sourceId != null) {
            mediaRepository
                .getPlaylistItems(sourceId, fields = fields)
                .filter { it.type.name in section.includeItemTypes }
                .let { if (section.randomOrder) it.shuffled() else it }
                .take(limit)
                .mapNotNull { it.toAfinityItem(baseUrl) }
        } else {
            mediaRepository
                .getItems(
                    parentId = sourceId,
                    sortBy = if (section.randomOrder) SortBy.RANDOM else section.sortBy,
                    sortDescending = section.sortDescending,
                    limit = limit,
                    includeItemTypes = section.includeItemTypes,
                    fields = fields,
                    imageTypes = imageTypes,
                    recursive =
                        when (section.sourceType) {
                            CustomSectionSourceType.LIBRARY -> true
                            CustomSectionSourceType.COLLECTION -> false
                            else -> null
                        },
                    criteria = criteria,
                )
                .items
                .mapNotNull { it.toAfinityItem(baseUrl) }
        }
    }

    private suspend fun hydratePersonFromMovie(
        descriptor: HomeSectionDescriptor,
        personKind: PersonKind,
        sectionType: PersonSectionType,
        bypassCache: Boolean = false,
    ): HomeSectionContent {
        val cachedPerson = descriptor.person ?: return HomeSectionContent.Empty
        val person = PersonWithCount.fromCached(cachedPerson, mediaRepository.getImageBase()).person
        val referenceMovie =
            decodeReferenceMovie(descriptor.referenceMovieJson) ?: return HomeSectionContent.Empty

        val sk = sessionKey() ?: return HomeSectionContent.Empty
        val cacheKey = contentCacheKey(sk, descriptor.key)
        val cachedItems = cachedRowItems(cacheKey, bypassCache)
        if (!cachedItems.isNullOrEmpty()) {
            return HomeSectionContent.PersonFromMovie(
                PersonFromMovieSection(
                    person = person,
                    referenceMovie = referenceMovie,
                    items = presentationSample(descriptor.key, cachedItems, ROW_SIZE),
                    sectionType = sectionType,
                ),
            )
        }

        val excluded = hydrationMutex.withLock { renderedItemIds.toSet() }
        val personMovies =
            mediaRepository
                .getPersonItems(
                    personId = person.id,
                    includeItemTypes = listOf("MOVIE"),
                    personTypes = listOf(personKind.serialName),
                )
                .filterIsInstance<AfinityMovie>()
                .filterNot { it.id == referenceMovie.id || it.id in excluded }
                .take(PERSON_POOL)
        if (personMovies.size < 5) return HomeSectionContent.Empty

        homeCacheRepository.putItems(cacheKey, personMovies)
        return HomeSectionContent.PersonFromMovie(
            PersonFromMovieSection(
                person = person,
                referenceMovie = referenceMovie,
                items = presentationSample(descriptor.key, personMovies, ROW_SIZE),
                sectionType = sectionType,
            ),
        )
    }

    private suspend fun hydrateSpotlight(
        descriptor: HomeSectionDescriptor,
        bypassCache: Boolean = false,
    ): HomeSectionContent {
        val sk = sessionKey() ?: return HomeSectionContent.Empty
        val cacheKey = contentCacheKey(sk, descriptor.key)
        val cachedItems =
            cachedRowItems(cacheKey, bypassCache)?.filter {
                it is AfinityMovie || it is AfinityShow
            }
        if (cachedItems != null && cachedItems.size >= 3) {
            return HomeSectionContent.Spotlight(
                presentationSample(descriptor.key, cachedItems, SPOTLIGHT_ROW_SIZE),
            )
        }

        val rawItems =
            when (descriptor.type) {
                HomeSectionType.SPOTLIGHT_GENRE_MOVIE ->
                    mediaRepository.getTopRatedByGenre(
                        descriptor.genreName ?: return HomeSectionContent.Empty,
                        GenreType.MOVIE,
                        limit = 20,
                    )
                HomeSectionType.SPOTLIGHT_GENRE_SHOW ->
                    mediaRepository.getTopRatedByGenre(
                        descriptor.genreName ?: return HomeSectionContent.Empty,
                        GenreType.SHOW,
                        limit = 20,
                    )
                HomeSectionType.SPOTLIGHT_STUDIO ->
                    mediaRepository.getTopRatedByStudio(
                        descriptor.studioName ?: return HomeSectionContent.Empty,
                        limit = 20,
                    )
                HomeSectionType.SPOTLIGHT_BOXSET -> {
                    val boxSetId =
                        descriptor.boxSetId?.let {
                            try {
                                UUID.fromString(it)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                null
                            }
                        } ?: return HomeSectionContent.Empty
                    val baseUrl = mediaRepository.getBaseUrl()
                    mediaRepository
                        .getItems(
                            parentId = boxSetId,
                            sortBy = SortBy.RELEASE_DATE,
                            includeItemTypes = DISCOVERY_ITEM_TYPES,
                            fields = FieldSets.MEDIA_ITEM_CARDS,
                        )
                        .items
                        .mapNotNull { it.toAfinityItem(baseUrl) }
                }
                else -> return HomeSectionContent.Empty
            }

        val excluded = hydrationMutex.withLock { spotlightSeenIds.toSet() }
        val pool = rawItems.filterNot { it.id in excluded }
        if (pool.size < 3) return HomeSectionContent.Empty

        homeCacheRepository.putItems(cacheKey, pool)
        return HomeSectionContent.Spotlight(
            presentationSample(descriptor.key, pool, SPOTLIGHT_ROW_SIZE),
        )
    }

    private suspend fun buildLayoutWithRetry(
        discovery: DiscoveryConfig,
    ): List<HomeSectionDescriptor> {
        repeat(LAYOUT_BUILD_ATTEMPTS - 1) { attempt ->
            val built =
                try {
                    buildLayout(discovery)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Home layout build attempt ${attempt + 1} failed")
                    emptyList()
                }
            if (built.isNotEmpty()) return built
            delay(LAYOUT_RETRY_DELAY * (attempt + 1))
        }
        return buildLayout(discovery)
    }

    private suspend fun buildLayout(discovery: DiscoveryConfig): List<HomeSectionDescriptor> =
        coroutineScope {
            fun cap(section: DiscoverySection) = discovery.countFor(section)

            val spotlightCap = cap(DiscoverySection.SPOTLIGHTS)
            val peopleScanLimit =
                ((cap(DiscoverySection.STARRING) +
                        cap(DiscoverySection.DIRECTED_BY) +
                        cap(DiscoverySection.WRITTEN_BY)) * PEOPLE_SCAN_PER_ROW)
                    .coerceIn(PEOPLE_SCAN_MIN, PEOPLE_SCAN_MAX)

            val actorsDeferred = async {
                if (cap(DiscoverySection.STARRING) == 0) emptyList()
                else
                    peopleRepository.getTopPeople(
                        PersonKind.ACTOR,
                        limit = 75,
                        minAppearances = 5,
                        scanLimit = peopleScanLimit,
                    )
            }
            val directorsDeferred = async {
                if (cap(DiscoverySection.DIRECTED_BY) == 0) emptyList()
                else
                    peopleRepository.getTopPeople(
                        PersonKind.DIRECTOR,
                        limit = 75,
                        minAppearances = 5,
                        scanLimit = peopleScanLimit,
                    )
            }
            val writersDeferred = async {
                if (cap(DiscoverySection.WRITTEN_BY) == 0) emptyList()
                else
                    peopleRepository.getTopPeople(
                        PersonKind.WRITER,
                        limit = 50,
                        minAppearances = 3,
                        scanLimit = peopleScanLimit,
                    )
            }
            val studiosDeferred = async {
                if (spotlightCap == 0) emptyList() else studiosPool(force = false)
            }
            val boxSetsDeferred = async {
                if (spotlightCap == 0) emptyList()
                else boxSetPool().filter { (it.itemCount ?: 0) >= 3 }
            }
            val decadesDeferred = async { decadeDescriptors(discovery) }

            val usedPeopleNames = mutableSetOf<String>()
            val usedPeopleIds = mutableSetOf<UUID>()

            fun personDescriptors(
                people: List<PersonWithCount>,
                type: HomeSectionType,
                max: Int,
                titleRes: Int,
            ): List<HomeSectionDescriptor> =
                people
                    .distinctBy { it.person.id }
                    .filterNot {
                        it.person.name in usedPeopleNames || it.person.id in usedPeopleIds
                    }
                    .shuffled()
                    .take(max)
                    .map { personWithCount ->
                        usedPeopleNames.add(personWithCount.person.name)
                        usedPeopleIds.add(personWithCount.person.id)
                        HomeSectionDescriptor(
                            key = "person_${type.name}_${personWithCount.person.id}",
                            type = type,
                            title = context.getString(titleRes, personWithCount.person.name),
                            person = personWithCount.toCached(),
                        )
                    }

            val actorDescriptors =
                personDescriptors(
                    actorsDeferred.await(),
                    HomeSectionType.STARRING,
                    max = cap(DiscoverySection.STARRING),
                    titleRes = R.string.home_person_starring,
                )
            val directorDescriptors =
                personDescriptors(
                    directorsDeferred.await(),
                    HomeSectionType.DIRECTED_BY,
                    max = cap(DiscoverySection.DIRECTED_BY),
                    titleRes = R.string.home_person_directed_by,
                )
            val writerDescriptors =
                personDescriptors(
                    writersDeferred.await(),
                    HomeSectionType.WRITTEN_BY,
                    max = cap(DiscoverySection.WRITTEN_BY),
                    titleRes = R.string.home_person_written_by,
                )

            val becauseYouWatchedDescriptors = mutableListOf<HomeSectionDescriptor>()
            val usedReferenceMovies = mutableSetOf<UUID>()
            while (becauseYouWatchedDescriptors.size < cap(DiscoverySection.BECAUSE_YOU_WATCHED)) {
                val referenceMovie = getRandomRecentlyWatchedMovie(usedReferenceMovies) ?: break
                usedReferenceMovies.add(referenceMovie.id)
                val movieJson = converters.fromAfinityMovie(referenceMovie) ?: continue
                becauseYouWatchedDescriptors.add(
                    HomeSectionDescriptor(
                        key = "byw_${referenceMovie.id}",
                        type = HomeSectionType.BECAUSE_YOU_WATCHED,
                        title =
                            context.getString(
                                R.string.home_because_you_watched,
                                referenceMovie.name,
                            ),
                        referenceMovieJson = movieJson,
                    ),
                )
            }

            val becauseYouLikedDescriptors = mutableListOf<HomeSectionDescriptor>()
            val usedFavoriteMovies = mutableSetOf<UUID>()
            while (becauseYouLikedDescriptors.size < cap(DiscoverySection.BECAUSE_YOU_LIKED)) {
                val referenceMovie = getRandomFavoriteMovie(usedFavoriteMovies) ?: break
                usedFavoriteMovies.add(referenceMovie.id)
                if (referenceMovie.id in usedReferenceMovies) continue
                val movieJson = converters.fromAfinityMovie(referenceMovie) ?: continue
                becauseYouLikedDescriptors.add(
                    HomeSectionDescriptor(
                        key = "byl_${referenceMovie.id}",
                        type = HomeSectionType.BECAUSE_YOU_LIKED,
                        title =
                            context.getString(R.string.home_because_you_liked, referenceMovie.name),
                        referenceMovieJson = movieJson,
                    ),
                )
            }

            val personFromMovieDescriptors = mutableListOf<HomeSectionDescriptor>()
            val usedPersonFromMovies = mutableSetOf<UUID>()
            val fromMovieTotal =
                cap(DiscoverySection.ACTOR_FROM_MOVIE) +
                    cap(DiscoverySection.DIRECTOR_FROM_MOVIE) +
                    cap(DiscoverySection.WRITER_FROM_MOVIE)
            val moviesWithPeople: Map<UUID, AfinityMovie> =
                if (fromMovieTotal == 0) {
                    emptyMap()
                } else {
                    val ids = recentlyWatchedMovies().map { it.id }
                    if (ids.isEmpty()) emptyMap()
                    else
                        try {
                            mediaRepository
                                .getItemsByIds(ids, fields = listOf(ItemFields.PEOPLE))
                                .filterIsInstance<AfinityMovie>()
                                .associateBy { it.id }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.w(e, "Failed to load people for recently watched movies")
                            emptyMap()
                        }
                }

            suspend fun addPersonFromMovieDescriptors(
                type: HomeSectionType,
                personKind: PersonKind,
                max: Int,
                titleRes: Int,
            ) {
                var added = 0
                while (added < max) {
                    val randomMovie = getRandomRecentlyWatchedMovie(usedPersonFromMovies) ?: break
                    usedPersonFromMovies.add(randomMovie.id)

                    val movieWithPeople = moviesWithPeople[randomMovie.id] ?: continue

                    val availablePeople =
                        movieWithPeople.people
                            .filter { it.type == personKind }
                            .filterNot { it.name in usedPeopleNames || it.id in usedPeopleIds }
                    val selectedPerson = availablePeople.take(3).randomOrNull() ?: continue
                    usedPeopleNames.add(selectedPerson.name)
                    usedPeopleIds.add(selectedPerson.id)

                    val movieJson = converters.fromAfinityMovie(movieWithPeople) ?: continue
                    personFromMovieDescriptors.add(
                        HomeSectionDescriptor(
                            key = "personfrom_${type.name}_${selectedPerson.id}_${randomMovie.id}",
                            type = type,
                            title =
                                context.getString(titleRes, selectedPerson.name, randomMovie.name),
                            person = PersonWithCount(selectedPerson, 0).toCached(),
                            referenceMovieJson = movieJson,
                        ),
                    )
                    added++
                }
            }

            addPersonFromMovieDescriptors(
                HomeSectionType.ACTOR_FROM_MOVIE,
                PersonKind.ACTOR,
                max = cap(DiscoverySection.ACTOR_FROM_MOVIE),
                titleRes = R.string.home_starring_from_watched,
            )
            addPersonFromMovieDescriptors(
                HomeSectionType.DIRECTOR_FROM_MOVIE,
                PersonKind.DIRECTOR,
                max = cap(DiscoverySection.DIRECTOR_FROM_MOVIE),
                titleRes = R.string.home_directed_by_from_watched,
            )
            addPersonFromMovieDescriptors(
                HomeSectionType.WRITER_FROM_MOVIE,
                PersonKind.WRITER,
                max = cap(DiscoverySection.WRITER_FROM_MOVIE),
                titleRes = R.string.home_written_by_from_watched,
            )

            val genres = genreRepository.combinedGenres.value
            val spotlightDescriptors = buildList {
                genres
                    .filter { it.type == GenreType.MOVIE }
                    .shuffled()
                    .take(7)
                    .forEach { genre ->
                        add(
                            HomeSectionDescriptor(
                                key = "spot_genre_movie_${genre.name}",
                                type = HomeSectionType.SPOTLIGHT_GENRE_MOVIE,
                                title =
                                    context.getString(
                                        R.string.home_genre_top_movies_fmt,
                                        genre.name,
                                    ),
                                genreName = genre.name,
                            ),
                        )
                    }
                genres
                    .filter { it.type == GenreType.SHOW }
                    .shuffled()
                    .take(7)
                    .forEach { genre ->
                        add(
                            HomeSectionDescriptor(
                                key = "spot_genre_show_${genre.name}",
                                type = HomeSectionType.SPOTLIGHT_GENRE_SHOW,
                                title =
                                    context.getString(
                                        R.string.home_genre_top_series_fmt,
                                        genre.name,
                                    ),
                                genreName = genre.name,
                            ),
                        )
                    }
                studiosDeferred.await().shuffled().take(10).forEach { studio ->
                    add(
                        HomeSectionDescriptor(
                            key = "spot_studio_${studio.name}",
                            type = HomeSectionType.SPOTLIGHT_STUDIO,
                            title =
                                context.getString(R.string.home_best_of_studio_fmt, studio.name),
                            studioName = studio.name,
                        ),
                    )
                }
                boxSetsDeferred.await().shuffled().take(8).forEach { boxSet ->
                    add(
                        HomeSectionDescriptor(
                            key = "spot_boxset_${boxSet.id}",
                            type = HomeSectionType.SPOTLIGHT_BOXSET,
                            title = boxSet.name.orEmpty(),
                            boxSetId = boxSet.id.toString(),
                        ),
                    )
                }
            }
            val finishCollections =
                if (cap(DiscoverySection.FINISH_COLLECTIONS) > 0) {
                    toggleDescriptor(DiscoverySection.FINISH_COLLECTIONS)
                } else {
                    null
                }
            val spotlights =
                (spotlightDescriptors.shuffled().take(spotlightCap) +
                        listOfNotNull(finishCollections))
                    .shuffled()

            val toggleDescriptors =
                DiscoverySection.entries
                    .filter { cap(it) > 0 && it != DiscoverySection.FINISH_COLLECTIONS }
                    .mapNotNull(::toggleDescriptor)

            val recommendationDescriptors =
                (actorDescriptors +
                        directorDescriptors +
                        writerDescriptors +
                        becauseYouWatchedDescriptors +
                        becauseYouLikedDescriptors +
                        personFromMovieDescriptors +
                        decadesDeferred.await() +
                        toggleDescriptors)
                    .shuffled()

            val genreDescriptors =
                genres.shuffled().take(cap(DiscoverySection.GENRES)).map { genre ->
                    HomeSectionDescriptor(
                        key = "genre_${genre.type.name.lowercase()}_${genre.name}",
                        type =
                            if (genre.type == GenreType.MOVIE) HomeSectionType.GENRE_MOVIE
                            else HomeSectionType.GENRE_SHOW,
                        title = genre.name,
                        genreName = genre.name,
                    )
                }

            interleave(genreDescriptors, recommendationDescriptors, spotlights).distinctBy {
                it.key
            }
        }

    private fun reinterleave(
        descriptors: List<HomeSectionDescriptor>,
    ): List<HomeSectionDescriptor> {
        val genres =
            descriptors
                .filter {
                    it.type == HomeSectionType.GENRE_MOVIE || it.type == HomeSectionType.GENRE_SHOW
                }
                .shuffled()
        val spotlights = descriptors.filter { it.isCarousel() }.shuffled()
        val recommendations =
            descriptors
                .filter {
                    it.type == HomeSectionType.STARRING ||
                        it.type == HomeSectionType.DIRECTED_BY ||
                        it.type == HomeSectionType.WRITTEN_BY ||
                        it.type == HomeSectionType.BECAUSE_YOU_WATCHED ||
                        it.type == HomeSectionType.BECAUSE_YOU_LIKED ||
                        it.type == HomeSectionType.ACTOR_FROM_MOVIE ||
                        it.type == HomeSectionType.DIRECTOR_FROM_MOVIE ||
                        it.type == HomeSectionType.WRITER_FROM_MOVIE ||
                        it.type == HomeSectionType.TOP_IMDB_MOVIES ||
                        it.type == HomeSectionType.TOP_IMDB_SHOWS ||
                        it.type == HomeSectionType.TRENDING_MOVIES ||
                        it.type == HomeSectionType.TRENDING_SHOWS ||
                        it.type == HomeSectionType.DECADE ||
                        it.type == HomeSectionType.HIDDEN_GEMS
                }
                .shuffled()

        return interleave(genres, recommendations, spotlights)
    }

    private fun HomeSectionDescriptor.isCarousel(): Boolean =
        type == HomeSectionType.SPOTLIGHT_GENRE_MOVIE ||
            type == HomeSectionType.SPOTLIGHT_GENRE_SHOW ||
            type == HomeSectionType.SPOTLIGHT_STUDIO ||
            type == HomeSectionType.SPOTLIGHT_BOXSET ||
            type == HomeSectionType.FINISH_COLLECTIONS

    private fun interleave(
        genres: List<HomeSectionDescriptor>,
        recommendations: List<HomeSectionDescriptor>,
        spotlights: List<HomeSectionDescriptor>,
    ): List<HomeSectionDescriptor> {
        val base = mergeProportionally(genres, recommendations)
        if (spotlights.isEmpty()) return base
        if (base.isEmpty()) return spotlights.take(1)

        val placeable = minOf(spotlights.size, base.size)
        val stride = base.size.toFloat() / (placeable + 1)

        val result = ArrayList<HomeSectionDescriptor>(base.size + placeable)
        var placed = 0
        base.forEachIndexed { index, descriptor ->
            result.add(descriptor)
            if (placed < placeable) {
                val target = ((placed + 1) * stride).toInt().coerceIn(1, base.size)
                if (index + 1 >= target) {
                    result.add(spotlights[placed])
                    placed++
                }
            }
        }
        return result
    }

    private fun mergeProportionally(
        primary: List<HomeSectionDescriptor>,
        secondary: List<HomeSectionDescriptor>,
    ): List<HomeSectionDescriptor> {
        if (primary.isEmpty()) return secondary
        if (secondary.isEmpty()) return primary

        val total = primary.size + secondary.size
        val merged = ArrayList<HomeSectionDescriptor>(total)
        var primaryIndex = 0
        var secondaryIndex = 0

        for (slot in 0 until total) {
            val takePrimary =
                if (primaryIndex >= primary.size) false
                else if (secondaryIndex >= secondary.size) true
                else {
                    val primaryProgress = (primaryIndex + 1).toFloat() / primary.size
                    val secondaryProgress = (secondaryIndex + 1).toFloat() / secondary.size
                    primaryProgress <= secondaryProgress
                }

            if (takePrimary) {
                merged.add(primary[primaryIndex])
                primaryIndex++
            } else {
                merged.add(secondary[secondaryIndex])
                secondaryIndex++
            }
        }
        return merged
    }

    private suspend fun getRandomFavoriteMovie(excludedMovies: Set<UUID>): AfinityMovie? {
        try {
            val now = System.currentTimeMillis()
            val cached = favoriteMoviesCache

            val allFavorites =
                if (cached != null && now - cached.first < recentCacheTTL) {
                    cached.second
                } else {
                    val movies =
                        mediaRepository.getMovies(
                            sortBy = SortBy.DATE_ADDED,
                            sortDescending = true,
                            limit = 10,
                            isFavorite = true,
                        )
                    favoriteMoviesCache = now to movies
                    movies
                }

            return allFavorites.filterNot { it.id in excludedMovies }.randomOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to get random favorite movie")
            return null
        }
    }

    private suspend fun recentlyWatchedMovies(): List<AfinityMovie> {
        try {
            val now = System.currentTimeMillis()
            val cached = recentWatchedCache
            if (cached != null && now - cached.first < recentCacheTTL) return cached.second
            val movies =
                mediaRepository.getMovies(
                    sortBy = SortBy.DATE_PLAYED,
                    sortDescending = true,
                    limit = 10,
                    isPlayed = true,
                )
            recentWatchedCache = now to movies
            return movies
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to get recently watched movies")
            return emptyList()
        }
    }

    private suspend fun getRandomRecentlyWatchedMovie(excludedMovies: Set<UUID>): AfinityMovie? {
        try {
            val recentWatched = recentlyWatchedMovies().filterNot { it.id in excludedMovies }

            if (recentWatched.isEmpty()) return null

            val random = Random.nextFloat()
            return if (random < 0.7f && recentWatched.size >= 5) {
                recentWatched.take(5).random()
            } else if (recentWatched.size > 5) {
                recentWatched.drop(5).take(5).randomOrNull() ?: recentWatched.random()
            } else {
                recentWatched.random()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to get random recently watched movie")
            return null
        }
    }

    companion object {
        const val ADMIN_REFRESH_DEBOUNCE_MS = 400L
        const val LIBRARY_REFRESH_DEBOUNCE_MS = 2_000L
    }
}

private const val WATCH_AGAIN_KEY = "watch_again"
private const val WATCH_AGAIN_POOL = 50
private const val WATCH_AGAIN_MIN_ITEMS = 5
private const val POPULAR_STUDIOS_KEY = "popular_studios"
private const val STUDIOS_POOL = 50
private const val MIN_STUDIO_TITLES = 5
private const val POOL_FAILURE_BACKOFF_MS = 10 * 60 * 1000L
private const val PEOPLE_SCAN_PER_ROW = 8
private const val PEOPLE_SCAN_MIN = 60
private const val PEOPLE_SCAN_MAX = 250

@Serializable
private data class CachedWatchPathCard(
    val packId: String,
    val name: String,
    val total: Int,
    val watched: Int,
    val nextTitle: String? = null,
    val inProgress: Boolean = false,
    val backdropItemId: String? = null,
    val accent: String? = null,
    val emblem: String? = null,
    val nextPart: WatchPathPart? = null,
) {
    fun toCard(backdropItem: AfinityItem?): WatchPathCard =
        WatchPathCard(
            packId = packId,
            name = name,
            total = total,
            watched = watched,
            nextTitle = nextTitle,
            inProgress = inProgress,
            backdropItem = backdropItem,
            accent = accent,
            emblem = emblem,
            nextPart = nextPart,
        )

    companion object {
        fun from(card: WatchPathCard) =
            CachedWatchPathCard(
                packId = card.packId,
                name = card.name,
                total = card.total,
                watched = card.watched,
                nextTitle = card.nextTitle,
                inProgress = card.inProgress,
                backdropItemId = card.backdropItem?.id?.toString(),
                accent = card.accent,
                emblem = card.emblem,
                nextPart = card.nextPart,
            )
    }
}

@Serializable
private data class CachedStudio(
    val id: String,
    val name: String,
    val primaryImageUrl: String?,
    val itemCount: Int,
) {
    fun toStudio(): AfinityStudio? = runCatching {
        AfinityStudio(
            id = UUID.fromString(id),
            name = name,
            primaryImageUrl = primaryImageUrl,
            itemCount = itemCount,
        )
    }
        .getOrNull()

    companion object {
        fun from(studio: AfinityStudio) =
            CachedStudio(
                id = studio.id.toString(),
                name = studio.name,
                primaryImageUrl = studio.primaryImageUrl,
                itemCount = studio.itemCount,
            )
    }
}

private const val POPULAR_STUDIOS_POOL = 20
private const val FRANCHISES_KEY = "franchises"
private val WATCH_PATHS_REFRESH_DELAY = 1.seconds
private val LIBRARY_ADDED_SETTLE = 10.seconds
private const val FRANCHISES_ROW_SIZE = 20
private const val MIN_POPULAR_STUDIOS = 3
private val POPULAR_STUDIOS_TYPES = listOf("MOVIE", "SERIES")
private const val MIN_CRITICS_RATING = 6.5f
private const val CRITICS_CHOICE_KEY = "critics_choice"

private const val HYDRATE_AHEAD = 4
private const val HYDRATION_WORKERS = 2
private const val PREFETCH_CACHED_ROWS = 6
private const val LAYOUT_BUILD_ATTEMPTS = 3
private val LAYOUT_RETRY_DELAY = 5.seconds

private enum class RowCacheRead {
    FRESH,
    STALE,
    SKIP,
}

private enum class RowCacheState {
    NONE,
    FRESH,
    STALE,
}

private class RowCacheReadMode(val read: RowCacheRead) :
    AbstractCoroutineContextElement(RowCacheReadMode) {
    companion object Key : CoroutineContext.Key<RowCacheReadMode>
}

private const val GENRE_POOL = 50

private const val ROW_SIZE = 20
private const val SPOTLIGHT_ROW_SIZE = 10
private const val CRITICS_ROW_SIZE = 10
private const val SIMILAR_POOL = 50
private const val PERSON_POOL = 50

@Serializable
private data class MdbListTopItem(
    val rank: Int? = null,
    @SerialName("imdb_id") val imdbId: String? = null,
    val title: String? = null,
)

@Serializable private data class CinemetaCatalog(val metas: List<CinemetaMeta> = emptyList())

@Serializable private data class CinemetaMeta(val id: String? = null)

private enum class RankedListFormat {
    MDBLIST,
    CINEMETA,
}

private enum class RankedList(
    val url: String,
    val idsCacheKey: String,
    val itemType: BaseItemKind,
    val ttl: Duration,
    val format: RankedListFormat,
) {
    IMDB_TOP_MOVIES(
        "https://mdblist.com/lists/snoak/imdb-top-250-movies/json",
        "imdb_top_movies_ids",
        BaseItemKind.MOVIE,
        7.days,
        RankedListFormat.MDBLIST,
    ),
    IMDB_TOP_SHOWS(
        "https://mdblist.com/lists/snoak/imdb-top-250-shows/json",
        "imdb_top_shows_ids",
        BaseItemKind.SERIES,
        7.days,
        RankedListFormat.MDBLIST,
    ),
    TRENDING_MOVIES(
        "https://cinemeta-catalogs.strem.io/top/catalog/movie/top.json",
        "trending_movies_ids",
        BaseItemKind.MOVIE,
        12.hours,
        RankedListFormat.CINEMETA,
    ),
    TRENDING_SHOWS(
        "https://cinemeta-catalogs.strem.io/top/catalog/series/top.json",
        "trending_shows_ids",
        BaseItemKind.SERIES,
        12.hours,
        RankedListFormat.CINEMETA,
    ),
}

private const val TOP_IMDB_MOVIES_KEY = "top_imdb_movies"
private const val TOP_IMDB_SHOWS_KEY = "top_imdb_shows"
private const val TRENDING_MOVIES_KEY = "trending_movies"
private const val TRENDING_SHOWS_KEY = "trending_shows"
private const val RANKED_ROW_SIZE = 15
private const val HIDDEN_GEMS_KEY = "hidden_gems"
private const val FINISH_COLLECTIONS_KEY = "finish_collections"
private const val HIDDEN_GEMS_MIN_RATING = 7.5
private val DISCOVERY_ITEM_TYPES = listOf("MOVIE", "SERIES")
private const val DISCOVERY_POOL = 40
private const val MIN_DISCOVERY_ITEMS = 5
private const val FINISH_COLLECTIONS_MIN_ITEMS = 3
private const val NEXT_IN_COLLECTION_PARALLELISM = 4
private const val MAX_COLLECTION_LOOKUPS = 5
private const val WATCH_AGAIN_GAP_DAYS = 28L
private const val RECENT_PLAYED_SCAN = 100
private const val RECENT_COLLECTION_LOOKUPS = 30
private const val DECADE_PLAYED_SAMPLE = 100
private const val FALLBACK_DECADES = 5
