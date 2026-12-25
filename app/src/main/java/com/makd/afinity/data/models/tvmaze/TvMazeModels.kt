package com.makd.afinity.data.models.tvmaze

import com.makd.afinity.data.models.calendar.languageZone
import kotlinx.serialization.Serializable

@Serializable
data class TvMazeShow(
    val id: Int,
    val language: String? = null,
    val network: TvMazeChannel? = null,
    val webChannel: TvMazeChannel? = null,
) {
    val zoneId: String?
        get() =
            network?.country?.timezone
                ?: webChannel?.country?.timezone
                ?: webChannel?.let { languageZone(language).id }
}

@Serializable data class TvMazeChannel(val country: TvMazeCountry? = null)

@Serializable data class TvMazeCountry(val timezone: String? = null)

@Serializable
data class TvMazeEpisode(
    val name: String? = null,
    val season: Int = 0,
    val number: Int? = null,
    val airdate: String? = null,
    val airtime: String? = null,
    val airstamp: String? = null,
)
