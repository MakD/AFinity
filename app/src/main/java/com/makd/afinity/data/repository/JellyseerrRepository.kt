package com.makd.afinity.data.repository

import com.makd.afinity.data.models.jellyseerr.CollectionDetails
import com.makd.afinity.data.models.jellyseerr.DiscoverFilterOptions
import com.makd.afinity.data.models.jellyseerr.DiscoverSlider
import com.makd.afinity.data.models.jellyseerr.Genre
import com.makd.afinity.data.models.jellyseerr.GenreSliderItem
import com.makd.afinity.data.models.jellyseerr.JellyseerrRequest
import com.makd.afinity.data.models.jellyseerr.JellyseerrSearchResult
import com.makd.afinity.data.models.jellyseerr.JellyseerrUser
import com.makd.afinity.data.models.jellyseerr.MediaDetails
import com.makd.afinity.data.models.jellyseerr.MediaDownloads
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.PersonCombinedCreditsResponse
import com.makd.afinity.data.models.jellyseerr.PublicSettings
import com.makd.afinity.data.models.jellyseerr.QuickConnectInitiateResponse
import com.makd.afinity.data.models.jellyseerr.RatingsCombined
import com.makd.afinity.data.models.jellyseerr.RequestCounts
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.jellyseerr.SeerrLanguage
import com.makd.afinity.data.models.jellyseerr.SeerrMediaKey
import com.makd.afinity.data.models.jellyseerr.ServiceDetailsResponse
import com.makd.afinity.data.models.jellyseerr.ServiceSettings
import com.makd.afinity.data.models.jellyseerr.SonarrSeries
import com.makd.afinity.data.models.jellyseerr.TmdbCompanySearchResponse
import com.makd.afinity.data.models.jellyseerr.TmdbKeyword
import com.makd.afinity.data.models.jellyseerr.TmdbKeywordSearchResponse
import com.makd.afinity.data.models.jellyseerr.UserQuotaResponse
import com.makd.afinity.data.models.jellyseerr.WatchProviderDetails
import com.makd.afinity.data.models.jellyseerr.WatchProviderRegion
import com.makd.afinity.data.models.jellyseerr.WatchlistEvent
import com.makd.afinity.data.models.server.AddressCheck
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

data class RequestEvent(val request: JellyseerrRequest)

interface JellyseerrRepository {

    suspend fun verifyServer(url: String): PublicSettings?

    suspend fun verifyAddressIdentity(url: String): AddressCheck

    suspend fun setActiveJellyfinSession(serverId: String, userId: UUID)

    fun clearActiveSession()

    fun clearCachedSettings()

    val currentSessionId: StateFlow<String?>

    suspend fun login(
        email: String,
        password: String,
        useJellyfinAuth: Boolean = false,
    ): Result<JellyseerrUser>

    suspend fun initiateQuickConnect(): Result<QuickConnectInitiateResponse>

    suspend fun authenticateQuickConnect(secret: String): Result<JellyseerrUser>

    suspend fun logout(): Result<Unit>

    suspend fun getCurrentUser(): Result<JellyseerrUser>

    suspend fun getPublicSettings(forceRefresh: Boolean = false): Result<PublicSettings>

    suspend fun getUserQuota(userId: Int): Result<UserQuotaResponse>

    suspend fun getUsers(take: Int = 1000): Result<List<JellyseerrUser>>

    suspend fun sonarrLookup(tmdbId: Int): Result<List<SonarrSeries>>

    suspend fun getPersonCombinedCredits(personId: Int): Result<PersonCombinedCreditsResponse>

    suspend fun getCollection(collectionId: Int): Result<CollectionDetails>

    suspend fun getRecommendations(
        mediaType: MediaType,
        tmdbId: Int,
        page: Int = 1,
    ): Result<JellyseerrSearchResult>

    suspend fun getSimilar(
        mediaType: MediaType,
        tmdbId: Int,
        page: Int = 1,
    ): Result<JellyseerrSearchResult>

    suspend fun isLoggedIn(): Boolean

    val isAuthenticated: StateFlow<Boolean>

    val isReachable: StateFlow<Boolean>

    val reconnected: SharedFlow<Unit>

    suspend fun retryConnection()

    suspend fun recheckConnection()

    val requestEvents: SharedFlow<RequestEvent>

    suspend fun setServerUrl(url: String)

    suspend fun getServerUrl(): String?

    suspend fun hasValidConfiguration(): Boolean

    suspend fun getAllKnownAddresses(): List<String>

    suspend fun createRequest(
        mediaId: Int,
        mediaType: MediaType,
        seasons: List<Int>? = null,
        is4k: Boolean = false,
        serverId: Int? = null,
        profileId: Int? = null,
        rootFolder: String? = null,
        tvdbId: Int? = null,
        languageProfileId: Int? = null,
        tags: List<Int>? = null,
        userId: Int? = null,
    ): Result<JellyseerrRequest>

    suspend fun getServiceSettings(mediaType: MediaType): Result<List<ServiceSettings>>

    suspend fun getServiceDetails(
        mediaType: MediaType,
        serviceId: Int,
    ): Result<ServiceDetailsResponse>

    suspend fun getRequests(
        take: Int = 100,
        skip: Int = 0,
        filter: String? = null,
    ): Result<List<JellyseerrRequest>>

    suspend fun getRequestCounts(): Result<RequestCounts>

    fun observeRequests(): Flow<List<JellyseerrRequest>>

    suspend fun enrichRequestIfNeeded(request: JellyseerrRequest)

    suspend fun getRequestById(requestId: Int): Result<JellyseerrRequest>

    val downloads: StateFlow<Map<SeerrMediaKey, MediaDownloads>>

    suspend fun refreshRequestDownloads(requestIds: Collection<Int>)

    suspend fun deleteRequest(requestId: Int): Result<Unit>

    suspend fun deleteMediaAndRequestsForJellyfinItem(
        jellyfinItemId: String,
        tmdbId: Int? = null,
        isMovie: Boolean? = null,
    ): Result<Unit>

    suspend fun approveRequest(requestId: Int): Result<JellyseerrRequest>

    suspend fun retryRequest(requestId: Int): Result<JellyseerrRequest>

    suspend fun updateRequest(
        requestId: Int,
        mediaId: Int,
        mediaType: MediaType,
        seasons: List<Int>? = null,
        is4k: Boolean = false,
        serverId: Int? = null,
        profileId: Int? = null,
        rootFolder: String? = null,
        languageProfileId: Int? = null,
        tags: List<Int>? = null,
    ): Result<JellyseerrRequest>

    suspend fun declineRequest(requestId: Int): Result<JellyseerrRequest>

    suspend fun searchMedia(query: String, page: Int = 1): Result<JellyseerrSearchResult>

    suspend fun getMovieDetails(movieId: Int): Result<MediaDetails>

    suspend fun getTvDetails(tvId: Int): Result<MediaDetails>

    val watchlistEvents: SharedFlow<WatchlistEvent>

    suspend fun getWatchlist(page: Int = 1, limit: Int? = null): Result<JellyseerrSearchResult>

    val watchlistArtwork: StateFlow<Map<String, SearchResultItem>>

    fun loadWatchlistArtwork(item: SearchResultItem)

    fun rememberWatchlistArtwork(details: MediaDetails, mediaType: MediaType)

    suspend fun addToWatchlist(tmdbId: Int, mediaType: MediaType, title: String): Result<Unit>

    suspend fun removeFromWatchlist(tmdbId: Int, mediaType: MediaType): Result<Unit>

    suspend fun getRatings(mediaType: MediaType, tmdbId: Int): Result<RatingsCombined>

    suspend fun findMediaByName(
        name: String,
        mediaType: MediaType? = null,
    ): Result<List<SearchResultItem>>

    suspend fun getTrending(
        page: Int = 1,
        limit: Int? = null,
        mediaType: String? = null,
        timeWindow: String? = null,
    ): Result<JellyseerrSearchResult>

    suspend fun getDiscoverSliders(): Result<List<DiscoverSlider>>

    suspend fun getDiscoverMovies(
        page: Int = 1,
        sortBy: String = "popularity.desc",
        studio: Int? = null,
        limit: Int? = null,
        keywords: String? = null,
        watchRegion: String? = null,
        watchProviders: String? = null,
        filterOptions: DiscoverFilterOptions = DiscoverFilterOptions(),
    ): Result<JellyseerrSearchResult>

    suspend fun getDiscoverTv(
        page: Int = 1,
        sortBy: String = "popularity.desc",
        network: Int? = null,
        limit: Int? = null,
        keywords: String? = null,
        watchRegion: String? = null,
        watchProviders: String? = null,
        filterOptions: DiscoverFilterOptions = DiscoverFilterOptions(),
    ): Result<JellyseerrSearchResult>

    suspend fun getUpcomingMovies(page: Int = 1, limit: Int? = null): Result<JellyseerrSearchResult>

    suspend fun getUpcomingTv(page: Int = 1, limit: Int? = null): Result<JellyseerrSearchResult>

    suspend fun getMoviesByStudio(studioId: Int, page: Int = 1): Result<JellyseerrSearchResult>

    suspend fun getTvByNetwork(networkId: Int, page: Int = 1): Result<JellyseerrSearchResult>

    suspend fun getMovieGenreSlider(): Result<List<GenreSliderItem>>

    suspend fun getTvGenreSlider(): Result<List<GenreSliderItem>>

    suspend fun getMovieGenres(): Result<List<Genre>>

    suspend fun getTvGenres(): Result<List<Genre>>

    suspend fun getMoviesByGenre(
        genreId: Int,
        page: Int = 1,
        sortBy: String = "popularity.desc",
        filterOptions: DiscoverFilterOptions = DiscoverFilterOptions(),
    ): Result<JellyseerrSearchResult>

    suspend fun getTvByGenre(
        genreId: Int,
        page: Int = 1,
        sortBy: String = "popularity.desc",
        filterOptions: DiscoverFilterOptions = DiscoverFilterOptions(),
    ): Result<JellyseerrSearchResult>

    suspend fun getWatchProviderRegions(): Result<List<WatchProviderRegion>>

    suspend fun getMovieWatchProviders(watchRegion: String): Result<List<WatchProviderDetails>>

    suspend fun getTvWatchProviders(watchRegion: String): Result<List<WatchProviderDetails>>

    suspend fun searchKeywords(query: String, page: Int = 1): Result<TmdbKeywordSearchResponse>

    suspend fun getKeyword(keywordId: Int): Result<TmdbKeyword>

    suspend fun searchCompanies(query: String): Result<TmdbCompanySearchResponse>

    suspend fun getLanguages(): Result<List<SeerrLanguage>>

    suspend fun getDiscoverFilterState(contextKey: String): Pair<String, DiscoverFilterOptions>?

    suspend fun saveDiscoverFilterState(
        contextKey: String,
        sortBy: String,
        filterOptions: DiscoverFilterOptions,
    )
}
