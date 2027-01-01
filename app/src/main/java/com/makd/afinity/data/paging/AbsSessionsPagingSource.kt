package com.makd.afinity.data.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.makd.afinity.data.models.audiobookshelf.AbsSession
import com.makd.afinity.data.models.audiobookshelf.AbsSessionsPage

class AbsSessionsPagingSource(
    private val loadPage: suspend (page: Int) -> Result<AbsSessionsPage>,
) : PagingSource<Int, AbsSession>() {

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, AbsSession> {
        val page = params.key ?: 0
        val response =
            loadPage(page).getOrElse { e ->
                return LoadResult.Error(e)
            }
        return LoadResult.Page(
            data = response.sessions,
            prevKey = if (page > 0) page - 1 else null,
            nextKey = if (page + 1 < response.numPages) page + 1 else null,
        )
    }

    override fun getRefreshKey(state: PagingState<Int, AbsSession>): Int? {
        val anchorPage =
            state.anchorPosition?.let { state.closestPageToPosition(it) } ?: return null
        return anchorPage.prevKey?.plus(1) ?: anchorPage.nextKey?.minus(1)
    }
}
