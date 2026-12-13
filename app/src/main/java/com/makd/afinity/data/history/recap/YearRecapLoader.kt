package com.makd.afinity.data.history.recap

import com.makd.afinity.data.database.dao.PlayHistoryDao
import com.makd.afinity.data.database.entities.PlayedItemEntity
import com.makd.afinity.data.history.sync.PlayHistorySync
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.NoActiveSessionException
import com.makd.afinity.data.repository.audiobookshelf.AbsRewindStore
import com.makd.afinity.data.repository.home.HomeCacheRepository
import com.makd.afinity.data.repository.media.MediaRepository
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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

    suspend fun load(year: Int): Result<YearRecap> {
        val session =
            sessionManager.currentSession.value ?: return Result.failure(NoActiveSessionException())
        playHistorySync.requestDownload(year)
        return try {
            val estimate = playHistoryDao.estimateFor(session.serverId, session.userId, year)
            val items =
                withShowKeys(
                    playHistoryDao
                        .estimateItems(session.serverId, session.userId, year)
                        .filter { it.state == PlayedItemEntity.STATE_OK }
                        .associate { it.itemId.toString() to it.toInput() },
                )
            val played = estimate.map {
                YearRecapBuilder.Played(
                    itemId = it.itemId.toString(),
                    type = it.itemType,
                    lastPlayedAt = it.lastPlayedAt,
                    playCount = it.playCount,
                    runtimeTicks = it.runtimeTicks,
                )
            }
            val remote = remoteInputs(session.serverId, session.userId, year, played, items)
            Result.success(
                YearRecapBuilder.build(
                    year = year,
                    now = System.currentTimeMillis(),
                    played = played,
                    items = items,
                    series =
                        remote.series?.map {
                            YearRecapBuilder.Series(it.id, it.name, it.ended, it.fullyPlayed)
                        },
                    cast =
                        remote.cast?.map { entry ->
                            YearRecapBuilder.Cast(
                                entry.titleId,
                                entry.actors.map {
                                    YearRecapBuilder.Person(it.id, it.name, it.imageTag)
                                },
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
                    audiobooks = audiobooks(year),
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun withShowKeys(
        items: Map<String, YearRecapBuilder.Item>,
    ): Map<String, YearRecapBuilder.Item> {
        val seriesIds = items.values.mapNotNull { it.seriesId?.toUuidOrNull() }.distinct()
        if (seriesIds.isEmpty()) return items
        val permits = Semaphore(SHOW_KEY_CONCURRENCY)
        val keys = coroutineScope {
            seriesIds
                .map { id ->
                    async { permits.withPermit { id to mediaRepository.getShowKey(id) } }
                }
                .awaitAll()
        }
            .mapNotNull { (id, key) ->
                key?.takeIf { it != id }?.let { id.toString() to it.toString() }
            }
            .toMap()
        if (keys.isEmpty()) return items
        return items.mapValues { (_, item) ->
            item.seriesId?.let { keys[it] }?.let { item.copy(seriesId = it) } ?: item
        }
    }

    private suspend fun remoteInputs(
        serverId: String,
        userId: UUID,
        year: Int,
        played: List<YearRecapBuilder.Played>,
        items: Map<String, YearRecapBuilder.Item>,
    ): RemoteInputs {
        val finishedYear = year < LocalDate.now().year
        val key =
            "year_recap_remote_v2_${serverId}_${userId}_$year" + if (finishedYear) "_final" else ""
        homeCache.getRaw(key, if (finishedYear) null else CURRENT_YEAR_TTL_MS)?.let { raw ->
            decode(raw)?.let {
                return it
            }
        }
        val seriesIds = items.values.mapNotNull { it.seriesId }.distinct()
        val movieIds = played.filter { it.type == YearRecapBuilder.TYPE_MOVIE }.map { it.itemId }
        val inputs =
            RemoteInputs(
                series = fetchSeries(seriesIds),
                cast = fetchCast(movieIds + seriesIds),
                requests = fetchRequests(),
            )
        if (inputs.series != null && inputs.cast != null) {
            try {
                homeCache.putRaw(key, json.encodeToString(RemoteInputs.serializer(), inputs))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Year recap: failed to cache remote inputs")
            }
        }
        return inputs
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

    private suspend fun fetchCast(titleIds: List<String>): List<CastDto>? {
        val out = mutableListOf<CastDto>()
        for (chunk in titleIds.mapNotNull { it.toUuidOrNull() }.chunked(BATCH_SIZE)) {
            val batch =
                mediaRepository.getItemsByIdsResult(chunk, listOf(ItemFields.PEOPLE)).getOrElse {
                    return null
                }
            batch.forEach { dto ->
                val actors =
                    dto.people
                        .orEmpty()
                        .filter { it.type == PersonKind.ACTOR }
                        .mapNotNull { person ->
                            person.name?.let {
                                PersonDto(person.id.toString(), it, person.primaryImageTag)
                            }
                        }
                if (actors.isNotEmpty()) out += CastDto(dto.id.toString(), actors)
            }
        }
        return out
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

    private suspend fun audiobooks(year: Int): RecapAudiobooks? {
        val config = audiobookshelfRepository.currentConfig.value ?: return null
        val stats = absRewindStore.stats(config.absUserId, year).getOrNull() ?: return null
        if (stats.totalListeningTime <= 0.0) return null
        return RecapAudiobooks(
            bookMs = ((stats.totalBookListeningTime ?: 0.0) * 1000).toLong(),
            podcastMs = ((stats.totalPodcastListeningTime ?: 0.0) * 1000).toLong(),
            topAuthor = stats.topAuthors?.firstOrNull()?.name,
            booksListened = stats.numBooksListened,
            booksFinished = stats.numBooksFinished,
            coverIds = stats.booksWithCovers.take(10),
        )
    }

    private fun decode(raw: String): RemoteInputs? =
        try {
            json.decodeFromString(RemoteInputs.serializer(), raw)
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

    @Serializable
    private data class RemoteInputs(
        val series: List<SeriesDto>? = null,
        val cast: List<CastDto>? = null,
        val requests: List<RequestDto>? = null,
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
        const val CURRENT_YEAR_TTL_MS = 24 * 60 * 60 * 1000L
    }
}
