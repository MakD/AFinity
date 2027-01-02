package com.makd.afinity.data.history.recap

import com.makd.afinity.data.database.dao.PlayHistoryDao
import com.makd.afinity.data.database.entities.PlayedItemEntity
import com.makd.afinity.data.history.sync.PlayHistorySync
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.audiobookshelf.AbsYearStats
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.NoActiveSessionException
import com.makd.afinity.data.repository.audiobookshelf.AbsRewindStore
import com.makd.afinity.data.repository.home.HomeCacheRepository
import com.makd.afinity.data.repository.media.MediaRepository
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.PersonKind
import timber.log.Timber

@Singleton
class YearRecapLoader
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val playHistoryDao: PlayHistoryDao,
    private val mediaRepository: MediaRepository,
    private val jellyseerrRepository: JellyseerrRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val absRewindStore: AbsRewindStore,
    private val homeCache: HomeCacheRepository,
    private val playHistorySync: PlayHistorySync,
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun load(year: Int): Flow<Result<YearRecap>> {
        var hasShownSaved = false
        return flow {
                val session =
                    sessionManager.currentSession.value ?: throw NoActiveSessionException()
                playHistorySync.requestDownload(year)
                val serverId = session.serverId
                val local = localInputs(serverId, session.userId, year)
                val key = "${REMOTE_KEY_PREFIX}${serverId}_${session.userId}_$year"
                val absUserId = audiobookshelfRepository.currentConfig.value?.absUserId
                val savedRemote = savedRemote(key, year)
                val savedStats = absUserId?.let { absRewindStore.savedStats(it, year) }

                if (savedRemote != null) {
                    emit(buildRecap(year, serverId, local, savedRemote.value, savedStats?.value))
                    hasShownSaved = true
                }

                val freshRemote = savedRemote?.takeUnless { it.isOutdated }?.value
                val freshStats = savedStats?.takeUnless { it.isOutdated }?.value
                if (freshRemote != null && (absUserId == null || freshStats != null)) return@flow

                val remote = freshRemote ?: refreshRemote(key, serverId, local, savedRemote?.value)
                val stats =
                    freshStats
                        ?: absUserId?.let { absRewindStore.refreshStats(it, year).getOrNull() }
                        ?: savedStats?.value
                emit(buildRecap(year, serverId, local, remote, stats))
            }
            .map { Result.success(it) }
            .catch { e ->
                if (e !is Exception) throw e
                if (hasShownSaved) Timber.w(e, "Year recap: refresh failed")
                else emit(Result.failure(e))
            }
            .flowOn(Dispatchers.Default)
    }

    private suspend fun localInputs(serverId: String, userId: UUID, year: Int): LocalInputs =
        LocalInputs(
            played =
                playHistoryDao.estimateFor(serverId, userId, year).map {
                    YearRecapBuilder.Played(
                        itemId = it.itemId.toString(),
                        type = it.itemType,
                        lastPlayedAt = it.lastPlayedAt,
                        playCount = it.playCount,
                        runtimeTicks = it.runtimeTicks,
                    )
                },
            items =
                playHistoryDao
                    .estimateItems(serverId, userId, year)
                    .filter { it.state == PlayedItemEntity.STATE_OK }
                    .associate { it.itemId.toString() to it.toInput() },
        )

    private suspend fun buildRecap(
        year: Int,
        serverId: String,
        local: LocalInputs,
        remote: RemoteInputs,
        stats: AbsYearStats?,
    ): YearRecap {
        val items = local.items.withShowKeys(remote.showKeys)
        return YearRecapBuilder.build(
            year = year,
            now = System.currentTimeMillis(),
            played = local.played,
            items = items,
            series =
                remote.series?.map {
                    YearRecapBuilder.Series(it.id, it.name, it.ended, it.fullyPlayed)
                },
            cast =
                savedCast(serverId, castTitleIds(local.played, items)).map { entry ->
                    YearRecapBuilder.Cast(
                        entry.titleId,
                        entry.actors.map { YearRecapBuilder.Person(it.id, it.name, it.imageTag) },
                    )
                },
            requests =
                remote.requests?.map {
                    YearRecapBuilder.Request(
                        it.createdAt,
                        it.addedAt,
                        it.status,
                        it.jellyfinItemId,
                    )
                },
            audiobooks = stats?.toAudiobooks(),
        )
    }

    private fun Map<String, YearRecapBuilder.Item>.withShowKeys(
        keys: Map<String, String>,
    ): Map<String, YearRecapBuilder.Item> {
        if (keys.isEmpty()) return this
        return mapValues { (_, item) ->
            item.seriesId?.let { keys[it] }?.let { item.copy(seriesId = it) } ?: item
        }
    }

    private suspend fun resolveShowKeys(
        items: Map<String, YearRecapBuilder.Item>,
        known: Map<String, String>,
    ): Map<String, String> {
        val sharedNames =
            items.values
                .filter { it.seriesId != null && it.seriesName != null }
                .groupBy({ it.seriesName }, { it.seriesId!! })
                .values
                .map { it.distinct() }
                .filter { it.size > 1 }
        val (settled, unsettled) = sharedNames.partition { ids -> ids.all { it in known } }
        val permits = Semaphore(SHOW_KEY_CONCURRENCY)
        val resolved = coroutineScope {
            unsettled
                .flatten()
                .distinct()
                .mapNotNull { it.toUuidOrNull() }
                .map { id ->
                    async { permits.withPermit { id to mediaRepository.getShowKey(id) } }
                }
                .awaitAll()
        }
            .mapNotNull { (id, key) -> key?.let { id.toString() to it.toString() } }
            .toMap()
        val kept = unsettled.flatten().mapNotNull { id -> known[id]?.let { id to it } }.toMap()
        return settled.flatten().associateWith { known.getValue(it) } + kept + resolved
    }

    private suspend fun savedRemote(key: String, year: Int): SavedRewind<RemoteInputs>? {
        val (raw, savedAt) = homeCache.getRawStamped(key) ?: return null
        val inputs = decode(RemoteInputs.serializer(), raw) ?: return null
        val canCatchUpOnRequests =
            inputs.requestsOutdated && jellyseerrRepository.isAuthenticated.value
        return SavedRewind(inputs, isRewindCopyOutdated(year, savedAt) || canCatchUpOnRequests)
    }

    private suspend fun refreshRemote(
        key: String,
        serverId: String,
        local: LocalInputs,
        saved: RemoteInputs?,
    ): RemoteInputs {
        val showKeys = resolveShowKeys(local.items, saved?.showKeys.orEmpty())
        val items = local.items.withShowKeys(showKeys)
        val series = fetchSeries(items.values.mapNotNull { it.seriesId }.distinct())
        val isCastComplete = fetchMissingCast(serverId, castTitleIds(local.played, items))
        val requests = fetchRequests()
        val inputs =
            RemoteInputs(
                series = series ?: saved?.series,
                requests = requests ?: saved?.requests,
                requestsOutdated = requests == null,
                showKeys = showKeys,
            )
        if (series != null && isCastComplete) {
            save(mapOf(key to json.encodeToString(RemoteInputs.serializer(), inputs)))
        }
        return inputs
    }

    private fun castTitleIds(
        played: List<YearRecapBuilder.Played>,
        items: Map<String, YearRecapBuilder.Item>,
    ): List<String> {
        val movieIds = played.filter { it.type == YearRecapBuilder.TYPE_MOVIE }.map { it.itemId }
        return (movieIds + items.values.mapNotNull { it.seriesId }).distinct()
    }

    private fun castKey(serverId: String, titleId: String) =
        "${CAST_KEY_PREFIX}${serverId}_$titleId"

    private suspend fun savedCast(serverId: String, titleIds: List<String>): List<CastDto> {
        val saved = homeCache.getAllRawStamped(titleIds.map { castKey(serverId, it) })
        return titleIds.mapNotNull { id ->
            saved[castKey(serverId, id)]?.let { (raw, _) -> decode(CastDto.serializer(), raw) }
        }
    }

    private suspend fun fetchMissingCast(serverId: String, titleIds: List<String>): Boolean {
        val savedIds = savedCast(serverId, titleIds).mapTo(HashSet()) { it.titleId }
        val missing = titleIds.filterNot { it in savedIds }.mapNotNull { it.toUuidOrNull() }
        for (chunk in missing.chunked(BATCH_SIZE)) {
            val cast = fetchCast(chunk) ?: return false
            save(
                cast.associate {
                    castKey(serverId, it.titleId) to json.encodeToString(CastDto.serializer(), it)
                },
            )
        }
        return true
    }

    private suspend fun save(values: Map<String, String>) {
        try {
            homeCache.putAllRaw(values)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Year recap: failed to save")
        }
    }

    private suspend fun fetchSeries(seriesIds: List<String>): List<SeriesDto>? {
        val out = mutableListOf<SeriesDto>()
        for (chunk in seriesIds.mapNotNull { it.toUuidOrNull() }.chunked(BATCH_SIZE)) {
            val batch =
                mediaRepository.getItemsByIdsResult(chunk, null, enableUserData = true).getOrElse {
                    return null
                }
            batch.forEach { dto ->
                val name = dto.name ?: return@forEach
                val userData = dto.userData
                out +=
                    SeriesDto(
                        id = dto.id.toString(),
                        name = name,
                        ended = dto.status.equals("Ended", ignoreCase = true),
                        fullyPlayed = userData?.unplayedItemCount == 0 || userData?.played == true,
                    )
            }
        }
        return out
    }

    private suspend fun fetchCast(titleIds: List<UUID>): List<CastDto>? {
        val batch =
            mediaRepository.getItemsByIdsResult(titleIds, listOf(ItemFields.PEOPLE)).getOrElse {
                return null
            }
        return batch.mapNotNull { dto ->
            val actors =
                dto.people
                    .orEmpty()
                    .filter { it.type == PersonKind.ACTOR }
                    .mapNotNull { person ->
                        person.name?.let {
                            PersonDto(person.id.toString(), it, person.primaryImageTag)
                        }
                    }
            if (actors.isEmpty()) null else CastDto(dto.id.toString(), actors)
        }
    }

    private suspend fun fetchRequests(): List<RequestDto>? {
        if (!jellyseerrRepository.isAuthenticated.value) return null
        val me =
            jellyseerrRepository
                .getCurrentUser()
                .getOrElse {
                    return null
                }
                .id
        val requests =
            jellyseerrRepository.getRequests().getOrElse {
                return null
            }
        return requests
            .filter { it.requestedBy.id == me }
            .mapNotNull { request ->
                val createdAt = request.createdAt.toEpochMillisOrNull() ?: return@mapNotNull null
                RequestDto(
                    createdAt = createdAt,
                    addedAt = request.media.mediaAddedAt?.toEpochMillisOrNull(),
                    status = request.media.status,
                    jellyfinItemId = request.media.jellyfinMediaId,
                )
            }
    }

    private fun AbsYearStats.toAudiobooks(): RecapAudiobooks? {
        if (totalListeningTime <= 0.0) return null
        return RecapAudiobooks(
            bookMs = ((totalBookListeningTime ?: 0.0) * 1000).toLong(),
            podcastMs = ((totalPodcastListeningTime ?: 0.0) * 1000).toLong(),
            topAuthor = topAuthors?.firstOrNull()?.name,
            booksListened = numBooksListened,
            booksFinished = numBooksFinished,
            coverIds = booksWithCovers.take(10),
        )
    }

    private fun <T> decode(serializer: KSerializer<T>, raw: String): T? =
        try {
            json.decodeFromString(serializer, raw)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Ignoring unreadable year recap cache entry")
            null
        }

    private fun PlayedItemEntity.toInput() =
        YearRecapBuilder.Item(
            itemId = itemId.toString(),
            name = name,
            seriesId = seriesId?.toString(),
            seriesName = seriesName,
            albumId = albumId?.toString(),
            artistNames = artistNames,
            genres = genres,
            productionYear = productionYear,
            imageTag = primaryImageTag,
        )

    private fun String.toUuidOrNull(): UUID? =
        try {
            UUID.fromString(this)
        } catch (e: IllegalArgumentException) {
            null
        }

    private fun String.toEpochMillisOrNull(): Long? =
        try {
            Instant.parse(this).toEpochMilli()
        } catch (e: DateTimeParseException) {
            null
        }

    private data class LocalInputs(
        val played: List<YearRecapBuilder.Played>,
        val items: Map<String, YearRecapBuilder.Item>,
    )

    @Serializable
    private data class RemoteInputs(
        val series: List<SeriesDto>? = null,
        val requests: List<RequestDto>? = null,
        val requestsOutdated: Boolean = false,
        val showKeys: Map<String, String> = emptyMap(),
    )

    @Serializable
    private data class SeriesDto(
        val id: String,
        val name: String,
        val ended: Boolean,
        val fullyPlayed: Boolean,
    )

    @Serializable
    private data class PersonDto(val id: String, val name: String, val imageTag: String? = null)

    @Serializable private data class CastDto(val titleId: String, val actors: List<PersonDto>)

    @Serializable
    private data class RequestDto(
        val createdAt: Long,
        val addedAt: Long? = null,
        val status: Int? = null,
        val jellyfinItemId: String? = null,
    )

    private companion object {
        const val BATCH_SIZE = 100
        const val SHOW_KEY_CONCURRENCY = 4
        const val REMOTE_KEY_PREFIX = "${HomeCacheRepository.REWIND_PREFIX}year_"
        const val CAST_KEY_PREFIX = "${HomeCacheRepository.REWIND_PREFIX}cast_"
    }
}
