package com.makd.afinity.data.repository

import com.makd.afinity.data.models.audiobookshelf.AbsYearStats
import com.makd.afinity.data.models.audiobookshelf.AudibleRating
import com.makd.afinity.data.models.audiobookshelf.AudioTrack
import com.makd.afinity.data.models.audiobookshelf.AudiobookshelfSeries
import com.makd.afinity.data.models.audiobookshelf.AudiobookshelfUser
import com.makd.afinity.data.models.audiobookshelf.Author
import com.makd.afinity.data.models.audiobookshelf.Bookmark
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.LibraryStats
import com.makd.afinity.data.models.audiobookshelf.ListeningSessionsResponse
import com.makd.afinity.data.models.audiobookshelf.ListeningStats
import com.makd.afinity.data.models.audiobookshelf.MediaProgress
import com.makd.afinity.data.models.audiobookshelf.PersonalizedView
import com.makd.afinity.data.models.audiobookshelf.PlaybackSession
import com.makd.afinity.data.models.audiobookshelf.SearchResponse
import com.makd.afinity.data.models.server.AddressCheck
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

data class ItemWithProgress(val item: LibraryItem, val progress: MediaProgress?)

interface AudiobookshelfRepository {

    suspend fun verifyServer(url: String): Boolean

    suspend fun verifyAddressIdentity(url: String): AddressCheck

    suspend fun setActiveJellyfinSession(serverId: String, userId: UUID)

    fun clearActiveSession()

    fun clearPersonalizedCache()

    val currentSessionId: StateFlow<String?>

    val isAuthenticated: StateFlow<Boolean>

    val isReachable: StateFlow<Boolean>

    val reconnected: SharedFlow<Unit>

    suspend fun retryConnection()

    suspend fun recheckConnection()

    val currentConfig: StateFlow<AudiobookshelfConfig?>

    suspend fun login(
        serverUrl: String,
        username: String,
        password: String,
    ): Result<AudiobookshelfUser>

    suspend fun logout(): Result<Unit>

    suspend fun validateToken(): Result<Boolean>

    suspend fun getSortingIgnorePrefix(): Boolean

    suspend fun getServerUrl(): String?

    suspend fun hasValidConfiguration(): Boolean

    suspend fun getAllKnownAddresses(): List<String>

    fun getLibrariesFlow(): Flow<List<Library>>

    suspend fun refreshLibraries(): Result<List<Library>>

    suspend fun getLibrary(libraryId: String): Result<Library>

    suspend fun getLibraryStats(libraryId: String): Result<LibraryStats>

    fun getLibraryItemsFlow(libraryId: String): Flow<List<LibraryItem>>

    suspend fun refreshLibraryItems(
        libraryId: String,
        limit: Int = 50,
        page: Int = 0,
        force: Boolean = false,
    ): Result<List<LibraryItem>>

    suspend fun getItemDetails(itemId: String): Result<LibraryItem>

    /** Reads title/author/coverUrl from Room cache only — no network call. */
    suspend fun getCachedItemMetadata(itemId: String): Triple<String, String?, String?>?

    suspend fun getCachedItem(itemId: String): LibraryItem?

    suspend fun getDownloadedEpisodeTracks(itemId: String): Map<String, AudioTrack>

    suspend fun getDownloadedTracks(itemId: String, episodeId: String?): List<AudioTrack>

    suspend fun isCurrentUserAdmin(): Boolean

    suspend fun searchLibrary(
        libraryId: String,
        query: String,
        limit: Int = 6,
    ): Result<SearchResponse>

    fun getSeriesPages(libraryId: String, limit: Int = 20): Flow<List<AudiobookshelfSeries>>

    suspend fun getSeriesItems(
        libraryId: String,
        seriesId: String,
        limit: Int = 4,
    ): Result<SeriesItemsResult>

    val personalizedCache: StateFlow<Map<String, List<PersonalizedView>>>

    suspend fun getPersonalized(
        libraryId: String,
        shelves: List<String>? = null,
        limit: Int = 10,
    ): Result<List<PersonalizedView>>

    fun getInProgressItemsFlow(): Flow<List<ItemWithProgress>>

    fun getBookmarksForItemFlow(itemId: String): Flow<List<Bookmark>>

    suspend fun cacheBookmarks(bookmarks: List<Bookmark>)

    suspend fun refreshBookmarks(): Result<List<Bookmark>>

    suspend fun createBookmark(
        itemId: String,
        timeSeconds: Long,
        title: String,
    ): Result<Unit>

    suspend fun deleteBookmark(itemId: String, serverTime: Double): Result<Unit>

    suspend fun syncPendingBookmarks(): Int

    suspend fun refreshProgress(): Result<List<MediaProgress>>

    suspend fun updateProgress(
        itemId: String,
        episodeId: String?,
        currentTime: Double,
        duration: Double,
        isFinished: Boolean,
        timeListened: Double = 0.0,
    ): Result<MediaProgress>

    suspend fun setContinueListeningHidden(
        itemId: String,
        episodeId: String?,
        hidden: Boolean,
    ): Result<Unit>

    suspend fun setSeriesContinueListeningHidden(seriesId: String, hidden: Boolean): Result<Unit>

    suspend fun applyRemoteProgress(progressList: List<MediaProgress>): Int

    suspend fun applyRemoteItem(item: LibraryItem)

    suspend fun removeRemoteItem(itemId: String)

    fun getProgressForItemFlow(itemId: String): Flow<MediaProgress?>

    fun getEpisodeProgressMapFlow(itemId: String): Flow<Map<String, MediaProgress>>

    fun getAllProgressFlow(): Flow<Map<String, MediaProgress>>

    fun getEpisodeProgressFlow(): Flow<Map<String, MediaProgress>>

    suspend fun startPlaybackSession(itemId: String, episodeId: String?): Result<PlaybackSession>

    suspend fun syncPlaybackSession(
        sessionId: String,
        timeListened: Double,
        currentTime: Double,
        duration: Double,
    ): Result<Unit>

    suspend fun closePlaybackSession(
        sessionId: String,
        currentTime: Double,
        timeListened: Double,
        duration: Double,
    ): Result<Unit>

    suspend fun recordSyncedProgress(
        itemId: String,
        episodeId: String?,
        currentTime: Double,
        duration: Double,
    )

    suspend fun pullServerProgress(itemId: String, episodeId: String?): MediaProgress?

    suspend fun applyRemoteEpisodeAdded(itemId: String)

    val currentActiveContext: Pair<String, UUID>?

    suspend fun syncPendingProgress(serverId: String, userId: UUID): Result<Int>

    suspend fun getGenres(libraryIds: List<String>): Result<List<String>>

    suspend fun getLibraryItemsByGenre(libraryId: String, genre: String): Result<List<LibraryItem>>

    suspend fun getGenreItemsLimited(
        libraryId: String,
        genre: String,
        limit: Int,
    ): Result<List<LibraryItem>>

    suspend fun getListeningStats(): Result<ListeningStats>

    suspend fun getYearStats(year: Int): Result<AbsYearStats>

    suspend fun getCachedItems(itemIds: List<String>): List<LibraryItem>

    suspend fun getListeningSessions(itemsPerPage: Int = 15): Result<ListeningSessionsResponse>

    suspend fun getItemListeningSessions(
        itemId: String,
        itemsPerPage: Int = 50,
    ): Result<ListeningSessionsResponse>

    suspend fun getAuthor(authorId: String): Result<Author>

    suspend fun getFilteredLibraryItems(
        libraryId: String,
        filter: AbsItemFilter,
        limit: Int,
        collapseSeries: Boolean = false,
    ): Result<FilteredItemsResult>

    suspend fun getRandomUnfinishedItems(
        libraryIds: List<String>,
        limit: Int,
    ): Result<List<LibraryItem>>

    suspend fun getAudibleRating(
        itemId: String,
        asin: String?,
        title: String,
        authorName: String?,
        allowNetwork: Boolean = true,
    ): Result<AudibleRating?>
}

class AbsSessionNotFoundException(sessionId: String) :
    Exception("Playback session $sessionId is no longer open on the server")

data class AudiobookshelfConfig(
    val serverUrl: String,
    val absUserId: String,
    val username: String,
    val imageBase: String,
)

data class SeriesItemsResult(val items: List<LibraryItem>, val totalBooks: Int)

data class FilteredItemsResult(val items: List<LibraryItem>, val total: Int)

sealed class AbsItemFilter(val group: String, val value: String) {
    class ByAuthor(authorId: String) : AbsItemFilter("authors", authorId)

    class ByNarrator(name: String) : AbsItemFilter("narrators", name)

    class ByGenre(genre: String) : AbsItemFilter("genres", genre)

    data object NotFinished : AbsItemFilter("progress", "not-finished")
}
