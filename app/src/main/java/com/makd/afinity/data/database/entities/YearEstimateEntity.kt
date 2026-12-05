package com.makd.afinity.data.database.entities

import androidx.room.Entity
import java.util.UUID

@Entity(tableName = "year_estimate", primaryKeys = ["serverId", "userId", "year", "itemId"])
data class YearEstimateEntity(
    val serverId: String,
    val userId: UUID,
    val year: Int,
    val itemId: UUID,
    val itemType: String,
    val lastPlayedAt: Long,
    val playCount: Int,
    val runtimeTicks: Long,
    val capturedAt: Long,
)
