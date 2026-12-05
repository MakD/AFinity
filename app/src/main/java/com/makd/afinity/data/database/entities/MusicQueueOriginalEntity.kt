package com.makd.afinity.data.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "music_queue_original")
data class MusicQueueOriginalEntity(
    @PrimaryKey val position: Int,
    val trackId: String,
    val name: String,
    val artist: String?,
    val albumId: String?,
    val album: String?,
    val durationMs: Long,
    val imageUrl: String?,
    val normalizationGain: Float?,
    val albumNormalizationGain: Float? = null,
    val indexNumber: Int?,
    val discNumber: Int?,
    val serverId: String,
    val artistId: String? = null,
)

fun MusicQueueEntity.toOriginalEntity() =
    MusicQueueOriginalEntity(
        position = position,
        trackId = trackId,
        name = name,
        artist = artist,
        albumId = albumId,
        album = album,
        durationMs = durationMs,
        imageUrl = imageUrl,
        normalizationGain = normalizationGain,
        albumNormalizationGain = albumNormalizationGain,
        indexNumber = indexNumber,
        discNumber = discNumber,
        serverId = serverId,
        artistId = artistId,
    )

fun MusicQueueOriginalEntity.toQueueEntity() =
    MusicQueueEntity(
        position = position,
        trackId = trackId,
        name = name,
        artist = artist,
        albumId = albumId,
        album = album,
        durationMs = durationMs,
        imageUrl = imageUrl,
        normalizationGain = normalizationGain,
        albumNormalizationGain = albumNormalizationGain,
        indexNumber = indexNumber,
        discNumber = discNumber,
        serverId = serverId,
        artistId = artistId,
    )
