package com.makd.afinity.data.models.audiobookshelf

data class AbsServerTotals(
    val books: Int,
    val podcasts: Int,
    val durationSeconds: Double,
    val sizeBytes: Long,
)
