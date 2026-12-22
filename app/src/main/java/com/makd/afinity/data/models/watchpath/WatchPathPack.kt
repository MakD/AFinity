package com.makd.afinity.data.models.watchpath

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WatchPathPack(
    val id: String,
    val name: String,
    val shortName: String? = null,
    val category: String? = null,
    val popularity: Int = 0,
    val theme: WatchPathTheme? = null,
    val nodes: List<WatchPathNode>,
    val routes: Map<String, WatchPathRoute>,
)

@Serializable data class WatchPathTheme(val accent: String, val emblem: String = "mask")

@Serializable
data class WatchPathNode(
    val key: String,
    val tmdb: Int,
    val imdb: String? = null,
    val tvdb: Int? = null,
    val type: WatchPathNodeType,
    val seasons: List<Int>? = null,
    val episodeRange: WatchPathEpisodeRange? = null,
    val title: String,
    val year: Int,
    val group: String? = null,
    val introduces: List<WatchPathCharacter> = emptyList(),
)

@Serializable
data class WatchPathEpisodeRange(val from: Int, val to: Int? = null) {
    operator fun contains(episode: Int): Boolean = episode >= from && (to == null || episode <= to)
}

@Serializable data class WatchPathPart(val season: Int, val episodes: WatchPathEpisodeRange? = null)

@Serializable
enum class WatchPathNodeType {
    @SerialName("movie") MOVIE,
    @SerialName("tv") TV,
}

@Serializable
data class WatchPathRoute(
    val name: String,
    val description: String? = null,
    val tagline: String? = null,
    val keys: List<String>,
)

@Serializable data class WatchPathCharacter(val name: String, val actor: String)

enum class WatchPathStatus {
    MISSING,
    OWNED,
    IN_PROGRESS,
    WATCHED,
}
