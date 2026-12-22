package com.makd.afinity.data.repository.watchpath

import com.makd.afinity.data.models.media.LibraryIndexEntry
import com.makd.afinity.data.models.watchpath.WatchPathEpisodeRange
import com.makd.afinity.data.models.watchpath.WatchPathNode
import com.makd.afinity.data.models.watchpath.WatchPathNodeType
import com.makd.afinity.data.models.watchpath.WatchPathPack
import com.makd.afinity.data.models.watchpath.WatchPathPart
import com.makd.afinity.data.models.watchpath.WatchPathStatus
import java.util.UUID

data class WatchPathSeasonCount(
    val index: Int,
    val episodes: Int,
    val unplayed: Int?,
    val played: Boolean,
    val missing: Boolean = false,
)

data class WatchPathEpisodeState(val index: Int, val played: Boolean)

data class WatchPathProgress(
    val status: WatchPathStatus,
    val ownedEpisodes: Int = 0,
    val watchedEpisodes: Int = 0,
)

data class WatchPathPhase(
    val name: String?,
    val start: Int,
    val end: Int,
    val firstYear: Int,
    val lastYear: Int,
)

object WatchPathRules {

    fun match(nodes: List<WatchPathNode>, entries: List<LibraryIndexEntry>): Map<String, UUID> {
        val byTmdb = IdIndex(entries) { it.tmdbId }
        val byImdb = IdIndex(entries) { it.imdbId }
        val byTvdb = IdIndex(entries) { it.tvdbId }
        return buildMap {
            for (node in nodes) {
                val series = node.type == WatchPathNodeType.TV
                val id =
                    byTmdb.find(series, node.tmdb.toString())
                        ?: node.imdb?.let { byImdb.find(series, it) }
                        ?: node.tvdb?.let { byTvdb.find(series, it.toString()) }
                if (id != null) put(node.key, id)
            }
        }
    }

    fun movieProgress(played: Boolean, positionTicks: Long): WatchPathProgress =
        WatchPathProgress(
            when {
                played -> WatchPathStatus.WATCHED
                positionTicks > 0 -> WatchPathStatus.IN_PROGRESS
                else -> WatchPathStatus.OWNED
            },
        )

    fun tvProgress(wanted: List<Int>?, seasons: List<WatchPathSeasonCount>?): WatchPathProgress {
        if (seasons.isNullOrEmpty()) return WatchPathProgress(WatchPathStatus.OWNED)
        val picked = seasons.filter {
            !it.missing && if (wanted == null) it.index != 0 else it.index in wanted
        }
        val owned = picked.sumOf { it.episodes.coerceAtLeast(0) }
        val watched = picked.sumOf { season ->
            val episodes = season.episodes.coerceAtLeast(0)
            if (season.played) episodes
            else (episodes - (season.unplayed ?: episodes)).coerceIn(0, episodes)
        }
        return episodeProgress(owned, watched)
    }

    fun rangeProgress(
        range: WatchPathEpisodeRange,
        episodes: List<WatchPathEpisodeState>,
    ): WatchPathProgress {
        val picked = episodes.filter { it.index in range }
        return episodeProgress(picked.size, picked.count { it.played })
    }

    private fun episodeProgress(owned: Int, watched: Int): WatchPathProgress {
        val status =
            when {
                owned == 0 -> WatchPathStatus.MISSING
                watched >= owned -> WatchPathStatus.WATCHED
                watched > 0 -> WatchPathStatus.IN_PROGRESS
                else -> WatchPathStatus.OWNED
            }
        return WatchPathProgress(status, owned, watched)
    }

    fun coversEpisode(node: WatchPathNode, season: Int, episode: Int): Boolean {
        val seasons = node.seasons ?: return season != 0
        return season in seasons && node.episodeRange?.contains(episode) != false
    }

    fun part(node: WatchPathNode, repeatedTitles: Set<String>): WatchPathPart? {
        val season = node.seasons?.singleOrNull() ?: return null
        if (node.episodeRange == null && node.title !in repeatedTitles) return null
        return WatchPathPart(season, node.episodeRange)
    }

    fun repeatedTitles(nodes: List<WatchPathNode>): Set<String> =
        nodes.groupingBy { it.title }.eachCount().filterValues { it > 1 }.keys

    fun markKey(node: WatchPathNode): String {
        val id = (if (node.type == WatchPathNodeType.TV) "tv:" else "movie:") + node.tmdb
        val seasons = node.seasons?.takeIf { it.isNotEmpty() } ?: return id
        val key = id + ":" + seasons.sorted().joinToString(",")
        val range = node.episodeRange ?: return key
        return "$key:e${range.from}-${range.to ?: ""}"
    }

    val SHELVES = listOf("superheroes", "sci-fi", "fantasy", "horror", "other")

    fun shelfOf(category: String?): String = category?.takeIf { it in SHELVES } ?: SHELVES.last()

    fun shelfRank(category: String?): Int = SHELVES.indexOf(shelfOf(category))

    fun isMarkKey(key: String): Boolean = key.startsWith("movie:") || key.startsWith("tv:")

    fun isMarkedElsewhere(status: WatchPathStatus, marked: Boolean): Boolean =
        marked && status != WatchPathStatus.WATCHED

    fun nextUp(statuses: List<WatchPathStatus>): Int? =
        statuses
            .indexOfFirst { it == WatchPathStatus.IN_PROGRESS || it == WatchPathStatus.OWNED }
            .takeIf { it >= 0 }

    fun routeNodes(pack: WatchPathPack, routeId: String): List<WatchPathNode> {
        val byKey = pack.nodes.associateBy { it.key }
        val keys = pack.routes[routeId]?.keys ?: return emptyList()
        return keys.mapNotNull { byKey[it] }
    }

    fun withoutDuplicateRoutes(pack: WatchPathPack): WatchPathPack {
        val release = pack.routes[RELEASE_ROUTE]?.keys ?: return pack
        if (pack.routes[CHRONOLOGICAL_ROUTE]?.keys != release) return pack
        return pack.copy(routes = pack.routes - CHRONOLOGICAL_ROUTE)
    }

    fun phases(nodes: List<WatchPathNode>): List<WatchPathPhase> {
        val result = mutableListOf<WatchPathPhase>()
        var start = 0
        for (i in 1..nodes.size) {
            if (i == nodes.size || nodes[i].group != nodes[start].group) {
                val run = nodes.subList(start, i)
                result +=
                    WatchPathPhase(
                        name = nodes[start].group,
                        start = start,
                        end = i - 1,
                        firstYear = run.minOf { it.year },
                        lastYear = run.maxOf { it.year },
                    )
                start = i
            }
        }
        return result
    }

    private const val RELEASE_ROUTE = "release"
    private const val CHRONOLOGICAL_ROUTE = "chronological"

    private class IdIndex(entries: List<LibraryIndexEntry>, id: (LibraryIndexEntry) -> String?) {
        private val movies = HashMap<String, UUID>()
        private val series = HashMap<String, UUID>()

        init {
            for (entry in entries) {
                val key = id(entry)?.let(::normalize) ?: continue
                (if (entry.isSeries) series else movies).putIfAbsent(key, entry.id)
            }
        }

        fun find(isSeries: Boolean, raw: String): UUID? =
            normalize(raw)?.let { (if (isSeries) series else movies)[it] }

        private fun normalize(raw: String): String? =
            raw.trim().lowercase().takeIf { it.isNotEmpty() }
    }
}
