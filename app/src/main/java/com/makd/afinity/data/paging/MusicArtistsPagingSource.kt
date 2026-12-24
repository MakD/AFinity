package com.makd.afinity.data.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.data.models.music.MusicFilters
import com.makd.afinity.data.repository.music.MusicRepository
import java.util.UUID
import kotlinx.coroutines.CancellationException
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import timber.log.Timber

class MusicArtistsPagingSource(
    private val musicRepository: MusicRepository,
    private val libraryId: UUID,
    private val sortBy: ItemSortBy,
    private val sortOrder: SortOrder,
    private val filters: MusicFilters,
    private val nameStartsWith: String?,
    private val albumArtistsOnly: Boolean = true,
) : PagingSource<Int, AfinityArtist>() {

    companion object {
        const val PAGE_SIZE = 50
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, AfinityArtist> {
        return try {
            val page = params.key ?: 0
            val items =
                musicRepository
                    .getArtistsResult(
                        libraryId = libraryId,
                        sortBy = sortBy,
                        sortOrder = sortOrder,
                        filters = filters,
                        startIndex = page * PAGE_SIZE,
                        limit = PAGE_SIZE,
                        nameStartsWith = nameStartsWith,
                        albumArtistsOnly = albumArtistsOnly,
                    )
                    .getOrThrow()
            LoadResult.Page(
                data = items,
                prevKey = if (page == 0) null else page - 1,
                nextKey = if (items.size < PAGE_SIZE) null else page + 1,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load artists page")
            LoadResult.Error(e)
        }
    }

    override fun getRefreshKey(state: PagingState<Int, AfinityArtist>): Int? =
        state.anchorPosition?.let { anchor ->
            val page = state.closestPageToPosition(anchor)
            page?.prevKey?.plus(1) ?: page?.nextKey?.minus(1)
        }
}
