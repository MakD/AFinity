package com.makd.afinity.data.repository.watchpath

import android.content.Context
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.extensions.toAfinityItem
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinitySeason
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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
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
    }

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
        val missing = itemIds.distinct().filterNot { it in castCache }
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
        val items =
            mediaRepository
                .getItemsByIdsResult(ids, FieldSets.MEDIA_ITEM_CARDS, enableUserData = true)
                .getOrElse {
                    return Result.failure(it)
                }
                .mapNotNull { it.toAfinityItem(baseUrl) }
        val seriesIds =
            pack.nodes
                .filter { it.type == WatchPathNodeType.TV }
                .mapNotNull { matches[it.key] }
                .distinct()
        return Result.success(WatchPathSnapshot(pack, matches, items, seasons(seriesIds)))
    }

    fun packIdsAffectedBy(itemIds: Set<UUID>): Set<String> =
        packs
            .filter { pack ->
                cachedSnapshot(pack)?.matches?.values?.any { it in itemIds } == true
            }
            .map { it.id }
            .toSet()

    suspend fun cards(refresh: (WatchPathPack) -> Boolean = { true }): List<WatchPathCard> =
        packs
            .mapNotNull { pack ->
                val cached = cachedSnapshot(pack)
                val snapshot =
                    cached?.takeUnless { refresh(pack) }
                        ?: snapshot(pack).getOrElse { e ->
                            if (e is CancellationException) throw e
                            Timber.w(e, "Failed to load watch path ${pack.id} for Home")
                            cached ?: return@mapNotNull null
                        }
                if (snapshot.matches.isEmpty() || pack.routes.isEmpty()) return@mapNotNull null
                val routeId = routeFor(pack)
                val stops =
                    buildWatchPathStops(
                        WatchPathRules.routeNodes(pack, routeId),
                        snapshot.matches,
                        snapshot.items,
                        snapshot.seasons,
                    )
                if (stops.none { it.isOwned() }) return@mapNotNull null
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
                )
            }
            .sortedWith(
                compareByDescending<WatchPathCard> { it.inProgress }
                    .thenByDescending { it.watched.toFloat() / it.total.coerceAtLeast(1) },
            )

    suspend fun seasons(seriesIds: List<UUID>): List<AfinitySeason> = coroutineScope {
        val permits = Semaphore(SEASON_CONCURRENCY)
        seriesIds
            .map { id ->
                async { permits.withPermit { mediaRepository.getSeasons(id, FieldSets.MINIMAL) } }
            }
            .awaitAll()
            .flatten()
    }

    suspend fun playTarget(stop: WatchPathStop, seasons: List<AfinitySeason>): AfinityItem? {
        val item = stop.item ?: return null
        if (stop.node.type == WatchPathNodeType.MOVIE) {
            return mediaRepository
                .getItemsByIds(listOf(item.id), FieldSets.PLAYABLE_EPISODE)
                .firstOrNull()
        }
        val candidates =
            seasons
                .filter { it.seriesId == item.id && !it.missing }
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
        val episodesBySeries: Map<UUID, List<AfinityEpisode>> = coroutineScope {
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
                        (node.seasons?.contains(episode.parentIndexNumber)
                            ?: (episode.parentIndexNumber != 0))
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

    private companion object {
        const val PACK_DIR = "watch_paths"
        const val SEASON_CONCURRENCY = 4
        const val PLAYLIST_CHUNK = 50
    }
}

fun WatchPathStop.isOwned(): Boolean = status != WatchPathStatus.MISSING
