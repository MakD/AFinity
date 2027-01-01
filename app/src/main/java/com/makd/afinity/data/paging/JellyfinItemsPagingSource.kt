package com.makd.afinity.data.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.makd.afinity.data.models.common.CollectionType
import com.makd.afinity.data.models.common.SortBy
import com.makd.afinity.data.models.extensions.toAfinityItem
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.ItemFilterCriteria
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.data.models.media.toItemFilterCriteria
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.media.MediaRepository
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaDuration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jellyfin.sdk.model.api.ItemFields
import timber.log.Timber

class JellyfinItemsPagingSource(
    private val mediaRepository: MediaRepository,
    private val parentId: UUID?,
    private val libraryType: CollectionType,
    private val sortBy: SortBy,
    private val sortDescending: Boolean,
    private val filters: LibraryFilters,
    private val baseUrl: String,
    private val nameStartsWith: String? = null,
    private val nameLessThan: String? = null,
    private val studioNames: List<String> = emptyList(),
    private val includeItemTypes: List<String>? = null,
    private val recursive: Boolean = true,
    private val randomOrder: RandomOrder? = null,
    private val placeholders: Boolean = false,
) : PagingSource<Int, AfinityItem>() {

    companion object {
        const val PAGE_SIZE = 50
        const val REFRESH_SIZE = 150
        private val CHANGE_CHECK_MARGIN = 10.minutes
        private val GRID_IMAGE_TYPES = listOf("Primary", "Backdrop", "Thumb", "Logo")
    }

    private val shuffledIdsMutex = Mutex()
    private var shuffledIds: List<UUID>? = null

    @Volatile private var loadedAt: Instant? = null
    @Volatile private var loadedTotal: Int? = null

    override val jumpingSupported: Boolean
        get() = placeholders

    private fun includeTypes(): List<String> =
        includeItemTypes?.takeIf { it.isNotEmpty() }
            ?: when (libraryType) {
                CollectionType.TvShows -> listOf("SERIES")
                CollectionType.Movies -> listOf("MOVIE")
                CollectionType.BoxSets -> listOf("BOX_SET")
                CollectionType.Playlists -> listOf("PLAYLIST")
                CollectionType.Books -> listOf("BOOK")
                CollectionType.MusicVideos -> listOf("MUSIC_VIDEO")
                CollectionType.HomeVideos,
                CollectionType.Photos -> listOf("PHOTO", "VIDEO")
                else -> listOf("MOVIE", "SERIES", "BOX_SET", "FOLDER")
            }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, AfinityItem> {
        return try {
            val key = params.key ?: 0
            val isRefresh = params is LoadParams.Refresh
            val from =
                if (params is LoadParams.Prepend) (key - params.loadSize).coerceAtLeast(0)
                else key.coerceAtLeast(0)
            val limit = if (params is LoadParams.Prepend) key - from else params.loadSize

            val includeTypes = includeTypes()
            val criteria = filters.toItemFilterCriteria(studioNames)
            val fields =
                when {
                    includeTypes.any { it == "PHOTO" || it == "PHOTO_ALBUM" } ->
                        FieldSets.PHOTO_GRID
                    libraryType == CollectionType.Playlists -> FieldSets.PLAYLIST_GRID
                    libraryType == CollectionType.Books -> FieldSets.BOOK_GRID
                    libraryType == CollectionType.MusicVideos -> FieldSets.MUSIC_VIDEO_GRID
                    else -> null
                }

            if (randomOrder != null) {
                return loadShuffledPage(
                    from,
                    limit,
                    isRefresh,
                    randomOrder,
                    includeTypes,
                    criteria,
                    fields,
                )
            }

            val requestedAt = Instant.now()
            var start = from
            var response = fetchPage(start, limit, isRefresh, includeTypes, criteria, fields)
            if (isRefresh && response.items.isEmpty() && start > 0) {
                start = (response.totalRecordCount - limit).coerceAtLeast(0)
                response = fetchPage(start, limit, isRefresh, includeTypes, criteria, fields)
            }

            val total = if (isRefresh) response.totalRecordCount else null
            if (isRefresh) {
                loadedAt = requestedAt
                loadedTotal = total
            }

            Timber.d(
                "PagingSource load: ${params::class.simpleName} from=$start limit=$limit " +
                    "got=${response.items.size} total=$total nameStartsWith='$nameStartsWith' " +
                    "nameLessThan='$nameLessThan'",
            )

            page(
                items = response.items.mapNotNull { it.toAfinityItem(baseUrl) },
                from = start,
                fetched = response.items.size,
                requested = limit,
                total = total,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load page")
            LoadResult.Error(e)
        }
    }

    private suspend fun fetchPage(
        from: Int,
        limit: Int,
        withTotal: Boolean,
        includeTypes: List<String>,
        criteria: ItemFilterCriteria,
        fields: List<ItemFields>?,
    ) =
        mediaRepository
            .getItemsResult(
                parentId = parentId,
                sortBy = sortBy,
                sortDescending = sortDescending,
                limit = limit,
                startIndex = from,
                includeItemTypes = includeTypes,
                nameStartsWith = nameStartsWith,
                nameLessThan = nameLessThan,
                recursive = recursive,
                criteria = criteria,
                fields = fields,
                enableTotalRecordCount = withTotal,
                enableImageTypes = GRID_IMAGE_TYPES,
            )
            .getOrThrow()

    private fun page(
        items: List<AfinityItem>,
        from: Int,
        fetched: Int,
        requested: Int,
        total: Int?,
    ): LoadResult.Page<Int, AfinityItem> {
        val end = from + fetched
        val reachedEnd = fetched < requested || (total != null && end >= total)
        val prevKey = from.takeIf { it > 0 }
        val nextKey = end.takeUnless { reachedEnd }
        return if (total != null) {
            LoadResult.Page(
                data = items,
                prevKey = prevKey,
                nextKey = nextKey,
                itemsBefore = from,
                itemsAfter = (total - end).coerceAtLeast(0),
            )
        } else {
            LoadResult.Page(data = items, prevKey = prevKey, nextKey = nextKey)
        }
    }

    private suspend fun loadShuffledPage(
        from: Int,
        limit: Int,
        isRefresh: Boolean,
        order: RandomOrder,
        includeTypes: List<String>,
        criteria: ItemFilterCriteria,
        fields: List<ItemFields>?,
    ): LoadResult<Int, AfinityItem> {
        val requestedAt = Instant.now()
        val ids = shuffledIds(order, includeTypes, criteria)
        val start = if (isRefresh && from >= ids.size) (ids.size - limit).coerceAtLeast(0) else from
        val pageIds = ids.drop(start).take(limit)
        val items =
            if (pageIds.isEmpty()) {
                emptyList()
            } else {
                val loaded =
                    mediaRepository
                        .getItemsResult(
                            parentId = parentId,
                            includeItemTypes = includeTypes,
                            recursive = recursive,
                            criteria = criteria.copy(ids = pageIds),
                            fields = fields,
                            enableImageTypes = GRID_IMAGE_TYPES,
                        )
                        .getOrThrow()
                        .items
                        .associateBy { it.id }
                pageIds.mapNotNull { id -> loaded[id]?.toAfinityItem(baseUrl) }
            }
        if (isRefresh) {
            loadedAt = requestedAt
            loadedTotal = ids.size
        }
        return page(
            items = items,
            from = start,
            fetched = pageIds.size,
            requested = limit,
            total = if (isRefresh) ids.size else null,
        )
    }

    private suspend fun shuffledIds(
        order: RandomOrder,
        includeTypes: List<String>,
        criteria: ItemFilterCriteria,
    ): List<UUID> = shuffledIdsMutex.withLock {
        shuffledIds
            ?: order
                .reconcile(
                    mediaRepository
                        .getItemsResult(
                            parentId = parentId,
                            sortBy = SortBy.RANDOM,
                            includeItemTypes = includeTypes,
                            nameStartsWith = nameStartsWith,
                            nameLessThan = nameLessThan,
                            recursive = recursive,
                            criteria = criteria,
                            fields = emptyList(),
                            enableImages = false,
                            enableUserData = false,
                        )
                        .getOrThrow()
                        .items
                        .map { it.id },
                )
                .also { shuffledIds = it }
    }

    suspend fun hasChangedSinceLoad(): Boolean {
        val since = loadedAt ?: return true
        val total = loadedTotal ?: return true
        return try {
            val savedSince =
                LocalDateTime.ofInstant(
                    since.minus(CHANGE_CHECK_MARGIN.toJavaDuration()),
                    ZoneId.systemDefault(),
                )
            coroutineScope {
                val saved = async {
                    mediaRepository
                        .getItemsResult(
                            parentId = parentId,
                            limit = 0,
                            recursive = true,
                            criteria = ItemFilterCriteria(minDateLastSaved = savedSince),
                            fields = emptyList(),
                            enableTotalRecordCount = true,
                            enableImages = false,
                            enableUserData = false,
                        )
                        .getOrThrow()
                        .totalRecordCount
                }
                val current = async { fetchTotal() }
                val savedCount = saved.await()
                val currentTotal = current.await()
                Timber.d(
                    "PagingSource change check: saved since load=$savedCount, total $total -> $currentTotal",
                )
                savedCount > 0 || currentTotal != total
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "PagingSource change check failed, treating as changed")
            true
        }
    }

    suspend fun hasTotalChanged(): Boolean {
        val total = loadedTotal ?: return false
        return try {
            fetchTotal() != total
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "PagingSource total check failed, keeping the loaded pages")
            false
        }
    }

    private suspend fun fetchTotal(): Int =
        mediaRepository
            .getItemsResult(
                parentId = parentId,
                limit = 0,
                includeItemTypes = includeTypes(),
                nameStartsWith = nameStartsWith,
                nameLessThan = nameLessThan,
                recursive = recursive,
                criteria = filters.toItemFilterCriteria(studioNames),
                fields = emptyList(),
                enableTotalRecordCount = true,
                enableImages = false,
                enableUserData = false,
            )
            .getOrThrow()
            .totalRecordCount

    override fun getRefreshKey(state: PagingState<Int, AfinityItem>): Int? {
        val anchor = state.anchorPosition ?: return null
        if (placeholders) return (anchor - REFRESH_SIZE / 2).coerceAtLeast(0)
        val anchorPage = state.closestPageToPosition(anchor) ?: return null
        return anchorPage.prevKey ?: 0
    }
}
