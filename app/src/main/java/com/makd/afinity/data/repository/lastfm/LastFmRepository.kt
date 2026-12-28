package com.makd.afinity.data.repository.lastfm

import com.makd.afinity.data.database.entities.LastFmArtistCacheEntity
import com.makd.afinity.data.database.entities.LastFmPopularCacheEntity
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.lastfm.LastFmTopTrack
import com.makd.afinity.data.models.lastfm.LastFmTrackPopularity
import com.makd.afinity.data.models.listenbrainz.ListenBrainzRecording
import com.makd.afinity.data.network.HotTracks
import com.makd.afinity.data.network.LastFmApiService
import com.makd.afinity.data.network.ListenBrainzApiService
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import java.time.Year
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import timber.log.Timber

enum class PopularitySource {
    LAST_FM,
    LISTENBRAINZ,
}

data class ArtistPopularity(
    val index: Map<String, Long>,
    val version: Int,
    val source: PopularitySource,
)

data class PopularityCandidate(val artistId: UUID, val artistName: String?, val releaseYear: Int?)

data class PopularRanking(val trackIds: List<UUID>, val trackCount: Int, val lastFmVersion: Int)

@Singleton
class LastFmRepository
@Inject
constructor(
    private val lastFmApiService: LastFmApiService,
    private val listenBrainzApiService: ListenBrainzApiService,
    private val databaseRepository: DatabaseRepository,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val sessionManager: SessionManager,
) {

    private class Lookup(
        val source: PopularitySource,
        val cacheKey: String,
        val query: String?,
        val credential: String?,
    )

    private class CachedIndex(
        val index: Map<String, Long>,
        val version: Int,
        val fetchedAt: Long,
        val hasTracks: Boolean,
        val confirmed: Boolean,
        val source: PopularitySource,
    ) {
        fun toPopularity() = ArtistPopularity(index, version, source)
    }

    private class Fetched(val entity: LastFmArtistCacheEntity, val persist: Boolean)

    private val inFlight = mutableMapOf<String, Mutex>()
    private val inFlightLock = Mutex()
    private val failedAt = ConcurrentHashMap<String, Long>()
    private val refusedCredentials = ConcurrentHashMap.newKeySet<String>()
    private val checkedCredentials = ConcurrentHashMap.newKeySet<String>()
    private val checkLock = Mutex()
    @Volatile private var lastListenBrainzCallAt = 0L
    private val _keyStatusVersion = MutableStateFlow(0)
    val keyStatusVersion: StateFlow<Int> = _keyStatusVersion.asStateFlow()
    private val memory =
        object : LinkedHashMap<String, CachedIndex>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedIndex>) =
                size > MEMORY_CACHE_SIZE
        }

    suspend fun isEnabled(): Boolean = lastFmKey() != null || listenBrainzToken() != null

    suspend fun isKeyRefused(source: PopularitySource): Boolean {
        val session = sessionManager.currentSession.value ?: return false
        return securePreferencesRepository.isPopularityKeyRefused(
            session.serverId,
            session.userId.toString(),
            source,
        )
    }

    fun onKeyAccepted(credential: String) {
        refusedCredentials.remove(credential)
        checkedCredentials.add(credential)
    }

    suspend fun checkKeys() = checkLock.withLock {
        lastFmKey()?.let { key ->
            checkOnce(PopularitySource.LAST_FM, key) {
                val response =
                    lastFmApiService.getArtistTopTracks(
                        artist = "Cher",
                        apiKey = key,
                        limit = 1,
                    )
                when {
                    response.toptracks != null -> true
                    response.error in REFUSED_KEY_ERRORS -> false
                    else -> null
                }
            }
        }
        listenBrainzToken()?.let { token ->
            checkOnce(PopularitySource.LISTENBRAINZ, token) {
                listenBrainzApiService
                    .validateToken(ListenBrainzApiService.authorization(token))
                    .valid
            }
        }
        Unit
    }

    private suspend fun checkOnce(
        source: PopularitySource,
        credential: String,
        isAccepted: suspend () -> Boolean?,
    ) {
        if (credential in checkedCredentials) {
            setRefused(source, credential, refused = credential in refusedCredentials)
            return
        }
        val accepted =
            try {
                isAccepted()
            } catch (e: HttpException) {
                if (e.code() == 401 || e.code() == 403) false else null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Could not check the saved $source key")
                null
            }
        if (accepted != null) setRefused(source, credential, refused = !accepted)
    }

    private suspend fun setRefused(
        source: PopularitySource,
        credential: String,
        refused: Boolean,
    ) {
        checkedCredentials.add(credential)
        if (refused) refusedCredentials.add(credential) else refusedCredentials.remove(credential)
        val session = sessionManager.currentSession.value ?: return
        val saved =
            when (source) {
                PopularitySource.LAST_FM -> lastFmKey()
                PopularitySource.LISTENBRAINZ -> listenBrainzToken()
            }
        if (saved != credential || isKeyRefused(source) == refused) return
        securePreferencesRepository.setPopularityKeyRefused(
            session.serverId,
            session.userId.toString(),
            source,
            refused,
        )
        _keyStatusVersion.update { it + 1 }
    }

    fun popularity(
        artistName: String?,
        artistId: UUID?,
        musicBrainzId: String?,
        allowNetwork: Boolean,
        freshForMs: Long,
    ): Flow<ArtistPopularity> = flow {
        val lookups = lookups(artistName, artistId, musicBrainzId)
        val shown =
            lookups
                .mapNotNull { stored(it) }
                .filter { it.index.isNotEmpty() }
                .maxByOrNull { it.fetchedAt }
        if (shown != null) emit(shown.toPopularity())

        if (!allowNetwork) return@flow
        if (shown != null && !shown.needsRefresh(freshForMs)) return@flow

        for (lookup in lookups) {
            val refreshed = refresh(lookup, freshForMs) ?: continue
            if (refreshed.index.isEmpty()) continue
            if (refreshed.version != shown?.version || refreshed.source != shown.source) {
                emit(refreshed.toPopularity())
            }
            return@flow
        }
    }

    suspend fun prefetch(
        candidates: List<PopularityCandidate>,
        mayContinue: suspend () -> Boolean,
        musicBrainzIds: suspend (List<UUID>) -> Map<UUID, String>,
    ) {
        val token = listenBrainzToken() ?: return
        if (candidates.isEmpty() || !mayContinue()) return
        checkKeys()
        if (token in refusedCredentials) return
        val lastFmKey = lastFmKey()
        if (lastFmKey != null && lastFmKey !in refusedCredentials) return

        val missing = withoutFreshLists(candidates).take(PREFETCH_POOL)
        if (missing.isEmpty()) return
        val idsByArtist =
            musicBrainzIds(missing.map { it.artistId }).filterValues { it != VARIOUS_ARTISTS_ID }

        var failures = 0
        for ((artistId, _, releaseYear) in
            missing.filter { it.artistId in idsByArtist }.take(PREFETCH_LIMIT)) {
            val musicBrainzId = idsByArtist[artistId] ?: continue
            val sinceLastCall = System.currentTimeMillis() - lastListenBrainzCallAt
            delay(
                (PREFETCH_SPACING_MS - sinceLastCall)
                    .coerceIn(0L, PREFETCH_SPACING_MS)
                    .milliseconds,
            )
            if (!mayContinue()) return
            val lookup =
                Lookup(
                    source = PopularitySource.LISTENBRAINZ,
                    cacheKey = "$LISTENBRAINZ_KEY_PREFIX$artistId",
                    query = musicBrainzId,
                    credential = token,
                )
            val result = refresh(lookup, freshnessFor(listOf(releaseYear)))
            if (token in refusedCredentials) return
            failures = if (result?.confirmed == true) 0 else failures + 1
            if (failures >= PREFETCH_MAX_FAILURES) return
        }
    }

    private suspend fun withoutFreshLists(
        candidates: List<PopularityCandidate>,
    ): List<PopularityCandidate> {
        val artists = candidates.distinctBy { it.artistId }
        val keys = artists.flatMap {
            listOfNotNull(it.lastFmCacheKey(), "$LISTENBRAINZ_KEY_PREFIX${it.artistId}")
        }
        val ages =
            databaseRepository.getLastFmArtistAges(keys.distinct()).associateBy { it.artistKey }
        val now = System.currentTimeMillis()
        return artists.filterNot { artist ->
            val freshForMs = freshnessFor(listOf(artist.releaseYear))
            val lastFm = artist.lastFmCacheKey()?.let { ages[it] }
            val listenBrainz = ages["$LISTENBRAINZ_KEY_PREFIX${artist.artistId}"]
            (lastFm != null && lastFm.hasTracks && now - lastFm.fetchedAt <= freshForMs) ||
                (listenBrainz != null &&
                    now - listenBrainz.fetchedAt <=
                        refreshWindow(listenBrainz.hasTracks, listenBrainz.confirmed, freshForMs))
        }
    }

    private fun PopularityCandidate.lastFmCacheKey(): String? =
        artistName?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

    private suspend fun lookups(
        artistName: String?,
        artistId: UUID?,
        musicBrainzId: String?,
    ): List<Lookup> {
        val lastFmKey = lastFmKey()
        val token = listenBrainzToken()
        if (lastFmKey == null && token == null) return emptyList()
        val name = artistName?.trim()?.takeIf { it.isNotEmpty() }
        return buildList {
            if (name != null) {
                add(Lookup(PopularitySource.LAST_FM, name.lowercase(), name, lastFmKey))
            }
            if (artistId != null && musicBrainzId != VARIOUS_ARTISTS_ID) {
                add(
                    Lookup(
                        source = PopularitySource.LISTENBRAINZ,
                        cacheKey = "$LISTENBRAINZ_KEY_PREFIX$artistId",
                        query = musicBrainzId,
                        credential = token,
                    ),
                )
            }
        }
    }

    suspend fun cachedRanking(artistId: UUID): PopularRanking? {
        val session = sessionManager.currentSession.value ?: return null
        if (!isEnabled()) return null
        val entity =
            runCatching {
                databaseRepository.getLastFmPopular(
                    session.serverId,
                    session.userId.toString(),
                    artistId.toString(),
                )
            }
                .getOrNull() ?: return null
        val ids = entity.trackIds.mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }
        if (ids.isEmpty()) return null
        return PopularRanking(ids, entity.trackCount, entity.lastFmVersion)
    }

    suspend fun saveRanking(artistId: UUID, ranking: PopularRanking) {
        val session = sessionManager.currentSession.value ?: return
        try {
            databaseRepository.insertLastFmPopular(
                LastFmPopularCacheEntity(
                    serverId = session.serverId,
                    userId = session.userId.toString(),
                    artistId = artistId.toString(),
                    trackIds = ranking.trackIds.map { it.toString() },
                    trackCount = ranking.trackCount,
                    lastFmVersion = ranking.lastFmVersion,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to cache popular ranking for artist $artistId")
        }
    }

    private suspend fun refresh(lookup: Lookup, freshForMs: Long): CachedIndex? {
        val query = lookup.query ?: return null
        val credential = lookup.credential ?: return null
        val key = lookup.cacheKey
        if (credential in refusedCredentials) return null
        if (failedAt[key]?.let { System.currentTimeMillis() - it < RETRY_TTL_MS } == true) {
            return null
        }
        val gate = inFlightLock.withLock { inFlight.getOrPut(key) { Mutex() } }
        try {
            gate.withLock {
                val current = stored(lookup)
                if (current != null && !current.needsRefresh(freshForMs)) return current
                if (credential in refusedCredentials) return null

                val fetched =
                    when (lookup.source) {
                        PopularitySource.LAST_FM -> fetchLastFm(key, query, credential)
                        PopularitySource.LISTENBRAINZ -> fetchListenBrainz(key, query, credential)
                    }
                val entity = fetched.entity
                val succeeded = entity.tracks.isNotEmpty() || entity.confirmed
                if (!succeeded) {
                    if (fetched.persist) failedAt[key] = System.currentTimeMillis()
                    if (current != null || !fetched.persist) return null
                    try {
                        databaseRepository.insertLastFmArtist(entity)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to cache popularity for $query")
                    }
                    return rememberIndex(lookup, entity)
                }

                failedAt.remove(key)
                setRefused(lookup.source, credential, refused = false)
                try {
                    databaseRepository.insertLastFmArtist(entity)
                    databaseRepository.deleteLastFmArtistsOlderThan(
                        System.currentTimeMillis() - PRUNE_AFTER_MS,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to cache popularity for $query")
                }
                return rememberIndex(lookup, entity)
            }
        } finally {
            inFlightLock.withLock { if (!gate.isLocked) inFlight.remove(key) }
        }
    }

    private suspend fun lastFmKey(): String? {
        val session = sessionManager.currentSession.value ?: return null
        return securePreferencesRepository
            .getLastFmApiKey(session.serverId, session.userId.toString())
            ?.takeIf { it.isNotBlank() }
    }

    private suspend fun listenBrainzToken(): String? {
        val session = sessionManager.currentSession.value ?: return null
        return securePreferencesRepository
            .getListenBrainzToken(session.serverId, session.userId.toString())
            ?.takeIf { it.isNotBlank() }
    }

    private suspend fun stored(lookup: Lookup): CachedIndex? =
        synchronized(memory) { memory[lookup.cacheKey] } ?: fromDatabase(lookup)

    private suspend fun fromDatabase(lookup: Lookup): CachedIndex? {
        val entity =
            runCatching { databaseRepository.getLastFmArtist(lookup.cacheKey) }.getOrNull()
                ?: return null
        return rememberIndex(lookup, entity)
    }

    private suspend fun rememberIndex(
        lookup: Lookup,
        entity: LastFmArtistCacheEntity,
    ): CachedIndex {
        val index =
            if (entity.tracks.isEmpty()) emptyMap()
            else withContext(Dispatchers.Default) { HotTracks.index(entity.tracks) }
        val cached =
            CachedIndex(
                index = index,
                version = entity.tracks.hashCode(),
                fetchedAt = entity.fetchedAt,
                hasTracks = entity.tracks.isNotEmpty(),
                confirmed = entity.confirmed,
                source = lookup.source,
            )
        synchronized(memory) { memory[lookup.cacheKey] = cached }
        return cached
    }

    private fun CachedIndex.needsRefresh(freshForMs: Long): Boolean =
        System.currentTimeMillis() - fetchedAt > refreshWindow(hasTracks, confirmed, freshForMs)

    private fun refreshWindow(hasTracks: Boolean, confirmed: Boolean, freshForMs: Long): Long =
        when {
            hasTracks -> freshForMs
            confirmed -> NEGATIVE_TTL_MS
            else -> RETRY_TTL_MS
        }

    private suspend fun fetchLastFm(
        artistKey: String,
        artistName: String,
        apiKey: String,
    ): Fetched =
        withContext(Dispatchers.IO) {
            try {
                val response =
                    lastFmApiService.getArtistTopTracks(
                        artist = artistName,
                        apiKey = apiKey,
                        limit = TOP_TRACKS_LIMIT,
                    )
                val topTracks = response.toptracks
                when {
                    topTracks != null ->
                        Fetched(
                            LastFmArtistCacheEntity(
                                artistKey = artistKey,
                                tracks = topTracks.track.toPopularity(),
                                confirmed = true,
                            ),
                            persist = true,
                        )
                    response.error == ERROR_INVALID_PARAMETERS ->
                        Fetched(
                            LastFmArtistCacheEntity(artistKey = artistKey, confirmed = true),
                            persist = true,
                        )
                    response.error in REFUSED_KEY_ERRORS ->
                        refused(artistKey, apiKey, PopularitySource.LAST_FM)
                    else -> {
                        Timber.w("Last.fm top tracks error ${response.error}: ${response.message}")
                        Fetched(LastFmArtistCacheEntity(artistKey = artistKey), persist = true)
                    }
                }
            } catch (e: HttpException) {
                if (e.code() == 401 || e.code() == 403) {
                    refused(artistKey, apiKey, PopularitySource.LAST_FM)
                } else {
                    Timber.w(e, "Last.fm top tracks HTTP ${e.code()} for $artistName")
                    Fetched(LastFmArtistCacheEntity(artistKey = artistKey), persist = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Last.fm top tracks lookup failed for $artistName")
                Fetched(LastFmArtistCacheEntity(artistKey = artistKey), persist = true)
            }
        }

    private suspend fun fetchListenBrainz(
        artistKey: String,
        musicBrainzId: String,
        token: String,
    ): Fetched =
        withContext(Dispatchers.IO) {
            lastListenBrainzCallAt = System.currentTimeMillis()
            try {
                val recordings =
                    listenBrainzApiService.getTopRecordings(
                        artistMbid = musicBrainzId,
                        authorization = ListenBrainzApiService.authorization(token),
                    )
                Fetched(
                    LastFmArtistCacheEntity(
                        artistKey = artistKey,
                        tracks = recordings.toListenerCounts(),
                        confirmed = true,
                    ),
                    persist = true,
                )
            } catch (e: HttpException) {
                when (e.code()) {
                    401 -> refused(artistKey, token, PopularitySource.LISTENBRAINZ)
                    400,
                    404 ->
                        Fetched(
                            LastFmArtistCacheEntity(artistKey = artistKey, confirmed = true),
                            persist = true,
                        )
                    else -> {
                        Timber.w(e, "ListenBrainz HTTP ${e.code()} for $musicBrainzId")
                        Fetched(
                            LastFmArtistCacheEntity(artistKey = artistKey),
                            persist = e.code() != 429,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "ListenBrainz lookup failed for $musicBrainzId")
                Fetched(LastFmArtistCacheEntity(artistKey = artistKey), persist = true)
            }
        }

    private suspend fun refused(
        artistKey: String,
        credential: String,
        source: PopularitySource,
    ): Fetched {
        setRefused(source, credential, refused = true)
        Timber.w("$source refused the saved key, not asking again until restart")
        return Fetched(LastFmArtistCacheEntity(artistKey = artistKey), persist = false)
    }

    private fun List<LastFmTopTrack>.toPopularity() = mapNotNull { track ->
        val trackName = track.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        LastFmTrackPopularity(
            name = trackName,
            listeners = track.listeners?.toLongOrNull() ?: 0L,
        )
    }

    private fun List<ListenBrainzRecording>.toListenerCounts() = mapNotNull { recording ->
        val trackName = recording.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        LastFmTrackPopularity(name = trackName, listeners = recording.listeners ?: 0L)
    }
        .sortedByDescending { it.listeners }
        .take(TOP_TRACKS_LIMIT)

    companion object {
        private const val TOP_TRACKS_LIMIT = 1000
        private const val MEMORY_CACHE_SIZE = 24
        private const val PREFETCH_POOL = 60
        private const val PREFETCH_LIMIT = 20
        private const val PREFETCH_SPACING_MS = 1000L
        private const val PREFETCH_MAX_FAILURES = 2
        private const val LISTENBRAINZ_KEY_PREFIX = "listenbrainz:"
        private const val VARIOUS_ARTISTS_ID = "89ad4ac3-39f7-470e-963a-56509c546377"
        private const val ERROR_INVALID_PARAMETERS = 6
        private const val ERROR_INVALID_API_KEY = 10
        private const val ERROR_SUSPENDED_API_KEY = 26
        const val ERROR_PRO_REQUIRED = 33
        private val REFUSED_KEY_ERRORS =
            setOf(ERROR_INVALID_API_KEY, ERROR_SUSPENDED_API_KEY, ERROR_PRO_REQUIRED)
        private const val DAY_MS = 24L * 60L * 60L * 1000L
        const val RECENT_RELEASE_FRESH_MS = DAY_MS
        const val DEFAULT_FRESH_MS = 7L * DAY_MS
        const val NEGATIVE_TTL_MS = 7L * DAY_MS
        const val RETRY_TTL_MS = 60L * 60L * 1000L
        const val PRUNE_AFTER_MS = 90L * DAY_MS
        private val PRO_REQUIRED_BODY = Regex("\"error\"\\s*:\\s*$ERROR_PRO_REQUIRED\\b")

        fun isProRequired(error: HttpException): Boolean {
            val body = error.response()?.errorBody()?.string() ?: return false
            return PRO_REQUIRED_BODY.containsMatchIn(body)
        }

        fun freshnessFor(releaseYears: List<Int?>): Long {
            val recent = Year.now().value - 1
            return if (releaseYears.any { it != null && it >= recent }) RECENT_RELEASE_FRESH_MS
            else DEFAULT_FRESH_MS
        }
    }
}
