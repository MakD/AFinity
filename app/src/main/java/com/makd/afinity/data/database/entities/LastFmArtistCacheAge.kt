package com.makd.afinity.data.database.entities

data class LastFmArtistCacheAge(
    val artistKey: String,
    val confirmed: Boolean,
    val fetchedAt: Long,
    val hasTracks: Boolean,
)
