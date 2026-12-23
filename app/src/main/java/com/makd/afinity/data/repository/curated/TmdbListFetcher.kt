package com.makd.afinity.data.repository.curated

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.curated.CuratedListEntry
import com.makd.afinity.data.models.curated.TmdbChart
import com.makd.afinity.data.models.curated.TmdbListQuery
import com.makd.afinity.data.models.jellyseerr.DiscoverFilterOptions
import com.makd.afinity.data.models.jellyseerr.JellyseerrSearchResult
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.network.TmdbApiService
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber

data class TmdbListAccess(
    val sessionKey: String?,
    val hasApiKey: Boolean,
    val hasSeerr: Boolean,
) {
    val isAvailable: Boolean
        get() = hasApiKey || hasSeerr
}

@Singleton
class TmdbListFetcher
@Inject
constructor(
    private val tmdbApiService: TmdbApiService,
    private val jellyseerrRepository: JellyseerrRepository,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val sessionManager: SessionManager,
) {
    private val tmdbPermits = Semaphore(PARALLEL_PAGES)
    private val seerrPermits = Semaphore(PARALLEL_PAGES)

    suspend fun access(): TmdbListAccess {
        val session = sessionManager.currentSession.value
        return TmdbListAccess(
            sessionKey = session?.let { "${it.serverId}_${it.userId}" },
            hasApiKey = apiKey() != null,
            hasSeerr = jellyseerrRepository.isAuthenticated.value,
        )
    }

    suspend fun fetch(query: TmdbListQuery): List<CuratedListEntry>? {
        val fromTmdb =
            apiKey()?.let { key ->
                collect(query) { page ->
                    tmdbPermits.withPermit { tmdbPage(query, key, page) }
                }
            }
        if (fromTmdb != null) return fromTmdb
        if (!jellyseerrRepository.isAuthenticated.value) return null
        return collect(query) { page -> seerrPermits.withPermit { seerrPage(query, page) } }
    }

    private suspend fun collect(
        query: TmdbListQuery,
        loadPage: suspend (Int) -> TitlePage?,
    ): List<CuratedListEntry>? {
        val firstPages = coroutineScope {
            (1..FIRST_PAGES).map { page -> async { loadPage(page) } }.awaitAll()
        }
        val entries = LinkedHashMap<Int, CuratedListEntry>()
        for (page in 1..MAX_PAGES) {
            val result = if (page <= FIRST_PAGES) firstPages[page - 1] else loadPage(page)
            val loaded = result ?: return null
            loaded.titles.forEach { title ->
                if (title.id !in entries) entries[title.id] = title.toEntry(query.isSeries)
            }
            if (entries.size >= LIST_SIZE || page >= loaded.totalPages) break
        }
        return entries.values.take(LIST_SIZE).takeIf { it.isNotEmpty() }
    }

    private suspend fun tmdbPage(query: TmdbListQuery, apiKey: String, page: Int): TitlePage? {
        val mediaType = mediaType(query)
        return try {
            val response =
                when {
                    query.genreId != null ->
                        tmdbApiService.discoverTitles(
                            mediaType = mediaType,
                            apiKey = apiKey,
                            page = page,
                            sortBy = SORT_BY_RATING,
                            genreId = query.genreId,
                            minimumVotes = GENRE_MINIMUM_VOTES,
                        )
                    query.chart == TmdbChart.TRENDING ->
                        tmdbApiService.getTrendingTitles(mediaType, TRENDING_WINDOW, apiKey, page)
                    query.chart == TmdbChart.POPULAR ->
                        tmdbApiService.getChartTitles(mediaType, "popular", apiKey, page)
                    else -> tmdbApiService.getChartTitles(mediaType, "top_rated", apiKey, page)
                }
            TitlePage(
                titles = response.results.map { it.toSearchResultItem() },
                totalPages = response.total_pages,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to load TMDB list $query")
            null
        }
    }

    private suspend fun seerrPage(query: TmdbListQuery, page: Int): TitlePage? {
        val mediaType = mediaType(query)
        val result =
            when (query.chart) {
                TmdbChart.TRENDING ->
                    jellyseerrRepository.getTrending(
                        page = page,
                        mediaType = mediaType,
                        timeWindow = TRENDING_WINDOW,
                    )
                TmdbChart.POPULAR -> seerrDiscover(query, page, SORT_BY_POPULARITY)
                TmdbChart.TOP_RATED -> seerrDiscover(query, page, SORT_BY_RATING)
            }
        val body = result.getOrElse { e ->
            Timber.w(e, "Failed to load Seerr list $query")
            return null
        }
        if (body.results.any { it.mediaType != mediaType }) {
            Timber.w("This Seerr version can't split $query by type")
            return null
        }
        return TitlePage(titles = body.results, totalPages = body.totalPages)
    }

    private suspend fun seerrDiscover(
        query: TmdbListQuery,
        page: Int,
        sortBy: String,
    ): Result<JellyseerrSearchResult> {
        val options =
            DiscoverFilterOptions(
                genreIds = listOfNotNull(query.genreId),
                voteCountGte =
                    when {
                        query.chart != TmdbChart.TOP_RATED -> null
                        query.genreId != null -> GENRE_MINIMUM_VOTES
                        query.isSeries -> SHOWS_MINIMUM_VOTES
                        else -> MOVIES_MINIMUM_VOTES
                    },
            )
        return if (query.isSeries) {
            jellyseerrRepository.getDiscoverTv(
                page = page,
                sortBy = sortBy,
                filterOptions = options,
            )
        } else {
            jellyseerrRepository.getDiscoverMovies(
                page = page,
                sortBy = sortBy,
                filterOptions = options,
            )
        }
    }

    private fun SearchResultItem.toEntry(isSeries: Boolean): CuratedListEntry =
        CuratedListEntry(
            title = getDisplayTitle(),
            year = getReleaseYear()?.toIntOrNull(),
            isSeries = isSeries,
            tmdbId = id,
            posterPath = posterPath,
        )

    private fun mediaType(query: TmdbListQuery): String = if (query.isSeries) "tv" else "movie"

    private suspend fun apiKey(): String? {
        val session = sessionManager.currentSession.value ?: return null
        return securePreferencesRepository
            .getTmdbApiKey(session.serverId, session.userId.toString())
            ?.takeIf { it.isNotBlank() }
    }

    private class TitlePage(val titles: List<SearchResultItem>, val totalPages: Int)

    private companion object {
        const val LIST_SIZE = 100
        const val FIRST_PAGES = 5
        const val PARALLEL_PAGES = 8
        const val MAX_PAGES = 7
        const val GENRE_MINIMUM_VOTES = 1000
        const val MOVIES_MINIMUM_VOTES = 300
        const val SHOWS_MINIMUM_VOTES = 200
        const val TRENDING_WINDOW = "week"
        const val SORT_BY_RATING = "vote_average.desc"
        const val SORT_BY_POPULARITY = "popularity.desc"
    }
}
