package com.makd.afinity.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.makd.afinity.data.database.entities.MusicQueueEntity
import com.makd.afinity.data.database.entities.MusicQueueOriginalEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicQueueDao {

    @Query("SELECT * FROM music_queue ORDER BY position ASC")
    fun getQueueFlow(): Flow<List<MusicQueueEntity>>

    @Query("SELECT * FROM music_queue ORDER BY position ASC")
    suspend fun getQueue(): List<MusicQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tracks: List<MusicQueueEntity>)

    @Query("DELETE FROM music_queue") suspend fun clearQueue()

    @Transaction
    suspend fun replaceQueue(tracks: List<MusicQueueEntity>) {
        clearQueue()
        if (tracks.isNotEmpty()) insertAll(tracks)
    }

    @Query("SELECT * FROM music_queue_original ORDER BY position ASC")
    suspend fun getOriginalQueue(): List<MusicQueueOriginalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllOriginal(tracks: List<MusicQueueOriginalEntity>)

    @Query("DELETE FROM music_queue_original") suspend fun clearOriginalQueue()

    @Transaction
    suspend fun replaceQueueAndOriginal(
        tracks: List<MusicQueueEntity>,
        original: List<MusicQueueOriginalEntity>,
    ) {
        replaceQueue(tracks)
        clearOriginalQueue()
        if (original.isNotEmpty()) insertAllOriginal(original)
    }

    @Query("DELETE FROM music_queue WHERE position = :position") suspend fun removeAt(position: Int)
}
