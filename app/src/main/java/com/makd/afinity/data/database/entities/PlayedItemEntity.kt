package com.makd.afinity.data.database.entities

import androidx.room.Entity
import java.util.UUID

@Entity(tableName = "played_items", primaryKeys = ["serverId", "itemId"])
data class PlayedItemEntity(
    val serverId: String,
    val itemId: UUID,
    val state: String,
    val type: String?,
    val name: String?,
    val seriesId: UUID?,
    val seriesName: String?,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val albumId: UUID?,
    val albumName: String?,
    val albumArtist: String?,
    val artistIds: List<String>,
    val artistNames: List<String>,
    val genres: List<String>,
    val runtimeTicks: Long,
    val productionYear: Int?,
    val primaryImageTag: String?,
    val fetchedAt: Long,
) {
    companion object {
        const val STATE_OK = "OK"
        const val STATE_MISSING = "MISSING"
    }
}
