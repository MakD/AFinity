package com.makd.afinity.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.makd.afinity.data.database.entities.HomeCacheEntity

@Dao
interface HomeCacheDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(entity: HomeCacheEntity)

    @Query("SELECT * FROM home_cache WHERE `key` = :key")
    suspend fun get(key: String): HomeCacheEntity?

    @Query("SELECT updatedAt FROM home_cache WHERE `key` = :key")
    suspend fun updatedAt(key: String): Long?

    @Query("SELECT * FROM home_cache WHERE `key` LIKE :prefix || '%'")
    suspend fun getByPrefix(prefix: String): List<HomeCacheEntity>

    @Query("DELETE FROM home_cache WHERE `key` = :key") suspend fun delete(key: String)

    @Query("DELETE FROM home_cache WHERE `key` LIKE :prefix || '%'")
    suspend fun deleteByPrefix(prefix: String)

    @Query("DELETE FROM home_cache") suspend fun deleteAll()

    @Query(
        "DELETE FROM home_cache WHERE `key` NOT LIKE :first || '%' AND `key` NOT LIKE :second || '%'",
    )
    suspend fun deleteAllExceptPrefixes(first: String, second: String)

    @Query("SELECT * FROM home_cache WHERE `key` IN (:keys)")
    suspend fun getAll(keys: List<String>): List<HomeCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<HomeCacheEntity>)

    @Query("SELECT (SELECT COUNT(*) FROM home_cache WHERE `key` NOT LIKE 'rewind_%')")
    suspend fun cachedEntryCount(): Int
}
