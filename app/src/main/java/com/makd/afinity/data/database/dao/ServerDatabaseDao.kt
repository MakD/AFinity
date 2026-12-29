package com.makd.afinity.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.makd.afinity.data.database.entities.AfinityEpisodeDto
import com.makd.afinity.data.database.entities.AfinityMediaStreamDto
import com.makd.afinity.data.database.entities.AfinityMovieDto
import com.makd.afinity.data.database.entities.AfinitySeasonDto
import com.makd.afinity.data.database.entities.AfinitySegmentDto
import com.makd.afinity.data.database.entities.AfinityShowDto
import com.makd.afinity.data.database.entities.AfinitySourceDto
import com.makd.afinity.data.database.entities.AfinityTrickplayInfoDto
import com.makd.afinity.data.database.entities.DownloadDto
import com.makd.afinity.data.models.download.DownloadStatus
import com.makd.afinity.data.models.user.AfinityUserDataDto
import java.util.UUID
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ServerDatabaseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertMovie(movie: AfinityMovieDto)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertShow(show: AfinityShowDto)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSeason(season: AfinitySeasonDto)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertEpisode(episode: AfinityEpisodeDto)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSource(source: AfinitySourceDto)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertMediaStream(stream: AfinityMediaStreamDto)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertTrickplayInfo(trickplayInfo: AfinityTrickplayInfoDto)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSegment(segment: AfinitySegmentDto)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertUserData(userData: AfinityUserDataDto)

    @Query("SELECT * FROM movies WHERE id = :movieId")
    abstract suspend fun getMovie(movieId: UUID): AfinityMovieDto?

    @Query("SELECT * FROM shows WHERE id = :showId")
    abstract suspend fun getShow(showId: UUID): AfinityShowDto?

    @Query("SELECT * FROM seasons WHERE id = :seasonId")
    abstract suspend fun getSeason(seasonId: UUID): AfinitySeasonDto?

    @Query("SELECT * FROM episodes WHERE id = :episodeId")
    abstract suspend fun getEpisode(episodeId: UUID): AfinityEpisodeDto?

    @Query("SELECT * FROM sources WHERE id = :sourceId")
    abstract suspend fun getSource(sourceId: String): AfinitySourceDto?

    @Query("SELECT * FROM sources WHERE itemId = :itemId")
    abstract suspend fun getSources(itemId: UUID): List<AfinitySourceDto>

    @Query("SELECT * FROM mediastreams WHERE sourceId = :sourceId")
    abstract suspend fun getMediaStreamsBySourceId(sourceId: String): List<AfinityMediaStreamDto>

    @Query("SELECT * FROM trickplayInfos WHERE sourceId = :sourceId")
    abstract suspend fun getTrickplayInfo(sourceId: String): AfinityTrickplayInfoDto?

    @Query("SELECT * FROM userdata WHERE userId = :userId AND itemId = :itemId")
    abstract suspend fun getUserData(userId: UUID, itemId: UUID): AfinityUserDataDto?

    @Transaction
    open suspend fun getUserDataOrCreateNew(
        itemId: UUID,
        userId: UUID,
        serverId: String,
    ): AfinityUserDataDto {
        return getUserData(userId, itemId)
            ?: AfinityUserDataDto(
                    userId = userId,
                    itemId = itemId,
                    serverId = serverId,
                    played = false,
                    favorite = false,
                    playbackPositionTicks = 0L,
                    likes = false,
                )
                .also { insertUserData(it) }
    }

    @Query("SELECT * FROM seasons WHERE seriesId = :seriesId ORDER BY indexNumber ASC")
    abstract suspend fun getSeasonsForSeries(seriesId: UUID): List<AfinitySeasonDto>

    @Query("SELECT * FROM episodes WHERE seasonId = :seasonId ORDER BY indexNumber ASC")
    abstract suspend fun getEpisodesForSeason(seasonId: UUID): List<AfinityEpisodeDto>

    @Query(
        "SELECT * FROM episodes WHERE seriesId = :seriesId ORDER BY parentIndexNumber ASC, indexNumber ASC",
    )
    abstract suspend fun getEpisodesForSeries(seriesId: UUID): List<AfinityEpisodeDto>

    @Query("SELECT * FROM segments WHERE itemId = :itemId")
    abstract suspend fun getSegmentsForItem(itemId: UUID): List<AfinitySegmentDto>

    @Query("DELETE FROM segments WHERE itemId = :itemId")
    abstract suspend fun deleteSegmentsForItem(itemId: UUID)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSegments(segments: List<AfinitySegmentDto>)

    @Transaction
    open suspend fun replaceSegmentsForItem(itemId: UUID, segments: List<AfinitySegmentDto>) {
        deleteSegmentsForItem(itemId)
        insertSegments(segments)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertDownload(download: DownloadDto)

    @Query("SELECT * FROM downloads WHERE id = :downloadId")
    abstract suspend fun getDownload(downloadId: UUID): DownloadDto?

    @Query("SELECT * FROM downloads WHERE itemId = :itemId")
    abstract suspend fun getDownloadByItemId(itemId: UUID): DownloadDto?

    @Query(
        "SELECT runtimeTicks FROM downloads WHERE itemId = :itemId AND sourceId = :sourceId LIMIT 1",
    )
    abstract suspend fun getDownloadRuntimeTicks(itemId: UUID, sourceId: String): Long?

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    abstract fun getAllDownloadsFlow(): Flow<List<DownloadDto>>

    @Query("SELECT * FROM downloads WHERE status IN (:statuses) ORDER BY createdAt DESC")
    abstract fun getDownloadsByStatusFlow(statuses: List<DownloadStatus>): Flow<List<DownloadDto>>

    @Query("SELECT * FROM downloads WHERE status = :status ORDER BY createdAt DESC")
    abstract suspend fun getDownloadsByStatus(status: DownloadStatus): List<DownloadDto>

    @Query("DELETE FROM downloads WHERE id = :downloadId")
    abstract suspend fun deleteDownload(downloadId: UUID)

    @Query(
        "UPDATE downloads SET progress = :progress, bytesDownloaded = :bytesDownloaded, totalBytes = :totalBytes, updatedAt = :updatedAt WHERE id = :downloadId",
    )
    abstract suspend fun updateDownloadProgress(
        downloadId: UUID,
        progress: Float,
        bytesDownloaded: Long,
        totalBytes: Long,
        updatedAt: Long,
    )

    @Query("DELETE FROM downloads WHERE status = :status")
    abstract suspend fun deleteDownloadsByStatus(status: DownloadStatus)

    @Query(
        "SELECT * FROM downloads WHERE itemId = :itemId AND serverId = :serverId AND userId = :userId",
    )
    abstract suspend fun getDownloadByItemIdScoped(
        itemId: UUID,
        serverId: String,
        userId: UUID,
    ): DownloadDto?

    @Query(
        "SELECT * FROM downloads WHERE serverId = :serverId AND userId = :userId ORDER BY createdAt DESC",
    )
    abstract fun getAllDownloadsFlowScoped(serverId: String, userId: UUID): Flow<List<DownloadDto>>

    @Query(
        "SELECT * FROM downloads WHERE status IN (:statuses) AND serverId = :serverId AND userId = :userId ORDER BY createdAt DESC",
    )
    abstract fun getDownloadsByStatusFlowScoped(
        statuses: List<DownloadStatus>,
        serverId: String,
        userId: UUID,
    ): Flow<List<DownloadDto>>

    @Query(
        "SELECT COALESCE(SUM(totalBytes), 0) FROM downloads WHERE serverId = :serverId AND status = 'COMPLETED'",
    )
    abstract suspend fun getTotalBytesForServer(serverId: String): Long

    @Query("SELECT COALESCE(SUM(totalBytes), 0) FROM downloads WHERE status = 'COMPLETED'")
    abstract suspend fun getTotalBytesAllServers(): Long

    @Query(
        "SELECT * FROM downloads WHERE seriesId = :albumSeriesId AND serverId = :serverId AND userId = :userId AND itemType = 'Audio' AND status = 'COMPLETED' ORDER BY seasonNumber ASC, episodeNumber ASC",
    )
    abstract suspend fun getCompletedAudioDownloadsByAlbum(
        albumSeriesId: String,
        serverId: String,
        userId: UUID,
    ): List<DownloadDto>

    @Query(
        "SELECT COUNT(*) FROM downloads WHERE seriesId = :seriesId AND serverId = :serverId AND userId = :userId",
    )
    abstract suspend fun countDownloadsWithSeriesId(
        seriesId: String,
        serverId: String,
        userId: UUID,
    ): Int

    @Query(
        "SELECT storageVolumeId, COALESCE(SUM(totalBytes), 0) AS totalBytes FROM downloads WHERE serverId = :serverId AND status = 'COMPLETED' GROUP BY storageVolumeId",
    )
    abstract suspend fun getTotalBytesPerVolumeForServer(serverId: String): List<VolumeUsage>

    @Query(
        "SELECT storageVolumeId, COALESCE(SUM(totalBytes), 0) AS totalBytes FROM downloads WHERE status = 'COMPLETED' GROUP BY storageVolumeId",
    )
    abstract suspend fun getTotalBytesPerVolume(): List<VolumeUsage>

    @Query("UPDATE downloads SET serverId = :serverId, userId = :userId WHERE serverId = ''")
    abstract suspend fun backfillEmptyServerIds(serverId: String, userId: UUID)

    @Query("DELETE FROM movies WHERE id = :movieId") abstract suspend fun deleteMovie(movieId: UUID)

    @Query("DELETE FROM shows WHERE id = :showId") abstract suspend fun deleteShow(showId: UUID)

    @Query(
        "SELECT DISTINCT seriesId FROM downloads WHERE serverId = :serverId AND userId = :userId AND itemType = 'Episode' AND seriesId IS NOT NULL",
    )
    abstract suspend fun getEpisodeDownloadSeriesIds(serverId: String, userId: UUID): List<String>

    @Query(
        "UPDATE downloads SET seriesId = :newId WHERE seriesId = :oldId AND serverId = :serverId AND itemType = 'Episode'",
    )
    abstract suspend fun rekeyEpisodeDownloads(oldId: String, newId: String, serverId: String)

    @Query("UPDATE seasons SET seriesId = :newId WHERE seriesId = :oldId")
    abstract suspend fun rekeySeasons(oldId: UUID, newId: UUID)

    @Query("UPDATE episodes SET seriesId = :newId WHERE seriesId = :oldId")
    abstract suspend fun rekeyEpisodes(oldId: UUID, newId: UUID)

    @Transaction
    open suspend fun rekeyShow(oldId: UUID, newId: UUID, serverId: String) {
        if (getShow(newId) == null) {
            getShow(oldId)?.let { insertShow(it.copy(id = newId)) }
        }
        if (getShow(newId) != null) {
            rekeySeasons(oldId, newId)
            rekeyEpisodes(oldId, newId)
            deleteShow(oldId)
        }
        rekeyEpisodeDownloads(oldId.toString(), newId.toString(), serverId)
    }

    @Query("DELETE FROM seasons WHERE id = :seasonId")
    abstract suspend fun deleteSeason(seasonId: UUID)

    @Query("DELETE FROM episodes WHERE id = :episodeId")
    abstract suspend fun deleteEpisode(episodeId: UUID)

    @Query("DELETE FROM sources WHERE id = :sourceId")
    abstract suspend fun deleteSource(sourceId: String)

    @Query("DELETE FROM userdata WHERE userId = :userId AND itemId = :itemId")
    abstract suspend fun deleteUserData(userId: UUID, itemId: UUID)

    @Query("DELETE FROM movies WHERE serverId = :serverId")
    abstract suspend fun deleteMoviesByServerId(serverId: String)

    @Query("DELETE FROM videos WHERE serverId = :serverId")
    abstract suspend fun deleteVideosByServerId(serverId: String)

    @Query("DELETE FROM music_videos WHERE serverId = :serverId")
    abstract suspend fun deleteMusicVideosByServerId(serverId: String)

    @Query("DELETE FROM books WHERE serverId = :serverId")
    abstract suspend fun deleteBooksByServerId(serverId: String)

    @Query("DELETE FROM audiobook_parts WHERE serverId = :serverId")
    abstract suspend fun deleteAudiobookPartsByServerId(serverId: String)

    @Query("DELETE FROM shows WHERE serverId = :serverId")
    abstract suspend fun deleteShowsByServerId(serverId: String)

    @Query("DELETE FROM seasons WHERE serverId = :serverId")
    abstract suspend fun deleteSeasonsByServerId(serverId: String)

    @Query("DELETE FROM episodes WHERE serverId = :serverId")
    abstract suspend fun deleteEpisodesByServerId(serverId: String)

    @Query("DELETE FROM userdata WHERE serverId = :serverId")
    abstract suspend fun deleteUserDataByServerId(serverId: String)

    @Query("DELETE FROM downloads WHERE serverId = :serverId")
    abstract suspend fun deleteDownloadsByServerId(serverId: String)

    @Query(
        "DELETE FROM sources WHERE itemId NOT IN (SELECT id FROM movies UNION ALL SELECT id FROM shows UNION ALL SELECT id FROM episodes)",
    )
    abstract suspend fun deleteOrphanedSources()

    @Query("DELETE FROM mediastreams WHERE sourceId NOT IN (SELECT id FROM sources)")
    abstract suspend fun deleteOrphanedMediaStreams()

    @Query("DELETE FROM genre_cache WHERE serverId = :serverId")
    abstract suspend fun deleteGenreCacheByServerId(serverId: String)

    @Query("DELETE FROM genre_movie_cache WHERE serverId = :serverId")
    abstract suspend fun deleteGenreMovieCacheByServerId(serverId: String)

    @Query("DELETE FROM show_genre_cache WHERE serverId = :serverId")
    abstract suspend fun deleteShowGenreCacheByServerId(serverId: String)

    @Query("DELETE FROM genre_show_cache WHERE serverId = :serverId")
    abstract suspend fun deleteGenreShowCacheByServerId(serverId: String)

    @Query("DELETE FROM top_people_cache WHERE serverId = :serverId")
    abstract suspend fun deleteTopPeopleCacheByServerId(serverId: String)

    @Query("DELETE FROM person_section_cache WHERE serverId = :serverId")
    abstract suspend fun deletePersonSectionCacheByServerId(serverId: String)

    @Query("DELETE FROM item_metadata_cache WHERE serverId = :serverId")
    abstract suspend fun deleteItemMetadataCacheByServerId(serverId: String)

    @Query("DELETE FROM jellyfin_stats_cache WHERE serverId = :serverId")
    abstract suspend fun deleteJellyfinStatsCacheByServerId(serverId: String)

    @Query("DELETE FROM server_storage_cache WHERE serverId = :serverId")
    abstract suspend fun deleteServerStorageCacheByServerId(serverId: String)

    @Query("DELETE FROM jellyseerr_requests WHERE jellyfinServerId = :serverId")
    abstract suspend fun deleteJellyseerrRequestsByServerId(serverId: String)

    @Query("DELETE FROM jellyseerr_config WHERE jellyfinServerId = :serverId")
    abstract suspend fun deleteJellyseerrConfigByServerId(serverId: String)

    @Query("SELECT * FROM downloads WHERE serverId = :serverId AND userId = :userId")
    abstract suspend fun getDownloadsForUser(serverId: String, userId: UUID): List<DownloadDto>

    @Query(
        "SELECT id FROM abs_downloads WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    abstract suspend fun getAbsDownloadIdsForUser(serverId: String, userId: String): List<UUID>

    @Query("DELETE FROM userdata WHERE userId = :userId AND serverId = :serverId")
    abstract suspend fun deleteUserDataForUser(userId: UUID, serverId: String)

    @Query("DELETE FROM play_history WHERE userId = :userId AND serverId = :serverId")
    abstract suspend fun deletePlayHistoryForUser(userId: UUID, serverId: String)

    @Query("DELETE FROM play_history WHERE serverId = :serverId")
    abstract suspend fun deletePlayHistoryByServerId(serverId: String)

    @Query("DELETE FROM year_estimate WHERE userId = :userId AND serverId = :serverId")
    abstract suspend fun deleteYearEstimateForUser(userId: UUID, serverId: String)

    @Query("DELETE FROM year_estimate WHERE serverId = :serverId")
    abstract suspend fun deleteYearEstimateByServerId(serverId: String)

    @Query(
        "DELETE FROM played_items WHERE serverId = :serverId AND itemId NOT IN (SELECT itemId FROM play_history WHERE serverId = :serverId) AND itemId NOT IN (SELECT itemId FROM year_estimate WHERE serverId = :serverId)",
    )
    abstract suspend fun deleteOrphanedPlayedItems(serverId: String)

    @Query("DELETE FROM downloads WHERE serverId = :serverId AND userId = :userId")
    abstract suspend fun deleteDownloadsForUser(serverId: String, userId: UUID)

    @Query(
        "DELETE FROM abs_downloads WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    abstract suspend fun deleteAbsDownloadsForUser(serverId: String, userId: String)

    @Query(
        "DELETE FROM jellyseerr_config WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    abstract suspend fun deleteJellyseerrConfigForUser(serverId: String, userId: String)

    @Query(
        "DELETE FROM audiobookshelf_config WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    abstract suspend fun deleteAudiobookshelfConfigForUser(serverId: String, userId: String)

    @Query(
        "DELETE FROM audiobookshelf_libraries WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    abstract suspend fun deleteAudiobookshelfLibrariesForUser(serverId: String, userId: String)

    @Query(
        "DELETE FROM audiobookshelf_items WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    abstract suspend fun deleteAudiobookshelfItemsForUser(serverId: String, userId: String)

    @Query(
        "DELETE FROM audiobookshelf_progress WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    abstract suspend fun deleteAudiobookshelfProgressForUser(serverId: String, userId: String)

    @Query("DELETE FROM music_tracks WHERE serverId = :serverId AND userId = :userId")
    abstract suspend fun deleteMusicTracksForUser(serverId: String, userId: String)

    @Query("DELETE FROM music_albums WHERE serverId = :serverId AND userId = :userId")
    abstract suspend fun deleteMusicAlbumsForUser(serverId: String, userId: String)

    @Query("DELETE FROM music_lyrics WHERE serverId = :serverId AND userId = :userId")
    abstract suspend fun deleteMusicLyricsForUser(serverId: String, userId: String)

    @Query("DELETE FROM item_metadata_cache WHERE serverId = :serverId AND userId = :userId")
    abstract suspend fun deleteItemMetadataCacheForUser(serverId: String, userId: String)

    @Query("DELETE FROM users WHERE id = :userId") abstract suspend fun deleteUserRow(userId: UUID)

    @Transaction
    open suspend fun clearAllDataForUser(serverId: String, userId: UUID) {
        val userIdText = userId.toString()
        deleteUserDataForUser(userId, serverId)
        deletePlayHistoryForUser(userId, serverId)
        deleteYearEstimateForUser(userId, serverId)
        deleteOrphanedPlayedItems(serverId)
        deleteDownloadsForUser(serverId, userId)
        deleteAbsDownloadsForUser(serverId, userIdText)
        deleteJellyseerrConfigForUser(serverId, userIdText)
        deleteAudiobookshelfConfigForUser(serverId, userIdText)
        deleteAudiobookshelfLibrariesForUser(serverId, userIdText)
        deleteAudiobookshelfItemsForUser(serverId, userIdText)
        deleteAudiobookshelfProgressForUser(serverId, userIdText)
        deleteMusicTracksForUser(serverId, userIdText)
        deleteMusicAlbumsForUser(serverId, userIdText)
        deleteMusicLyricsForUser(serverId, userIdText)
        deleteItemMetadataCacheForUser(serverId, userIdText)
        deleteOrphanedSources()
        deleteOrphanedMediaStreams()
        deleteUserRow(userId)
    }

    @Transaction
    open suspend fun clearAllDataForServer(serverId: String) {
        deleteMoviesByServerId(serverId)
        deleteVideosByServerId(serverId)
        deleteMusicVideosByServerId(serverId)
        deleteBooksByServerId(serverId)
        deleteAudiobookPartsByServerId(serverId)
        deleteShowsByServerId(serverId)
        deleteSeasonsByServerId(serverId)
        deleteEpisodesByServerId(serverId)
        deleteUserDataByServerId(serverId)
        deleteOfflinePlaysByServerId(serverId)
        deletePlayHistoryByServerId(serverId)
        deleteYearEstimateByServerId(serverId)
        deleteOrphanedPlayedItems(serverId)
        deleteDownloadsByServerId(serverId)
        deleteOrphanedSources()
        deleteOrphanedMediaStreams()
        deleteGenreCacheByServerId(serverId)
        deleteGenreMovieCacheByServerId(serverId)
        deleteShowGenreCacheByServerId(serverId)
        deleteGenreShowCacheByServerId(serverId)
        deleteTopPeopleCacheByServerId(serverId)
        deletePersonSectionCacheByServerId(serverId)
        deleteItemMetadataCacheByServerId(serverId)
        deleteJellyfinStatsCacheByServerId(serverId)
        deleteServerStorageCacheByServerId(serverId)
        deleteJellyseerrRequestsByServerId(serverId)
        deleteJellyseerrConfigByServerId(serverId)
    }

    @Query(
        """
        SELECT * FROM movies 
        WHERE name LIKE '%' || :query || '%' OR originalTitle LIKE '%' || :query || '%'
        ORDER BY name ASC
        LIMIT :limit
    """,
    )
    abstract suspend fun searchMovies(query: String, limit: Int = 50): List<AfinityMovieDto>

    @Query(
        """
        SELECT * FROM shows 
        WHERE name LIKE '%' || :query || '%' OR originalTitle LIKE '%' || :query || '%'
        ORDER BY name ASC
        LIMIT :limit
    """,
    )
    abstract suspend fun searchShows(query: String, limit: Int = 50): List<AfinityShowDto>

    @Query(
        """
        SELECT * FROM episodes 
        WHERE name LIKE '%' || :query || '%' OR overview LIKE '%' || :query || '%'
        ORDER BY seriesName ASC, parentIndexNumber ASC, indexNumber ASC
        LIMIT :limit
    """,
    )
    abstract suspend fun searchEpisodes(query: String, limit: Int = 50): List<AfinityEpisodeDto>

    @Query(
        """
        SELECT m.* FROM movies m
        INNER JOIN userdata u ON m.id = u.itemId
        WHERE u.userId = :userId AND u.favorite = 1
        ORDER BY m.name ASC
    """,
    )
    abstract suspend fun getFavoriteMovies(userId: UUID): List<AfinityMovieDto>

    @Query(
        """
        SELECT s.* FROM shows s
        INNER JOIN userdata u ON s.id = u.itemId
        WHERE u.userId = :userId AND u.favorite = 1
        ORDER BY s.name ASC
    """,
    )
    abstract suspend fun getFavoriteShows(userId: UUID): List<AfinityShowDto>

    @Query(
        """
        SELECT e.* FROM episodes e
        INNER JOIN userdata u ON e.id = u.itemId
        WHERE u.userId = :userId AND u.favorite = 1
        ORDER BY e.seriesName ASC, e.parentIndexNumber ASC, e.indexNumber ASC
    """,
    )
    abstract suspend fun getFavoriteEpisodes(userId: UUID): List<AfinityEpisodeDto>

    @Query(
        """
        SELECT m.* FROM movies m
        INNER JOIN userdata u ON m.id = u.itemId
        WHERE u.userId = :userId AND u.playbackPositionTicks > 0 AND u.played = 0
        ORDER BY u.playbackPositionTicks DESC
        LIMIT :limit
    """,
    )
    abstract suspend fun getContinueWatchingMovies(userId: UUID, limit: Int): List<AfinityMovieDto>

    @Query(
        """
        SELECT e.* FROM episodes e
        INNER JOIN userdata u ON e.id = u.itemId
        WHERE u.userId = :userId AND u.playbackPositionTicks > 0 AND u.played = 0
        ORDER BY u.playbackPositionTicks DESC
        LIMIT :limit
    """,
    )
    abstract suspend fun getContinueWatchingEpisodes(
        userId: UUID,
        limit: Int,
    ): List<AfinityEpisodeDto>

    @Query("SELECT COUNT(*) FROM movies") abstract suspend fun getMovieCount(): Int

    @Query("SELECT COUNT(*) FROM shows") abstract suspend fun getShowCount(): Int

    @Query("SELECT COUNT(*) FROM episodes") abstract suspend fun getEpisodeCount(): Int

    @Query("SELECT COUNT(*) FROM sources WHERE type = 'LOCAL'")
    abstract suspend fun getDownloadedItemCount(): Int

    @Transaction
    open suspend fun clearAllData() {
        deleteAllMovies()
        deleteAllVideos()
        deleteAllMusicVideos()
        deleteAllBooks()
        deleteAllAudiobookParts()
        deleteAllShows()
        deleteAllSeasons()
        deleteAllEpisodes()
        deleteAllSources()
        deleteAllMediaStreams()
        deleteAllTrickplayInfos()
        deleteAllSegments()
        deleteAllUserData()
        deleteAllOfflinePlays()
        deleteAllDownloads()
    }

    @Query("DELETE FROM movies") abstract suspend fun deleteAllMovies()

    @Query("DELETE FROM videos") abstract suspend fun deleteAllVideos()

    @Query("DELETE FROM music_videos") abstract suspend fun deleteAllMusicVideos()

    @Query("DELETE FROM books") abstract suspend fun deleteAllBooks()

    @Query("DELETE FROM audiobook_parts") abstract suspend fun deleteAllAudiobookParts()

    @Query("DELETE FROM shows") abstract suspend fun deleteAllShows()

    @Query("DELETE FROM seasons") abstract suspend fun deleteAllSeasons()

    @Query("DELETE FROM episodes") abstract suspend fun deleteAllEpisodes()

    @Query("DELETE FROM sources") abstract suspend fun deleteAllSources()

    @Query("DELETE FROM mediastreams") abstract suspend fun deleteAllMediaStreams()

    @Query("DELETE FROM trickplayInfos") abstract suspend fun deleteAllTrickplayInfos()

    @Query("DELETE FROM segments") abstract suspend fun deleteAllSegments()

    @Query("DELETE FROM userdata") abstract suspend fun deleteAllUserData()

    @Query("DELETE FROM offline_plays") abstract suspend fun deleteAllOfflinePlays()

    @Query("DELETE FROM offline_plays WHERE serverId = :serverId")
    abstract suspend fun deleteOfflinePlaysByServerId(serverId: String)

    @Query("DELETE FROM downloads") abstract suspend fun deleteAllDownloads()
}
