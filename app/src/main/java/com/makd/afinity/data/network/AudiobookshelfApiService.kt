package com.makd.afinity.data.network

import com.makd.afinity.data.models.audiobookshelf.AbsApiKeyResponse
import com.makd.afinity.data.models.audiobookshelf.AbsApiKeysResponse
import com.makd.afinity.data.models.audiobookshelf.AbsAuthorChangeResponse
import com.makd.afinity.data.models.audiobookshelf.AbsAuthorsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsBackupsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsBatchMatchRequest
import com.makd.afinity.data.models.audiobookshelf.AbsBatchUpdateResponse
import com.makd.afinity.data.models.audiobookshelf.AbsBookSearchResult
import com.makd.afinity.data.models.audiobookshelf.AbsChangePasswordRequest
import com.makd.afinity.data.models.audiobookshelf.AbsChapterSearchResponse
import com.makd.afinity.data.models.audiobookshelf.AbsChaptersRequest
import com.makd.afinity.data.models.audiobookshelf.AbsChaptersUpdateResponse
import com.makd.afinity.data.models.audiobookshelf.AbsCreateUserRequest
import com.makd.afinity.data.models.audiobookshelf.AbsDeleteEpisodesRequest
import com.makd.afinity.data.models.audiobookshelf.AbsDeleteSessionsRequest
import com.makd.afinity.data.models.audiobookshelf.AbsEmailSettingsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownloadsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeSearchResponse
import com.makd.afinity.data.models.audiobookshelf.AbsEreadersRequest
import com.makd.afinity.data.models.audiobookshelf.AbsEreadersResponse
import com.makd.afinity.data.models.audiobookshelf.AbsGenresResponse
import com.makd.afinity.data.models.audiobookshelf.AbsItemIdsRequest
import com.makd.afinity.data.models.audiobookshelf.AbsItemScanResponse
import com.makd.afinity.data.models.audiobookshelf.AbsItemsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsLibraryOrderEntry
import com.makd.afinity.data.models.audiobookshelf.AbsLoggerDataResponse
import com.makd.afinity.data.models.audiobookshelf.AbsMatchEpisodesResponse
import com.makd.afinity.data.models.audiobookshelf.AbsMediaShare
import com.makd.afinity.data.models.audiobookshelf.AbsMetadataProvidersResponse
import com.makd.afinity.data.models.audiobookshelf.AbsNarratorsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsNewEpisodesResponse
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsOnlineUsersResponse
import com.makd.afinity.data.models.audiobookshelf.AbsOpenSessionsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsPathExistsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastFeedRequest
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastFeedResponse
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastListResponse
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastTitlesResponse
import com.makd.afinity.data.models.audiobookshelf.AbsQueuedTasksResponse
import com.makd.afinity.data.models.audiobookshelf.AbsRenameGenreRequest
import com.makd.afinity.data.models.audiobookshelf.AbsRenameTagRequest
import com.makd.afinity.data.models.audiobookshelf.AbsRssFeedResponse
import com.makd.afinity.data.models.audiobookshelf.AbsRssFeedsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsSearchProvidersResponse
import com.makd.afinity.data.models.audiobookshelf.AbsSendEbookRequest
import com.makd.afinity.data.models.audiobookshelf.AbsSeriesDetails
import com.makd.afinity.data.models.audiobookshelf.AbsSeriesFeedResponse
import com.makd.afinity.data.models.audiobookshelf.AbsServerDirectoriesResponse
import com.makd.afinity.data.models.audiobookshelf.AbsServerStatus
import com.makd.afinity.data.models.audiobookshelf.AbsServerYear
import com.makd.afinity.data.models.audiobookshelf.AbsSessionsPage
import com.makd.afinity.data.models.audiobookshelf.AbsSignInSettings
import com.makd.afinity.data.models.audiobookshelf.AbsTagsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsTasksResponse
import com.makd.afinity.data.models.audiobookshelf.AbsTermChangeResponse
import com.makd.afinity.data.models.audiobookshelf.AbsUpdatedResponse
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.data.models.audiobookshelf.AbsUserResponse
import com.makd.afinity.data.models.audiobookshelf.AbsUsersResponse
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
import com.makd.afinity.data.models.audiobookshelf.EpisodeProgressUpdate
import com.makd.afinity.data.models.audiobookshelf.FilterDataResponse
import com.makd.afinity.data.models.audiobookshelf.ItemResponse
import com.makd.afinity.data.models.audiobookshelf.ItemsInProgressResponse
import com.makd.afinity.data.models.audiobookshelf.LibrariesResponse
import com.makd.afinity.data.models.audiobookshelf.Library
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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

interface AudiobookshelfApiService {

    @POST("api/authorize") suspend fun authorize(): Response<AuthorizeResponse>

    @GET("api/tasks") suspend fun getTasks(): Response<AbsTasksResponse>

    @Multipart
    @POST("api/items/{itemId}/cover")
    suspend fun uploadItemCover(
        @Path("itemId") itemId: String,
        @Part cover: MultipartBody.Part,
    ): Response<Unit>

    @POST("api/items/{itemId}/cover")
    suspend fun downloadItemCover(
        @Path("itemId") itemId: String,
        @Body request: JsonObject,
    ): Response<Unit>

    @PATCH("api/items/{itemId}/cover")
    suspend fun setItemCoverFile(
        @Path("itemId") itemId: String,
        @Body request: JsonObject,
    ): Response<Unit>

    @DELETE("api/items/{itemId}/cover")
    suspend fun removeItemCover(@Path("itemId") itemId: String): Response<Unit>

    @POST("api/items/{itemId}/scan")
    suspend fun scanItem(@Path("itemId") itemId: String): Response<AbsItemScanResponse>

    @DELETE("api/items/{itemId}")
    suspend fun deleteItem(
        @Path("itemId") itemId: String,
        @Query("hard") withFiles: Int?,
    ): Response<Unit>

    @DELETE("api/items/{itemId}/file/{ino}")
    suspend fun deleteItemFile(
        @Path("itemId") itemId: String,
        @Path("ino") ino: String,
    ): Response<Unit>

    @PATCH("api/items/{itemId}/ebook/{ino}/status")
    suspend fun toggleMainEbook(
        @Path("itemId") itemId: String,
        @Path("ino") ino: String,
    ): Response<Unit>

    @POST("api/filesystem/pathexists")
    suspend fun checkPathExists(@Body request: JsonObject): Response<AbsPathExistsResponse>

    @GET("api/sessions/open") suspend fun getOpenSessions(): Response<AbsOpenSessionsResponse>

    @GET("api/sessions")
    suspend fun getSessions(
        @Query("page") page: Int,
        @Query("itemsPerPage") itemsPerPage: Int,
        @Query("sort") sort: String,
        @Query("desc") descending: Int?,
        @Query("user") userId: String?,
    ): Response<AbsSessionsPage>

    @POST("api/session/{sessionId}/close")
    suspend fun closeOpenSession(@Path("sessionId") sessionId: String): Response<Unit>

    @POST("api/sessions/batch/delete")
    suspend fun deleteSessions(@Body request: AbsDeleteSessionsRequest): Response<Unit>

    @GET("api/users") suspend fun getUsers(): Response<AbsUsersResponse>

    @GET("api/users/online") suspend fun getOnlineUsers(): Response<AbsOnlineUsersResponse>

    @GET("api/users/{userId}")
    suspend fun getUser(@Path("userId") userId: String): Response<AbsUser>

    @GET("api/users/{userId}/listening-stats")
    suspend fun getUserListeningStats(@Path("userId") userId: String): Response<ListeningStats>

    @POST("api/users")
    suspend fun createUser(@Body request: AbsCreateUserRequest): Response<AbsUserResponse>

    @PATCH("api/users/{userId}")
    suspend fun updateUser(
        @Path("userId") userId: String,
        @Body changes: JsonObject,
        @Header("x-refresh-token") refreshToken: String?,
    ): Response<AbsUserResponse>

    @PATCH("api/users/{userId}/openid-unlink")
    suspend fun unlinkUserOpenId(@Path("userId") userId: String): Response<Unit>

    @DELETE("api/users/{userId}")
    suspend fun deleteUser(@Path("userId") userId: String): Response<Unit>

    @PATCH("api/me/password")
    suspend fun changeOwnPassword(
        @Body request: AbsChangePasswordRequest,
        @Header("x-refresh-token") refreshToken: String?,
    ): Response<ResponseBody>

    @GET("api/tags") suspend fun getTags(): Response<AbsTagsResponse>

    @POST("api/tags/rename")
    suspend fun renameTag(@Body request: AbsRenameTagRequest): Response<AbsTermChangeResponse>

    @DELETE("api/tags/{encodedTag}")
    suspend fun deleteTag(
        @Path("encodedTag") encodedTag: String,
    ): Response<AbsTermChangeResponse>

    @GET("api/genres") suspend fun getGenres(): Response<AbsGenresResponse>

    @POST("api/genres/rename")
    suspend fun renameGenre(@Body request: AbsRenameGenreRequest): Response<AbsTermChangeResponse>

    @DELETE("api/genres/{encodedGenre}")
    suspend fun deleteGenre(
        @Path("encodedGenre") encodedGenre: String,
    ): Response<AbsTermChangeResponse>

    @GET("api/search/providers")
    suspend fun getSearchProviders(): Response<AbsSearchProvidersResponse>

    @PATCH("api/settings")
    suspend fun updateServerSettings(@Body changes: JsonObject): Response<Unit>

    @PATCH("api/sorting-prefixes")
    suspend fun updateSortingPrefixes(@Body request: JsonObject): Response<Unit>

    @GET("api/api-keys") suspend fun getApiKeys(): Response<AbsApiKeysResponse>

    @POST("api/api-keys")
    suspend fun createApiKey(@Body request: JsonObject): Response<AbsApiKeyResponse>

    @PATCH("api/api-keys/{keyId}")
    suspend fun updateApiKey(
        @Path("keyId") keyId: String,
        @Body changes: JsonObject,
    ): Response<Unit>

    @DELETE("api/api-keys/{keyId}")
    suspend fun deleteApiKey(@Path("keyId") keyId: String): Response<Unit>

    @Headers("Cache-Control: no-store")
    @GET("api/custom-metadata-providers")
    suspend fun getMetadataProviders(): Response<AbsMetadataProvidersResponse>

    @POST("api/custom-metadata-providers")
    suspend fun addMetadataProvider(@Body request: JsonObject): Response<Unit>

    @DELETE("api/custom-metadata-providers/{providerId}")
    suspend fun removeMetadataProvider(@Path("providerId") providerId: String): Response<Unit>

    @GET("api/feeds") suspend fun getFeeds(): Response<AbsRssFeedsResponse>

    @POST("api/feeds/{kind}/{entityId}/open")
    suspend fun openFeed(
        @Path("kind") kind: String,
        @Path("entityId") entityId: String,
        @Body request: JsonObject,
    ): Response<AbsRssFeedResponse>

    @POST("api/feeds/{feedId}/close")
    suspend fun closeFeed(@Path("feedId") feedId: String): Response<Unit>

    @GET("api/libraries/{libraryId}/series/{seriesId}?include=rssfeed")
    suspend fun getSeriesFeed(
        @Path("libraryId") libraryId: String,
        @Path("seriesId") seriesId: String,
    ): Response<AbsSeriesFeedResponse>

    @Headers("Cache-Control: no-store")
    @GET("api/emails/settings")
    suspend fun getEmailSettings(): Response<AbsEmailSettingsResponse>

    @PATCH("api/emails/settings")
    suspend fun updateEmailSettings(@Body request: JsonObject): Response<Unit>

    @POST("api/emails/test") suspend fun sendTestEmail(): Response<Unit>

    @POST("api/emails/ereader-devices")
    suspend fun updateEreaders(@Body request: AbsEreadersRequest): Response<AbsEreadersResponse>

    @POST("api/me/ereader-devices")
    suspend fun updateOwnEreaders(@Body request: AbsEreadersRequest): Response<AbsEreadersResponse>

    @POST("api/emails/send-ebook-to-device")
    suspend fun sendEbook(@Body request: AbsSendEbookRequest): Response<Unit>

    @Headers("Cache-Control: no-store")
    @GET("api/auth-settings")
    suspend fun getSignInSettings(): Response<AbsSignInSettings>

    @PATCH("api/auth-settings")
    suspend fun updateSignInSettings(@Body request: JsonObject): Response<Unit>

    @Headers("Cache-Control: no-store")
    @GET("status")
    suspend fun getServerStatus(): Response<AbsServerStatus>

    @Headers("Cache-Control: no-store")
    @GET("api/notifications")
    suspend fun getNotifications(): Response<AbsNotificationsResponse>

    @PATCH("api/notifications")
    suspend fun updateNotificationSettings(@Body request: JsonObject): Response<Unit>

    @POST("api/notifications")
    suspend fun createNotification(@Body request: JsonObject): Response<Unit>

    @PATCH("api/notifications/{notificationId}")
    suspend fun updateNotification(
        @Path("notificationId") notificationId: String,
        @Body request: JsonObject,
    ): Response<Unit>

    @DELETE("api/notifications/{notificationId}")
    suspend fun deleteNotification(@Path("notificationId") notificationId: String): Response<Unit>

    @GET("api/notifications/{notificationId}/test")
    suspend fun testNotification(@Path("notificationId") notificationId: String): Response<Unit>

    @GET("api/notifications/test")
    suspend fun fireTestEvent(@Query("fail") fail: Int): Response<Unit>

    @POST("api/cache/purge") suspend fun purgeCache(): Response<Unit>

    @POST("api/cache/items/purge") suspend fun purgeItemsCache(): Response<Unit>

    @GET("api/logger-data") suspend fun getLoggerData(): Response<AbsLoggerDataResponse>

    @GET("api/backups") suspend fun getBackups(): Response<AbsBackupsResponse>

    @POST("api/backups") suspend fun createBackup(): Response<AbsBackupsResponse>

    @DELETE("api/backups/{backupId}")
    suspend fun deleteBackup(@Path("backupId") backupId: String): Response<AbsBackupsResponse>

    @Streaming
    @GET("api/backups/{backupId}/download")
    suspend fun downloadBackup(@Path("backupId") backupId: String): Response<ResponseBody>

    @Multipart
    @POST("api/backups/upload")
    suspend fun uploadBackup(@Part file: MultipartBody.Part): Response<AbsBackupsResponse>

    @PATCH("api/backups/path")
    suspend fun setBackupFolder(@Body request: JsonObject): Response<Unit>

    @GET("api/backups/{backupId}/apply")
    suspend fun restoreBackup(@Path("backupId") backupId: String): Response<Unit>

    @POST("api/libraries/{libraryId}/scan")
    suspend fun scanLibrary(@Path("libraryId") libraryId: String): Response<Unit>

    @GET("api/libraries/{libraryId}/matchall")
    suspend fun matchLibrary(@Path("libraryId") libraryId: String): Response<Unit>

    @POST("api/libraries/order")
    suspend fun setLibraryOrder(
        @Body order: List<AbsLibraryOrderEntry>,
    ): Response<LibrariesResponse>

    @POST("api/libraries") suspend fun createLibrary(@Body library: JsonObject): Response<Library>

    @PATCH("api/libraries/{libraryId}")
    suspend fun updateLibrary(
        @Path("libraryId") libraryId: String,
        @Body changes: JsonObject,
    ): Response<Library>

    @GET("api/filesystem")
    suspend fun getServerDirectories(
        @Query("path") path: String?,
    ): Response<AbsServerDirectoriesResponse>

    @POST("api/validate-cron") suspend fun validateCron(@Body request: JsonObject): Response<Unit>

    @DELETE("api/libraries/{libraryId}")
    suspend fun deleteLibrary(@Path("libraryId") libraryId: String): Response<Unit>

    @DELETE("api/libraries/{libraryId}/issues")
    suspend fun deleteItemsWithIssues(@Path("libraryId") libraryId: String): Response<Unit>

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

    @GET("api/search/books")
    suspend fun findBookMatches(
        @Query("provider") provider: String,
        @Query("title") title: String,
        @Query("author") author: String?,
        @Query("id") itemId: String?,
    ): Response<JsonElement>

    @GET("api/search/podcast")
    suspend fun findPodcastMatches(@Query("term") term: String): Response<JsonElement>

    @GET("api/search/chapters")
    suspend fun findChapters(
        @Query("asin") asin: String,
        @Query("region") region: String,
    ): Response<AbsChapterSearchResponse>

    @POST("api/items/{itemId}/chapters")
    suspend fun updateItemChapters(
        @Path("itemId") itemId: String,
        @Body request: AbsChaptersRequest,
    ): Response<AbsChaptersUpdateResponse>

    @GET("api/items/{itemId}")
    suspend fun getItem(
        @Path("itemId") id: String,
        @Query("expanded") expanded: Int = 1,
        @Query("include") include: String? = "progress,rssfeed",
        @Query("episode") episode: String? = null,
    ): Response<ItemResponse>

    @PATCH("api/items/{itemId}/media")
    suspend fun updateItemMedia(
        @Path("itemId") itemId: String,
        @Body changes: JsonObject,
    ): Response<Unit>

    @POST("api/podcasts/feed")
    suspend fun getPodcastFeed(
        @Body request: AbsPodcastFeedRequest,
    ): Response<AbsPodcastFeedResponse>

    @POST("api/podcasts/{itemId}/download-episodes")
    suspend fun downloadEpisodes(
        @Path("itemId") itemId: String,
        @Body episodes: JsonArray,
    ): Response<Unit>

    @GET("api/podcasts/{itemId}/checknew")
    suspend fun checkNewEpisodes(
        @Path("itemId") itemId: String,
        @Query("limit") limit: Int,
    ): Response<AbsNewEpisodesResponse>

    @GET("api/podcasts/{itemId}/clear-queue")
    suspend fun clearEpisodeQueue(@Path("itemId") itemId: String): Response<Unit>

    @GET("api/podcasts/{itemId}/search-episode")
    suspend fun searchEpisode(
        @Path("itemId") itemId: String,
        @Query("title") title: String,
    ): Response<AbsEpisodeSearchResponse>

    @POST("api/podcasts/{itemId}/match-episodes")
    suspend fun matchEpisodes(@Path("itemId") itemId: String): Response<AbsMatchEpisodesResponse>

    @PATCH("api/podcasts/{itemId}/episode/{episodeId}")
    suspend fun updateEpisode(
        @Path("itemId") itemId: String,
        @Path("episodeId") episodeId: String,
        @Body changes: JsonObject,
    ): Response<Unit>

    @DELETE("api/podcasts/{itemId}/episode/{episodeId}")
    suspend fun deleteEpisode(
        @Path("itemId") itemId: String,
        @Path("episodeId") episodeId: String,
        @Query("hard") withFile: Int?,
    ): Response<Unit>

    @POST("api/podcasts/episodes/batch/delete")
    suspend fun deleteEpisodes(
        @Body request: AbsDeleteEpisodesRequest,
        @Query("hard") withFiles: Int?,
    ): Response<Unit>

    @GET("api/libraries/{libraryId}/episode-downloads")
    suspend fun getEpisodeDownloads(
        @Path("libraryId") libraryId: String,
        @Query("t") cacheBuster: Long = System.currentTimeMillis(),
    ): Response<AbsEpisodeDownloadsResponse>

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

    @PATCH("api/me/progress/batch/update")
    suspend fun updateEpisodesProgress(@Body updates: List<EpisodeProgressUpdate>): Response<Unit>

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
        @Body syncData: MediaProgressSyncData,
    ): Response<Unit>

    @POST("api/session/{sessionId}/close")
    suspend fun closeSyncedPlaybackSession(@Path("sessionId") id: String): Response<Unit>

    @POST("api/session/local-all")
    suspend fun syncAllLocalSessions(
        @Body request: BatchLocalSessionRequest,
    ): Response<BatchSyncResponse>

    @GET("api/search/podcast")
    suspend fun findPodcasts(
        @Query("term") term: String,
        @Query("country") country: String,
    ): Response<JsonElement>

    @GET("api/libraries/{libraryId}/podcast-titles")
    suspend fun getPodcastTitles(
        @Path("libraryId") libraryId: String,
        @Query("t") cacheBuster: Long = System.currentTimeMillis(),
    ): Response<AbsPodcastTitlesResponse>

    @POST("api/podcasts")
    suspend fun createPodcast(@Body request: JsonObject): Response<ItemResponse>

    @POST("api/podcasts/opml/parse")
    suspend fun parsePodcastList(@Body request: JsonObject): Response<AbsPodcastListResponse>

    @POST("api/podcasts/opml/create")
    suspend fun importPodcastList(@Body request: JsonObject): Response<Unit>

    @Streaming
    @GET("api/libraries/{libraryId}/opml")
    suspend fun exportPodcastList(
        @Path("libraryId") libraryId: String,
        @Query("t") cacheBuster: Long = System.currentTimeMillis(),
    ): Response<ResponseBody>

    @GET("api/libraries/{libraryId}/authors")
    suspend fun getAuthors(
        @Path("libraryId") libraryId: String,
        @Query("sort") sort: String = "name",
        @Query("t") cacheBuster: Long = System.currentTimeMillis(),
    ): Response<AbsAuthorsResponse>

    @PATCH("api/authors/{authorId}")
    suspend fun updateAuthor(
        @Path("authorId") authorId: String,
        @Body changes: JsonObject,
    ): Response<AbsAuthorChangeResponse>

    @DELETE("api/authors/{authorId}")
    suspend fun deleteAuthor(@Path("authorId") authorId: String): Response<Unit>

    @POST("api/authors/{authorId}/match")
    suspend fun matchAuthor(
        @Path("authorId") authorId: String,
        @Body request: JsonObject,
    ): Response<AbsAuthorChangeResponse>

    @POST("api/authors/{authorId}/image")
    suspend fun setAuthorImage(
        @Path("authorId") authorId: String,
        @Body request: JsonObject,
    ): Response<Unit>

    @DELETE("api/authors/{authorId}/image")
    suspend fun removeAuthorImage(@Path("authorId") authorId: String): Response<Unit>

    @GET("api/libraries/{libraryId}/narrators")
    suspend fun getNarrators(
        @Path("libraryId") libraryId: String,
        @Query("t") cacheBuster: Long = System.currentTimeMillis(),
    ): Response<AbsNarratorsResponse>

    @PATCH("api/libraries/{libraryId}/narrators/{narratorId}")
    suspend fun renameNarrator(
        @Path("libraryId") libraryId: String,
        @Path(value = "narratorId", encoded = true) narratorId: String,
        @Body request: JsonObject,
    ): Response<AbsUpdatedResponse>

    @DELETE("api/libraries/{libraryId}/narrators/{narratorId}")
    suspend fun removeNarrator(
        @Path("libraryId") libraryId: String,
        @Path(value = "narratorId", encoded = true) narratorId: String,
    ): Response<AbsUpdatedResponse>

    @GET("api/series/{seriesId}")
    suspend fun getSeriesDetails(@Path("seriesId") seriesId: String): Response<AbsSeriesDetails>

    @PATCH("api/series/{seriesId}")
    suspend fun updateSeries(
        @Path("seriesId") seriesId: String,
        @Body changes: JsonObject,
    ): Response<AbsSeriesDetails>

    @POST("api/items/batch/get")
    suspend fun getItems(@Body request: AbsItemIdsRequest): Response<AbsItemsResponse>

    @POST("api/items/batch/update")
    suspend fun updateItems(@Body updates: JsonArray): Response<AbsBatchUpdateResponse>

    @POST("api/items/batch/quickmatch")
    suspend fun matchItems(@Body request: AbsBatchMatchRequest): Response<Unit>

    @POST("api/items/batch/scan")
    suspend fun scanItems(@Body request: AbsItemIdsRequest): Response<Unit>

    @POST("api/items/batch/delete")
    suspend fun deleteItems(
        @Body request: AbsItemIdsRequest,
        @Query("hard") withFiles: Int?,
    ): Response<Unit>

    @POST("api/tools/batch/embed-metadata")
    suspend fun embedItemsMetadata(@Body request: AbsItemIdsRequest): Response<Unit>

    @PATCH("api/items/{itemId}/tracks")
    suspend fun updateItemTracks(
        @Path("itemId") itemId: String,
        @Body request: JsonObject,
    ): Response<Unit>

    @GET("api/items/{itemId}/metadata-object")
    suspend fun getItemFileTags(@Path("itemId") itemId: String): Response<JsonObject>

    @POST("api/tools/item/{itemId}/embed-metadata")
    suspend fun embedItemMetadata(
        @Path("itemId") itemId: String,
        @Query("backup") keepsCopy: Int?,
    ): Response<Unit>

    @POST("api/tools/item/{itemId}/encode-m4b")
    suspend fun startM4bEncode(
        @Path("itemId") itemId: String,
        @Query("codec") codec: String,
        @Query("bitrate") bitrate: String,
        @Query("channels") channels: String,
    ): Response<Unit>

    @DELETE("api/tools/item/{itemId}/encode-m4b")
    suspend fun cancelM4bEncode(@Path("itemId") itemId: String): Response<Unit>

    @GET("api/tasks?include=queue") suspend fun getQueuedTasks(): Response<AbsQueuedTasksResponse>

    @POST("api/share/mediaitem")
    suspend fun createMediaShare(@Body request: JsonObject): Response<AbsMediaShare>

    @DELETE("api/share/mediaitem/{shareId}")
    suspend fun deleteMediaShare(@Path("shareId") shareId: String): Response<Unit>

    @POST("api/upload") suspend fun uploadItem(@Body body: RequestBody): Response<Unit>

    @GET("api/stats/year/{year}")
    suspend fun getServerYear(@Path("year") year: Int): Response<AbsServerYear>
}
