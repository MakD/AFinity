package com.makd.afinity.data.network

import com.makd.afinity.data.models.jellyseerr.CollectionDetails
import com.makd.afinity.data.models.jellyseerr.CreateRequestBody
import com.makd.afinity.data.models.jellyseerr.DiscoverSlider
import com.makd.afinity.data.models.jellyseerr.JellyfinLoginRequest
import com.makd.afinity.data.models.jellyseerr.JellyseerrRequest
import com.makd.afinity.data.models.jellyseerr.JellyseerrSearchResult
import com.makd.afinity.data.models.jellyseerr.JellyseerrUser
import com.makd.afinity.data.models.jellyseerr.LoginRequest
import com.makd.afinity.data.models.jellyseerr.LoginResponse
import com.makd.afinity.data.models.jellyseerr.MediaDetails
import com.makd.afinity.data.models.jellyseerr.PersonCombinedCreditsResponse
import com.makd.afinity.data.models.jellyseerr.PublicSettings
import com.makd.afinity.data.models.jellyseerr.QuickConnectAuthenticateRequest
import com.makd.afinity.data.models.jellyseerr.QuickConnectInitiateResponse
import com.makd.afinity.data.models.jellyseerr.RatingsCombined
import com.makd.afinity.data.models.jellyseerr.RequestsResponse
import com.makd.afinity.data.models.jellyseerr.RottenTomatoesRating
import com.makd.afinity.data.models.jellyseerr.SeerrLanguage
import com.makd.afinity.data.models.jellyseerr.ServiceDetailsResponse
import com.makd.afinity.data.models.jellyseerr.ServiceSettings
import com.makd.afinity.data.models.jellyseerr.SonarrSeries
import com.makd.afinity.data.models.jellyseerr.TmdbCompanySearchResponse
import com.makd.afinity.data.models.jellyseerr.TmdbKeyword
import com.makd.afinity.data.models.jellyseerr.TmdbKeywordSearchResponse
import com.makd.afinity.data.models.jellyseerr.UserQuotaResponse
import com.makd.afinity.data.models.jellyseerr.UserResultsResponse
import com.makd.afinity.data.models.jellyseerr.WatchProviderDetails
import com.makd.afinity.data.models.jellyseerr.WatchProviderRegion
import com.makd.afinity.data.models.jellyseerr.WatchlistAddBody
import com.makd.afinity.data.models.jellyseerr.WatchlistResponse
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface JellyseerrApiService {

    @POST("api/v1/auth/local")
    suspend fun loginLocal(@Body request: LoginRequest): Response<LoginResponse>

    @POST("api/v1/auth/jellyfin")
    suspend fun loginJellyfin(@Body request: JellyfinLoginRequest): Response<LoginResponse>

    @POST("api/v1/auth/jellyfin/quickconnect/initiate")
    suspend fun initiateQuickConnect(): Response<QuickConnectInitiateResponse>

    @POST("api/v1/auth/jellyfin/quickconnect/authenticate")
    suspend fun authenticateQuickConnect(
        @Body request: QuickConnectAuthenticateRequest,
    ): Response<LoginResponse>

    @GET("api/v1/auth/me") suspend fun getCurrentUser(): Response<JellyseerrUser>

    @GET("api/v1/settings/public") suspend fun getPublicSettings(): Response<PublicSettings>

    @GET("api/v1/user/{userId}/quota")
    suspend fun getUserQuota(@Path("userId") userId: Int): Response<UserQuotaResponse>

    @GET("api/v1/user")
    suspend fun getUsers(
        @Query("take") take: Int = 1000,
        @Query("sort") sort: String = "displayname",
    ): Response<UserResultsResponse>

    @GET("api/v1/service/sonarr/lookup/{tmdbId}")
    suspend fun sonarrLookup(@Path("tmdbId") tmdbId: Int): Response<List<SonarrSeries>>

    @GET("api/v1/person/{personId}/combined_credits")
    suspend fun getPersonCombinedCredits(
        @Path("personId") personId: Int,
    ): Response<PersonCombinedCreditsResponse>

    @GET("api/v1/collection/{collectionId}")
    suspend fun getCollection(@Path("collectionId") collectionId: Int): Response<CollectionDetails>

    @POST("api/v1/auth/logout") suspend fun logout(): Response<Unit>

    @POST("api/v1/request")
    suspend fun createRequest(@Body request: CreateRequestBody): Response<JsonObject>

    @GET("api/v1/request")
    suspend fun getRequests(
        @Query("take") take: Int = 20,
        @Query("skip") skip: Int = 0,
        @Query("filter") filter: String? = null,
        @Query("sort") sort: String? = "added",
    ): Response<RequestsResponse>

    @GET("api/v1/request/{requestId}")
    suspend fun getRequestById(@Path("requestId") requestId: Int): Response<JellyseerrRequest>

    @DELETE("api/v1/request/{requestId}")
    suspend fun deleteRequest(@Path("requestId") requestId: Int): Response<Unit>

    @DELETE("api/v1/media/{mediaId}")
    suspend fun deleteMedia(@Path("mediaId") mediaId: Int): Response<Unit>

    @POST("api/v1/settings/jobs/{jobId}/run")
    suspend fun runJob(@Path("jobId") jobId: String): Response<Unit>

    @POST("api/v1/request/{requestId}/approve")
    suspend fun approveRequest(@Path("requestId") requestId: Int): Response<JellyseerrRequest>

    @POST("api/v1/request/{requestId}/retry")
    suspend fun retryRequest(@Path("requestId") requestId: Int): Response<JellyseerrRequest>

    @retrofit2.http.PUT("api/v1/request/{requestId}")
    suspend fun updateRequest(
        @Path("requestId") requestId: Int,
        @Body request: CreateRequestBody,
    ): Response<JsonObject>

    @POST("api/v1/request/{requestId}/decline")
    suspend fun declineRequest(@Path("requestId") requestId: Int): Response<JellyseerrRequest>

    @GET("api/v1/search")
    suspend fun search(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
    ): Response<JellyseerrSearchResult>

    @GET("api/v1/discover/watchlist")
    suspend fun getWatchlist(@Query("page") page: Int = 1): Response<WatchlistResponse>

    @POST("api/v1/watchlist")
    suspend fun addToWatchlist(@Body body: WatchlistAddBody): Response<JsonObject>

    @DELETE("api/v1/watchlist/{tmdbId}")
    suspend fun removeFromWatchlist(
        @Path("tmdbId") tmdbId: Int,
        @Query("mediaType") mediaType: String,
    ): Response<Unit>

    @GET("api/v1/movie/{movieId}")
    suspend fun getMovieDetails(@Path("movieId") movieId: Int): Response<MediaDetails>

    @GET("api/v1/tv/{tvId}")
    suspend fun getTvDetails(@Path("tvId") tvId: Int): Response<MediaDetails>

    @GET("api/v1/movie/{movieId}/recommendations")
    suspend fun getMovieRecommendations(
        @Path("movieId") movieId: Int,
        @Query("page") page: Int = 1,
    ): Response<JellyseerrSearchResult>

    @GET("api/v1/movie/{movieId}/similar")
    suspend fun getMovieSimilar(
        @Path("movieId") movieId: Int,
        @Query("page") page: Int = 1,
    ): Response<JellyseerrSearchResult>

    @GET("api/v1/tv/{tvId}/recommendations")
    suspend fun getTvRecommendations(
        @Path("tvId") tvId: Int,
        @Query("page") page: Int = 1,
    ): Response<JellyseerrSearchResult>

    @GET("api/v1/tv/{tvId}/similar")
    suspend fun getTvSimilar(
        @Path("tvId") tvId: Int,
        @Query("page") page: Int = 1,
    ): Response<JellyseerrSearchResult>

    @GET("api/v1/movie/{movieId}/ratingscombined")
    suspend fun getMovieRatingsCombined(@Path("movieId") movieId: Int): Response<RatingsCombined>

    @GET("api/v1/tv/{tvId}/ratings")
    suspend fun getTvRatings(@Path("tvId") tvId: Int): Response<RottenTomatoesRating>

    @GET("api/v1/settings/discover")
    suspend fun getDiscoverSliders(): Response<List<DiscoverSlider>>

    @GET("api/v1/discover/trending")
    suspend fun getTrending(
        @Query("page") page: Int = 1,
        @Query("mediaType") mediaType: String? = null,
        @Query("timeWindow") timeWindow: String? = null,
    ): Response<JellyseerrSearchResult>

    @GET("api/v1/discover/movies")
    suspend fun getDiscoverMovies(
        @Query("page") page: Int = 1,
        @Query("sortBy") sortBy: String = "popularity.desc",
        @Query("studio") studio: Int? = null,
        @Query("genre") genre: String? = null,
        @Query("keywords") keywords: String? = null,
        @Query("excludeKeywords") excludeKeywords: String? = null,
        @Query("watchRegion") watchRegion: String? = null,
        @Query("watchProviders") watchProviders: String? = null,
        @Query("primaryReleaseDateGte") primaryReleaseDateGte: String? = null,
        @Query("primaryReleaseDateLte") primaryReleaseDateLte: String? = null,
        @Query("withRuntimeGte") withRuntimeGte: Int? = null,
        @Query("withRuntimeLte") withRuntimeLte: Int? = null,
        @Query("voteAverageGte") voteAverageGte: Double? = null,
        @Query("voteAverageLte") voteAverageLte: Double? = null,
        @Query("voteCountGte") voteCountGte: Int? = null,
        @Query("voteCountLte") voteCountLte: Int? = null,
        @Query("certificationCountry") certificationCountry: String? = null,
        @Query("certification") certification: String? = null,
        @Query("language") language: String? = null,
    ): Response<JellyseerrSearchResult>

    @GET("api/v1/discover/tv")
    suspend fun getDiscoverTv(
        @Query("page") page: Int = 1,
        @Query("sortBy") sortBy: String = "popularity.desc",
        @Query("network") network: Int? = null,
        @Query("genre") genre: String? = null,
        @Query("keywords") keywords: String? = null,
        @Query("excludeKeywords") excludeKeywords: String? = null,
        @Query("watchRegion") watchRegion: String? = null,
        @Query("watchProviders") watchProviders: String? = null,
        @Query("firstAirDateGte") firstAirDateGte: String? = null,
        @Query("firstAirDateLte") firstAirDateLte: String? = null,
        @Query("withRuntimeGte") withRuntimeGte: Int? = null,
        @Query("withRuntimeLte") withRuntimeLte: Int? = null,
        @Query("voteAverageGte") voteAverageGte: Double? = null,
        @Query("voteAverageLte") voteAverageLte: Double? = null,
        @Query("voteCountGte") voteCountGte: Int? = null,
        @Query("voteCountLte") voteCountLte: Int? = null,
        @Query("status") status: String? = null,
        @Query("certificationCountry") certificationCountry: String? = null,
        @Query("certification") certification: String? = null,
        @Query("language") language: String? = null,
    ): Response<JellyseerrSearchResult>

    @GET("api/v1/discover/movies/upcoming")
    suspend fun getUpcomingMovies(@Query("page") page: Int = 1): Response<JellyseerrSearchResult>

    @GET("api/v1/discover/tv/upcoming")
    suspend fun getUpcomingTv(@Query("page") page: Int = 1): Response<JellyseerrSearchResult>

    @GET("api/v1/genres/movie")
    suspend fun getMovieGenres(): Response<List<com.makd.afinity.data.models.jellyseerr.Genre>>

    @GET("api/v1/genres/tv")
    suspend fun getTvGenres(): Response<List<com.makd.afinity.data.models.jellyseerr.Genre>>

    @GET("api/v1/discover/genreslider/movie")
    suspend fun getMovieGenreSlider():
        Response<List<com.makd.afinity.data.models.jellyseerr.GenreSliderItem>>

    @GET("api/v1/discover/genreslider/tv")
    suspend fun getTvGenreSlider():
        Response<List<com.makd.afinity.data.models.jellyseerr.GenreSliderItem>>

    @GET("api/v1/watchproviders/regions")
    suspend fun getWatchProviderRegions(): Response<List<WatchProviderRegion>>

    @GET("api/v1/watchproviders/movies")
    suspend fun getMovieWatchProviders(
        @Query("watchRegion") watchRegion: String,
    ): Response<List<WatchProviderDetails>>

    @GET("api/v1/watchproviders/tv")
    suspend fun getTvWatchProviders(
        @Query("watchRegion") watchRegion: String,
    ): Response<List<WatchProviderDetails>>

    @GET("api/v1/search/keyword")
    suspend fun searchKeywords(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
    ): Response<TmdbKeywordSearchResponse>

    @GET("api/v1/keyword/{keywordId}")
    suspend fun getKeyword(@Path("keywordId") keywordId: Int): Response<TmdbKeyword>

    @GET("api/v1/search/company")
    suspend fun searchCompanies(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
    ): Response<TmdbCompanySearchResponse>

    @GET("api/v1/languages") suspend fun getLanguages(): Response<List<SeerrLanguage>>

    @GET("api/v1/service/radarr") suspend fun getRadarrSettings(): Response<List<ServiceSettings>>

    @GET("api/v1/service/sonarr") suspend fun getSonarrSettings(): Response<List<ServiceSettings>>

    @GET("api/v1/service/radarr/{serviceId}")
    suspend fun getRadarrDetails(
        @Path("serviceId") serviceId: Int,
    ): Response<ServiceDetailsResponse>

    @GET("api/v1/service/sonarr/{serviceId}")
    suspend fun getSonarrDetails(
        @Path("serviceId") serviceId: Int,
    ): Response<ServiceDetailsResponse>
}
