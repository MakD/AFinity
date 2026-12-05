package com.makd.afinity.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.makd.afinity.data.database.entities.PlayHistoryEntity
import com.makd.afinity.data.database.entities.PlayedItemEntity
import com.makd.afinity.data.database.entities.YearEstimateEntity
import java.util.UUID
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayHistoryDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(row: PlayHistoryEntity): Long

    @Query(
        "UPDATE play_history SET playedMs = :playedMs, endPositionTicks = :endPositionTicks, playMethod = COALESCE(:playMethod, playMethod), synced = 0 WHERE id = :id",
    )
    suspend fun updateProgress(
        id: Long,
        playedMs: Long,
        endPositionTicks: Long,
        playMethod: String?,
    )

    @Query(
        "UPDATE play_history SET playedMs = :playedMs, endPositionTicks = :endPositionTicks, runtimeTicks = CASE WHEN :runtimeTicks > 0 THEN :runtimeTicks ELSE runtimeTicks END, naturalEnd = :naturalEnd, endedAt = :endedAt, synced = 0 WHERE id = :id",
    )
    suspend fun close(
        id: Long,
        playedMs: Long,
        endPositionTicks: Long,
        runtimeTicks: Long,
        naturalEnd: Boolean,
        endedAt: Long,
    )

    @Query(
        "UPDATE play_history SET endedAt = startedAt + playedMs WHERE endedAt IS NULL AND deviceId = :deviceId",
    )
    suspend fun closeStale(deviceId: String)

    @Query(
        "SELECT DISTINCT itemId FROM play_history WHERE serverId = :serverId AND userId = :userId AND itemId NOT IN (SELECT itemId FROM played_items WHERE serverId = :serverId) LIMIT :limit",
    )
    suspend fun unresolvedItemIds(serverId: String, userId: UUID, limit: Int): List<UUID>

    @Upsert suspend fun upsertItems(items: List<PlayedItemEntity>)

    @Query("DELETE FROM play_history WHERE serverId = :serverId AND userId = :userId")
    suspend fun deleteForAccount(serverId: String, userId: UUID)

    @Query(
        "DELETE FROM played_items WHERE serverId = :serverId AND itemId NOT IN (SELECT itemId FROM play_history WHERE serverId = :serverId) AND itemId NOT IN (SELECT itemId FROM year_estimate WHERE serverId = :serverId)",
    )
    suspend fun deleteOrphanedItems(serverId: String)

    @Upsert suspend fun upsertEstimate(rows: List<YearEstimateEntity>)

    @Query(
        "SELECT * FROM year_estimate WHERE serverId = :serverId AND userId = :userId AND year = :year",
    )
    suspend fun estimateFor(serverId: String, userId: UUID, year: Int): List<YearEstimateEntity>

    @Query("DELETE FROM year_estimate WHERE serverId = :serverId AND userId = :userId")
    suspend fun deleteEstimateForAccount(serverId: String, userId: UUID)

    @Query(
        "SELECT p.* FROM played_items p INNER JOIN year_estimate y ON y.itemId = p.itemId AND y.serverId = p.serverId WHERE y.serverId = :serverId AND y.userId = :userId AND y.year = :year",
    )
    suspend fun estimateItems(serverId: String, userId: UUID, year: Int): List<PlayedItemEntity>

    @Query(
        "SELECT * FROM year_estimate WHERE serverId = :serverId AND userId = :userId AND year = :year ORDER BY lastPlayedAt DESC",
    )
    fun estimateFlow(serverId: String, userId: UUID, year: Int): Flow<List<YearEstimateEntity>>

    @Query("SELECT MAX(year) FROM year_estimate WHERE serverId = :serverId AND userId = :userId")
    fun latestEstimateYearFlow(serverId: String, userId: UUID): Flow<Int?>

    @Query(
        "SELECT * FROM play_history WHERE deviceId = :deviceId AND serverId = :serverId AND userId = :userId AND synced = 0 AND endedAt IS NOT NULL",
    )
    suspend fun unsyncedClosed(
        deviceId: String,
        serverId: String,
        userId: UUID,
    ): List<PlayHistoryEntity>

    @Query(
        "SELECT * FROM play_history WHERE deviceId = :deviceId AND serverId = :serverId AND userId = :userId AND endedAt IS NOT NULL AND startedAt >= :from AND startedAt < :to ORDER BY startedAt",
    )
    suspend fun closedBetween(
        deviceId: String,
        serverId: String,
        userId: UUID,
        from: Long,
        to: Long,
    ): List<PlayHistoryEntity>

    @Query("UPDATE play_history SET synced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<Long>)

    @Query(
        "SELECT MIN(startedAt) FROM play_history WHERE deviceId = :deviceId AND serverId = :serverId AND userId = :userId AND endedAt IS NOT NULL",
    )
    suspend fun firstStartedAt(deviceId: String, serverId: String, userId: UUID): Long?

    @Query(
        "SELECT MAX(startedAt) FROM play_history WHERE deviceId = :deviceId AND serverId = :serverId AND userId = :userId AND endedAt IS NOT NULL",
    )
    suspend fun lastStartedAt(deviceId: String, serverId: String, userId: UUID): Long?

    @Query(
        "DELETE FROM play_history WHERE deviceId = :deviceId AND serverId = :serverId AND userId = :userId AND synced = 1 AND startedAt >= :from AND startedAt < :to",
    )
    suspend fun deleteSyncedBetween(
        deviceId: String,
        serverId: String,
        userId: UUID,
        from: Long,
        to: Long,
    )

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(rows: List<PlayHistoryEntity>)
}
