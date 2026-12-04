package com.makd.afinity.data.network

import com.makd.afinity.data.models.audiobookshelf.AbsBookSearchResult
import com.makd.afinity.data.models.audiobookshelf.AbsYearStats
import com.makd.afinity.data.models.audiobookshelf.AudiobookshelfUser
import com.makd.afinity.data.models.audiobookshelf.Author
import com.makd.afinity.data.models.audiobookshelf.AuthorizeResponse
import com.makd.afinity.data.models.audiobookshelf.BatchLocalSessionRequest
import com.makd.afinity.data.models.audiobookshelf.BatchSyncResponse
import com.makd.afinity.data.models.audiobookshelf.Bookmark
import com.makd.afinity.data.models.audiobookshelf.BookmarkRequest
import com.makd.afinity.data.models.audiobookshelf.BookmarksResponse
import com.makd.afinity.data.models.audiobookshelf.ContinueListeningVisibilityRequest
import com.makd.afinity.data.models.audiobookshelf.FilterDataResponse
import com.makd.afinity.data.models.audiobookshelf.ItemResponse
import com.makd.afinity.data.models.audiobookshelf.ItemsInProgressResponse
import com.makd.afinity.data.models.audiobookshelf.LibrariesResponse
import com.makd.afinity.data.models.audiobookshelf.LibraryItemsResponse
import com.makd.afinity.data.models.audiobookshelf.LibraryResponse
import com.makd.afinity.data.models.audiobookshelf.LibraryStats
import com.makd.afinity.data.models.audiobookshelf.ListeningSessionsResponse
import com.makd.afinity.data.models.audiobookshelf.ListeningStats
import com.makd.afinity.data.models.audiobookshelf.LoginRequest
import com.makd.afinity.data.models.audiobookshelf.LoginResponse
import com.makd.afinity.data.models.audiobookshelf.MediaProgress
import com.makd.afinity.data.models.audiobookshelf.MediaProgressListResponse
import com.makd.afinity.data.models.audiobookshelf.MediaProgressSyncData
import com.makd.afinity.data.models.audiobookshelf.PersonalizedView
import com.makd.afinity.data.models.audiobookshelf.PlaybackSession
import com.makd.afinity.data.models.audiobookshelf.PlaybackSessionRequest
import com.makd.afinity.data.models.audiobookshelf.ProgressUpdateRequest
import com.makd.afinity.data.models.audiobookshelf.SearchResponse
import com.makd.afinity.data.models.audiobookshelf.SeriesListResponse
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface AudiobookshelfApiService {

    @POST("api/authorize") suspend fun authorize(): Response<AuthorizeResponse>

    @POST("login") suspend fun login(@Body credentials: LoginRequest): Response<LoginResponse>

    @POST("logout")
    suspend fun logout(@Header("x-refresh-token") refreshToken: String?): Response<Unit>

    @GET("api/libraries") suspend fun getLibraries(): Response<LibrariesResponse>

    @GET("api/libraries/{libraryId}")
    suspend fun getLibrary(
        @Path("libraryId") id: String,
        @Query("include") include: String? = null,
    ): Response<LibraryResponse>

    @GET("api/libraries/{libraryId}/items")
    suspend fun getLibraryItems(
        @Path("libraryId") id: String,
        @Query("minified") minified: Int = 1,
        @Query("limit") limit: Int = 100,
        @Query("page") page: Int = 0,
        @Query("sort") sort: String? = null,
        @Query("desc") desc: Int? = null,
        @Query("filter") filter: String? = null,
        @Query("include") include: String? = null,
        @Query("collapseseries") collapseseries: Int? = null,
    ): Response<LibraryItemsResponse>

    @GET("api/libraries/{libraryId}/series")
    suspend fun getSeries(
        @Path("libraryId") id: String,
        @Query("sort") sort: String = "name",
        @Query("desc") desc: Int = 0,
        @Query("filter") filter: String = "all",
        @Query("limit") limit: Int = 100,
        @Query("page") page: Int = 0,
        @Query("minified") minified: Int = 1,
        @Query("include") include: String = "progress",
    ): Response<SeriesListResponse>

    @GET("api/libraries/{libraryId}/personalized")
    suspend fun getPersonalized(
        @Path("libraryId") id: String,
        @Query("limit") limit: Int? = null,
        @Query("minified") minified: Int? = null,
        @Query("include") include: String? = null,
        @Query("shelves") shelves: String? = null,
    ): Response<List<PersonalizedView>>

    @GET("api/libraries/{libraryId}/search")
    suspend fun search(
        @Path("libraryId") id: String,
        @Query("q") query: String,
        @Query("limit") limit: Int? = null,
    ): Response<SearchResponse>

    @GET("api/search/books")
    suspend fun searchBooks(
        @Query("title") title: String,
        @Query("author") author: String? = null,
        @Query("provider") provider: String = "audible",
    ): Response<List<AbsBookSearchResult>>

    @GET("api/items/{itemId}")
    suspend fun getItem(
        @Path("itemId") id: String,
        @Query("expanded") expanded: Int = 1,
        @Query("include") include: String? = "progress",
        @Query("episode") episode: String? = null,
    ): Response<ItemResponse>

    @GET("api/libraries/{libraryId}/stats")
    suspend fun getLibraryStats(@Path("libraryId") libraryId: String): Response<LibraryStats>

    @GET("api/libraries/{libraryId}/filterdata")
    suspend fun getFilterData(@Path("libraryId") libraryId: String): Response<FilterDataResponse>

    @GET("api/me") suspend fun getMe(): Response<AudiobookshelfUser>

    @GET("api/me/progress") suspend fun getMyProgress(): Response<MediaProgressListResponse>

    @GET("api/me/bookmarks") suspend fun getMyBookmarks(): Response<BookmarksResponse>

    @GET("api/me/listening-stats") suspend fun getListeningStats(): Response<ListeningStats>

    @GET("api/me/stats/year/{year}")
    suspend fun getYearStats(@Path("year") year: Int): Response<AbsYearStats>

    @GET("api/me/listening-sessions")
    suspend fun getListeningSessions(
        @Query("itemsPerPage") itemsPerPage: Int = 15,
        @Query("page") page: Int = 0,
    ): Response<ListeningSessionsResponse>

    @GET("api/me/item/listening-sessions/{libraryItemId}")
    suspend fun getItemListeningSessions(
        @Path("libraryItemId") itemId: String,
        @Query("itemsPerPage") itemsPerPage: Int,
        @Query("page") page: Int = 0,
    ): Response<ListeningSessionsResponse>

    @GET("api/authors/{authorId}")
    suspend fun getAuthor(@Path("authorId") id: String): Response<Author>

    @GET("api/me/items-in-progress")
    suspend fun getItemsInProgress(
        @Query("limit") limit: Int? = null,
    ): Response<ItemsInProgressResponse>

    @GET("api/me/progress/{itemId}")
    suspend fun getMediaProgress(@Path("itemId") itemId: String): Response<MediaProgress>

    @GET("api/me/progress/{itemId}/{episodeId}")
    suspend fun getEpisodeMediaProgress(
        @Path("itemId") itemId: String,
        @Path("episodeId") episodeId: String,
    ): Response<MediaProgress>

    @PATCH("api/me/progress/{itemId}")
    suspend fun updateProgress(
        @Path("itemId") id: String,
        @Body progress: ProgressUpdateRequest,
    ): Response<ResponseBody>

    @PATCH("api/me/progress/{itemId}/{episodeId}")
    suspend fun updateEpisodeProgress(
        @Path("itemId") itemId: String,
        @Path("episodeId") episodeId: String,
        @Body progress: ProgressUpdateRequest,
    ): Response<ResponseBody>

    @PATCH("api/me/progress/{itemId}")
    suspend fun setContinueListeningVisibility(
        @Path("itemId") itemId: String,
        @Body body: ContinueListeningVisibilityRequest,
    ): Response<Unit>

    @PATCH("api/me/progress/{itemId}/{episodeId}")
    suspend fun setEpisodeContinueListeningVisibility(
        @Path("itemId") itemId: String,
        @Path("episodeId") episodeId: String,
        @Body body: ContinueListeningVisibilityRequest,
    ): Response<Unit>

    @GET("api/me/series/{seriesId}/remove-from-continue-listening")
    suspend fun hideSeriesFromContinueListening(@Path("seriesId") seriesId: String): Response<Unit>

    @GET("api/me/series/{seriesId}/readd-to-continue-listening")
    suspend fun showSeriesInContinueListening(@Path("seriesId") seriesId: String): Response<Unit>

    @POST("api/me/item/{itemId}/bookmark")
    suspend fun createBookmark(
        @Path("itemId") itemId: String,
        @Body bookmark: BookmarkRequest,
    ): Response<Bookmark>

    @PATCH("api/me/item/{itemId}/bookmark")
    suspend fun updateBookmark(
        @Path("itemId") itemId: String,
        @Body bookmark: BookmarkRequest,
    ): Response<Bookmark>

    @DELETE("api/me/item/{itemId}/bookmark/{time}")
    suspend fun deleteBookmark(
        @Path("itemId") itemId: String,
        @Path("time") time: Double,
    ): Response<ResponseBody>

    @POST("api/items/{itemId}/play")
    suspend fun startPlaybackSession(
        @Path("itemId") itemId: String,
        @Body request: PlaybackSessionRequest,
    ): Response<PlaybackSession>

    @POST("api/items/{itemId}/play/{episodeId}")
    suspend fun startEpisodePlaybackSession(
        @Path("itemId") itemId: String,
        @Path("episodeId") episodeId: String,
        @Body request: PlaybackSessionRequest,
    ): Response<PlaybackSession>

    @POST("api/session/{sessionId}/sync")
    suspend fun syncPlaybackSession(
        @Path("sessionId") id: String,
        @Body syncData: MediaProgressSyncData,
    ): Response<Unit>

    @POST("api/session/{sessionId}/close")
    suspend fun closePlaybackSession(
        @Path("sessionId") id: String,
        @Body syncData: MediaProgressSyncData? = null,
    ): Response<Unit>

    @POST("api/session/local-all")
    suspend fun syncAllLocalSessions(
        @Body request: BatchLocalSessionRequest,
    ): Response<BatchSyncResponse>
}
