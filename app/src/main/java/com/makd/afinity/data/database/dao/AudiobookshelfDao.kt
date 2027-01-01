package com.makd.afinity.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.makd.afinity.data.database.entities.AudiobookshelfAddressEntity
import com.makd.afinity.data.database.entities.AudiobookshelfBookmarkEntity
import com.makd.afinity.data.database.entities.AudiobookshelfConfigEntity
import com.makd.afinity.data.database.entities.AudiobookshelfEpisodeEntity
import com.makd.afinity.data.database.entities.AudiobookshelfItemEntity
import com.makd.afinity.data.database.entities.AudiobookshelfLibraryEntity
import com.makd.afinity.data.database.entities.AudiobookshelfProgressEntity
import java.util.UUID
import kotlinx.coroutines.flow.Flow

@Dao
interface AudiobookshelfDao {

    @Query(
        "SELECT * FROM audiobookshelf_config WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun getConfig(serverId: String, userId: String): AudiobookshelfConfigEntity?

    @Query(
        "SELECT * FROM audiobookshelf_config WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    fun getConfigFlow(serverId: String, userId: String): Flow<AudiobookshelfConfigEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConfig(config: AudiobookshelfConfigEntity)

    @Query(
        "UPDATE audiobookshelf_config SET userType = :userType WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun updateUserType(serverId: String, userId: String, userType: String?)

    @Query(
        "UPDATE audiobookshelf_config SET username = :username WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun updateUsername(serverId: String, userId: String, username: String)

    @Query(
        "DELETE FROM audiobookshelf_config WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteConfig(serverId: String, userId: String)

    @Query(
        "SELECT * FROM audiobookshelf_libraries WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId ORDER BY displayOrder ASC",
    )
    fun getLibrariesFlow(serverId: String, userId: String): Flow<List<AudiobookshelfLibraryEntity>>

    @Query(
        "SELECT * FROM audiobookshelf_libraries WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId ORDER BY displayOrder ASC",
    )
    suspend fun getLibraries(serverId: String, userId: String): List<AudiobookshelfLibraryEntity>

    @Query(
        "SELECT * FROM audiobookshelf_libraries WHERE id = :libraryId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun getLibrary(
        libraryId: String,
        serverId: String,
        userId: String,
    ): AudiobookshelfLibraryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLibraries(libraries: List<AudiobookshelfLibraryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLibrary(library: AudiobookshelfLibraryEntity)

    @Query(
        "DELETE FROM audiobookshelf_libraries WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteAllLibraries(serverId: String, userId: String)

    @Query(
        "SELECT * FROM audiobookshelf_items WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND libraryId = :libraryId ORDER BY title ASC",
    )
    fun getItemsFlow(
        serverId: String,
        userId: String,
        libraryId: String,
    ): Flow<List<AudiobookshelfItemEntity>>

    @Query(
        "SELECT * FROM audiobookshelf_items WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND libraryId = :libraryId ORDER BY title ASC",
    )
    suspend fun getItems(
        serverId: String,
        userId: String,
        libraryId: String,
    ): List<AudiobookshelfItemEntity>

    @Query(
        "SELECT * FROM audiobookshelf_items WHERE id = :itemId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun getItem(itemId: String, serverId: String, userId: String): AudiobookshelfItemEntity?

    @Query(
        "SELECT * FROM audiobookshelf_items WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND id IN (:itemIds)",
    )
    suspend fun getItemsByIds(
        serverId: String,
        userId: String,
        itemIds: List<String>,
    ): List<AudiobookshelfItemEntity>

    @Query(
        "SELECT id FROM audiobookshelf_items WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND id IN (:itemIds)",
    )
    suspend fun getExistingItemIds(
        serverId: String,
        userId: String,
        itemIds: List<String>,
    ): List<String>

    @Query(
        "SELECT numEpisodesIncomplete FROM audiobookshelf_items WHERE id = :itemId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun getNumEpisodesIncomplete(itemId: String, serverId: String, userId: String): Int?

    @Query(
        "UPDATE audiobookshelf_items SET numEpisodesIncomplete = MAX(numEpisodesIncomplete + :delta, 0) WHERE id = :itemId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId AND numEpisodesIncomplete IS NOT NULL",
    )
    suspend fun adjustNumEpisodesIncomplete(
        itemId: String,
        serverId: String,
        userId: String,
        delta: Int,
    )

    @Query(
        "SELECT * FROM audiobookshelf_episodes WHERE libraryItemId = :itemId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId ORDER BY episodeIndex ASC, publishedAt DESC",
    )
    suspend fun getEpisodesForItem(
        itemId: String,
        serverId: String,
        userId: String,
    ): List<AudiobookshelfEpisodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpisodes(episodes: List<AudiobookshelfEpisodeEntity>)

    @Query(
        "DELETE FROM audiobookshelf_episodes WHERE libraryItemId = :itemId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteEpisodesForItem(itemId: String, serverId: String, userId: String)

    @Transaction
    suspend fun replaceEpisodesForItem(
        itemId: String,
        serverId: String,
        userId: String,
        episodes: List<AudiobookshelfEpisodeEntity>,
    ) {
        deleteEpisodesForItem(itemId, serverId, userId)
        if (episodes.isNotEmpty()) {
            insertEpisodes(episodes)
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<AudiobookshelfItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: AudiobookshelfItemEntity)

    @Query(
        "DELETE FROM audiobookshelf_items WHERE id = :itemId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteItem(itemId: String, serverId: String, userId: String)

    @Query(
        "DELETE FROM audiobookshelf_items WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND libraryId = :libraryId",
    )
    suspend fun deleteItemsByLibrary(serverId: String, userId: String, libraryId: String)

    @Query(
        "DELETE FROM audiobookshelf_items WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND libraryId = :libraryId AND cachedAt < :threshold",
    )
    suspend fun deleteStaleItemsByLibrary(
        serverId: String,
        userId: String,
        libraryId: String,
        threshold: Long,
    )

    @Query(
        "SELECT MIN(cachedAt) FROM audiobookshelf_items WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND libraryId = :libraryId",
    )
    suspend fun getOldestCachedAtForLibrary(
        serverId: String,
        userId: String,
        libraryId: String,
    ): Long?

    @Query(
        "SELECT COUNT(*) FROM audiobookshelf_items WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND libraryId = :libraryId",
    )
    suspend fun countItemsForLibrary(serverId: String, userId: String, libraryId: String): Int

    @Query(
        "SELECT (SELECT COUNT(*) FROM audiobookshelf_items) + (SELECT COUNT(*) FROM audiobookshelf_libraries) + (SELECT COUNT(*) FROM audiobookshelf_episodes)",
    )
    suspend fun cachedEntryCount(): Int

    @Query("DELETE FROM audiobookshelf_items") suspend fun deleteAllItems()

    @Query("DELETE FROM audiobookshelf_episodes") suspend fun deleteAllEpisodes()

    @Query("DELETE FROM audiobookshelf_libraries") suspend fun deleteAllLibraries()

    @Query(
        "DELETE FROM audiobookshelf_items WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteAllItems(serverId: String, userId: String)

    @Query(
        "SELECT * FROM audiobookshelf_items WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND (title LIKE '%' || :query || '%' OR authorName LIKE '%' || :query || '%') ORDER BY title ASC",
    )
    suspend fun searchItems(
        serverId: String,
        userId: String,
        query: String,
    ): List<AudiobookshelfItemEntity>

    @Query(
        "SELECT * FROM audiobookshelf_progress WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId ORDER BY lastUpdate DESC",
    )
    fun getAllProgressFlow(
        serverId: String,
        userId: String,
    ): Flow<List<AudiobookshelfProgressEntity>>

    @Query(
        "SELECT * FROM audiobookshelf_progress WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND isFinished = 0 ORDER BY lastUpdate DESC",
    )
    fun getInProgressFlow(
        serverId: String,
        userId: String,
    ): Flow<List<AudiobookshelfProgressEntity>>

    @Query(
        "SELECT * FROM audiobookshelf_progress WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND isFinished = 0 ORDER BY lastUpdate DESC",
    )
    suspend fun getInProgress(serverId: String, userId: String): List<AudiobookshelfProgressEntity>

    @Query(
        "SELECT * FROM audiobookshelf_progress WHERE libraryItemId = :itemId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId AND (episodeId IS NULL OR episodeId = '')",
    )
    suspend fun getProgressForItem(
        itemId: String,
        serverId: String,
        userId: String,
    ): AudiobookshelfProgressEntity?

    @Query(
        "DELETE FROM audiobookshelf_progress WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND libraryItemId = :itemId AND episodeId = :episodeId AND id != :keepId",
    )
    suspend fun deleteDuplicateEpisodeProgress(
        serverId: String,
        userId: String,
        itemId: String,
        episodeId: String,
        keepId: String,
    )

    @Query(
        "DELETE FROM audiobookshelf_progress WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND libraryItemId = :itemId AND (episodeId IS NULL OR episodeId = '') AND id != :keepId",
    )
    suspend fun deleteDuplicateItemProgress(
        serverId: String,
        userId: String,
        itemId: String,
        keepId: String,
    )

    @Query(
        "SELECT * FROM audiobookshelf_progress WHERE libraryItemId = :itemId AND episodeId = :episodeId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun getProgressForEpisode(
        itemId: String,
        episodeId: String,
        serverId: String,
        userId: String,
    ): AudiobookshelfProgressEntity?

    @Query(
        "SELECT * FROM audiobookshelf_progress WHERE libraryItemId = :itemId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId AND (episodeId IS NULL OR episodeId = '')",
    )
    fun getProgressForItemFlow(
        itemId: String,
        serverId: String,
        userId: String,
    ): Flow<AudiobookshelfProgressEntity?>

    @Query(
        "SELECT * FROM audiobookshelf_progress WHERE libraryItemId = :itemId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId AND episodeId IS NOT NULL AND episodeId != ''",
    )
    fun getEpisodeProgressFlow(
        itemId: String,
        serverId: String,
        userId: String,
    ): Flow<List<AudiobookshelfProgressEntity>>

    @Query(
        "SELECT * FROM audiobookshelf_progress WHERE pendingSync = 1 AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun getPendingSyncProgress(
        serverId: String,
        userId: String,
    ): List<AudiobookshelfProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgress(progress: AudiobookshelfProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgressList(progressList: List<AudiobookshelfProgressEntity>)

    @Query(
        "UPDATE audiobookshelf_progress SET hideFromContinueListening = :hidden WHERE libraryItemId = :itemId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId AND ((:episodeId IS NULL AND (episodeId IS NULL OR episodeId = '')) OR episodeId = :episodeId)",
    )
    suspend fun setHideFromContinueListening(
        itemId: String,
        episodeId: String?,
        serverId: String,
        userId: String,
        hidden: Boolean,
    )

    @Query(
        "UPDATE audiobookshelf_progress SET pendingSync = 0, localSessionListened = localSessionListened + pendingTimeListened, pendingTimeListened = 0 WHERE id = :progressId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId AND lastUpdate = :lastUpdate",
    )
    suspend fun markSyncedIfUnchanged(
        progressId: String,
        serverId: String,
        userId: String,
        lastUpdate: Long,
    ): Int

    @Query(
        "UPDATE audiobookshelf_progress SET localSessionId = NULL, localSessionStart = 0, localSessionListened = 0 WHERE libraryItemId = :itemId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId AND ((:episodeId IS NULL AND (episodeId IS NULL OR episodeId = '')) OR episodeId = :episodeId) AND pendingSync = 0 AND localSessionId IS NOT NULL",
    )
    suspend fun endLocalSession(
        itemId: String,
        episodeId: String?,
        serverId: String,
        userId: String,
    )

    @Query(
        "DELETE FROM audiobookshelf_progress WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteAllProgress(serverId: String, userId: String)

    @Query(
        "DELETE FROM audiobookshelf_progress WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND pendingSync = 0",
    )
    suspend fun deleteSyncedProgress(serverId: String, userId: String)

    @Query(
        "DELETE FROM audiobookshelf_progress WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND pendingSync = 0 AND id NOT IN (:keptIds)",
    )
    suspend fun deleteSyncedProgressExcept(
        serverId: String,
        userId: String,
        keptIds: List<String>,
    )

    @Query(
        "SELECT * FROM audiobookshelf_bookmarks WHERE libraryItemId = :itemId AND deleted = 0 " +
            "AND jellyfinServerId = :serverId AND jellyfinUserId = :userId ORDER BY time ASC",
    )
    fun getBookmarksForItemFlow(
        itemId: String,
        serverId: String,
        userId: String,
    ): Flow<List<AudiobookshelfBookmarkEntity>>

    @Query(
        "SELECT * FROM audiobookshelf_bookmarks WHERE pendingSync = 1 " +
            "AND jellyfinServerId = :serverId AND jellyfinUserId = :userId ORDER BY updatedAt ASC",
    )
    suspend fun getPendingSyncBookmarks(
        serverId: String,
        userId: String,
    ): List<AudiobookshelfBookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: AudiobookshelfBookmarkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmarks(bookmarks: List<AudiobookshelfBookmarkEntity>)

    @Query(
        "DELETE FROM audiobookshelf_bookmarks WHERE libraryItemId = :itemId AND time = :time " +
            "AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteBookmarkRow(
        itemId: String,
        time: Long,
        serverId: String,
        userId: String,
    )

    @Query(
        "DELETE FROM audiobookshelf_bookmarks WHERE pendingSync = 0 " +
            "AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteSyncedBookmarks(serverId: String, userId: String)

    @Query(
        "DELETE FROM audiobookshelf_bookmarks WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteAllBookmarks(serverId: String, userId: String)

    @Query(
        "DELETE FROM audiobookshelf_items WHERE cachedAt < :expiryTime AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteExpiredItems(expiryTime: Long, serverId: String, userId: String)

    @Query(
        "DELETE FROM audiobookshelf_libraries WHERE cachedAt < :expiryTime AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteExpiredLibraries(expiryTime: Long, serverId: String, userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAddress(address: AudiobookshelfAddressEntity)

    @Query(
        "SELECT * FROM audiobookshelf_addresses WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun getAddresses(serverId: String, userId: String): List<AudiobookshelfAddressEntity>

    @Query(
        "SELECT * FROM audiobookshelf_addresses WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND address = :address",
    )
    suspend fun getAddressByUrl(
        serverId: String,
        userId: String,
        address: String,
    ): AudiobookshelfAddressEntity?

    @Query("SELECT address FROM audiobookshelf_addresses")
    suspend fun getAllAddressStrings(): List<String>

    @Query("DELETE FROM audiobookshelf_addresses WHERE id = :addressId")
    suspend fun deleteAddress(addressId: UUID)

    @Query(
        "DELETE FROM audiobookshelf_addresses WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteAllAddresses(serverId: String, userId: String)
}
