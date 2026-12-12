package com.makd.afinity.data.models.watchpath

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WatchPathPack(
    val id: String,
    val name: String,
    val shortName: String? = null,
    val nodes: List<WatchPathNode>,
    val routes: Map<String, WatchPathRoute>,
)

@Serializable
data class WatchPathNode(
    val key: String,
    val tmdb: Int,
    val imdb: String? = null,
    val tvdb: Int? = null,
    val type: WatchPathNodeType,
    val seasons: List<Int>? = null,
    val title: String,
    val year: Int,
    val group: String? = null,
    val introduces: List<WatchPathCharacter> = emptyList(),
)

@Serializable
enum class WatchPathNodeType {
    @SerialName("movie") MOVIE,
    @SerialName("tv") TV,
}

@Serializable
data class WatchPathRoute(
    val name: String,
    val description: String? = null,
    val keys: List<String>,
)

@Serializable data class WatchPathCharacter(val name: String, val actor: String)

enum class WatchPathStatus {
    MISSING,
    OWNED,
    IN_PROGRESS,
    WATCHED,
}
