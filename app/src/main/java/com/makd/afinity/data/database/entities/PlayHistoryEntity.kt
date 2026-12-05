package com.makd.afinity.data.database.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "play_history",
    indices =
        [
            Index(value = ["deviceId", "sessionKey"], unique = true),
            Index(value = ["serverId", "userId", "startedAt"]),
            Index(value = ["synced"]),
        ],
)
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val serverId: String,
    val userId: UUID,
    val itemId: UUID,
    val sessionKey: String,
    val deviceId: String,
    val startedAt: Long,
    val endedAt: Long?,
    val playedMs: Long,
    val endPositionTicks: Long,
    val runtimeTicks: Long,
    val naturalEnd: Boolean,
    val isLive: Boolean,
    val playMethod: String?,
    val synced: Boolean,
)
