package com.makd.afinity.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.makd.afinity.data.database.entities.AbsDownloadEntity
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadStatus
import java.util.UUID
import kotlinx.coroutines.flow.Flow

@Dao
interface AbsDownloadDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(entity: AbsDownloadEntity)

    @Query("SELECT * FROM abs_downloads WHERE id = :id")
    suspend fun getById(id: UUID): AbsDownloadEntity?

    @Query(
        """SELECT * FROM abs_downloads
           WHERE libraryItemId = :libraryItemId
             AND episodeId IS NULL
             AND jellyfinServerId = :serverId
             AND jellyfinUserId = :userId
           ORDER BY updatedAt DESC
           LIMIT 1""",
    )
    suspend fun getDownloadForBook(
        libraryItemId: String,
        serverId: String,
        userId: String,
    ): AbsDownloadEntity?

    @Query(
        """SELECT * FROM abs_downloads
           WHERE libraryItemId = :libraryItemId
             AND episodeId = :episodeId
             AND jellyfinServerId = :serverId
             AND jellyfinUserId = :userId
           LIMIT 1""",
    )
    suspend fun getDownloadForEpisode(
        libraryItemId: String,
        episodeId: String,
        serverId: String,
        userId: String,
    ): AbsDownloadEntity?

    @Query(
        """SELECT * FROM abs_downloads
           WHERE libraryItemId = :libraryItemId
             AND episodeId IS NOT NULL
             AND status = 'COMPLETED'
             AND jellyfinServerId = :serverId
             AND jellyfinUserId = :userId
           ORDER BY updatedAt DESC
           LIMIT 1""",
    )
    suspend fun getFirstCompletedEpisodeForItem(
        libraryItemId: String,
        serverId: String,
        userId: String,
    ): AbsDownloadEntity?

    @Query(
        """SELECT * FROM abs_downloads
           WHERE libraryItemId = :libraryItemId
             AND episodeId IS NOT NULL
             AND status = 'COMPLETED'
             AND jellyfinServerId = :serverId
             AND jellyfinUserId = :userId
           ORDER BY updatedAt DESC""",
    )
    suspend fun getCompletedEpisodesForItem(
        libraryItemId: String,
        serverId: String,
        userId: String,
    ): List<AbsDownloadEntity>

    @Query(
        """SELECT * FROM abs_downloads
           WHERE status IN ('QUEUED', 'DOWNLOADING')
             AND jellyfinServerId = :serverId
             AND jellyfinUserId = :userId
           ORDER BY createdAt DESC""",
    )
    fun getActiveDownloadsFlow(serverId: String, userId: String): Flow<List<AbsDownloadEntity>>

    @Query(
        """SELECT * FROM abs_downloads
           WHERE status = 'COMPLETED'
             AND jellyfinServerId = :serverId
             AND jellyfinUserId = :userId
           ORDER BY updatedAt DESC""",
    )
    fun getCompletedDownloadsFlow(serverId: String, userId: String): Flow<List<AbsDownloadEntity>>

    @Query(
        """SELECT * FROM abs_downloads
           WHERE status = 'COMPLETED'
             AND jellyfinServerId = :serverId
             AND jellyfinUserId = :userId
           ORDER BY updatedAt DESC""",
    )
    suspend fun getCompletedDownloads(serverId: String, userId: String): List<AbsDownloadEntity>

    @Query(
        """SELECT COUNT(*) FROM abs_downloads
           WHERE libraryItemId = :libraryItemId
             AND episodeId IS NULL
             AND status = 'COMPLETED'
             AND jellyfinServerId = :serverId
             AND jellyfinUserId = :userId""",
    )
    suspend fun isBookDownloaded(libraryItemId: String, serverId: String, userId: String): Int

    @Query(
        """SELECT COUNT(*) FROM abs_downloads
           WHERE libraryItemId = :libraryItemId
             AND episodeId = :episodeId
             AND status = 'COMPLETED'
             AND jellyfinServerId = :serverId
             AND jellyfinUserId = :userId""",
    )
    suspend fun isEpisodeDownloaded(
        libraryItemId: String,
        episodeId: String,
        serverId: String,
        userId: String,
    ): Int

    @Query(
        """UPDATE abs_downloads
           SET status = :status,
               progress = :progress,
               bytesDownloaded = :bytesDownloaded,
               totalBytes = CASE WHEN :totalBytes > 0 THEN :totalBytes ELSE totalBytes END,
               tracksDownloaded = :tracksDownloaded,
               serializedSession = COALESCE(:serializedSession, serializedSession),
               updatedAt = :updatedAt
           WHERE id = :id AND status != 'CANCELLED'""",
    )
    suspend fun updateProgress(
        id: UUID,
        status: AbsDownloadStatus,
        progress: Float,
        bytesDownloaded: Long,
        totalBytes: Long,
        tracksDownloaded: Int,
        serializedSession: String?,
        updatedAt: Long,
    )

    @Query(
        "UPDATE abs_downloads SET status = :status, error = :error, updatedAt = :updatedAt WHERE id = :id",
    )
    suspend fun updateStatus(id: UUID, status: AbsDownloadStatus, error: String?, updatedAt: Long)

    @Query(
        """UPDATE abs_downloads
           SET authorDescription = :description,
               authorImagePath = :imagePath,
               authorTitleCount = :titleCount
           WHERE id = :id""",
    )
    suspend fun updateAuthor(id: UUID, description: String?, imagePath: String?, titleCount: Int?)

    @Query(
        """UPDATE abs_downloads
           SET title = :title,
               authorName = :authorName
           WHERE libraryItemId = :libraryItemId
             AND episodeId IS NULL
             AND jellyfinServerId = :serverId
             AND jellyfinUserId = :userId
             AND (title != :title OR authorName IS NOT :authorName)""",
    )
    suspend fun updateBookNames(
        libraryItemId: String,
        title: String,
        authorName: String?,
        serverId: String,
        userId: String,
    )

    @Query(
        """UPDATE abs_downloads
           SET authorName = :podcastTitle
           WHERE libraryItemId = :libraryItemId
             AND episodeId IS NOT NULL
             AND jellyfinServerId = :serverId
             AND jellyfinUserId = :userId
             AND authorName IS NOT :podcastTitle""",
    )
    suspend fun updatePodcastTitle(
        libraryItemId: String,
        podcastTitle: String,
        serverId: String,
        userId: String,
    )

    @Query(
        """UPDATE abs_downloads
           SET serializedSession = :session
           WHERE id = :id AND serializedSession = :previous""",
    )
    suspend fun replaceSession(id: UUID, previous: String, session: String)

    @Query("DELETE FROM abs_downloads WHERE id = :id") suspend fun deleteById(id: UUID)

    @Query(
        """SELECT COALESCE(SUM(bytesDownloaded), 0) FROM abs_downloads
           WHERE status = 'COMPLETED'
             AND jellyfinServerId = :serverId
             AND jellyfinUserId = :userId""",
    )
    suspend fun getTotalBytesForServer(serverId: String, userId: String): Long

    @Query(
        """SELECT COALESCE(SUM(bytesDownloaded), 0) FROM abs_downloads
           WHERE status = 'COMPLETED'""",
    )
    suspend fun getTotalBytesAllServers(): Long

    @Query(
        """SELECT storageVolumeId, COALESCE(SUM(bytesDownloaded), 0) AS totalBytes
           FROM abs_downloads
           WHERE status = 'COMPLETED'
             AND jellyfinServerId = :serverId
             AND jellyfinUserId = :userId
           GROUP BY storageVolumeId""",
    )
    suspend fun getStorageUsedPerVolume(serverId: String, userId: String): List<VolumeUsage>

    @Query(
        """SELECT storageVolumeId, COALESCE(SUM(bytesDownloaded), 0) AS totalBytes
           FROM abs_downloads
           WHERE status = 'COMPLETED'
           GROUP BY storageVolumeId""",
    )
    suspend fun getStorageUsedPerVolumeAllServers(): List<VolumeUsage>
}
