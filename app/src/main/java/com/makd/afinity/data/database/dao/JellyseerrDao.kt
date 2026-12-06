package com.makd.afinity.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.makd.afinity.data.database.entities.JellyseerrAddressEntity
import com.makd.afinity.data.database.entities.JellyseerrConfigEntity
import com.makd.afinity.data.database.entities.JellyseerrDiscoverFilterEntity
import com.makd.afinity.data.database.entities.JellyseerrRequestEntity
import com.makd.afinity.data.database.entities.SeerrArtworkEntity
import java.util.UUID
import kotlinx.coroutines.flow.Flow

@Dao
interface JellyseerrDao {

    @Query(
        "SELECT * FROM jellyseerr_requests WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId ORDER BY requestedAt DESC",
    )
    fun getAllRequests(serverId: String, userId: String): Flow<List<JellyseerrRequestEntity>>

    @Query(
        "SELECT * FROM jellyseerr_requests WHERE id = :requestId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun getRequestById(
        requestId: Int,
        serverId: String,
        userId: String,
    ): JellyseerrRequestEntity?

    @Query(
        "SELECT * FROM jellyseerr_requests WHERE status = :status AND jellyfinServerId = :serverId AND jellyfinUserId = :userId ORDER BY requestedAt DESC",
    )
    fun getRequestsByStatus(
        status: Int,
        serverId: String,
        userId: String,
    ): Flow<List<JellyseerrRequestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRequest(request: JellyseerrRequestEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRequests(requests: List<JellyseerrRequestEntity>)

    @Query(
        "DELETE FROM jellyseerr_requests WHERE id = :requestId AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteRequest(requestId: Int, serverId: String, userId: String)

    @Query(
        "DELETE FROM jellyseerr_requests WHERE id IN (:requestIds) AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteRequests(requestIds: List<Int>, serverId: String, userId: String)

    @Transaction
    suspend fun syncRequests(
        requests: List<JellyseerrRequestEntity>,
        staleIds: List<Int>,
        serverId: String,
        userId: String,
    ) {
        insertRequests(requests)
        staleIds.chunked(500).forEach { deleteRequests(it, serverId, userId) }
    }

    @Query(
        "DELETE FROM jellyseerr_requests WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun clearAllRequests(serverId: String, userId: String)

    @Query("DELETE FROM jellyseerr_requests") suspend fun deleteAllRequests()

    @Query("SELECT (SELECT COUNT(*) FROM jellyseerr_requests)") suspend fun cachedEntryCount(): Int

    @Query(
        "DELETE FROM jellyseerr_requests WHERE cachedAt < :expiryTime AND jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteExpiredRequests(expiryTime: Long, serverId: String, userId: String)

    @Query(
        "SELECT * FROM jellyseerr_config WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun getConfig(serverId: String, userId: String): JellyseerrConfigEntity?

    @Query(
        "SELECT * FROM jellyseerr_config WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    fun getConfigFlow(serverId: String, userId: String): Flow<JellyseerrConfigEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveConfig(config: JellyseerrConfigEntity)

    @Query(
        "DELETE FROM jellyseerr_config WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun clearConfig(serverId: String, userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAddress(address: JellyseerrAddressEntity)

    @Query(
        "SELECT * FROM jellyseerr_addresses WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun getAddresses(serverId: String, userId: String): List<JellyseerrAddressEntity>

    @Query(
        "SELECT * FROM jellyseerr_addresses WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND address = :address",
    )
    suspend fun getAddressByUrl(
        serverId: String,
        userId: String,
        address: String,
    ): JellyseerrAddressEntity?

    @Query("SELECT address FROM jellyseerr_addresses")
    suspend fun getAllAddressStrings(): List<String>

    @Query("DELETE FROM jellyseerr_addresses WHERE id = :addressId")
    suspend fun deleteAddress(addressId: UUID)

    @Query(
        "DELETE FROM jellyseerr_addresses WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun deleteAllAddresses(serverId: String, userId: String)

    @Query(
        "SELECT * FROM jellyseerr_discover_filters WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId AND filterContextKey = :contextKey",
    )
    suspend fun getDiscoverFilterState(
        serverId: String,
        userId: String,
        contextKey: String,
    ): JellyseerrDiscoverFilterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDiscoverFilterState(entity: JellyseerrDiscoverFilterEntity)

    @Query(
        "DELETE FROM jellyseerr_discover_filters WHERE jellyfinServerId = :serverId AND jellyfinUserId = :userId",
    )
    suspend fun clearDiscoverFilterState(serverId: String, userId: String)

    @Query("SELECT * FROM seerr_artwork WHERE `key` IN (:keys) AND fetchedAt >= :freshSince")
    suspend fun getArtwork(keys: List<String>, freshSince: Long): List<SeerrArtworkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveArtwork(entity: SeerrArtworkEntity)

    @Query("DELETE FROM seerr_artwork WHERE fetchedAt < :cutoff")
    suspend fun deleteArtworkOlderThan(cutoff: Long)

    @Query("DELETE FROM seerr_artwork") suspend fun deleteAllArtwork()
}
