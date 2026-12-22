package com.makd.afinity.data.repository.watchpath

import android.content.Context
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.extensions.toAfinityItem
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinityPersonImage
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.watchpath.WatchPathNode
import com.makd.afinity.data.models.watchpath.WatchPathNodeType
import com.makd.afinity.data.models.watchpath.WatchPathPack
import com.makd.afinity.data.models.watchpath.WatchPathStatus
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.media.LibraryIndexRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.music.MusicRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.MediaType
import timber.log.Timber

class WatchPathNothingOwnedException : Exception("Nothing on this route is in the library")

@Singleton
class WatchPathRepository
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val mediaRepository: MediaRepository,
    private val musicRepository: MusicRepository,
    private val libraryIndexRepository: LibraryIndexRepository,
    private val sessionManager: SessionManager,
    private val preferencesRepository: PreferencesRepository,
    private val marksRepository: WatchPathMarksRepository,
    private val artworkRepository: WatchPathArtworkRepository,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val castCache = ConcurrentHashMap<UUID, List<AfinityPerson>>()
    private val snapshots = ConcurrentHashMap<String, WatchPathSnapshot>()

    private val packs: List<WatchPathPack> by lazy { loadPacks() }

    fun packs(): List<WatchPathPack> = packs

    fun pack(id: String): WatchPathPack? = packs.firstOrNull { it.id == id }

    fun cachedSnapshot(pack: WatchPathPack): WatchPathSnapshot? =
        snapshotKey(pack)?.let { snapshots[it] }

    fun clear() {
        snapshots.clear()
        castCache.clear()
        marksRepository.clear()
        artworkRepository.clear()
    }

    private val _hiddenChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val hiddenChanges: SharedFlow<Unit> = _hiddenChanges.asSharedFlow()

    suspend fun hiddenPacks(): Set<String> {
        val session = sessionManager.currentSession.value ?: return emptySet()
        if (session.serverId.isBlank()) return emptySet()
        return preferencesRepository.getHiddenWatchPaths(
            session.serverId,
            session.userId.toString(),
        )
    }

    suspend fun setHidden(packIds: Set<String>, hidden: Boolean) {
        val session = sessionManager.currentSession.value ?: return
        if (session.serverId.isBlank()) return
        val current = hiddenPacks()
        val next = if (hidden) current + packIds else current - packIds
        if (next == current) return
        preferencesRepository.setHiddenWatchPaths(
            session.serverId,
            session.userId.toString(),
            next,
        )
        _hiddenChanges.emit(Unit)
    }

    suspend fun franchises(): List<WatchPathFranchise> {
        val hidden = hiddenPacks()
        val marks = marksRepository.marks()
        val index =
            if (packs.all { cachedSnapshot(it) != null }) {
                null
            } else {
                val movies = libraryIndexRepository.index(BaseItemKind.MOVIE).getOrNull()
                val series = libraryIndexRepository.index(BaseItemKind.SERIES).getOrNull()
                if (movies == null || series == null) null else movies + series
            }
        return packs
            .mapNotNull { pack ->
                val snapshot = cachedSnapshot(pack)
                val owned =
                    if (snapshot != null) {
                        buildWatchPathStops(
                                pack.nodes,
                                snapshot.matches,
                                snapshot.items,
                                snapshot.seasons,
                                marks,
                                snapshot.seasonFacts,
                                snapshot.episodes,
                            )
                            .count { it.inLibrary }
                    } else {
                        val entries = index ?: return@mapNotNull null
                        WatchPathRules.match(pack.nodes, entries).size
                    }
                WatchPathFranchise(
                    pack = pack,
                    owned = owned,
                    total = pack.nodes.size,
                    hidden = pack.id in hidden,
                )
            }
            .sortedWith(
                compareBy<WatchPathFranchise> { WatchPathRules.shelfRank(it.pack.category) }
                    .thenByDescending { it.pack.popularity }
                    .thenBy { it.pack.name },
            )
    }

    suspend fun marks(refresh: Boolean = false): Set<String> = marksRepository.marks(refresh)

    val markChanges: SharedFlow<Unit>
        get() = marksRepository.changes

    suspend fun setMarked(node: WatchPathNode, marked: Boolean): Result<Set<String>> =
        marksRepository.setMarked(node, marked)

    suspend fun artworkFor(nodes: List<WatchPathNode>): Map<String, WatchPathArt> =
        artworkRepository.artworkFor(nodes)

    suspend fun portraitsFor(actors: Collection<String>): Map<String, AfinityPersonImage> =
        artworkRepository.portraitsFor(actors)

    suspend fun routeFor(pack: WatchPathPack): String {
        val session = sessionManager.currentSession.value
        val saved =
            session
                ?.takeIf { it.serverId.isNotBlank() }
                ?.let {
                    preferencesRepository.getWatchPathRoute(
                        it.serverId,
                        it.userId.toString(),
                        pack.id,
                    )
                }
        return saved?.takeIf { it in pack.routes } ?: pack.routes.keys.first()
    }

    suspend fun saveRoute(pack: WatchPathPack, routeId: String) {
        val session = sessionManager.currentSession.value ?: return
        if (session.serverId.isBlank()) return
        preferencesRepository.setWatchPathRoute(
            session.serverId,
            session.userId.toString(),
            pack.id,
            routeId,
        )
        _routeChanges.emit(pack.id)
    }

    private val _routeChanges = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val routeChanges: SharedFlow<String> = _routeChanges.asSharedFlow()

    suspend fun snapshot(pack: WatchPathPack): Result<WatchPathSnapshot> =
        loadSnapshot(pack).onSuccess { snapshot ->
            snapshotKey(pack)?.let { snapshots[it] = snapshot }
        }

    suspend fun castFor(itemIds: List<UUID>): Map<UUID, List<AfinityPerson>> {
        val missing = itemIds.distinct().filterNot { castCache.containsKey(it) }
        if (missing.isNotEmpty()) {
            val baseUrl = mediaRepository.getBaseUrl()
            mediaRepository
                .getItemsByIdsResult(missing, listOf(ItemFields.PEOPLE))
                .onSuccess { dtos ->
                    dtos.forEach { dto ->
                        dto.toAfinityItem(baseUrl)?.let { castCache[it.id] = it.people }
                    }
                }
                .onFailure { e ->
                    if (e is CancellationException) throw e
                    Timber.w(e, "Failed to load watch path cast")
                }
        }
        return itemIds.associateWith { castCache[it].orEmpty() }
    }

    private fun snapshotKey(pack: WatchPathPack): String? {
        val session = sessionManager.currentSession.value ?: return null
        if (session.serverId.isBlank()) return null
        return "${session.serverId}_${session.userId}_${pack.id}"
    }

    private suspend fun loadSnapshot(pack: WatchPathPack): Result<WatchPathSnapshot> {
        val movies =
            libraryIndexRepository.index(BaseItemKind.MOVIE).getOrElse {
                return Result.failure(it)
            }
        val series =
            libraryIndexRepository.index(BaseItemKind.SERIES).getOrElse {
                return Result.failure(it)
            }
        val matches = WatchPathRules.match(pack.nodes, movies + series)
        val ids = matches.values.distinct()
        if (ids.isEmpty()) {
            return Result.success(WatchPathSnapshot(pack, matches, emptyList(), emptyList()))
        }
        val baseUrl = mediaRepository.getBaseUrl()
        val dtos =
            mediaRepository
                .getItemsByIdsResult(
                    ids,
                    FieldSets.MEDIA_ITEM_CARDS + ItemFields.OVERVIEW,
                    enableUserData = true,
                )
                .getOrElse {
                    return Result.failure(it)
                }
        val items = dtos.mapNotNull { it.toAfinityItem(baseUrl) }
        val lastPlayed =
            dtos.mapNotNull { dto -> dto.userData?.lastPlayedDate?.let { dto.id to it } }.toMap()
        val seriesIds =
            pack.nodes
                .filter { it.type == WatchPathNodeType.TV }
                .mapNotNull { matches[it.key] }
                .distinct()
        val (seasons, seasonFacts) = loadSeasons(seriesIds)
        val episodesBySeries = loadSplitSeasonEpisodes(pack, matches)
        val seriesByEpisode = buildMap {
            episodesBySeries.forEach { (id, episodes) -> episodes.forEach { put(it.id, id) } }
        }
        return Result.success(
            WatchPathSnapshot(
                pack,
                matches,
                items,
                seasons,
                lastPlayed,
                seasonFacts.copy(seriesByEpisode = seriesByEpisode),
                episodesBySeries.values.flatten(),
            ),
        )
    }

    private suspend fun loadSplitSeasonEpisodes(
        pack: WatchPathPack,
        matches: Map<String, UUID>,
    ): Map<UUID, List<AfinityEpisode>> {
        val splitSeasons =
            pack.nodes
                .filter { it.episodeRange != null }
                .mapNotNull { node ->
                    val id = matches[node.key] ?: return@mapNotNull null
                    node.seasons?.singleOrNull()?.let { id to it }
                }
                .groupBy({ it.first }, { it.second })
                .mapValues { it.value.toSet() }
        if (splitSeasons.isEmpty()) return emptyMap()
        return loadSeriesEpisodes(splitSeasons.keys).mapValues { (id, episodes) ->
            episodes.filter {
                !it.missing && it.parentIndexNumber in splitSeasons[id].orEmpty()
            }
        }
    }

    private suspend fun loadSeriesEpisodes(
        seriesIds: Collection<UUID>,
    ): Map<UUID, List<AfinityEpisode>> = coroutineScope {
        val permits = Semaphore(SEASON_CONCURRENCY)
        seriesIds
            .map { id ->
                async {
                    id to
                        permits.withPermit {
                            mediaRepository.getSeriesEpisodes(id, fields = emptyList())
                        }
                }
            }
            .awaitAll()
            .toMap()
    }

    suspend fun packIdsWithChangedSeries(): Set<String> {
        val cached = packs.mapNotNull { pack -> cachedSnapshot(pack)?.let { pack to it } }
        val seriesIds =
            cached
                .flatMap { (pack, snapshot) ->
                    pack.nodes
                        .filter { it.type == WatchPathNodeType.TV }
                        .mapNotNull { snapshot.matches[it.key] }
                }
                .distinct()
        if (seriesIds.isEmpty()) return emptySet()
        val fresh =
            seriesIds
                .chunked(PLAYLIST_CHUNK)
                .flatMap { mediaRepository.getItemsByIds(it, FieldSets.REFRESH_USER_DATA) }
                .associateBy { it.id }
        return cached
            .filter { (_, snapshot) ->
                snapshot.items.any { item ->
                    val now = fresh[item.id] ?: return@any false
                    now.played != item.played || now.unplayedItemCount != item.unplayedItemCount
                }
            }
            .map { (pack, _) -> pack.id }
            .toSet()
    }

    fun packIdsAffectedBy(itemIds: Set<UUID>): Set<String> =
        packs
            .filter { pack ->
                cachedSnapshot(pack)?.matches?.values?.any { it in itemIds } == true
            }
            .map { it.id }
            .toSet()

    suspend fun cards(refresh: (WatchPathPack) -> Boolean = { true }): List<WatchPathCard> {
        val hidden = hiddenPacks()
        val marks = marksRepository.marks()
        val permits = Semaphore(PACK_CONCURRENCY)
        val loaded = coroutineScope {
            packs
                .filterNot { it.id in hidden }
                .map { pack ->
                    async {
                        permits.withPermit {
                            val cached = cachedSnapshot(pack)
                            if (cached != null && !refresh(pack)) {
                                return@withPermit LoadedPack(pack, cached, fetched = false)
                            }
                            snapshot(pack)
                                .map { LoadedPack(pack, it, fetched = true) }
                                .getOrElse { e ->
                                    if (e is CancellationException) throw e
                                    Timber.w(e, "Failed to load watch path ${pack.id} for Home")
                                    cached?.let { LoadedPack(pack, it, fetched = true) }
                                }
                        }
                    }
                }
                .awaitAll()
                .filterNotNull()
        }
        val fetched = loaded.any { it.fetched }
        val built = loaded.mapNotNull { (pack, snapshot) ->
            if (snapshot.matches.isEmpty() || pack.routes.isEmpty()) {
                return@mapNotNull null
            }
            val stops =
                buildWatchPathStops(
                    WatchPathRules.routeNodes(pack, routeFor(pack)),
                    snapshot.matches,
                    snapshot.items,
                    snapshot.seasons,
                    marks,
                    snapshot.seasonFacts,
                    snapshot.episodes,
                )
            if (stops.none { it.isOwned() }) return@mapNotNull null
            Triple(pack, snapshot, stops)
        }
        val ownsSeries = built.any { (pack, snapshot) ->
            pack.nodes.any { it.type == WatchPathNodeType.TV && it.key in snapshot.matches }
        }
        val seriesPlayed =
            if (ownsSeries) {
                val started =
                    built
                        .flatMap { (_, snapshot) -> snapshot.items.filterIsInstance<AfinityShow>() }
                        .filter { it.isStarted() }
                        .map { it.id }
                        .distinct()
                seriesLastPlayed(refresh = fetched, started = started)
            } else {
                emptyMap()
            }
        return built
            .map { (pack, snapshot, stops) ->
                val lastWatched =
                    pack.nodes
                        .mapNotNull { node ->
                            val id = snapshot.matches[node.key] ?: return@mapNotNull null
                            if (node.type == WatchPathNodeType.TV) seriesPlayed[id]
                            else snapshot.lastPlayed[id]
                        }
                        .maxOrNull()
                Triple(pack, stops, lastWatched)
            }
            .sortedWith(
                compareByDescending<Triple<WatchPathPack, List<WatchPathStop>, LocalDateTime?>> {
                        it.third
                    }
                    .thenByDescending { it.first.popularity }
                    .thenBy { it.first.name },
            )
            .map { (pack, stops) ->
                val next = WatchPathRules.nextUp(stops.map { it.status })?.let { stops[it] }
                WatchPathCard(
                    packId = pack.id,
                    name = pack.name,
                    total = stops.size,
                    watched = stops.count { it.status == WatchPathStatus.WATCHED },
                    nextTitle = next?.node?.title,
                    inProgress = next?.status == WatchPathStatus.IN_PROGRESS,
                    backdropItem =
                        (next ?: stops.lastOrNull { it.status == WatchPathStatus.WATCHED })?.item
                            ?: stops.firstNotNullOfOrNull { it.item },
                    accent = pack.theme?.accent,
                    emblem = pack.theme?.emblem,
                    nextPart = next?.part,
                )
            }
    }

    val playedOrderChanges: Flow<Unit>
        get() = mediaRepository.continueWatchingOrder.distinctUntilChanged().drop(1).map {}

    private suspend fun seriesLastPlayed(
        refresh: Boolean,
        started: List<UUID>,
    ): Map<UUID, LocalDateTime> {
        val result = mediaRepository.getSeriesPlayedAt(refresh).toMutableMap()
        val resumedAt = mediaRepository.continueWatchingOrder.first().resumedAt
        mediaRepository.continueWatching.first().filterIsInstance<AfinityEpisode>().forEach {
            episode ->
            val at = resumedAt[episode.id] ?: return@forEach
            result.merge(episode.seriesId, at) { a, b -> maxOf(a, b) }
        }
        val session = sessionManager.currentSession.value?.let { "${it.serverId}_${it.userId}" }
        if (session != null) {
            if (refresh || lastPlayedFillsSession != session) {
                lastPlayedFillsSession = session
                lastPlayedFills.clear()
                val missing = started.filterNot { it in result }.take(MISSING_LAST_PLAYED_LIMIT)
                coroutineScope {
                    missing
                        .map { id ->
                            async { mediaRepository.getShowLastPlayed(id)?.let { id to it } }
                        }
                        .awaitAll()
                }
                    .filterNotNull()
                    .forEach { (id, at) -> lastPlayedFills[id] = at }
            }
            lastPlayedFills.forEach { (id, at) -> result.merge(id, at) { a, b -> maxOf(a, b) } }
        }
        return result
    }

    private fun AfinityShow.isStarted(): Boolean {
        if (played) return true
        val unplayed = unplayedItemCount ?: return false
        val total = episodeCount ?: return false
        return unplayed < total
    }

    private val lastPlayedFills = ConcurrentHashMap<UUID, LocalDateTime>()

    @Volatile private var lastPlayedFillsSession: String? = null

    private suspend fun loadSeasons(
        seriesIds: List<UUID>,
    ): Pair<List<AfinitySeason>, WatchPathSeasonFacts> = coroutineScope {
        val permits = Semaphore(SEASON_CONCURRENCY)
        val bySeries =
            seriesIds
                .map { id ->
                    async {
                        id to
                            permits.withPermit {
                                mediaRepository.getSeasons(id, FieldSets.MINIMAL)
                            }
                    }
                }
                .awaitAll()
        val seriesBySeason = buildMap {
            bySeries.forEach { (id, seasons) -> seasons.forEach { put(it.id, id) } }
        }
        val seasons = bySeries.flatMap { it.second }
        val placeholdersWithEpisodes =
            seasons
                .filter { it.missing }
                .map { season ->
                    async {
                        val seriesId = seriesBySeason[season.id] ?: season.seriesId
                        val hasRealEpisodes = permits.withPermit {
                            mediaRepository
                                .getEpisodes(season.id, seriesId, fields = emptyList())
                                .any { !it.missing }
                        }
                        season.id.takeIf { hasRealEpisodes }
                    }
                }
                .awaitAll()
                .filterNotNull()
                .toSet()
        seasons to WatchPathSeasonFacts(seriesBySeason, placeholdersWithEpisodes)
    }

    suspend fun playTarget(
        stop: WatchPathStop,
        seasons: List<AfinitySeason>,
        seasonFacts: WatchPathSeasonFacts,
        episodes: List<AfinityEpisode>,
    ): AfinityItem? {
        val item = stop.item ?: return null
        if (stop.node.type == WatchPathNodeType.MOVIE) {
            return mediaRepository
                .getItemsByIds(listOf(item.id), FieldSets.PLAYABLE_EPISODE)
                .firstOrNull()
        }
        if (stop.node.episodeRange != null) {
            val covered =
                episodes
                    .filter {
                        seasonFacts.seriesOf(it) == item.id &&
                            WatchPathRules.coversEpisode(
                                stop.node,
                                it.parentIndexNumber,
                                it.indexNumber,
                            )
                    }
                    .sortedBy { it.indexNumber }
            val episode = covered.firstOrNull { !it.played } ?: covered.firstOrNull()
            if (episode != null) {
                return mediaRepository
                    .getItemsByIds(listOf(episode.id), FieldSets.PLAYABLE_EPISODE)
                    .firstOrNull()
            }
        }
        val candidates =
            seasons
                .filter { seasonFacts.seriesOf(it) == item.id && !seasonFacts.isMissing(it) }
                .filter { season ->
                    stop.node.seasons?.contains(season.indexNumber) ?: (season.indexNumber != 0)
                }
                .sortedBy { it.indexNumber }
        val season =
            candidates.firstOrNull { !it.played && (it.unplayedItemCount ?: 1) > 0 }
                ?: candidates.firstOrNull()
                ?: return mediaRepository.getEpisodeToPlay(item.id)
        return mediaRepository.getEpisodeToPlayForSeason(season.id, item.id)
    }

    suspend fun savePlaylist(
        pack: WatchPathPack,
        routeId: String,
        matches: Map<String, UUID>,
    ): Result<Int> =
        withContext(Dispatchers.IO) {
            try {
                val route = pack.routes[routeId] ?: return@withContext Result.success(0)
                val ids = playlistIds(WatchPathRules.routeNodes(pack, routeId), matches)
                if (ids.isEmpty()) {
                    return@withContext Result.failure(WatchPathNothingOwnedException())
                }
                val name = "${pack.name} · ${route.name}"
                val existing = musicRepository.getPlaylists(null).firstOrNull { it.name == name }
                val playlistId =
                    if (existing != null) {
                        val entryIds =
                            musicRepository.getPlaylistContents(existing.id).entries.mapNotNull {
                                it.playlistItemId
                            }
                        entryIds.chunked(PLAYLIST_CHUNK).forEach {
                            musicRepository.removeTracksFromPlaylist(existing.id, it)
                        }
                        existing.id
                    } else {
                        musicRepository
                            .createPlaylist(
                                name = name,
                                trackIds = emptyList(),
                                isPublic = false,
                                mediaType = MediaType.VIDEO,
                            )
                            ?.id
                            ?: return@withContext Result.failure(
                                IllegalStateException("Playlist was not created"),
                            )
                    }
                ids.chunked(PLAYLIST_CHUNK).forEach {
                    musicRepository.addTracksToPlaylist(playlistId, it)
                }
                Result.success(ids.size)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to save watch path playlist for ${pack.id}/$routeId")
                Result.failure(e)
            }
        }

    private suspend fun playlistIds(
        nodes: List<WatchPathNode>,
        matches: Map<String, UUID>,
    ): List<UUID> {
        val seriesIds =
            nodes
                .filter { it.type == WatchPathNodeType.TV }
                .mapNotNull { matches[it.key] }
                .distinct()
        val episodesBySeries = loadSeriesEpisodes(seriesIds)
        val ids = LinkedHashSet<UUID>()
        for (node in nodes) {
            val id = matches[node.key] ?: continue
            if (node.type == WatchPathNodeType.MOVIE) {
                ids += id
                continue
            }
            val episodes = episodesBySeries[id].orEmpty()
            episodes
                .filter { episode ->
                    !episode.missing &&
                        WatchPathRules.coversEpisode(
                            node,
                            episode.parentIndexNumber,
                            episode.indexNumber,
                        )
                }
                .sortedWith(compareBy({ it.parentIndexNumber }, { it.indexNumber }))
                .forEach { ids += it.id }
        }
        return ids.toList()
    }

    private fun loadPacks(): List<WatchPathPack> = runCatching {
        context.assets.list(PACK_DIR).orEmpty()
    }
        .getOrDefault(emptyArray())
        .filter { it.endsWith(".json") }
        .sorted()
        .mapNotNull { file ->
            runCatching {
                context.assets.open("$PACK_DIR/$file").bufferedReader().use { reader ->
                    json.decodeFromString<WatchPathPack>(reader.readText())
                }
            }
                .onFailure { Timber.e(it, "Failed to read watch path pack $file") }
                .getOrNull()
        }
        .map(WatchPathRules::withoutDuplicateRoutes)

    private companion object {
        const val PACK_DIR = "watch_paths"
        const val SEASON_CONCURRENCY = 4
        const val PACK_CONCURRENCY = 4
        const val MISSING_LAST_PLAYED_LIMIT = 10
        const val PLAYLIST_CHUNK = 50
    }
}

private data class LoadedPack(
    val pack: WatchPathPack,
    val snapshot: WatchPathSnapshot,
    val fetched: Boolean,
)

data class WatchPathFranchise(
    val pack: WatchPathPack,
    val owned: Int,
    val total: Int,
    val hidden: Boolean,
)

fun WatchPathStop.isOwned(): Boolean = inLibrary
