package com.makd.afinity.data.repository.media

import androidx.core.net.toUri
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import com.makd.afinity.data.manager.DeviceFeatures
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.GenreCount
import com.makd.afinity.data.models.GenreType
import com.makd.afinity.data.models.common.CollectionType
import com.makd.afinity.data.models.common.SortBy
import com.makd.afinity.data.models.extensions.toAfinityAlbum
import com.makd.afinity.data.models.extensions.toAfinityArtist
import com.makd.afinity.data.models.extensions.toAfinityAudiobook
import com.makd.afinity.data.models.extensions.toAfinityBook
import com.makd.afinity.data.models.extensions.toAfinityBoxSet
import com.makd.afinity.data.models.extensions.toAfinityEpisode
import com.makd.afinity.data.models.extensions.toAfinityItem
import com.makd.afinity.data.models.extensions.toAfinityMovie
import com.makd.afinity.data.models.extensions.toAfinityMusicVideo
import com.makd.afinity.data.models.extensions.toAfinityPersonDetail
import com.makd.afinity.data.models.extensions.toAfinitySeason
import com.makd.afinity.data.models.extensions.toAfinityShow
import com.makd.afinity.data.models.extensions.toAfinityTrack
import com.makd.afinity.data.models.extensions.toAfinityVideo
import com.makd.afinity.data.models.mdblist.MdbListRatingBadges
import com.makd.afinity.data.models.mdblist.MdbListRatingsResult
import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityCollection
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityPersonDetail
import com.makd.afinity.data.models.media.AfinityPersonImage
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityStudio
import com.makd.afinity.data.models.media.AfinityUserDataOwner
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.BookLibraryComposition
import com.makd.afinity.data.models.media.ContinueWatchingOrder
import com.makd.afinity.data.models.media.ItemFilterCriteria
import com.makd.afinity.data.models.media.LibraryFilterOptions
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.data.models.media.LibraryIndexEntry
import com.makd.afinity.data.models.media.LibraryLanguageOption
import com.makd.afinity.data.models.media.PersonRoleFilter
import com.makd.afinity.data.models.media.PlaylistEntry
import com.makd.afinity.data.models.media.ThemeSong
import com.makd.afinity.data.models.media.ThemeSongLookup
import com.makd.afinity.data.models.media.asBook
import com.makd.afinity.data.models.media.toAfinityCollection
import com.makd.afinity.data.models.media.withPatchedImages
import com.makd.afinity.data.models.music.AfinityPlaylistContents
import com.makd.afinity.data.models.omdb.OmdbApiResult
import com.makd.afinity.data.network.MdbListApiService
import com.makd.afinity.data.network.OmdbApiService
import com.makd.afinity.data.paging.BookLibraryPagingSource
import com.makd.afinity.data.paging.JellyfinItemsPagingSource
import com.makd.afinity.data.paging.RandomOrder
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.JellyfinApiInvoker
import com.makd.afinity.data.repository.NoActiveSessionException
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.home.HomeCacheRepository
import com.makd.afinity.data.storage.StorageLocationProvider
import com.makd.afinity.di.ApplicationScope
import java.io.File
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.hours
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.operations.ArtistApi
import org.jellyfin.sdk.api.operations.FilterApi
import org.jellyfin.sdk.api.operations.GenreApi
import org.jellyfin.sdk.api.operations.LibraryApi
import org.jellyfin.sdk.api.operations.LocalizationApi
import org.jellyfin.sdk.api.operations.MovieApi
import org.jellyfin.sdk.api.operations.PersonApi
import org.jellyfin.sdk.api.operations.PlaylistApi
import org.jellyfin.sdk.api.operations.ShowApi
import org.jellyfin.sdk.api.operations.StudioApi
import org.jellyfin.sdk.api.operations.TrickPlayApi
import org.jellyfin.sdk.api.operations.UserViewApi
import org.jellyfin.sdk.api.operations.VideoApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemDtoQueryResult
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.NameValuePair
import org.jellyfin.sdk.model.api.ParentalRating
import org.jellyfin.sdk.model.api.SeriesStatus
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.api.UserItemDataDto
import org.jellyfin.sdk.model.api.VideoType
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import timber.log.Timber

private const val LOCAL_SOURCE_SUFFIX = "_local"

private val RESUMABLE_ITEM_TYPES =
    listOf(BaseItemKind.MOVIE, BaseItemKind.EPISODE, BaseItemKind.VIDEO, BaseItemKind.MUSIC_VIDEO)

private val CARD_IMAGE_TYPES =
    listOf(ImageType.PRIMARY, ImageType.BACKDROP, ImageType.THUMB, ImageType.LOGO)

private const val PLAYED_EPISODES_PAGE_SIZE = 100

private const val CONTINUE_READING_LIMIT = 12

private const val AUDIOBOOK_PAGE_SIZE = 500

private const val CONTINUE_LISTENING_LIMIT = 12

private const val PLAYED_EPISODES_MAX_PAGES = 3
private const val MISSING_PLAYED_AT_LIMIT = 5
private val TITLE_PROVIDERS = listOf("Tmdb", "Imdb", "Tvdb")
private const val PERSON_SEARCH_LIMIT = 5

private class PlayedEpisodesPage(
    val seriesPlayedAt: Map<UUID, LocalDateTime>,
    val cursor: PlayedEpisodesCursor?,
)

private class PlayedEpisodesCursor(val floor: LocalDateTime, val nextIndex: Int)

@Singleton
class JellyfinMediaRepository
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val mdbListApiService: MdbListApiService,
    private val omdbApiService: OmdbApiService,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val preferencesRepository: PreferencesRepository,
    private val databaseRepository: DatabaseRepository,
    private val storageLocationProvider: StorageLocationProvider,
    private val apiInvoker: JellyfinApiInvoker,
    private val homeCacheRepository: HomeCacheRepository,
    private val deviceFeatures: DeviceFeatures,
    @ApplicationScope private val scope: CoroutineScope,
) : MediaRepository {

    private fun List<BaseItemKind>.supportedOnDevice(): List<BaseItemKind> =
        if (deviceFeatures.books) this else this - BaseItemKind.BOOK

    private val librariesLoadMutex = Mutex()
    private var librariesLoadJob: Deferred<Result<List<AfinityCollection>>>? = null

    override suspend fun refreshItemUserData(
        itemId: UUID,
        fields: List<ItemFields>?,
    ): AfinityItem? {
        return withContext(Dispatchers.IO) {
            try {
                val apiClient = sessionManager.getCurrentApiClient() ?: return@withContext null
                val userId = getCurrentUserId() ?: return@withContext null
                val libraryApi = LibraryApi(apiClient)
                val freshItem =
                    libraryApi
                        .getItem(userId = userId, itemId = itemId)
                        .content
                        .toAfinityItem(getBaseUrl())

                if (freshItem is AfinityBook) {
                    updateBookInContinueReading(freshItem)
                } else if (freshItem != null) {
                    updateItemInCache(_continueWatching, freshItem)

                    if (freshItem is AfinityEpisode) {
                        updateEpisodeInNextUpCache(freshItem)
                    }
                }
                return@withContext freshItem
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh UserData")
                null
            }
        }
    }

    private fun updateItemInCache(
        cache: MutableStateFlow<List<AfinityItem>>,
        updatedItem: AfinityItem,
    ) {
        if (
            cache == _continueWatching &&
                updatedItem.playbackPositionTicks > 0 &&
                !updatedItem.played
        ) {
            _continueWatchingOrder.update { it.copy(resumedAt = it.resumedAt - updatedItem.id) }
        }
        cache.update { currentList ->
            val newList = currentList.toMutableList()
            val existingIndex = newList.indexOfFirst { it.id == updatedItem.id }

            when {
                updatedItem.played && cache == _continueWatching -> {
                    if (existingIndex != -1) {
                        newList.removeAt(existingIndex)
                        Timber.d("Removed completed item: ${updatedItem.name}")
                    }
                }

                updatedItem.playbackPositionTicks > 0 &&
                    !updatedItem.played &&
                    cache == _continueWatching -> {
                    if (existingIndex != -1) {
                        newList.removeAt(existingIndex)
                    }
                    newList.add(0, updatedItem)
                    Timber.d("Moved item to start of continue watching: ${updatedItem.name}")
                }

                existingIndex != -1 -> {
                    newList[existingIndex] = updatedItem
                    Timber.d("Updated item in cache: ${updatedItem.name}")
                }
            }
            if (updatedItem is AfinityEpisode) {
                val parentSeriesIndex = newList.indexOfFirst {
                    it is AfinityShow && it.id == updatedItem.seriesId
                }

                if (parentSeriesIndex != -1) {
                    val parent = newList[parentSeriesIndex] as AfinityShow
                    val currentCount = parent.unplayedItemCount ?: 0
                    val newCount =
                        if (updatedItem.played) {
                            (currentCount - 1).coerceAtLeast(0)
                        } else {
                            currentCount + 1
                        }
                    if (currentCount != newCount) {
                        newList[parentSeriesIndex] = parent.copy(unplayedItemCount = newCount)
                        Timber.d(
                            "Optimistic Update: Series '${parent.name}' badge $currentCount -> $newCount",
                        )
                    }
                }
            }
            newList
        }
    }

    override suspend fun invalidateContinueListeningCache() {
        withContext(Dispatchers.IO) {
            try {
                val sessionKeyAtStart = currentSessionKey() ?: return@withContext
                val apiClient = sessionManager.getCurrentApiClient() ?: return@withContext
                val userId = getCurrentUserId() ?: return@withContext
                val baseUrl = getBaseUrl()
                val (resumed, recentlyFinished) =
                    coroutineScope {
                        val resumedDeferred = async {
                            LibraryApi(apiClient)
                                .getResumeItems(
                                    userId = userId,
                                    limit = CONTINUE_LISTENING_LIMIT,
                                    fields = FieldSets.AUDIOBOOK_GRID,
                                    includeItemTypes = listOf(BaseItemKind.AUDIO_BOOK),
                                    enableImages = true,
                                    enableUserData = true,
                                    enableTotalRecordCount = false,
                                    imageTypeLimit = 1,
                                    enableImageTypes = listOf(ImageType.PRIMARY),
                                )
                                .content
                                .items
                        }
                        val finishedDeferred = async {
                            getItemsResult(
                                    sortBy = SortBy.DATE_PLAYED,
                                    sortDescending = true,
                                    limit = CONTINUE_LISTENING_LIMIT * 2,
                                    includeItemTypes = listOf("AUDIO_BOOK"),
                                    fields = FieldSets.AUDIOBOOK_GRID,
                                    recursive = true,
                                    criteria = ItemFilterCriteria(isPlayed = true),
                                )
                                .getOrNull()
                                ?.items
                                .orEmpty()
                        }
                        resumedDeferred.await() to finishedDeferred.await()
                    }
                val candidates =
                    (resumed + recentlyFinished)
                        .filter { it.type == BaseItemKind.AUDIO_BOOK }
                        .map { it.toAfinityAudiobook(baseUrl) }
                        .distinctBy { it.id }
                val books = coroutineScope {
                    candidates
                        .groupBy { part ->
                            val album = part.album?.trim()?.lowercase()
                            if (album.isNullOrEmpty() || part.parentId == null) part.id
                            else part.parentId to album
                        }
                        .map { (key, parts) ->
                            async {
                                if (key is UUID) parts.asBook()
                                else bookAround(parts.first(), parts, baseUrl)
                            }
                        }
                        .awaitAll()
                }
                    .filterNotNull()
                    .filter { !it.played && it.playbackPositionTicks > 0 }
                    .sortedByDescending { it.lastPlayedDate }
                    .take(CONTINUE_LISTENING_LIMIT)
                if (currentSessionKey() != sessionKeyAtStart) return@withContext
                _continueListening.value = books
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh continue listening cache")
            }
        }
    }

    private suspend fun bookAround(
        part: AfinityAudiobook,
        known: List<AfinityAudiobook>,
        baseUrl: String,
    ): AfinityAudiobook? {
        val album = part.album?.trim()?.lowercase()
        val siblings =
            getItemsResult(
                    parentId = part.parentId,
                    includeItemTypes = listOf("AUDIO_BOOK"),
                    fields = FieldSets.AUDIOBOOK_GRID,
                    recursive = false,
                )
                .getOrNull()
                ?.items
                ?.filter { it.type == BaseItemKind.AUDIO_BOOK }
                ?.map { it.toAfinityAudiobook(baseUrl) }
                ?.filter { it.album?.trim()?.lowercase() == album }
                ?.takeIf { it.isNotEmpty() } ?: known
        return siblings.asBook()
    }

    private fun updateBookInContinueReading(book: AfinityBook) {
        _continueReading.update { current ->
            val without = current.filterNot { it.id == book.id }
            when {
                book.played -> without
                book.playbackPositionTicks > 0 -> listOf(book) + without
                else -> without
            }
        }
    }

    override suspend fun invalidateContinueReadingCache() {
        withContext(Dispatchers.IO) {
            try {
                val sessionKeyAtStart = currentSessionKey() ?: return@withContext
                val apiClient = sessionManager.getCurrentApiClient() ?: return@withContext
                val userId = getCurrentUserId() ?: return@withContext
                val response =
                    LibraryApi(apiClient)
                        .getResumeItems(
                            userId = userId,
                            limit = CONTINUE_READING_LIMIT,
                            fields = FieldSets.BOOK_GRID,
                            includeItemTypes = listOf(BaseItemKind.BOOK),
                            enableImages = true,
                            enableUserData = true,
                            enableTotalRecordCount = false,
                            imageTypeLimit = 1,
                            enableImageTypes = listOf(ImageType.PRIMARY),
                        )
                val baseUrl = getBaseUrl()
                val books =
                    response.content.items
                        .filter { it.type == BaseItemKind.BOOK }
                        .map { it.toAfinityBook(baseUrl) }
                if (currentSessionKey() != sessionKeyAtStart) return@withContext
                _continueReading.value = books
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh continue reading cache")
            }
        }
    }

    private fun updateEpisodeInNextUpCache(updatedEpisode: AfinityEpisode) {
        _nextUp.update { currentList ->
            val newList = currentList.toMutableList()
            val existingIndex = newList.indexOfFirst { it.id == updatedEpisode.id }

            when {
                updatedEpisode.played || updatedEpisode.playbackPositionTicks > 0 -> {
                    if (existingIndex != -1) {
                        newList.removeAt(existingIndex)
                        Timber.d(
                            "Removed episode from next up (played=${updatedEpisode.played}, resumable=${updatedEpisode.playbackPositionTicks > 0}): ${updatedEpisode.name}",
                        )
                    }
                }

                existingIndex != -1 -> {
                    newList[existingIndex] = updatedEpisode
                    Timber.d("Updated episode in next up: ${updatedEpisode.name}")
                }
            }
            newList
        }
    }

    private fun currentSessionKey(): String? =
        sessionManager.currentSession.value?.let { "${it.serverId}_${it.userId}" }

    override suspend fun invalidateContinueWatchingCache() {
        withContext(Dispatchers.IO) {
            try {
                val sessionKeyAtStart = currentSessionKey() ?: return@withContext
                val apiClient = sessionManager.getCurrentApiClient() ?: return@withContext
                val userId = getCurrentUserId() ?: return@withContext
                val libraryApi = LibraryApi(apiClient)
                val response =
                    libraryApi.getResumeItems(
                        userId = userId,
                        limit = 12,
                        fields = FieldSets.CACHE_CONTINUE_WATCHING,
                        mediaTypes = listOf(MediaType.VIDEO),
                        includeItemTypes = RESUMABLE_ITEM_TYPES,
                        enableImages = true,
                        enableUserData = true,
                        enableTotalRecordCount = false,
                        imageTypeLimit = 1,
                        enableImageTypes = CARD_IMAGE_TYPES,
                    )

                val continueWatchingItems =
                    response.content.items.mapNotNull { baseItemDto ->
                        baseItemDto.toAfinityItem(getBaseUrl())
                    }
                val resumedAt =
                    response.content.items
                        .mapNotNull { baseItemDto ->
                            baseItemDto.userData?.lastPlayedDate?.let { baseItemDto.id to it }
                        }
                        .toMap()

                if (currentSessionKey() != sessionKeyAtStart) {
                    Timber.d("Session changed during continue watching refresh — discarding")
                    return@withContext
                }
                _continueWatchingOrder.update { it.copy(resumedAt = resumedAt) }
                _continueWatching.value = continueWatchingItems
                Timber.d("Full refresh of continue watching cache completed")
                extendSeriesPlayedDates()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh continue watching cache")
            }
        }
    }

    override suspend fun invalidateNextUpCache() {
        withContext(Dispatchers.IO) {
            try {
                val sessionKeyAtStart = currentSessionKey() ?: return@withContext
                val apiClient = sessionManager.getCurrentApiClient() ?: return@withContext
                val userId = getCurrentUserId() ?: return@withContext
                val showApi = ShowApi(apiClient)
                val mergeWithContinueWatching =
                    preferencesRepository.getMergeContinueWatchingNextUp()
                val maxDays = preferencesRepository.getNextUpMaxDays()
                val (response, playedEpisodes) =
                    coroutineScope {
                        val nextUpDeferred = async {
                            showApi.getNextUp(
                                userId = userId,
                                limit = 16,
                                fields = FieldSets.CACHE_NEXT_UP,
                                enableImages = true,
                                enableUserData = true,
                                nextUpDateCutoff =
                                    maxDays
                                        .takeIf { it > 0 }
                                        ?.let { LocalDateTime.now().minusDays(it.toLong()) },
                                enableResumable = false,
                                enableRewatching = false,
                                enableTotalRecordCount = false,
                                imageTypeLimit = 1,
                                enableImageTypes = CARD_IMAGE_TYPES,
                            )
                        }
                        val playedEpisodesDeferred =
                            if (mergeWithContinueWatching) {
                                async { fetchPlayedEpisodesPage(apiClient, userId, 0) }
                            } else {
                                null
                            }
                        nextUpDeferred.await() to playedEpisodesDeferred?.await()
                    }

                val nextUpEpisodes =
                    response.content.items.mapNotNull { baseItemDto ->
                        baseItemDto.toAfinityEpisode(getBaseUrl())
                    }

                if (currentSessionKey() != sessionKeyAtStart) {
                    Timber.d("Session changed during next up refresh — discarding")
                    return@withContext
                }
                if (!mergeWithContinueWatching) {
                    playedEpisodesCursor = null
                    seriesPlayedAtLoaded = false
                    _continueWatchingOrder.update { it.copy(seriesPlayedAt = emptyMap()) }
                } else if (playedEpisodes != null) {
                    playedEpisodesCursor = playedEpisodes.cursor
                    seriesPlayedAtLoaded = true
                    _continueWatchingOrder.update {
                        it.copy(seriesPlayedAt = playedEpisodes.seriesPlayedAt)
                    }
                }
                _nextUp.value = nextUpEpisodes
                Timber.d("Full refresh of next up cache completed")
                extendSeriesPlayedDates()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh next up cache")
            }
        }
    }

    private suspend fun fetchPlayedEpisodesPage(
        apiClient: ApiClient,
        userId: UUID,
        startIndex: Int,
    ): PlayedEpisodesPage? =
        try {
            val episodes =
                LibraryApi(apiClient)
                    .getItems(
                        userId = userId,
                        includeItemTypes = listOf(BaseItemKind.EPISODE),
                        filters = listOf(ItemFilter.IS_PLAYED),
                        recursive = true,
                        sortBy = listOf(ItemSortBy.DATE_PLAYED),
                        sortOrder = listOf(SortOrder.DESCENDING),
                        startIndex = startIndex,
                        limit = PLAYED_EPISODES_PAGE_SIZE,
                        fields = emptyList(),
                        enableImages = false,
                        enableUserData = true,
                        enableTotalRecordCount = false,
                    )
                    .content
                    .items

            val seriesPlayedAt = mutableMapOf<UUID, LocalDateTime>()
            var floor: LocalDateTime? = null
            episodes.forEach { episode ->
                val playedAt = episode.userData?.lastPlayedDate ?: return@forEach
                floor = playedAt
                episode.seriesId?.let { seriesPlayedAt.putIfAbsent(it, playedAt) }
            }
            val oldestPlayedAt = floor
            PlayedEpisodesPage(
                seriesPlayedAt = seriesPlayedAt,
                cursor =
                    if (episodes.size == PLAYED_EPISODES_PAGE_SIZE && oldestPlayedAt != null) {
                        PlayedEpisodesCursor(
                            floor = oldestPlayedAt,
                            nextIndex = startIndex + PLAYED_EPISODES_PAGE_SIZE,
                        )
                    } else {
                        null
                    },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to load recently played episodes")
            null
        }

    private suspend fun extendSeriesPlayedDates() {
        pageSeriesPlayedDates()
        fillMissingSeriesPlayedDates()
    }

    private suspend fun fillMissingSeriesPlayedDates() {
        if (!seriesPlayedAtLoaded) return
        val sessionKeyAtStart = currentSessionKey() ?: return
        val known = _continueWatchingOrder.value.seriesPlayedAt
        val missing =
            _nextUp.value
                .map { it.seriesId }
                .distinct()
                .filterNot { it in known }
                .take(MISSING_PLAYED_AT_LIMIT)
        if (missing.isEmpty()) return
        val found = coroutineScope {
            missing
                .map { id -> async { getShowLastPlayed(id)?.let { id to it } } }
                .awaitAll()
                .filterNotNull()
                .toMap()
        }
        if (found.isEmpty() || currentSessionKey() != sessionKeyAtStart) return
        _continueWatchingOrder.update { it.copy(seriesPlayedAt = found + it.seriesPlayedAt) }
    }

    private suspend fun pageSeriesPlayedDates() {
        playedEpisodesMutex.withLock {
            while (true) {
                val cursor = playedEpisodesCursor ?: return
                if (cursor.nextIndex >= PLAYED_EPISODES_PAGE_SIZE * PLAYED_EPISODES_MAX_PAGES) {
                    return
                }
                val order = _continueWatchingOrder.value
                val oldestResumedAt = order.resumedAt.values.minOrNull() ?: return
                if (cursor.floor <= oldestResumedAt) return
                if (_nextUp.value.all { it.seriesId in order.seriesPlayedAt }) return

                val sessionKeyAtStart = currentSessionKey() ?: return
                val apiClient = sessionManager.getCurrentApiClient() ?: return
                val userId = getCurrentUserId() ?: return
                val page = fetchPlayedEpisodesPage(apiClient, userId, cursor.nextIndex) ?: return
                if (currentSessionKey() != sessionKeyAtStart || playedEpisodesCursor !== cursor) {
                    return
                }
                playedEpisodesCursor = page.cursor
                _continueWatchingOrder.update {
                    it.copy(seriesPlayedAt = page.seriesPlayedAt + it.seriesPlayedAt)
                }
            }
        }
    }

    override suspend fun invalidateAllCaches() {
        Timber.d("Full cache invalidation requested - refreshing all caches")
        coroutineScope {
            launch { invalidateContinueWatchingCache() }
            launch { invalidateNextUpCache() }
        }
    }

    override suspend fun invalidateItemCache(itemId: UUID) {
        refreshItemUserData(itemId)
    }

    private val _libraries = MutableStateFlow<List<AfinityCollection>>(emptyList())
    override val libraries: Flow<List<AfinityCollection>> = _libraries.asStateFlow()

    private val _liveTvLibrary = MutableStateFlow<Pair<String, Boolean>?>(null)
    override val hasLiveTvLibrary: Flow<Boolean?> =
        combine(sessionManager.currentSession, _liveTvLibrary) { session, known ->
                val sessionKey = session?.let { "${it.serverId}_${it.userId}" }
                known?.takeIf { it.first == sessionKey }?.second
            }
            .distinctUntilChanged()

    override suspend fun seedHasLiveTvLibrary() {
        val session = sessionManager.currentSession.value ?: return
        if (session.serverId.isBlank()) return
        val sessionKey = "${session.serverId}_${session.userId}"
        if (_liveTvLibrary.value?.first == sessionKey) return
        try {
            val cached =
                preferencesRepository.getNavHasLiveTv(session.serverId, session.userId.toString())
                    ?: return
            _liveTvLibrary.update { known ->
                if (known?.first == sessionKey) known else sessionKey to cached
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to read persisted Live TV availability")
        }
    }

    private fun rememberHasLiveTvLibrary(serverId: String, userId: UUID, hasLiveTv: Boolean) {
        val sessionKey = "${serverId}_$userId"
        if (currentSessionKey() != sessionKey) return
        val known = sessionKey to hasLiveTv
        if (_liveTvLibrary.value == known) return
        _liveTvLibrary.value = known
        if (serverId.isBlank()) return
        scope.launch {
            try {
                preferencesRepository.setNavHasLiveTv(serverId, userId.toString(), hasLiveTv)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to persist Live TV availability")
            }
        }
    }

    override fun patchItemImages(updatedItem: AfinityItem) {
        _continueWatching.update { it.withPatchedImages(updatedItem) }
        _continueReading.update { it.withPatchedImages(updatedItem) }
        _nextUp.update { it.withPatchedImages(updatedItem) }
    }

    override fun clearPlaybackCaches() {
        Timber.d("Clearing in-memory playback caches")
        _continueWatching.value = emptyList()
        _continueReading.value = emptyList()
        _continueListening.value = emptyList()
        _nextUp.value = emptyList()
        playedEpisodesCursor = null
        seriesPlayedAtLoaded = false
        fallbackSeriesPlayedAt = null
        _continueWatchingOrder.value = ContinueWatchingOrder()
    }

    override suspend fun getSeriesPlayedAt(refresh: Boolean): Map<UUID, LocalDateTime> {
        if (seriesPlayedAtLoaded) return _continueWatchingOrder.value.seriesPlayedAt
        if (!refresh)
            fallbackSeriesPlayedAt?.let {
                return it
            }
        val sessionKeyAtStart = currentSessionKey() ?: return emptyMap()
        val apiClient = sessionManager.getCurrentApiClient() ?: return emptyMap()
        val userId = getCurrentUserId() ?: return emptyMap()
        val page =
            withContext(Dispatchers.IO) { fetchPlayedEpisodesPage(apiClient, userId, 0) }
                ?: return fallbackSeriesPlayedAt.orEmpty()
        if (currentSessionKey() != sessionKeyAtStart) return emptyMap()
        fallbackSeriesPlayedAt = page.seriesPlayedAt
        return page.seriesPlayedAt
    }

    override suspend fun getShowKey(seriesId: UUID): UUID? {
        val sessionKey = currentSessionKey() ?: return null
        showKeys["${sessionKey}_$seriesId"]?.let {
            return it
        }
        val copyIds =
            apiCall(null, "Failed to resolve show key for $seriesId") { apiClient, userId ->
                ShowApi(apiClient)
                    .getEpisodes(
                        seriesId = seriesId,
                        userId = userId,
                        fields = emptyList(),
                        enableImages = false,
                        enableUserData = false,
                    )
                    .content
                    .items
                    .mapNotNullTo(HashSet()) { it.seriesId }
                    .plus(seriesId)
            } ?: return null
        val key = copyIds.minBy { it.toString() }
        copyIds.forEach { showKeys["${sessionKey}_$it"] = key }
        return key
    }

    override suspend fun getShowLastPlayed(seriesId: UUID): LocalDateTime? =
        apiCall(null, "Failed to get last played for show $seriesId") { apiClient, userId ->
            ShowApi(apiClient)
                .getEpisodes(
                    seriesId = seriesId,
                    userId = userId,
                    isMissing = false,
                    fields = emptyList(),
                    enableImages = false,
                    enableUserData = true,
                )
                .content
                .items
                .mapNotNull { it.userData?.lastPlayedDate }
                .maxOrNull()
        }

    private val showKeys = ConcurrentHashMap<String, UUID>()

    override fun removeItemFromCache(itemId: String) {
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

        _continueWatching.update { list -> list.filterNot { matches(it.id) } }
        _continueReading.update { list -> list.filterNot { matches(it.id) } }
        _continueListening.update { list ->
            list.filterNot { book -> matches(book.id) || book.parts.any { matches(it.id) } }
        }
        _nextUp.update { list -> list.filterNot { matches(it.id) || matches(it.seriesId) } }
    }

    private val _continueWatching = MutableStateFlow<List<AfinityItem>>(emptyList())
    override val continueWatching: Flow<List<AfinityItem>> = _continueWatching.asStateFlow()

    private val _continueReading = MutableStateFlow<List<AfinityBook>>(emptyList())
    override val continueReading: Flow<List<AfinityBook>> = _continueReading.asStateFlow()

    private val _continueListening = MutableStateFlow<List<AfinityAudiobook>>(emptyList())
    override val continueListening: Flow<List<AfinityAudiobook>> = _continueListening.asStateFlow()

    private val _nextUp = MutableStateFlow<List<AfinityEpisode>>(emptyList())
    override val nextUp: Flow<List<AfinityEpisode>> = _nextUp.asStateFlow()

    @Volatile private var seriesPlayedAtLoaded = false
    @Volatile private var fallbackSeriesPlayedAt: Map<UUID, LocalDateTime>? = null

    private val _continueWatchingOrder = MutableStateFlow(ContinueWatchingOrder())
    override val continueWatchingOrder: Flow<ContinueWatchingOrder> =
        _continueWatchingOrder.asStateFlow()

    private val playedEpisodesMutex = Mutex()
    @Volatile private var playedEpisodesCursor: PlayedEpisodesCursor? = null

    private fun getCurrentUserId(): UUID? = sessionManager.currentSession.value?.userId

    private suspend fun <T> apiCall(
        default: T,
        errorMessage: String,
        block: suspend (apiClient: ApiClient, userId: UUID) -> T,
    ): T = apiInvoker.apiCall(default, errorMessage, block)

    override fun getBaseUrl(): String {
        return sessionManager.currentSession.value?.serverUrl ?: ""
    }

    override fun getImageBase(): String = sessionManager.currentSession.value?.imageBase ?: ""

    override fun getItemsPaging(
        parentId: UUID?,
        libraryType: CollectionType,
        sortBy: SortBy,
        sortDescending: Boolean,
        filters: LibraryFilters,
        nameStartsWith: String?,
        nameLessThan: String?,
        studioNames: List<String>,
        includeItemTypes: List<String>?,
        recursive: Boolean,
        placeholders: Boolean,
        onSourceCreated: ((PagingSource<Int, AfinityItem>) -> Unit)?,
    ): Flow<PagingData<AfinityItem>> {
        val randomOrder = if (sortBy == SortBy.RANDOM) RandomOrder() else null
        return Pager(
                config =
                    PagingConfig(
                        pageSize = JellyfinItemsPagingSource.PAGE_SIZE,
                        initialLoadSize = JellyfinItemsPagingSource.REFRESH_SIZE,
                        enablePlaceholders = placeholders,
                        jumpThreshold =
                            if (placeholders) JellyfinItemsPagingSource.REFRESH_SIZE
                            else PagingSource.LoadResult.Page.COUNT_UNDEFINED,
                    ),
            ) {
                JellyfinItemsPagingSource(
                        mediaRepository = this,
                        parentId = parentId,
                        libraryType = libraryType,
                        sortBy = sortBy,
                        sortDescending = sortDescending,
                        filters = filters,
                        baseUrl = getBaseUrl(),
                        nameStartsWith = nameStartsWith,
                        nameLessThan = nameLessThan,
                        studioNames = studioNames,
                        includeItemTypes = includeItemTypes,
                        recursive = recursive,
                        randomOrder = randomOrder,
                        placeholders = placeholders,
                    )
                    .also { source -> onSourceCreated?.invoke(source) }
            }
            .flow
    }

    override fun getBookLibraryPaging(
        parentId: UUID?,
        composition: BookLibraryComposition,
        sortBy: SortBy,
        sortDescending: Boolean,
        filters: LibraryFilters,
        nameStartsWith: String?,
        onSourceCreated: ((PagingSource<*, AfinityItem>) -> Unit)?,
    ): Flow<PagingData<AfinityItem>> =
        Pager(
                config =
                    PagingConfig(pageSize = 50, enablePlaceholders = false, initialLoadSize = 50),
            ) {
                BookLibraryPagingSource(
                        mediaRepository = this,
                        parentId = parentId,
                        sortBy = sortBy,
                        sortDescending = sortDescending,
                        filters = filters,
                        baseUrl = getBaseUrl(),
                        nameStartsWith = nameStartsWith,
                        includeBooks = deviceFeatures.books && composition.includesBooks(filters),
                        includeAudiobooks = composition.includesAudiobooks(filters),
                    )
                    .also { source -> onSourceCreated?.invoke(source) }
            }
            .flow

    override suspend fun getBookLibraryCompositionResult(
        parentId: UUID?,
    ): Result<BookLibraryComposition> = apiInvoker.apiResult { _, _ ->
        coroutineScope {
            val books = async { countItems(parentId, "BOOK") }
            val audiobooks = async { countItems(parentId, "AUDIO_BOOK") }
            val hasBooks = books.await() > 0
            val hasAudiobooks = audiobooks.await() > 0
            when {
                hasBooks && hasAudiobooks -> BookLibraryComposition.MIXED
                hasAudiobooks -> BookLibraryComposition.AUDIOBOOKS
                else -> BookLibraryComposition.BOOKS
            }
        }
    }

    private suspend fun countItems(parentId: UUID?, itemType: String): Int =
        getItemsResult(
                parentId = parentId,
                limit = 0,
                includeItemTypes = listOf(itemType),
                fields = emptyList(),
                recursive = true,
                enableTotalRecordCount = true,
            )
            .getOrThrow()
            .totalRecordCount

    override suspend fun getFilterOptions(
        parentId: UUID?,
        libraryType: CollectionType,
        includeItemTypes: List<String>,
    ): LibraryFilterOptions =
        getFilterOptionsResult(parentId, libraryType, includeItemTypes).getOrElse { e ->
            if (e !is NoActiveSessionException) Timber.e(e, "Failed to get filter options")
            LibraryFilterOptions()
        }

    override suspend fun getFilterOptionsResult(
        parentId: UUID?,
        libraryType: CollectionType,
        includeItemTypes: List<String>,
    ): Result<LibraryFilterOptions> = apiInvoker.apiResult { apiClient, userId ->
        val requestedTypes =
            includeItemTypes
                .mapNotNull {
                    try {
                        BaseItemKind.valueOf(it.uppercase())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w("Unknown item type dropped from filter query: $it")
                        null
                    }
                }
                .ifEmpty {
                    when (libraryType) {
                        CollectionType.TvShows -> listOf(BaseItemKind.SERIES)
                        CollectionType.Movies -> listOf(BaseItemKind.MOVIE)
                        CollectionType.BoxSets -> listOf(BaseItemKind.BOX_SET)
                        CollectionType.Books -> listOf(BaseItemKind.BOOK)
                        CollectionType.MusicVideos -> listOf(BaseItemKind.MUSIC_VIDEO)
                        else -> emptyList()
                    }
                }

        val filterApi = FilterApi(apiClient)
        val types = requestedTypes.ifEmpty { null }

        val (legacy, modern, studioNames) =
            coroutineScope {
                val studiosDeferred =
                    if (libraryType == CollectionType.Books) {
                        async {
                            try {
                                StudioApi(apiClient)
                                    .getStudios(
                                        userId = userId,
                                        parentId = parentId,
                                        includeItemTypes = types,
                                    )
                                    .content
                                    .items
                                    .mapNotNull { it.name?.takeIf(String::isNotBlank) }
                                    .distinct()
                                    .sortedBy { it.lowercase() }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Timber.w(e, "Publisher filter options unavailable")
                                emptyList()
                            }
                        }
                    } else {
                        null
                    }
                val legacyDeferred = async {
                    filterApi
                        .getQueryFiltersLegacy(
                            userId = userId,
                            parentId = parentId,
                            includeItemTypes = types,
                        )
                        .content
                }
                val modernDeferred = async {
                    try {
                        filterApi
                            .getQueryFilters(
                                userId = userId,
                                parentId = parentId,
                                includeItemTypes = types,
                            )
                            .content
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Language filter options unavailable")
                        null
                    }
                }
                Triple(
                    legacyDeferred.await(),
                    modernDeferred.await(),
                    studiosDeferred?.await().orEmpty(),
                )
            }

        val modernGenres =
            modern?.genres?.mapNotNull { it.name?.takeIf(String::isNotBlank) }.orEmpty()

        LibraryFilterOptions(
            genres = modernGenres.ifEmpty { legacy.genres.orEmpty() },
            tags = legacy.tags.orEmpty(),
            officialRatings = legacy.officialRatings.orEmpty(),
            years = legacy.years.orEmpty().sortedDescending(),
            audioLanguages = modern?.audioLanguages.toLanguageOptions(),
            subtitleLanguages = modern?.subtitleLanguages.toLanguageOptions(),
            studios = studioNames,
        )
    }

    private class ShowLanguages(val sessionKey: String, val options: LibraryFilterOptions) {
        val loadedAt = TimeSource.Monotonic.markNow()
    }

    private val showLanguagesMutex = Mutex()
    private var showLanguages: ShowLanguages? = null

    override suspend fun getShowLanguagesResult(): Result<LibraryFilterOptions> =
        showLanguagesMutex.withLock {
            val sessionKey = currentSessionKey()
            showLanguages
                ?.takeIf { it.sessionKey == sessionKey && it.loadedAt.elapsedNow() < 1.hours }
                ?.let {
                    return@withLock Result.success(it.options)
                }
            apiInvoker
                .apiResult { apiClient, userId ->
                    val filters =
                        FilterApi(apiClient)
                            .getQueryFilters(
                                userId = userId,
                                includeItemTypes = listOf(BaseItemKind.SERIES),
                            )
                            .content
                    LibraryFilterOptions(
                        audioLanguages = filters.audioLanguages.toLanguageOptions(),
                        subtitleLanguages = filters.subtitleLanguages.toLanguageOptions(),
                    )
                }
                .onSuccess {
                    if (sessionKey != null && sessionKey == currentSessionKey()) {
                        showLanguages = ShowLanguages(sessionKey, it)
                    }
                }
        }

    private fun List<NameValuePair>?.toLanguageOptions(): List<LibraryLanguageOption> =
        orEmpty()
            .mapNotNull { pair ->
                val code = pair.value?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                LibraryLanguageOption(
                    name = pair.name?.takeIf { it.isNotBlank() } ?: code,
                    code = code,
                )
            }
            .distinctBy { it.code }
            .sortedBy { it.name.lowercase() }

    override suspend fun getLibraries(): List<AfinityCollection> =
        getLibrariesResult().getOrElse { e ->
            if (e !is NoActiveSessionException) Timber.e(e, "Failed to get libraries")
            emptyList()
        }

    override suspend fun getLibrariesResult(): Result<List<AfinityCollection>> {
        val job = librariesLoadMutex.withLock {
            librariesLoadJob?.takeIf { it.isActive }
                ?: scope.async { fetchLibraries() }.also { librariesLoadJob = it }
        }
        return job.await()
    }

    private suspend fun fetchLibraries(): Result<List<AfinityCollection>> =
        apiInvoker.apiResult { apiClient, userId ->
            val sessionAtStart = sessionManager.currentSession.value
            val views = UserViewApi(apiClient).getUserViews(userId = userId).content.items

            val hasLiveTv = views.any {
                it.collectionType == org.jellyfin.sdk.model.api.CollectionType.LIVETV
            }
            if (sessionAtStart != null && sessionAtStart.userId == userId) {
                rememberHasLiveTvLibrary(sessionAtStart.serverId, userId, hasLiveTv)
            }

            val libraryViews = views.filter {
                it.collectionType != org.jellyfin.sdk.model.api.CollectionType.LIVETV
            }
            val libraries = libraryViews.toLibraries()

            _libraries.value = libraries
            Timber.d("Successfully retrieved ${libraries.size} libraries via UserViews API")
            val sessionKey = currentSessionKey()
            if (
                sessionKey != null &&
                    sessionAtStart?.userId == userId &&
                    sessionKey == "${sessionAtStart.serverId}_${sessionAtStart.userId}"
            ) {
                cacheLibraryViews(sessionKey, libraryViews)
            }
            libraries
        }

    private fun List<BaseItemDto>.toLibraries(): List<AfinityCollection> {
        val baseUrl = getBaseUrl()
        return mapNotNull { baseItemDto ->
            try {
                baseItemDto.toAfinityCollection(baseUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to convert item to collection: ${baseItemDto.name}")
                null
            }
        }
    }

    private suspend fun cacheLibraryViews(sessionKey: String, views: List<BaseItemDto>) {
        if (views.isEmpty()) return
        try {
            homeCacheRepository.putRaw(
                "libraries_$sessionKey",
                libraryCacheJson.encodeToString(ListSerializer(BaseItemDto.serializer()), views),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to cache libraries")
        }
    }

    override suspend fun restoreCachedLibraries(): List<AfinityCollection>? {
        val sessionKey = currentSessionKey() ?: return null
        val raw = homeCacheRepository.getRaw("libraries_$sessionKey") ?: return null
        val views =
            try {
                libraryCacheJson.decodeFromString(ListSerializer(BaseItemDto.serializer()), raw)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Unreadable cached libraries")
                return null
            }
        val libraries = views.toLibraries().takeIf { it.isNotEmpty() } ?: return null
        if (currentSessionKey() != sessionKey) return null
        if (_libraries.value.isEmpty()) _libraries.value = libraries
        return libraries
    }

    private val libraryCacheJson = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    override suspend fun getLatestMediaResult(
        parentId: UUID?,
        limit: Int,
        fields: List<ItemFields>?,
        groupItems: Boolean,
        includeItemTypes: List<BaseItemKind>?,
    ): Result<List<AfinityItem>> {
        val baseUrl = getBaseUrl()
        return getLatestDtosResult(parentId, limit, fields, groupItems, includeItemTypes).map { dtos
            ->
            dtos.mapNotNull { it.toAfinityItem(baseUrl) }
        }
    }

    override suspend fun getLatestDtosResult(
        parentId: UUID?,
        limit: Int,
        fields: List<ItemFields>?,
        groupItems: Boolean,
        includeItemTypes: List<BaseItemKind>?,
    ): Result<List<BaseItemDto>> = apiInvoker.apiResult { apiClient, userId ->
        LibraryApi(apiClient)
            .getLatestMedia(
                userId = userId,
                parentId = parentId,
                limit = limit,
                fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                enableImages = true,
                enableUserData = true,
                groupItems = groupItems,
                includeItemTypes = includeItemTypes,
                imageTypeLimit = 1,
                enableImageTypes = CARD_IMAGE_TYPES,
            )
            .content
    }

    override suspend fun getContinueWatching(
        limit: Int,
        fields: List<ItemFields>?,
    ): List<AfinityItem> =
        apiCall(emptyList(), "Failed to get continue watching") { apiClient, userId ->
            val sessionKeyAtStart = currentSessionKey()
            val continueWatchingItems =
                LibraryApi(apiClient)
                    .getResumeItems(
                        userId = userId,
                        limit = limit,
                        fields = fields ?: FieldSets.CONTINUE_WATCHING,
                        mediaTypes = listOf(MediaType.VIDEO),
                        includeItemTypes = RESUMABLE_ITEM_TYPES,
                        enableImages = true,
                        enableUserData = true,
                        enableTotalRecordCount = false,
                        imageTypeLimit = 1,
                        enableImageTypes = CARD_IMAGE_TYPES,
                    )
                    .content
                    .items
                    .mapNotNull { baseItemDto -> baseItemDto.toAfinityItem(getBaseUrl()) }

            if (currentSessionKey() == sessionKeyAtStart) {
                _continueWatching.value = continueWatchingItems
            }
            continueWatchingItems
        }

    override suspend fun getItems(
        parentId: UUID?,
        collectionTypes: List<CollectionType>,
        sortBy: SortBy,
        sortDescending: Boolean,
        limit: Int?,
        startIndex: Int,
        searchTerm: String?,
        includeItemTypes: List<String>,
        nameStartsWith: String?,
        fields: List<ItemFields>?,
        imageTypes: List<String>,
        recursive: Boolean?,
        criteria: ItemFilterCriteria,
        enableTotalRecordCount: Boolean,
        enableImageTypes: List<String>,
        mediaTypes: List<MediaType>,
    ): BaseItemDtoQueryResult =
        getItemsResult(
                parentId = parentId,
                collectionTypes = collectionTypes,
                sortBy = sortBy,
                sortDescending = sortDescending,
                limit = limit,
                startIndex = startIndex,
                searchTerm = searchTerm,
                includeItemTypes = includeItemTypes,
                nameStartsWith = nameStartsWith,
                fields = fields,
                imageTypes = imageTypes,
                recursive = recursive,
                criteria = criteria,
                enableTotalRecordCount = enableTotalRecordCount,
                enableImageTypes = enableImageTypes,
                mediaTypes = mediaTypes,
            )
            .getOrElse { e ->
                if (e !is NoActiveSessionException) Timber.e(e, "Failed to get items")
                BaseItemDtoQueryResult(items = emptyList(), totalRecordCount = 0, startIndex = 0)
            }

    override suspend fun getAudiobooksResult(
        parentId: UUID?,
        fields: List<ItemFields>?,
        criteria: ItemFilterCriteria,
    ): Result<List<AfinityAudiobook>> = apiInvoker.apiResult { _, _ ->
        val baseUrl = getBaseUrl()
        val all = mutableListOf<AfinityAudiobook>()
        var startIndex = 0
        while (true) {
            val page =
                getItemsResult(
                        parentId = parentId,
                        sortBy = SortBy.NAME,
                        limit = AUDIOBOOK_PAGE_SIZE,
                        startIndex = startIndex,
                        includeItemTypes = listOf("AUDIO_BOOK"),
                        fields = fields,
                        recursive = true,
                        criteria = criteria,
                    )
                    .getOrThrow()
                    .items
            page
                .filter { it.type == BaseItemKind.AUDIO_BOOK }
                .mapTo(all) { it.toAfinityAudiobook(baseUrl) }
            if (page.size < AUDIOBOOK_PAGE_SIZE) break
            startIndex += page.size
        }
        all
    }

    override suspend fun getItemsResult(
        parentId: UUID?,
        collectionTypes: List<CollectionType>,
        sortBy: SortBy,
        sortDescending: Boolean,
        limit: Int?,
        startIndex: Int,
        searchTerm: String?,
        includeItemTypes: List<String>,
        nameStartsWith: String?,
        fields: List<ItemFields>?,
        imageTypes: List<String>,
        recursive: Boolean?,
        criteria: ItemFilterCriteria,
        enableTotalRecordCount: Boolean,
        enableImageTypes: List<String>,
        enableImages: Boolean,
        enableUserData: Boolean,
        nameLessThan: String?,
        mediaTypes: List<MediaType>,
    ): Result<BaseItemDtoQueryResult> = apiInvoker.apiResult { apiClient, userId ->
        val filters = buildList {
            if (criteria.isLiked == true) add(ItemFilter.LIKES)
            if (criteria.isResumable == true) add(ItemFilter.IS_RESUMABLE)
        }
        val requestedTypes = includeItemTypes.mapNotNull {
            try {
                BaseItemKind.valueOf(it.uppercase())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w("Unknown item type dropped from filter: $it")
                null
            }
        }
        val itemTypes = requestedTypes.supportedOnDevice()
        if (itemTypes.isEmpty() && requestedTypes.isNotEmpty()) {
            return@apiResult BaseItemDtoQueryResult(
                items = emptyList(),
                totalRecordCount = 0,
                startIndex = 0,
            )
        }

        LibraryApi(apiClient)
            .getItems(
                userId = userId,
                parentId = parentId,
                limit = limit,
                startIndex = startIndex,
                searchTerm = searchTerm,
                sortBy = listOf(sortBy.toJellyfinSortBy(itemTypes)),
                sortOrder =
                    if (sortDescending) listOf(SortOrder.DESCENDING)
                    else listOf(SortOrder.ASCENDING),
                includeItemTypes = itemTypes.ifEmpty { null },
                mediaTypes = mediaTypes.ifEmpty { null },
                recursive =
                    recursive
                        ?: if (parentId == null) true
                        else if (
                            includeItemTypes.size == 1 &&
                                (includeItemTypes.contains("SERIES") ||
                                    includeItemTypes.contains("BOX_SET"))
                        )
                            true
                        else if (searchTerm != null) true else null,
                genres = criteria.genres,
                years = criteria.years,
                isFavorite = criteria.isFavorite,
                isPlayed = criteria.isPlayed,
                isMissing = false,
                filters = filters.ifEmpty { null },
                nameStartsWith = nameStartsWith,
                nameLessThan = nameLessThan,
                studios = criteria.studios.ifEmpty { null },
                officialRatings = criteria.officialRatings.ifEmpty { null },
                maxOfficialRating = criteria.maxOfficialRating,
                minCommunityRating = criteria.minCommunityRating,
                ids = criteria.ids.ifEmpty { null },
                minDateLastSaved = criteria.minDateLastSaved,
                tags = criteria.tags.ifEmpty { null },
                audioLanguages = criteria.audioLanguages.ifEmpty { null },
                subtitleLanguages = criteria.subtitleLanguages.ifEmpty { null },
                videoTypes =
                    criteria.videoTypes
                        .mapNotNull { VideoType.fromNameOrNull(it) }
                        .ifEmpty { null },
                seriesStatus =
                    criteria.seriesStatuses
                        .mapNotNull { SeriesStatus.fromNameOrNull(it) }
                        .ifEmpty { null },
                hasSubtitles = criteria.hasSubtitles,
                hasTrailer = criteria.hasTrailer,
                hasSpecialFeature = criteria.hasSpecialFeature,
                hasThemeSong = criteria.hasThemeSong,
                hasThemeVideo = criteria.hasThemeVideo,
                isHd = criteria.isHd,
                is4k = criteria.is4k,
                is3d = criteria.is3d,
                enableTotalRecordCount = enableTotalRecordCount,
                fields = fields ?: FieldSets.LIBRARY_GRID,
                imageTypes =
                    if (imageTypes.isNotEmpty()) {
                        imageTypes.mapNotNull {
                            try {
                                ImageType.valueOf(it.uppercase())
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                null
                            }
                        }
                    } else {
                        null
                    },
                hasOverview = criteria.hasOverview,
                enableImages = enableImages,
                enableImageTypes =
                    enableImageTypes
                        .mapNotNull {
                            try {
                                ImageType.valueOf(it.uppercase())
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                null
                            }
                        }
                        .ifEmpty { null },
                imageTypeLimit = 1,
                enableUserData = enableUserData,
            )
            .content
    }

    override suspend fun getPlaylistItems(
        playlistId: UUID,
        fields: List<ItemFields>?,
    ): List<BaseItemDto> =
        apiCall(emptyList(), "Failed to get items for playlist: $playlistId") { apiClient, userId ->
            PlaylistApi(apiClient)
                .getPlaylistItems(
                    playlistId = playlistId,
                    userId = userId,
                    fields = fields,
                    enableUserData = true,
                )
                .content
                .items
        }

    override suspend fun getPlaylistEntries(
        playlistId: UUID,
        fields: List<ItemFields>?,
    ): AfinityPlaylistContents {
        val baseUrl = getBaseUrl()
        val items = getPlaylistItems(playlistId, fields = fields ?: FieldSets.MINIMAL)
        return withContext(Dispatchers.Default) {
            yield()
            val entries = items.mapNotNull { dto ->
                when (dto.mediaType) {
                    MediaType.AUDIO -> runCatching {
                            PlaylistEntry.Audio(
                                playlistItemId = dto.playlistItemId,
                                track = dto.toAfinityTrack(baseUrl),
                            )
                        }
                            .getOrNull()
                    MediaType.VIDEO ->
                        dto.toAfinityItem(baseUrl)?.let {
                            PlaylistEntry.Video(playlistItemId = dto.playlistItemId, item = it)
                        }
                    else -> null
                }
            }
            AfinityPlaylistContents(
                entries = entries,
                audioCount = entries.count { it is PlaylistEntry.Audio },
                videoCount = entries.count { it is PlaylistEntry.Video },
            )
        }
    }

    override suspend fun movePlaylistItem(
        playlistId: UUID,
        playlistItemId: String,
        newIndex: Int,
    ): Boolean =
        apiCall(false, "Failed to move item $playlistItemId in playlist $playlistId") { apiClient, _
            ->
            PlaylistApi(apiClient)
                .moveItem(
                    playlistId = playlistId.toString(),
                    itemId = playlistItemId,
                    newIndex = newIndex,
                )
            true
        }

    override suspend fun getItem(itemId: UUID, fields: List<ItemFields>?): BaseItemDto? =
        getItemResult(itemId, fields).getOrElse { e ->
            if (e !is NoActiveSessionException) Timber.e(e, "Failed to get item with id: $itemId")
            null
        }

    override suspend fun getItemResult(
        itemId: UUID,
        fields: List<ItemFields>?,
    ): Result<BaseItemDto?> = apiInvoker.apiResult { apiClient, userId ->
        getSingleItemOrNull(apiClient, itemId, userId)
    }

    private suspend fun getSingleItemOrNull(
        apiClient: ApiClient,
        itemId: UUID,
        userId: UUID,
    ): BaseItemDto? =
        try {
            LibraryApi(apiClient).getItem(itemId = itemId, userId = userId).content
        } catch (e: InvalidStatusException) {
            if (e.status == 404) null else throw e
        }

    override suspend fun getItemDetail(itemId: UUID): BaseItemDto? =
        apiCall(null, "Failed to get item detail for id: $itemId") { apiClient, userId ->
            LibraryApi(apiClient).getItem(itemId = itemId, userId = userId).content
        }

    override suspend fun getItemById(itemId: UUID): AfinityItem? {
        val item = getItem(itemId, FieldSets.ITEM_DETAIL) ?: return null
        return if (item.type == BaseItemKind.TRAILER) item.toAfinityVideo(getBaseUrl())
        else item.toAfinityItem(getBaseUrl())
    }

    override suspend fun getItemsByIds(
        ids: List<UUID>,
        fields: List<ItemFields>?,
    ): List<AfinityItem> =
        apiCall(emptyList(), "Failed to batch-fetch items by ids") { apiClient, userId ->
            if (ids.isEmpty()) return@apiCall emptyList()
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    ids = ids,
                    fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                    enableImages = true,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                )
                .content
                .items
                .mapNotNull { it.toAfinityItem(getBaseUrl()) }
        }

    override suspend fun getItemsByIdsResult(
        ids: List<UUID>,
        fields: List<ItemFields>?,
        enableUserData: Boolean,
    ): Result<List<BaseItemDto>> = apiInvoker.apiResult { apiClient, userId ->
        if (ids.isEmpty()) return@apiResult emptyList()
        LibraryApi(apiClient)
            .getItems(
                userId = userId,
                ids = ids,
                fields = fields,
                enableUserData = enableUserData,
                enableTotalRecordCount = false,
            )
            .content
            .items
    }

    override suspend fun getRecentlyPlayedPageResult(
        itemTypes: List<BaseItemKind>,
        fields: List<ItemFields>?,
        startIndex: Int,
        limit: Int,
    ): Result<List<BaseItemDto>> = apiInvoker.apiResult { apiClient, userId ->
        LibraryApi(apiClient)
            .getItems(
                userId = userId,
                recursive = true,
                includeItemTypes = itemTypes,
                sortBy = listOf(ItemSortBy.DATE_PLAYED),
                sortOrder = listOf(SortOrder.DESCENDING),
                fields = fields,
                enableUserData = true,
                startIndex = startIndex,
                limit = limit,
                enableTotalRecordCount = false,
            )
            .content
            .items
    }

    override suspend fun getOwnersByIds(
        ids: List<UUID>,
        fields: List<ItemFields>?,
    ): List<AfinityUserDataOwner> =
        apiCall(emptyList(), "Failed to batch-fetch owners by ids") { apiClient, userId ->
            if (ids.isEmpty()) return@apiCall emptyList()
            val baseUrl = getBaseUrl()
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    ids = ids,
                    fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                    enableImages = true,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                )
                .content
                .items
                .mapNotNull { dto ->
                    when (dto.type) {
                        BaseItemKind.AUDIO -> dto.toAfinityTrack(baseUrl)
                        BaseItemKind.MUSIC_ALBUM -> dto.toAfinityAlbum(baseUrl)
                        BaseItemKind.MUSIC_ARTIST -> dto.toAfinityArtist(baseUrl)
                        else -> dto.toAfinityItem(baseUrl)
                    }
                }
        }

    override suspend fun getLibraryIndexResult(
        itemType: BaseItemKind,
    ): Result<List<LibraryIndexEntry>> = apiInvoker.apiResult { apiClient, userId ->
        LibraryApi(apiClient)
            .getItems(
                userId = userId,
                includeItemTypes = listOf(itemType),
                recursive = true,
                collapseBoxSetItems = false,
                hasImdbId = true,
                fields = listOf(ItemFields.PROVIDER_IDS, ItemFields.STUDIOS),
                enableImages = false,
                enableUserData = false,
                enableTotalRecordCount = false,
            )
            .content
            .items
            .map { item ->
                LibraryIndexEntry(
                    id = item.id,
                    name = item.name.orEmpty(),
                    year = item.productionYear,
                    isSeries = item.type == BaseItemKind.SERIES,
                    imdbId = item.providerId("imdb"),
                    tmdbId = item.providerId("tmdb"),
                    tvdbId = item.providerId("tvdb"),
                    tmdbCollectionId = item.providerId("tmdbcollection"),
                    studioIds = item.studios.orEmpty().map { it.id },
                )
            }
    }

    override suspend fun getCollectionTmdbIdsResult(): Result<Set<String>> =
        apiInvoker.apiResult { apiClient, userId ->
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    includeItemTypes = listOf(BaseItemKind.BOX_SET),
                    recursive = true,
                    fields = listOf(ItemFields.PROVIDER_IDS),
                    enableImages = false,
                    enableUserData = false,
                    enableTotalRecordCount = false,
                )
                .content
                .items
                .mapNotNull { it.providerId("tmdb") }
                .toSet()
        }

    override suspend fun getEpisodesPremieringResult(
        from: LocalDateTime,
        to: LocalDateTime,
    ): Result<List<AfinityEpisode>> = apiInvoker.apiResult { apiClient, userId ->
        val baseUrl = getBaseUrl()
        LibraryApi(apiClient)
            .getItems(
                userId = userId,
                includeItemTypes = listOf(BaseItemKind.EPISODE),
                recursive = true,
                minPremiereDate = from,
                maxPremiereDate = to,
                sortBy = listOf(ItemSortBy.PREMIERE_DATE),
                enableImages = true,
                enableUserData = true,
                enableTotalRecordCount = false,
            )
            .content
            .items
            .mapNotNull { it.toAfinityEpisode(baseUrl) }
    }

    override suspend fun getMoviesPremieredSinceResult(
        since: LocalDateTime,
    ): Result<List<AfinityMovie>> = apiInvoker.apiResult { apiClient, userId ->
        val baseUrl = getBaseUrl()
        LibraryApi(apiClient)
            .getItems(
                userId = userId,
                includeItemTypes = listOf(BaseItemKind.MOVIE),
                recursive = true,
                collapseBoxSetItems = false,
                minPremiereDate = since,
                sortBy = listOf(ItemSortBy.PREMIERE_DATE),
                sortOrder = listOf(SortOrder.DESCENDING),
                fields = listOf(ItemFields.PROVIDER_IDS),
                enableImages = true,
                enableUserData = true,
                enableTotalRecordCount = false,
            )
            .content
            .items
            .map { it.toAfinityMovie(baseUrl) }
    }

    private fun BaseItemDto.providerId(key: String): String? =
        providerIds
            ?.entries
            ?.firstOrNull { it.key.equals(key, ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() }

    override suspend fun getUserDataByIds(ids: List<UUID>): List<UserItemDataDto> =
        apiCall(emptyList(), "Failed to batch-fetch user data by ids") { apiClient, userId ->
            if (ids.isEmpty()) return@apiCall emptyList()
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    ids = ids,
                    fields = emptyList(),
                    enableImages = false,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                )
                .content
                .items
                .mapNotNull { dto -> dto.userData?.copy(itemId = dto.id) }
        }

    override suspend fun getIntros(itemId: UUID): List<AfinityItem> =
        apiCall(emptyList(), "Failed to get intros for item: $itemId") { apiClient, userId ->
            LibraryApi(apiClient)
                .getIntros(itemId = itemId, userId = userId)
                .content
                .items
                .mapNotNull { baseItem -> baseItem.toAfinityItem(getBaseUrl()) }
        }

    override suspend fun getAdditionalParts(itemId: UUID): List<AfinityItem> =
        apiCall(emptyList(), "[MultiPart] Exception in getAdditionalParts for item: $itemId") {
            apiClient,
            userId ->
            VideoApi(apiClient)
                .getAdditionalPart(itemId = itemId, userId = userId)
                .content
                .items
                .mapNotNull { baseItem -> baseItem.toAfinityItem(getBaseUrl()) }
        }

    override suspend fun getSimilarItems(
        itemId: UUID,
        limit: Int,
        fields: List<ItemFields>?,
    ): List<AfinityItem> =
        apiCall(emptyList(), "Failed to get similar items") { apiClient, userId ->
            LibraryApi(apiClient)
                .getSimilarItems(
                    itemId = itemId,
                    userId = userId,
                    limit = limit,
                    fields = fields ?: FieldSets.SIMILAR_ITEMS,
                )
                .content
                .items
                .mapNotNull { baseItem -> baseItem.toAfinityItem(getBaseUrl()) }
        }

    override suspend fun getRelatedItems(
        excludeItemId: UUID,
        personId: UUID?,
        genre: String?,
        limit: Int,
        excludeProviderIds: Map<String, String>?,
    ): List<AfinityItem> =
        apiCall(
            emptyList(),
            "Failed to get related items for $excludeItemId",
        ) { apiClient, userId ->
            val dropCopies = !excludeProviderIds.isNullOrEmpty()
            val fetchLimit = if (dropCopies) limit + 1 else limit
            suspend fun fetch(types: List<BaseItemKind>): List<BaseItemDto> =
                LibraryApi(apiClient)
                    .getItems(
                        userId = userId,
                        excludeItemIds = listOf(excludeItemId),
                        personIds = personId?.let { listOf(it) },
                        genres = genre?.let { listOf(it) },
                        includeItemTypes = types,
                        recursive = true,
                        limit = fetchLimit,
                        sortBy =
                            if (personId != null) listOf(ItemSortBy.PREMIERE_DATE)
                            else listOf(ItemSortBy.RANDOM),
                        sortOrder = if (personId != null) listOf(SortOrder.DESCENDING) else null,
                        fields =
                            if (dropCopies) FieldSets.SIMILAR_ITEMS + ItemFields.PROVIDER_IDS
                            else FieldSets.SIMILAR_ITEMS,
                        enableImages = true,
                        imageTypeLimit = 1,
                        enableUserData = true,
                        enableTotalRecordCount = false,
                    )
                    .content
                    .items
            val types = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES)
            val items =
                if (personId != null) {
                    coroutineScope {
                            types.map { type -> async { fetch(listOf(type)) } }.awaitAll()
                        }
                        .flatten()
                        .sortedByDescending { it.premiereDate }
                        .take(fetchLimit)
                } else {
                    fetch(types)
                }
            items
                .filterNot { dropCopies && sharesTitleId(it.providerIds, excludeProviderIds) }
                .take(limit)
                .mapNotNull { baseItem -> baseItem.toAfinityItem(getBaseUrl()) }
        }

    private fun sharesTitleId(ids: Map<String, String?>?, other: Map<String, String>?): Boolean {
        if (ids.isNullOrEmpty() || other.isNullOrEmpty()) return false
        return TITLE_PROVIDERS.any { provider ->
            val mine = other.entries.firstOrNull { it.key.equals(provider, true) }?.value
            val theirs = ids.entries.firstOrNull { it.key.equals(provider, true) }?.value
            !mine.isNullOrBlank() && mine == theirs
        }
    }

    override suspend fun getMovies(
        parentId: UUID?,
        sortBy: SortBy,
        sortDescending: Boolean,
        limit: Int?,
        startIndex: Int,
        searchTerm: String?,
        isPlayed: Boolean?,
        isFavorite: Boolean?,
        isLiked: Boolean?,
        fields: List<ItemFields>?,
    ): List<AfinityMovie> =
        getMoviesResult(
                parentId = parentId,
                sortBy = sortBy,
                sortDescending = sortDescending,
                limit = limit,
                startIndex = startIndex,
                searchTerm = searchTerm,
                isPlayed = isPlayed,
                isFavorite = isFavorite,
                isLiked = isLiked,
                fields = fields,
            )
            .getOrElse { e ->
                if (e !is NoActiveSessionException) Timber.e(e, "Failed to get movies")
                emptyList()
            }

    override suspend fun getMoviesResult(
        parentId: UUID?,
        sortBy: SortBy,
        sortDescending: Boolean,
        limit: Int?,
        startIndex: Int,
        searchTerm: String?,
        isPlayed: Boolean?,
        isFavorite: Boolean?,
        isLiked: Boolean?,
        fields: List<ItemFields>?,
    ): Result<List<AfinityMovie>> = apiInvoker.apiResult { apiClient, userId ->
        val filters = buildList { if (isLiked == true) add(ItemFilter.LIKES) }
        LibraryApi(apiClient)
            .getItems(
                userId = userId,
                parentId = parentId,
                includeItemTypes = listOf(BaseItemKind.MOVIE),
                recursive = true,
                limit = limit,
                startIndex = startIndex,
                searchTerm = searchTerm,
                sortBy = listOf(sortBy.toJellyfinSortBy()),
                sortOrder =
                    if (sortDescending) listOf(SortOrder.DESCENDING)
                    else listOf(SortOrder.ASCENDING),
                isPlayed = isPlayed,
                isFavorite = isFavorite,
                filters = filters.ifEmpty { null },
                fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                enableImages = true,
                enableUserData = true,
                enableTotalRecordCount = false,
                imageTypeLimit = 1,
            )
            .content
            .items
            .map { baseItem -> baseItem.toAfinityMovie(getBaseUrl()) }
    }

    override suspend fun getMoviesByGenre(
        genre: String,
        parentId: UUID?,
        limit: Int,
        shuffle: Boolean,
        fields: List<ItemFields>?,
    ): List<AfinityMovie> =
        apiCall(emptyList(), "Failed to get movies for genre: $genre") { apiClient, userId ->
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    parentId = parentId,
                    includeItemTypes = listOf(BaseItemKind.MOVIE),
                    recursive = true,
                    genres = listOf(genre),
                    limit = limit,
                    sortBy =
                        if (shuffle) listOf(ItemSortBy.RANDOM) else listOf(ItemSortBy.SORT_NAME),
                    fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                    enableImages = true,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                    imageTypeLimit = 1,
                )
                .content
                .items
                .map { baseItem -> baseItem.toAfinityMovie(getBaseUrl()) }
        }

    override suspend fun getShowsByGenre(
        genre: String,
        parentId: UUID?,
        limit: Int,
        shuffle: Boolean,
        fields: List<ItemFields>?,
    ): List<AfinityShow> =
        apiCall(emptyList(), "Failed to get shows for genre: $genre") { apiClient, userId ->
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    parentId = parentId,
                    includeItemTypes = listOf(BaseItemKind.SERIES),
                    recursive = true,
                    genres = listOf(genre),
                    limit = limit,
                    sortBy =
                        if (shuffle) listOf(ItemSortBy.RANDOM) else listOf(ItemSortBy.SORT_NAME),
                    fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                    enableImages = true,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                    imageTypeLimit = 1,
                )
                .content
                .items
                .map { baseItem -> baseItem.toAfinityShow(getBaseUrl()) }
        }

    override suspend fun getTopRatedByGenre(
        genre: String,
        type: GenreType,
        limit: Int,
    ): List<AfinityItem> =
        apiCall(emptyList(), "Failed to get top-rated items for genre: $genre") { apiClient, userId
            ->
            val includeTypes =
                when (type) {
                    GenreType.MOVIE -> listOf(BaseItemKind.MOVIE)
                    GenreType.SHOW -> listOf(BaseItemKind.SERIES)
                }
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    includeItemTypes = includeTypes,
                    recursive = true,
                    genres = listOf(genre),
                    limit = limit,
                    sortBy = listOf(ItemSortBy.COMMUNITY_RATING),
                    sortOrder = listOf(SortOrder.DESCENDING),
                    imageTypes = listOf(ImageType.BACKDROP),
                    fields = FieldSets.MEDIA_ITEM_CARDS,
                    enableImages = true,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                )
                .content
                .items
                .mapNotNull { it.toAfinityItem(getBaseUrl()) }
        }

    override suspend fun getTopRatedByStudio(studioName: String, limit: Int): List<AfinityItem> =
        apiCall(emptyList(), "Failed to get top-rated items for studio: $studioName") {
            apiClient,
            userId ->
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
                    recursive = true,
                    studios = listOf(studioName),
                    limit = limit,
                    sortBy = listOf(ItemSortBy.COMMUNITY_RATING),
                    sortOrder = listOf(SortOrder.DESCENDING),
                    imageTypes = listOf(ImageType.BACKDROP),
                    fields = FieldSets.MEDIA_ITEM_CARDS,
                    enableImages = true,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                )
                .content
                .items
                .mapNotNull { it.toAfinityItem(getBaseUrl()) }
        }

    override suspend fun getShows(
        parentId: UUID?,
        sortBy: SortBy,
        sortDescending: Boolean,
        limit: Int?,
        startIndex: Int,
        searchTerm: String?,
        isPlayed: Boolean?,
        isFavorite: Boolean?,
        isLiked: Boolean?,
        fields: List<ItemFields>?,
    ): List<AfinityShow> =
        getShowsResult(
                parentId = parentId,
                sortBy = sortBy,
                sortDescending = sortDescending,
                limit = limit,
                startIndex = startIndex,
                searchTerm = searchTerm,
                isPlayed = isPlayed,
                isFavorite = isFavorite,
                isLiked = isLiked,
                fields = fields,
            )
            .getOrElse { e ->
                if (e !is NoActiveSessionException) Timber.e(e, "Failed to get shows")
                emptyList()
            }

    override suspend fun getShowsResult(
        parentId: UUID?,
        sortBy: SortBy,
        sortDescending: Boolean,
        limit: Int?,
        startIndex: Int,
        searchTerm: String?,
        isPlayed: Boolean?,
        isFavorite: Boolean?,
        isLiked: Boolean?,
        fields: List<ItemFields>?,
    ): Result<List<AfinityShow>> = apiInvoker.apiResult { apiClient, userId ->
        val filters = buildList { if (isLiked == true) add(ItemFilter.LIKES) }
        LibraryApi(apiClient)
            .getItems(
                userId = userId,
                parentId = parentId,
                includeItemTypes = listOf(BaseItemKind.SERIES),
                recursive = true,
                collapseBoxSetItems = false,
                limit = limit,
                startIndex = startIndex,
                searchTerm = searchTerm,
                sortBy = listOf(sortBy.toJellyfinSortBy()),
                sortOrder =
                    if (sortDescending) listOf(SortOrder.DESCENDING)
                    else listOf(SortOrder.ASCENDING),
                isPlayed = isPlayed,
                isFavorite = isFavorite,
                filters = filters.ifEmpty { null },
                fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                enableImages = true,
                enableUserData = true,
                enableTotalRecordCount = false,
                imageTypeLimit = 1,
            )
            .content
            .items
            .map { baseItem -> baseItem.toAfinityShow(getBaseUrl()) }
    }

    override suspend fun getSeasons(
        seriesId: UUID,
        fields: List<ItemFields>?,
    ): List<AfinitySeason> =
        apiCall(emptyList(), "Failed to get seasons") { apiClient, userId ->
            ShowApi(apiClient)
                .getSeasons(
                    seriesId = seriesId,
                    userId = userId,
                    fields = fields ?: FieldSets.SEASON_DETAIL,
                    enableImages = true,
                    enableUserData = true,
                )
                .content
                .items
                .map { baseItem -> baseItem.toAfinitySeason(getBaseUrl()) }
        }

    override suspend fun getEpisodes(
        seasonId: UUID,
        seriesId: UUID?,
        fields: List<ItemFields>?,
        startIndex: Int,
        limit: Int?,
        imageTypes: List<ImageType>?,
    ): List<AfinityEpisode> =
        apiCall(emptyList(), "Failed to get episodes") { apiClient, userId ->
            val actualSeriesId =
                seriesId ?: getItem(seasonId)?.seriesId ?: return@apiCall emptyList()

            ShowApi(apiClient)
                .getEpisodes(
                    seriesId = actualSeriesId,
                    userId = userId,
                    seasonId = seasonId,
                    isMissing = null,
                    fields = fields ?: FieldSets.EPISODE_LIST,
                    enableImages = true,
                    imageTypeLimit = imageTypes?.let { 1 },
                    enableImageTypes = imageTypes,
                    enableUserData = true,
                    startIndex = startIndex.takeIf { it > 0 },
                    limit = limit,
                )
                .content
                .items
                .mapNotNull { baseItem -> baseItem.toAfinityEpisode(getBaseUrl()) }
                .distinctBy { it.id }
        }

    override suspend fun getSeriesEpisodes(
        seriesId: UUID,
        fields: List<ItemFields>?,
        limit: Int?,
        imageTypes: List<ImageType>?,
    ): List<AfinityEpisode> =
        apiCall(emptyList(), "Failed to get series episodes") { apiClient, userId ->
            ShowApi(apiClient)
                .getEpisodes(
                    seriesId = seriesId,
                    userId = userId,
                    isMissing = null,
                    fields = fields ?: FieldSets.EPISODE_LIST,
                    enableImages = true,
                    imageTypeLimit = imageTypes?.let { 1 },
                    enableImageTypes = imageTypes,
                    enableUserData = true,
                    limit = limit,
                )
                .content
                .items
                .mapNotNull { baseItem -> baseItem.toAfinityEpisode(getBaseUrl()) }
                .distinctBy { it.id }
        }

    override suspend fun getFavoriteMovies(fields: List<ItemFields>?): List<AfinityMovie> =
        apiCall(emptyList(), "Failed to get favorite movies") { apiClient, userId ->
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    includeItemTypes = listOf(BaseItemKind.MOVIE),
                    isFavorite = true,
                    recursive = true,
                    fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                    enableImages = true,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                    imageTypeLimit = 1,
                    sortBy = listOf(ItemSortBy.SORT_NAME),
                )
                .content
                .items
                .map { baseItem -> baseItem.toAfinityMovie(getBaseUrl()) }
        }

    override suspend fun getFavoriteShows(fields: List<ItemFields>?): List<AfinityShow> =
        apiCall(emptyList(), "Failed to get favorite shows") { apiClient, userId ->
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    includeItemTypes = listOf(BaseItemKind.SERIES),
                    isFavorite = true,
                    recursive = true,
                    fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                    enableImages = true,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                    imageTypeLimit = 1,
                    sortBy = listOf(ItemSortBy.SORT_NAME),
                )
                .content
                .items
                .map { baseItem -> baseItem.toAfinityShow(getBaseUrl()) }
        }

    override suspend fun getFavoriteEpisodes(fields: List<ItemFields>?): List<AfinityEpisode> =
        apiCall(emptyList(), "Failed to get favorite episodes") { apiClient, userId ->
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    includeItemTypes = listOf(BaseItemKind.EPISODE),
                    isFavorite = true,
                    recursive = true,
                    fields = fields ?: FieldSets.EPISODE_LIST,
                    enableImages = true,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                    imageTypeLimit = 1,
                    sortBy = listOf(ItemSortBy.SORT_NAME),
                )
                .content
                .items
                .mapNotNull { baseItem -> baseItem.toAfinityEpisode(getBaseUrl()) }
        }

    override suspend fun getFavoriteSeasons(fields: List<ItemFields>?): List<AfinitySeason> =
        apiCall(emptyList(), "Failed to get favorite seasons") { apiClient, userId ->
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    includeItemTypes = listOf(BaseItemKind.SEASON),
                    isFavorite = true,
                    recursive = true,
                    fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                    enableImages = true,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                    imageTypeLimit = 1,
                    sortBy = listOf(ItemSortBy.SORT_NAME),
                )
                .content
                .items
                .map { baseItem -> baseItem.toAfinitySeason(getBaseUrl()) }
        }

    override suspend fun getFavoriteBoxSets(fields: List<ItemFields>?): List<AfinityBoxSet> =
        apiCall(emptyList(), "Failed to get favorite box sets") { apiClient, userId ->
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    includeItemTypes = listOf(BaseItemKind.BOX_SET),
                    isFavorite = true,
                    recursive = true,
                    fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                    enableImages = true,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                    imageTypeLimit = 1,
                    sortBy = listOf(ItemSortBy.SORT_NAME),
                )
                .content
                .items
                .map { baseItem -> baseItem.toAfinityBoxSet(getBaseUrl()) }
        }

    override suspend fun getFavoriteMedia(fields: List<ItemFields>?): List<AfinityItem> =
        getFavoriteMediaResult(fields).getOrElse { e ->
            if (e !is NoActiveSessionException) Timber.e(e, "Failed to get favorite media")
            emptyList()
        }

    override suspend fun getFavoriteMediaResult(
        fields: List<ItemFields>?,
    ): Result<List<AfinityItem>> = apiInvoker.apiResult { apiClient, userId ->
        val baseUrl = getBaseUrl()
        LibraryApi(apiClient)
            .getItems(
                userId = userId,
                includeItemTypes =
                    listOf(
                            BaseItemKind.MOVIE,
                            BaseItemKind.SERIES,
                            BaseItemKind.SEASON,
                            BaseItemKind.EPISODE,
                            BaseItemKind.BOX_SET,
                            BaseItemKind.BOOK,
                            BaseItemKind.AUDIO_BOOK,
                            BaseItemKind.VIDEO,
                            BaseItemKind.MUSIC_VIDEO,
                            BaseItemKind.PHOTO,
                            BaseItemKind.PHOTO_ALBUM,
                        )
                        .supportedOnDevice(),
                isFavorite = true,
                recursive = true,
                fields = fields ?: FieldSets.FAVORITES_AND_WATCHLIST,
                enableImages = true,
                enableUserData = true,
                enableTotalRecordCount = false,
                imageTypeLimit = 1,
                sortBy = listOf(ItemSortBy.SORT_NAME),
            )
            .content
            .items
            .mapNotNull { baseItem -> baseItem.toAfinityItem(baseUrl) }
    }

    override suspend fun getFavoritesCountResult(): Result<Int> =
        apiInvoker.apiResult { apiClient, userId ->
            val items =
                LibraryApi(apiClient)
                    .getItems(
                        userId = userId,
                        includeItemTypes =
                            listOf(
                                    BaseItemKind.MOVIE,
                                    BaseItemKind.SERIES,
                                    BaseItemKind.SEASON,
                                    BaseItemKind.EPISODE,
                                    BaseItemKind.BOX_SET,
                                    BaseItemKind.BOOK,
                                    BaseItemKind.MUSIC_ALBUM,
                                    BaseItemKind.AUDIO,
                                    BaseItemKind.PLAYLIST,
                                )
                                .supportedOnDevice(),
                        isFavorite = true,
                        recursive = true,
                        limit = 0,
                        enableTotalRecordCount = true,
                        enableImages = false,
                        enableUserData = false,
                    )
                    .content
                    .totalRecordCount
            val artists =
                ArtistApi(apiClient)
                    .getAlbumArtists(
                        userId = userId,
                        filters = listOf(ItemFilter.IS_FAVORITE),
                        limit = 0,
                        enableTotalRecordCount = true,
                    )
                    .content
                    .totalRecordCount
            val people =
                PersonApi(apiClient)
                    .getPersons(
                        userId = userId,
                        isFavorite = true,
                        enableImages = false,
                        enableUserData = false,
                    )
                    .content
                    .items
                    .size
            items + artists + people
        }

    override suspend fun findPersonImage(name: String): AfinityPersonImage? =
        apiCall(null, "Failed to find person $name") { apiClient, userId ->
            val person =
                PersonApi(apiClient)
                    .getPersons(
                        userId = userId,
                        searchTerm = name,
                        limit = PERSON_SEARCH_LIMIT,
                        enableImages = true,
                        enableUserData = false,
                        imageTypeLimit = 1,
                    )
                    .content
                    .items
                    .firstOrNull {
                        it.name.equals(name, ignoreCase = true) &&
                            it.imageTags?.get(ImageType.PRIMARY) != null
                    } ?: return@apiCall null
            val tag = person.imageTags?.get(ImageType.PRIMARY) ?: return@apiCall null
            AfinityPersonImage(
                uri =
                    getImageBase()
                        .toUri()
                        .buildUpon()
                        .appendEncodedPath("Items/${person.id}/Images/Primary")
                        .appendQueryParameter("tag", tag)
                        .build(),
                blurHash = person.imageBlurHashes?.get(ImageType.PRIMARY)?.get(tag),
            )
        }

    override suspend fun getFavoritePeople(fields: List<ItemFields>?): List<AfinityPersonDetail> =
        apiCall(emptyList(), "Failed to get favorite people") { apiClient, userId ->
            PersonApi(apiClient)
                .getPersons(
                    userId = userId,
                    isFavorite = true,
                    fields = fields ?: listOf(ItemFields.PRIMARY_IMAGE_ASPECT_RATIO),
                    enableImages = true,
                    enableUserData = true,
                    imageTypeLimit = 1,
                )
                .content
                .items
                .map { baseItem -> baseItem.toAfinityPersonDetail(getBaseUrl()) }
        }

    override suspend fun getFavoritePeopleIdsResult(role: PersonRoleFilter): Result<Set<UUID>> =
        apiInvoker.apiResult { apiClient, userId ->
            PersonApi(apiClient)
                .getPersons(
                    userId = userId,
                    isFavorite = true,
                    personTypes = listOf(role.serialName),
                    enableImages = false,
                    enableUserData = false,
                )
                .content
                .items
                .mapTo(HashSet()) { it.id }
        }

    override suspend fun getNextUp(
        seriesId: UUID?,
        limit: Int,
        fields: List<ItemFields>?,
        enableResumable: Boolean,
    ): List<AfinityEpisode> =
        apiCall(emptyList(), "Failed to get next up") { apiClient, userId ->
            val sessionKeyAtStart = currentSessionKey()
            val nextUpItems =
                ShowApi(apiClient)
                    .getNextUp(
                        userId = userId,
                        seriesId = seriesId,
                        limit = limit,
                        fields = fields ?: FieldSets.NEXT_UP,
                        enableResumable = enableResumable,
                        enableImages = true,
                        enableUserData = true,
                        enableTotalRecordCount = false,
                        imageTypeLimit = 1,
                        enableImageTypes = CARD_IMAGE_TYPES,
                    )
                    .content
                    .items
                    .mapNotNull { baseItem -> baseItem.toAfinityEpisode(getBaseUrl()) }

            if (seriesId == null && currentSessionKey() == sessionKeyAtStart) {
                _nextUp.value = nextUpItems
            }

            nextUpItems
        }

    override suspend fun getUpcomingEpisodes(
        limit: Int,
        fields: List<ItemFields>?,
    ): List<AfinityEpisode> =
        apiCall(emptyList(), "Failed to get upcoming episodes") { apiClient, userId ->
            val now = LocalDateTime.now()
            ShowApi(apiClient)
                .getUpcomingEpisodes(
                    userId = userId,
                    limit = limit,
                    fields = fields ?: (FieldSets.EPISODE_LIST + ItemFields.MEDIA_SOURCES),
                    enableImages = true,
                    enableUserData = true,
                )
                .content
                .items
                .mapNotNull { baseItem -> baseItem.toAfinityEpisode(getBaseUrl()) }
                .filter { episode ->
                    episode.premiereDate?.isAfter(now) == true &&
                        (episode.missing || episode.sources.isEmpty())
                }
                .distinctBy { episode ->
                    "${episode.seriesName}_${episode.parentIndexNumber}_${episode.indexNumber}"
                }
        }

    override suspend fun getThemeSong(itemId: UUID): ThemeSongLookup? =
        apiCall(null, "Failed to get theme song for item: $itemId") { apiClient, userId ->
            val result =
                LibraryApi(apiClient)
                    .getThemeSongs(itemId = itemId, userId = userId, inheritFromParent = true)
                    .content
            ThemeSongLookup(
                song = result.items.randomOrNull()?.let { ThemeSong(it.id, result.ownerId) },
                ownerId = result.ownerId,
            )
        }

    override suspend fun getSpecialFeatures(itemId: UUID, userId: UUID): List<AfinityItem> =
        apiCall(emptyList(), "Failed to get special features for item: $itemId") { apiClient, _ ->
            LibraryApi(apiClient)
                .getSpecialFeatures(itemId = itemId, userId = userId)
                .content
                .mapNotNull { baseItem ->
                    when (baseItem.type) {
                        BaseItemKind.EPISODE -> baseItem.toAfinityEpisode(getBaseUrl())
                        BaseItemKind.MOVIE -> baseItem.toAfinityMovie(getBaseUrl())
                        BaseItemKind.VIDEO -> baseItem.toAfinityVideo(getBaseUrl())
                        else -> {
                            Timber.d("Unsupported special feature type: ${baseItem.type}")
                            null
                        }
                    }
                }
        }

    override suspend fun getLocalTrailers(itemId: UUID): List<AfinityVideo> =
        apiCall(emptyList(), "Failed to get local trailers for item: $itemId") { apiClient, userId
            ->
            LibraryApi(apiClient).getLocalTrailers(itemId = itemId, userId = userId).content.map {
                it.toAfinityVideo(getBaseUrl())
            }
        }

    override suspend fun getMusicVideos(
        artistIds: List<UUID>,
        genreIds: List<UUID>,
        studioIds: List<UUID>,
        personIds: List<UUID>,
        genres: List<String>,
        studios: List<String>,
        limit: Int?,
    ): List<AfinityMusicVideo> {
        val knownLibraries = _libraries.value.ifEmpty { getLibraries() }
        if (knownLibraries.none { it.type == CollectionType.MusicVideos }) return emptyList()
        return apiCall(emptyList(), "Failed to get music videos") { apiClient, userId ->
            val baseUrl = getBaseUrl()
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    includeItemTypes = listOf(BaseItemKind.MUSIC_VIDEO),
                    artistIds = artistIds.ifEmpty { null },
                    genreIds = genreIds.ifEmpty { null },
                    studioIds = studioIds.ifEmpty { null },
                    personIds = personIds.ifEmpty { null },
                    genres = genres.ifEmpty { null },
                    studios = studios.ifEmpty { null },
                    sortBy = listOf(ItemSortBy.SORT_NAME),
                    limit = limit,
                    fields = FieldSets.MUSIC_VIDEO_GRID,
                    recursive = true,
                    enableUserData = true,
                    enableImages = true,
                    imageTypeLimit = 1,
                    enableTotalRecordCount = false,
                )
                .content
                .items
                .filter { it.type == BaseItemKind.MUSIC_VIDEO }
                .map { it.toAfinityMusicVideo(baseUrl) }
        }
    }

    override suspend fun searchItems(
        query: String,
        limit: Int,
        includeItemTypes: List<String>,
        fields: List<ItemFields>?,
    ): List<AfinityItem> =
        apiCall(emptyList(), "Failed to search items") { apiClient, userId ->
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    searchTerm = query,
                    limit = limit,
                    includeItemTypes =
                        includeItemTypes
                            .mapNotNull {
                                try {
                                    BaseItemKind.valueOf(it.uppercase())
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    null
                                }
                            }
                            .ifEmpty { null },
                    fields = fields ?: FieldSets.SEARCH_RESULTS,
                    enableImages = true,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                )
                .content
                .items
                .mapNotNull { baseItem -> baseItem.toAfinityItem(getBaseUrl()) }
        }

    override suspend fun getPerson(personId: UUID): AfinityPersonDetail? =
        getPersonResult(personId).getOrElse { e ->
            if (e !is NoActiveSessionException) {
                Timber.e(e, "Failed to get person details for ID: $personId")
            }
            null
        }

    override suspend fun getPersonResult(personId: UUID): Result<AfinityPersonDetail?> =
        apiInvoker.apiResult { apiClient, userId ->
            LibraryApi(apiClient)
                .getItem(itemId = personId, userId = userId)
                .content
                .toAfinityPersonDetail(getBaseUrl())
        }

    override suspend fun getPersonWithoutRefresh(
        personId: UUID,
        fields: List<ItemFields>?,
    ): AfinityPersonDetail? =
        apiCall(null, "Failed to get stored person for ID: $personId") { apiClient, userId ->
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    ids = listOf(personId),
                    fields = fields ?: FieldSets.PERSON_DETAIL,
                    enableImages = true,
                    enableUserData = true,
                    imageTypeLimit = 1,
                    enableTotalRecordCount = false,
                    limit = 1,
                )
                .content
                .items
                .firstOrNull()
                ?.toAfinityPersonDetail(getBaseUrl())
        }

    override suspend fun getPersonItems(
        personId: UUID,
        includeItemTypes: List<String>,
        fields: List<ItemFields>?,
        personTypes: List<String>,
    ): List<AfinityItem> =
        apiCall(emptyList(), "Failed to get person items for ID: $personId") { apiClient, userId ->
            LibraryApi(apiClient)
                .getItems(
                    userId = userId,
                    personIds = listOf(personId),
                    personTypes = personTypes.ifEmpty { null },
                    includeItemTypes =
                        includeItemTypes
                            .mapNotNull {
                                try {
                                    BaseItemKind.valueOf(it.uppercase())
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    null
                                }
                            }
                            .supportedOnDevice()
                            .ifEmpty { null },
                    fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                    enableImages = true,
                    imageTypeLimit = 1,
                    enableImageTypes = CARD_IMAGE_TYPES,
                    enableUserData = true,
                    recursive = true,
                    limit = 150,
                    enableTotalRecordCount = false,
                )
                .content
                .items
                .mapNotNull { baseItem -> baseItem.toAfinityItem(getBaseUrl()) }
        }

    override suspend fun getSimilarMovies(
        movieId: UUID,
        limit: Int,
        fields: List<ItemFields>?,
    ): List<AfinityMovie> =
        apiCall(emptyList(), "Failed to get similar movies for ID: $movieId") { apiClient, userId ->
            LibraryApi(apiClient)
                .getSimilarItems(
                    itemId = movieId,
                    userId = userId,
                    limit = limit,
                    fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                )
                .content
                .items
                .filter { it.id != movieId && it.type == BaseItemKind.MOVIE }
                .map { baseItem -> baseItem.toAfinityMovie(getBaseUrl()) }
        }

    override suspend fun getMovieRecommendations(
        parentId: UUID?,
        categoryLimit: Int,
        itemLimit: Int,
        fields: List<ItemFields>?,
    ): List<AfinityItem> =
        apiCall(emptyList(), "Failed to get movie recommendations") { apiClient, userId ->
            MovieApi(apiClient)
                .getMovieRecommendations(
                    userId = userId,
                    parentId = parentId,
                    fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                    categoryLimit = categoryLimit,
                    itemLimit = itemLimit,
                )
                .content
                .flatMap { it.items.orEmpty() }
                .distinctBy { it.id }
                .mapNotNull { baseItem -> baseItem.toAfinityItem(getBaseUrl()) }
        }

    override suspend fun getParentalRatings(): List<ParentalRating> =
        apiCall(emptyList(), "Failed to get parental ratings") { apiClient, _ ->
            LocalizationApi(apiClient).getParentalRatings().content
        }

    override suspend fun getTrickplayLocalDir(itemId: UUID, mediaSourceId: String?): File? =
        withContext(Dispatchers.IO) {
            try {
                val download = databaseRepository.getDownloadByItemId(itemId)
                val playingSourceId = mediaSourceId?.removeSuffix(LOCAL_SOURCE_SUFFIX)
                if (
                    download != null &&
                        playingSourceId != null &&
                        download.sourceId.removeSuffix(LOCAL_SOURCE_SUFFIX) != playingSourceId
                ) {
                    return@withContext null
                }
                val volumeId =
                    download?.storageVolumeId ?: StorageLocationProvider.PRIMARY_VOLUME_ID
                val baseDir =
                    storageLocationProvider.resolveBaseDir(volumeId)
                        ?: storageLocationProvider.primaryBaseDir()
                File(File(baseDir, download?.folderPath ?: itemId.toString()), "trickplay").takeIf {
                    it.isDirectory
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to resolve local trickplay directory for $itemId")
                null
            }
        }

    override suspend fun getTrickplayTile(
        itemId: UUID,
        mediaSourceId: String?,
        width: Int,
        index: Int,
        localDir: File?,
    ): ByteArray? =
        withContext(Dispatchers.IO) {
            if (localDir != null) {
                try {
                    val file = File(localDir, "$width/$index.jpg")
                    if (file.isFile) return@withContext file.readBytes()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to read local trickplay tile $width/$index")
                }
            }

            try {
                val apiClient = sessionManager.getCurrentApiClient() ?: return@withContext null
                TrickPlayApi(apiClient)
                    .getTrickplayTileImage(
                        itemId = itemId,
                        width = width,
                        index = index,
                        mediaSourceId =
                            mediaSourceId?.removeSuffix(LOCAL_SOURCE_SUFFIX)?.toUUIDOrNull(),
                    )
                    .content
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to get trickplay tile $width/$index for $itemId")
                null
            }
        }

    override suspend fun getGenresResult(
        parentId: UUID?,
        limit: Int?,
        includeItemTypes: List<String>,
    ): Result<List<String>> =
        getGenreCountsResult(parentId, limit, includeItemTypes).map { genres ->
            genres.map { it.name }
        }

    override suspend fun getGenreCountsResult(
        parentId: UUID?,
        limit: Int?,
        includeItemTypes: List<String>,
    ): Result<List<GenreCount>> = apiInvoker.apiResult { apiClient, userId ->
        val requestedTypes = includeItemTypes.mapNotNull {
            try {
                BaseItemKind.valueOf(it.uppercase())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
        val itemTypes = requestedTypes.supportedOnDevice()
        if (itemTypes.isEmpty() && requestedTypes.isNotEmpty()) return@apiResult emptyList()

        GenreApi(apiClient)
            .getGenres(
                userId = userId,
                parentId = parentId,
                limit = limit,
                sortBy = listOf(ItemSortBy.SORT_NAME),
                sortOrder = listOf(SortOrder.ASCENDING),
                enableImages = false,
                enableTotalRecordCount = false,
                includeItemTypes = itemTypes.ifEmpty { null },
            )
            .content
            .items
            .mapNotNull { genreDto ->
                genreDto.name
                    ?.takeIf { it.isNotBlank() }
                    ?.let { GenreCount(name = it, titles = genreDto.titleCount()) }
            }
    }

    private fun BaseItemDto.titleCount(): Int {
        val moviesAndShows = (movieCount ?: 0) + (seriesCount ?: 0)
        return if (moviesAndShows > 0) moviesAndShows else childCount ?: 0
    }

    override suspend fun getStudios(
        includeItemTypes: List<String>,
        parentId: UUID?,
        limit: Int?,
        requireImages: Boolean,
        minItemCount: Int,
    ): List<AfinityStudio> =
        getStudiosResult(includeItemTypes, parentId, limit, requireImages, minItemCount)
            .getOrElse { e ->
                if (e !is NoActiveSessionException) Timber.e(e, "Failed to get studios")
                emptyList()
            }

    override suspend fun getStudiosResult(
        includeItemTypes: List<String>,
        parentId: UUID?,
        limit: Int?,
        requireImages: Boolean,
        minItemCount: Int,
    ): Result<List<AfinityStudio>> = apiInvoker.apiResult { apiClient, userId ->
        val response =
            StudioApi(apiClient)
                .getStudios(
                    userId = userId,
                    parentId = parentId,
                    includeItemTypes =
                        includeItemTypes
                            .mapNotNull {
                                try {
                                    BaseItemKind.valueOf(it.uppercase())
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Timber.w("Unknown item type dropped from studio query: $it")
                                    null
                                }
                            }
                            .ifEmpty { null },
                    enableImages = true,
                    imageTypeLimit = 1,
                    enableImageTypes = listOf(ImageType.THUMB),
                    enableTotalRecordCount = false,
                )

        Timber.d("Fetched ${response.content.items.size} studios server-wide")

        response.content.items
            .mapNotNull { studioDto ->
                val id: UUID = studioDto.id
                val name = studioDto.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val childCount = studioDto.childCount ?: 0
                val thumbImageUrl =
                    studioDto.imageTags?.get(ImageType.THUMB)?.let { tag ->
                        getImageBase()
                            .toUri()
                            .buildUpon()
                            .appendEncodedPath("Items/$id/Images/Thumb")
                            .appendQueryParameter("tag", tag)
                            .build()
                            .toString()
                    }
                AfinityStudio(
                    id = id,
                    name = name,
                    primaryImageUrl = thumbImageUrl,
                    itemCount = childCount,
                )
            }
            .filter {
                it.itemCount >= minItemCount && (!requireImages || it.primaryImageUrl != null)
            }
            .sortedByDescending { it.itemCount }
            .take(limit ?: 15)
            .also { Timber.d("Returning ${it.size} studios after filtering") }
    }

    override suspend fun getBoxSetsForSpotlight(
        minChildCount: Int,
        maxBoxSets: Int,
    ): List<Pair<AfinityBoxSet, List<AfinityItem>>> =
        apiCall(emptyList(), "Failed to get boxsets for spotlight") { apiClient, userId ->
            val libraryApi = LibraryApi(apiClient)
            val baseUrl = getBaseUrl()

            val boxSetsResponse =
                libraryApi.getItems(
                    userId = userId,
                    includeItemTypes = listOf(BaseItemKind.BOX_SET),
                    recursive = true,
                    fields = FieldSets.MEDIA_ITEM_CARDS,
                    enableImages = true,
                    enableUserData = false,
                    enableTotalRecordCount = false,
                )

            val qualifying =
                boxSetsResponse.content.items
                    .filter { (it.childCount ?: 0) >= minChildCount }
                    .shuffled()
                    .take(maxBoxSets)

            Timber.d(
                "BoxSet spotlight: ${qualifying.size} qualifying sets (min $minChildCount children)",
            )

            val semaphore = Semaphore(5)
            coroutineScope {
                qualifying
                    .map { boxSetDto ->
                        async {
                            semaphore.withPermit {
                                try {
                                    val childrenResponse =
                                        libraryApi.getItems(
                                            userId = userId,
                                            parentId = boxSetDto.id,
                                            recursive = false,
                                            fields = FieldSets.MEDIA_ITEM_CARDS,
                                            enableImages = true,
                                            enableUserData = false,
                                            sortBy = listOf(ItemSortBy.PRODUCTION_YEAR),
                                            enableTotalRecordCount = false,
                                        )
                                    val children =
                                        childrenResponse.content.items.mapNotNull {
                                            it.toAfinityItem(baseUrl)
                                        }
                                    if (children.size >= minChildCount) {
                                        boxSetDto.toAfinityBoxSet(baseUrl) to children
                                    } else {
                                        null
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Timber.w(
                                        e,
                                        "Failed to fetch children for BoxSet spotlight: ${boxSetDto.name}",
                                    )
                                    null
                                }
                            }
                        }
                    }
                    .awaitAll()
                    .filterNotNull()
            }
        }

    override suspend fun getBoxSetsContaining(
        itemId: UUID,
        fields: List<ItemFields>?,
    ): List<AfinityBoxSet> =
        apiCall(emptyList(), "Failed to get BoxSets containing item $itemId") { apiClient, userId ->
            LibraryApi(apiClient)
                .getItemCollections(
                    itemId = itemId,
                    userId = userId,
                    fields = fields ?: FieldSets.MEDIA_ITEM_CARDS,
                )
                .content
                .items
                .map { boxSetDto -> boxSetDto.toAfinityBoxSet(getBaseUrl()) }
        }

    override suspend fun getBoxSetChildrenResult(
        boxSetId: UUID,
        limit: Int,
        fields: List<ItemFields>,
    ): Result<List<BaseItemDto>> = apiInvoker.apiResult { apiClient, userId ->
        LibraryApi(apiClient)
            .getItems(
                userId = userId,
                parentId = boxSetId,
                limit = limit,
                isMissing = false,
                fields = fields,
                enableImages = true,
                enableUserData = true,
                enableTotalRecordCount = false,
            )
            .content
            .items
            .filter { deviceFeatures.books || it.type != BaseItemKind.BOOK }
    }

    override suspend fun getBoxSetPlaybackItemsResult(boxSetId: UUID): Result<List<AfinityItem>> =
        apiInvoker.apiResult { apiClient, userId ->
            val baseUrl = getBaseUrl()
            val children =
                LibraryApi(apiClient)
                    .getItems(
                        userId = userId,
                        parentId = boxSetId,
                        includeItemTypes =
                            listOf(
                                BaseItemKind.MOVIE,
                                BaseItemKind.SERIES,
                                BaseItemKind.SEASON,
                                BaseItemKind.EPISODE,
                            ),
                        sortBy = listOf(ItemSortBy.PREMIERE_DATE),
                        sortOrder = listOf(SortOrder.ASCENDING),
                        isMissing = false,
                        fields = emptyList(),
                        enableImages = true,
                        imageTypeLimit = 1,
                        enableImageTypes = BOX_SET_QUEUE_IMAGE_TYPES,
                        enableUserData = true,
                        enableTotalRecordCount = false,
                    )
                    .content
                    .items
                    .mapNotNull { it.toAfinityItem(baseUrl) }
            val semaphore = Semaphore(4)
            coroutineScope {
                children
                    .map { child ->
                        async {
                            when (child) {
                                is AfinityMovie,
                                is AfinityEpisode -> listOf(child)
                                is AfinityShow ->
                                    semaphore.withPermit {
                                        getSeriesEpisodes(
                                            child.id,
                                            fields = emptyList(),
                                            imageTypes = BOX_SET_QUEUE_IMAGE_TYPES,
                                        )
                                    }
                                is AfinitySeason ->
                                    semaphore.withPermit {
                                        getEpisodes(
                                            child.id,
                                            child.seriesId,
                                            fields = emptyList(),
                                            imageTypes = BOX_SET_QUEUE_IMAGE_TYPES,
                                        )
                                    }
                                else -> emptyList()
                            }
                        }
                    }
                    .awaitAll()
            }
                .flatten()
                .filterNot { it is AfinityEpisode && it.missing }
                .distinctBy { it.id }
        }

    override fun getLibrariesFlow(): Flow<List<AfinityCollection>> = libraries

    override fun getContinueWatchingFlow(): Flow<List<AfinityItem>> = continueWatching

    override fun getNextUpFlow(): Flow<List<AfinityEpisode>> = nextUp

    private fun SortBy.toJellyfinSortBy(itemTypes: List<BaseItemKind> = emptyList()): ItemSortBy {
        return when (this) {
            SortBy.NAME -> ItemSortBy.SORT_NAME
            SortBy.IMDB_RATING -> ItemSortBy.COMMUNITY_RATING
            SortBy.CRITIC_RATING -> ItemSortBy.CRITIC_RATING
            SortBy.PARENTAL_RATING -> ItemSortBy.OFFICIAL_RATING
            SortBy.DATE_ADDED -> ItemSortBy.DATE_CREATED
            SortBy.DATE_PLAYED ->
                if (itemTypes.singleOrNull() == BaseItemKind.SERIES) ItemSortBy.SERIES_DATE_PLAYED
                else ItemSortBy.DATE_PLAYED
            SortBy.RELEASE_DATE -> ItemSortBy.PREMIERE_DATE
            SortBy.SERIES_DATE_PLAYED -> ItemSortBy.SERIES_DATE_PLAYED
            SortBy.DATE_LAST_CONTENT_ADDED -> ItemSortBy.DATE_LAST_CONTENT_ADDED
            SortBy.SERIES_NUMBER -> ItemSortBy.INDEX_NUMBER
            SortBy.PLAY_COUNT -> ItemSortBy.PLAY_COUNT
            SortBy.RUNTIME -> ItemSortBy.RUNTIME
            SortBy.RANDOM -> ItemSortBy.RANDOM
        }
    }

    override suspend fun getMdbListRatings(tmdbId: String, isMovie: Boolean): MdbListRatingsResult =
        withContext(Dispatchers.IO) {
            try {
                val serverId =
                    sessionManager.currentSession.value?.serverId
                        ?: return@withContext MdbListRatingsResult()
                val userId =
                    sessionManager.currentSession.value?.userId?.toString()
                        ?: return@withContext MdbListRatingsResult()

                val apiKey = securePreferencesRepository.getMdbListApiKey(serverId, userId)
                if (apiKey.isNullOrBlank()) {
                    return@withContext MdbListRatingsResult()
                }

                val type = if (isMovie) "movie" else "show"
                val result = mdbListApiService.getRatings(type, tmdbId, apiKey)
                val keywords =
                    (result.keywords + result.keyword).map { it.name.lowercase() }.toSet()

                MdbListRatingsResult(
                    ratings = result.ratings,
                    badges =
                        MdbListRatingBadges(
                            certifiedFresh = "certified-fresh" in keywords,
                            verifiedHot = "certified-hot" in keywords || "verified-hot" in keywords,
                        ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get MDBList ratings for TMDB ID: $tmdbId")
                MdbListRatingsResult()
            }
        }

    override suspend fun getOmdbDetails(imdbId: String): OmdbApiResult? =
        withContext(Dispatchers.IO) {
            try {
                val serverId =
                    sessionManager.currentSession.value?.serverId ?: return@withContext null
                val userId =
                    sessionManager.currentSession.value?.userId?.toString()
                        ?: return@withContext null
                val apiKey = securePreferencesRepository.getOmdbApiKey(serverId, userId)

                if (apiKey.isNullOrBlank()) {
                    return@withContext null
                }

                val result = omdbApiService.getTitleDetails(imdbId = imdbId, apiKey = apiKey)

                if (result.response == "True") {
                    result
                } else {
                    Timber.w("OMDb API Error: ${result.error}")
                    null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get OMDb details for IMDb ID: $imdbId")
                null
            }
        }

    private suspend fun episodesForSelection(
        seriesId: UUID,
        seasonId: UUID? = null,
    ): List<AfinityEpisode> =
        apiCall(emptyList(), "Failed to scan episodes for series $seriesId") { apiClient, userId ->
            ShowApi(apiClient)
                .getEpisodes(
                    seriesId = seriesId,
                    userId = userId,
                    seasonId = seasonId,
                    isMissing = false,
                    fields = emptyList(),
                    enableImages = false,
                    enableUserData = true,
                    sortBy = ItemSortBy.SORT_NAME,
                )
                .content
                .items
                .mapNotNull { baseItem -> baseItem.toAfinityEpisode(getBaseUrl()) }
                .distinctBy { it.id }
        }

    private suspend fun withPlaybackSources(episode: AfinityEpisode): AfinityEpisode =
        try {
            getItem(episode.id, fields = FieldSets.PLAYABLE_EPISODE)?.toAfinityEpisode(getBaseUrl())
                ?: episode
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to hydrate playback sources for episode ${episode.id}")
            episode
        }

    override suspend fun getEpisodeToPlay(seriesId: UUID): AfinityEpisode? {
        return try {
            Timber.d("Getting episode to play for series: $seriesId")
            try {
                val nextUpEpisodes =
                    getNextUp(
                        seriesId = seriesId,
                        limit = 1,
                        fields = FieldSets.PLAYABLE_EPISODE,
                        enableResumable = true,
                    )
                val playableNextUp = nextUpEpisodes.filter {
                    !it.missing && it.parentIndexNumber != 0
                }
                if (playableNextUp.isNotEmpty()) {
                    Timber.d("Found NextUp episode: ${playableNextUp.first().name}")
                    return playableNextUp.first()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "NextUp API failed")
            }
            Timber.d("Fallback to manual logic")
            val episodesBySeason =
                episodesForSelection(seriesId)
                    .groupBy { it.parentIndexNumber }
                    .toSortedMap(compareBy({ it == 0 }, { it }))
                    .mapValues { (_, episodes) -> episodes.sortedBy { it.indexNumber } }

            var firstEpisodeOfSeries: AfinityEpisode? = null
            for ((_, episodes) in episodesBySeason) {
                if (episodes.isEmpty()) continue
                if (firstEpisodeOfSeries == null) firstEpisodeOfSeries = episodes.firstOrNull()
                val nextEpisode = episodes.firstOrNull { !it.played }
                if (nextEpisode != null) return withPlaybackSources(nextEpisode)
            }
            return firstEpisodeOfSeries?.let { withPlaybackSources(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to determine episode to play for series: $seriesId")
            null
        }
    }

    override suspend fun getEpisodeToPlayForSeason(
        seasonId: UUID,
        seriesId: UUID,
    ): AfinityEpisode? {
        return try {
            Timber.d("Getting episode to play for season: $seasonId")
            val playableEpisodes = episodesForSelection(seriesId, seasonId).filter { !it.missing }
            if (playableEpisodes.isEmpty()) return null

            val pick = playableEpisodes.firstOrNull { !it.played } ?: playableEpisodes.first()
            withPlaybackSources(pick)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to determine episode to play for season: $seasonId")
            null
        }
    }

    override suspend fun getSeriesNextEpisode(seriesId: UUID): AfinityEpisode? {
        return try {
            getNextUp(seriesId, limit = 1).firstOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to get next episode for series: $seriesId")
            null
        }
    }
}

private val BOX_SET_QUEUE_IMAGE_TYPES = listOf(ImageType.PRIMARY, ImageType.THUMB, ImageType.LOGO)
