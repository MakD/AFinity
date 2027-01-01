package com.makd.afinity.data.repository.admin

import android.net.Uri
import androidx.paging.PagingData
import com.makd.afinity.data.models.admin.ServerFolder
import com.makd.afinity.data.models.audiobookshelf.AbsApiKey
import com.makd.afinity.data.models.audiobookshelf.AbsAuthorChangeResponse
import com.makd.afinity.data.models.audiobookshelf.AbsBackup
import com.makd.afinity.data.models.audiobookshelf.AbsBackupJob
import com.makd.afinity.data.models.audiobookshelf.AbsBackupSetup
import com.makd.afinity.data.models.audiobookshelf.AbsBatchMatchRequest
import com.makd.afinity.data.models.audiobookshelf.AbsCachePart
import com.makd.afinity.data.models.audiobookshelf.AbsChapterBook
import com.makd.afinity.data.models.audiobookshelf.AbsChapterPayload
import com.makd.afinity.data.models.audiobookshelf.AbsChapterSaveResult
import com.makd.afinity.data.models.audiobookshelf.AbsChapterSearchResult
import com.makd.afinity.data.models.audiobookshelf.AbsCoverQuery
import com.makd.afinity.data.models.audiobookshelf.AbsCoverSearchEvent
import com.makd.afinity.data.models.audiobookshelf.AbsCreatedLibrary
import com.makd.afinity.data.models.audiobookshelf.AbsDeleteResult
import com.makd.afinity.data.models.audiobookshelf.AbsEditableItem
import com.makd.afinity.data.models.audiobookshelf.AbsEmailSettings
import com.makd.afinity.data.models.audiobookshelf.AbsEncodeOptions
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownload
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownloads
import com.makd.afinity.data.models.audiobookshelf.AbsEreader
import com.makd.afinity.data.models.audiobookshelf.AbsFeedEpisode
import com.makd.afinity.data.models.audiobookshelf.AbsFeedTarget
import com.makd.afinity.data.models.audiobookshelf.AbsFileTag
import com.makd.afinity.data.models.audiobookshelf.AbsGeneralSettings
import com.makd.afinity.data.models.audiobookshelf.AbsImageFile
import com.makd.afinity.data.models.audiobookshelf.AbsItemAudio
import com.makd.afinity.data.models.audiobookshelf.AbsItemFile
import com.makd.afinity.data.models.audiobookshelf.AbsItemFiles
import com.makd.afinity.data.models.audiobookshelf.AbsItemScanResult
import com.makd.afinity.data.models.audiobookshelf.AbsItemShare
import com.makd.afinity.data.models.audiobookshelf.AbsLibraryFormOptions
import com.makd.afinity.data.models.audiobookshelf.AbsLogLine
import com.makd.afinity.data.models.audiobookshelf.AbsMailServer
import com.makd.afinity.data.models.audiobookshelf.AbsMatchQuery
import com.makd.afinity.data.models.audiobookshelf.AbsMatchResult
import com.makd.afinity.data.models.audiobookshelf.AbsMatchRules
import com.makd.afinity.data.models.audiobookshelf.AbsMediaShare
import com.makd.afinity.data.models.audiobookshelf.AbsMetadataProvider
import com.makd.afinity.data.models.audiobookshelf.AbsNarrator
import com.makd.afinity.data.models.audiobookshelf.AbsNewApiKey
import com.makd.afinity.data.models.audiobookshelf.AbsNewMediaShare
import com.makd.afinity.data.models.audiobookshelf.AbsNewMetadataProvider
import com.makd.afinity.data.models.audiobookshelf.AbsNewPodcast
import com.makd.afinity.data.models.audiobookshelf.AbsNewRssFeed
import com.makd.afinity.data.models.audiobookshelf.AbsNewUser
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationDraft
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationLimits
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastFeedPodcast
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastListEntry
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastResult
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastTitle
import com.makd.afinity.data.models.audiobookshelf.AbsRssFeed
import com.makd.afinity.data.models.audiobookshelf.AbsSearchProvider
import com.makd.afinity.data.models.audiobookshelf.AbsSeriesDetails
import com.makd.afinity.data.models.audiobookshelf.AbsServerLog
import com.makd.afinity.data.models.audiobookshelf.AbsServerTotals
import com.makd.afinity.data.models.audiobookshelf.AbsServerYear
import com.makd.afinity.data.models.audiobookshelf.AbsSession
import com.makd.afinity.data.models.audiobookshelf.AbsSessionQuery
import com.makd.afinity.data.models.audiobookshelf.AbsSessionsPage
import com.makd.afinity.data.models.audiobookshelf.AbsSignInSettings
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.data.models.audiobookshelf.AbsTermChange
import com.makd.afinity.data.models.audiobookshelf.AbsTermKind
import com.makd.afinity.data.models.audiobookshelf.AbsTestResult
import com.makd.afinity.data.models.audiobookshelf.AbsUploadFile
import com.makd.afinity.data.models.audiobookshelf.AbsUploadItem
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.data.models.audiobookshelf.AbsUserAccess
import com.makd.afinity.data.models.audiobookshelf.Author
import com.makd.afinity.data.models.audiobookshelf.FilterDataResponse
import com.makd.afinity.data.models.audiobookshelf.Folder
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.ListeningStats
import com.makd.afinity.data.models.audiobookshelf.PodcastEpisode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

interface AbsAdminRepository {

    val tasks: StateFlow<Result<List<AbsTask>>?>

    val itemFilesTask: Flow<AbsTask?>

    val openSessions: StateFlow<Result<List<AbsSession>>?>

    val users: StateFlow<Result<List<AbsUser>>?>

    val libraries: StateFlow<Result<List<Library>>?>

    val removingLibraryIds: StateFlow<Set<String>>

    val contentChanges: Flow<Unit>

    val backupJob: StateFlow<AbsBackupJob?>

    val termChange: StateFlow<AbsTermChange?>

    val metadataProviderChanges: Flow<Unit>

    val feedChanges: Flow<Unit>

    val authorChanges: Flow<Unit>

    val notificationChanges: Flow<Unit>

    val emailChanges: Flow<Unit>

    val failedEpisodeDownloads: Flow<AbsEpisodeDownload>

    val serverResyncs: Flow<Unit>

    val isLive: Flow<Boolean>

    val serverLogLines: Flow<AbsLogLine>

    fun refresh()

    fun cancelScan(libraryId: String): Boolean

    suspend fun getServerTotals(): Result<AbsServerTotals>

    suspend fun getNotifications(): Result<AbsNotificationsResponse>

    suspend fun changeNotificationLimits(
        change: (AbsNotificationLimits) -> AbsNotificationLimits,
    ): Result<Unit>

    suspend fun createNotification(notification: AbsNotificationDraft): Result<Unit>

    suspend fun updateNotification(
        notificationId: String,
        from: AbsNotificationDraft,
        to: AbsNotificationDraft,
    ): Result<Unit>

    suspend fun deleteNotification(notificationId: String): Result<Unit>

    suspend fun testNotification(notificationId: String): Result<AbsTestResult>

    suspend fun fireTestEvent(
        notificationId: String,
        shouldFail: Boolean,
    ): Result<AbsTestResult>

    suspend fun getEmailSettings(): Result<AbsEmailSettings>

    suspend fun updateMailServer(from: AbsMailServer, to: AbsMailServer): Result<Unit>

    suspend fun sendTestEmail(): Result<Unit>

    suspend fun saveEreader(replacedName: String?, ereader: AbsEreader): Result<Unit>

    suspend fun removeEreader(name: String): Result<Unit>

    suspend fun saveOwnEreader(replacedName: String?, name: String, email: String): Result<Unit>

    suspend fun removeOwnEreader(name: String): Result<Unit>

    suspend fun sendEbook(itemId: String, ereaderName: String): Result<Unit>

    suspend fun getSignInSettings(): Result<AbsSignInSettings>

    suspend fun updateSignInSettings(allowsPassword: Boolean?, message: String?): Result<Unit>

    fun getSessionsPaging(query: AbsSessionQuery): Flow<PagingData<AbsSession>>

    suspend fun getUser(userId: String): Result<AbsUser>

    suspend fun getUserListeningStats(userId: String): Result<ListeningStats>

    suspend fun getLatestSession(userId: String): Result<AbsSessionsPage>

    suspend fun getLibraries(): Result<List<Library>>

    suspend fun scanLibrary(libraryId: String): Result<Unit>

    suspend fun getMatchRules(library: Library): Result<AbsMatchRules>

    suspend fun matchLibrary(libraryId: String): Result<Unit>

    suspend fun reorderLibraries(libraryIds: List<String>): Result<Unit>

    suspend fun getGeneralSettings(): Result<AbsGeneralSettings>

    suspend fun updateGeneralSettings(
        changes: JsonObject,
        sortingPrefixes: List<String>?,
    ): Result<Unit>

    suspend fun clearCache(part: AbsCachePart): Result<Unit>

    suspend fun getApiKeys(): Result<List<AbsApiKey>>

    suspend fun createApiKey(key: AbsNewApiKey): Result<AbsApiKey>

    suspend fun updateApiKey(keyId: String, userId: String?, isActive: Boolean?): Result<Unit>

    suspend fun deleteApiKey(keyId: String): Result<Unit>

    suspend fun getMetadataProviders(): Result<List<AbsMetadataProvider>>

    suspend fun addMetadataProvider(provider: AbsNewMetadataProvider): Result<Unit>

    suspend fun removeMetadataProvider(providerId: String): Result<Unit>

    suspend fun getFeeds(): Result<List<AbsRssFeed>>

    suspend fun getSeriesFeed(libraryId: String, seriesId: String): Result<AbsRssFeed?>

    suspend fun openFeed(target: AbsFeedTarget, feed: AbsNewRssFeed): Result<AbsRssFeed>

    suspend fun closeFeed(feedId: String): Result<Unit>

    suspend fun getServerLog(): Result<AbsServerLog>

    suspend fun setLogLevel(level: Int): Result<Unit>

    suspend fun getBackupSetup(): Result<AbsBackupSetup>

    suspend fun updateBackupSettings(changes: JsonObject): Result<Unit>

    suspend fun setBackupFolder(path: String): Result<Unit>

    suspend fun createBackup(): Result<Unit>

    suspend fun uploadBackup(source: Uri): Result<Unit>

    suspend fun downloadBackup(backup: AbsBackup, target: Uri): Result<Unit>

    suspend fun restoreBackup(backupId: String): Result<Unit>

    suspend fun deleteBackup(backupId: String): Result<Unit>

    suspend fun getLibraryFormOptions(): Result<AbsLibraryFormOptions>

    suspend fun createLibrary(
        library: JsonObject,
        scanSchedule: String?,
    ): Result<AbsCreatedLibrary>

    suspend fun updateLibrary(libraryId: String, changes: JsonObject): Result<Library>

    suspend fun addLibraryFolder(libraryId: String, path: String): Result<Unit>

    suspend fun removeLibraryFolder(libraryId: String, folderId: String): Result<Unit>

    suspend fun getServerFolders(path: String?): Result<List<ServerFolder>>

    suspend fun validateSchedule(expression: String): Result<Unit>

    suspend fun deleteLibrary(libraryId: String): Result<Unit>

    suspend fun getIssueCount(libraryId: String): Result<Int>

    suspend fun getItemsWithIssues(libraryId: String): Result<List<LibraryItem>>

    suspend fun deleteItemsWithIssues(libraryId: String): Result<Unit>

    suspend fun getTags(): Result<List<String>>

    suspend fun getTerms(kind: AbsTermKind): Result<List<String>>

    suspend fun changeTerm(change: AbsTermChange): Result<Int?>

    suspend fun getEditableItem(itemId: String): Result<AbsEditableItem>

    suspend fun getKnownNames(libraryId: String): Result<FilterDataResponse>

    suspend fun updateItem(itemId: String, changes: JsonObject): Result<Unit>

    suspend fun getBookProviders(): Result<List<AbsSearchProvider>>

    suspend fun findMatches(query: AbsMatchQuery): Result<List<AbsMatchResult>>

    suspend fun getCoverProviders(isPodcast: Boolean): Result<List<AbsSearchProvider>>

    fun searchCovers(query: AbsCoverQuery): Flow<AbsCoverSearchEvent>

    suspend fun setCoverFromAddress(itemId: String, address: String): Result<Unit>

    suspend fun setCoverFromFile(itemId: String, file: AbsImageFile): Result<Unit>

    suspend fun uploadCover(itemId: String, image: PickedImage): Result<Unit>

    suspend fun removeCover(itemId: String): Result<Unit>

    suspend fun scanItem(itemId: String): Result<AbsItemScanResult>

    suspend fun getItemFiles(itemId: String): Result<AbsItemFiles>

    suspend fun deleteItemFile(
        item: AbsEditableItem,
        file: AbsItemFile,
    ): Result<AbsDeleteResult>

    suspend fun setMainEbook(
        itemId: String,
        file: AbsItemFile,
        isMain: Boolean,
    ): Result<Unit>

    suspend fun getChapterBook(itemId: String): Result<AbsChapterBook>

    suspend fun findChapters(asin: String, region: String): Result<AbsChapterSearchResult>

    suspend fun saveChapters(
        book: AbsChapterBook,
        chapters: List<AbsChapterPayload>,
        overwrite: Boolean,
    ): Result<AbsChapterSaveResult>

    suspend fun deleteItem(item: LibraryItem, withFiles: Boolean): Result<AbsDeleteResult>

    fun observeEpisodeDownloads(libraryId: String): Flow<Result<AbsEpisodeDownloads>>

    suspend fun getPodcastFeed(address: String): Result<List<AbsFeedEpisode>>

    suspend fun downloadEpisodes(itemId: String, episodes: List<AbsFeedEpisode>): Result<Unit>

    suspend fun checkNewEpisodes(itemId: String, newSince: Long?, limit: Int): Result<Int>

    suspend fun clearEpisodeQueue(itemId: String): Result<Unit>

    suspend fun findEpisodes(itemId: String, title: String): Result<List<AbsFeedEpisode>>

    suspend fun matchEpisodes(itemId: String): Result<Int>

    suspend fun updateEpisode(
        itemId: String,
        episodeId: String,
        changes: JsonObject,
    ): Result<Unit>

    suspend fun deleteEpisodes(
        item: LibraryItem,
        episodes: List<PodcastEpisode>,
        withFiles: Boolean,
    ): Result<AbsDeleteResult>

    suspend fun createUser(user: AbsNewUser): Result<AbsUser>

    suspend fun renameUser(userId: String, name: String): Result<AbsUser>

    suspend fun setUserEmail(userId: String, email: String): Result<AbsUser>

    suspend fun setUserPassword(
        userId: String,
        newPassword: String,
        currentPassword: String?,
    ): Result<Unit>

    suspend fun setUserActive(userId: String, isActive: Boolean): Result<AbsUser>

    suspend fun setUserAccess(userId: String, access: AbsUserAccess): Result<AbsUser>

    suspend fun unlinkUserOpenId(userId: String): Result<Unit>

    suspend fun deleteUser(userId: String): Result<Unit>

    suspend fun closeSession(sessionId: String): Result<Unit>

    suspend fun deleteSessions(sessionIds: Collection<String>): Result<Unit>

    suspend fun getLibrary(libraryId: String): Result<Library>

    suspend fun findPodcasts(term: String, country: String): Result<List<AbsPodcastResult>>

    suspend fun getPodcastTitles(libraryId: String): Result<List<AbsPodcastTitle>>

    suspend fun readPodcastFeed(address: String): Result<AbsPodcastFeedPodcast>

    suspend fun addPodcast(
        podcast: AbsNewPodcast,
        folder: Folder,
        libraryId: String,
    ): Result<String>

    suspend fun readPodcastList(source: Uri): Result<List<AbsPodcastListEntry>>

    suspend fun importPodcastList(
        feedUrls: List<String>,
        libraryId: String,
        folderId: String,
        downloadsEpisodes: Boolean,
    ): Result<Unit>

    suspend fun exportPodcastList(libraryId: String, target: Uri): Result<Unit>

    suspend fun getAuthors(libraryId: String): Result<List<Author>>

    suspend fun updateAuthor(
        authorId: String,
        changes: JsonObject,
    ): Result<AbsAuthorChangeResponse>

    suspend fun deleteAuthor(authorId: String): Result<Unit>

    suspend fun matchAuthor(
        authorId: String,
        asin: String,
        name: String,
        region: String,
    ): Result<AbsAuthorChangeResponse>

    suspend fun setAuthorPicture(authorId: String, address: String): Result<Unit>

    suspend fun removeAuthorPicture(authorId: String): Result<Unit>

    suspend fun getNarrators(libraryId: String): Result<List<AbsNarrator>>

    suspend fun renameNarrator(
        libraryId: String,
        narrator: AbsNarrator,
        name: String,
    ): Result<Int>

    suspend fun removeNarrator(libraryId: String, narrator: AbsNarrator): Result<Int>

    suspend fun getSeriesDetails(seriesId: String): Result<AbsSeriesDetails>

    suspend fun updateSeries(seriesId: String, changes: JsonObject): Result<Unit>

    suspend fun getEditableItems(itemIds: List<String>): Result<List<AbsEditableItem>>

    suspend fun updateItems(updates: JsonArray, changesSeries: Boolean): Result<Int>

    suspend fun matchItems(request: AbsBatchMatchRequest): Result<Unit>

    suspend fun scanItems(itemIds: List<String>): Result<Unit>

    suspend fun writeTags(itemIds: List<String>): Result<Unit>

    suspend fun deleteItems(
        libraryId: String,
        itemIds: List<String>,
        withFiles: Boolean,
    ): Result<AbsDeleteResult>

    suspend fun getItemAudio(itemId: String): Result<AbsItemAudio>

    suspend fun updateTracks(itemId: String, request: JsonObject): Result<Unit>

    suspend fun getFileTags(itemId: String): Result<List<AbsFileTag>>

    suspend fun writeItemTags(itemId: String, keepsCopy: Boolean): Result<Unit>

    suspend fun areTagsQueued(itemId: String): Result<Boolean>

    suspend fun makeM4b(itemId: String, options: AbsEncodeOptions): Result<Unit>

    suspend fun cancelM4b(itemId: String): Result<Unit>

    suspend fun getItemShare(itemId: String): Result<AbsItemShare>

    suspend fun createShare(share: AbsNewMediaShare): Result<AbsMediaShare>

    suspend fun closeShare(shareId: String): Result<Unit>

    suspend fun describeUploadFiles(files: List<Uri>): List<AbsUploadFile>

    suspend fun describeUploadFolder(folder: Uri): List<AbsUploadFile>

    suspend fun checkUploadPath(folder: Folder, directory: String): Result<Unit>

    suspend fun uploadItem(
        item: AbsUploadItem,
        library: Library,
        folder: Folder,
        onProgress: (sentBytes: Long) -> Unit,
    ): Result<Unit>

    suspend fun getServerYear(year: Int): Result<AbsServerYear>
}
