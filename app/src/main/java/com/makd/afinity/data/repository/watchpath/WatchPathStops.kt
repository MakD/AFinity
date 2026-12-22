package com.makd.afinity.data.repository.watchpath

import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityImages
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.watchpath.WatchPathNode
import com.makd.afinity.data.models.watchpath.WatchPathNodeType
import com.makd.afinity.data.models.watchpath.WatchPathPack
import com.makd.afinity.data.models.watchpath.WatchPathPart
import com.makd.afinity.data.models.watchpath.WatchPathStatus
import java.time.LocalDateTime
import java.util.UUID

data class WatchPathStop(
    val node: WatchPathNode,
    val item: AfinityItem?,
    val progress: WatchPathProgress,
    val markedElsewhere: Boolean = false,
    val part: WatchPathPart? = null,
    val seasonImages: AfinityImages? = null,
) {
    val status: WatchPathStatus
        get() = if (markedElsewhere) WatchPathStatus.WATCHED else progress.status

    val inLibrary: Boolean
        get() = progress.status != WatchPathStatus.MISSING

    val playableItem: AfinityItem?
        get() = item?.takeIf { inLibrary }
}

data class WatchPathCard(
    val packId: String,
    val name: String,
    val total: Int,
    val watched: Int,
    val nextTitle: String?,
    val inProgress: Boolean,
    val backdropItem: AfinityItem?,
    val accent: String?,
    val emblem: String?,
    val nextPart: WatchPathPart? = null,
)

data class WatchPathSeasonFacts(
    val seriesBySeason: Map<UUID, UUID> = emptyMap(),
    val placeholdersWithEpisodes: Set<UUID> = emptySet(),
    val seriesByEpisode: Map<UUID, UUID> = emptyMap(),
) {
    fun seriesOf(season: AfinitySeason): UUID = seriesBySeason[season.id] ?: season.seriesId

    fun seriesOf(episode: AfinityEpisode): UUID = seriesByEpisode[episode.id] ?: episode.seriesId

    fun isMissing(season: AfinitySeason): Boolean =
        season.missing && season.id !in placeholdersWithEpisodes
}

data class WatchPathSnapshot(
    val pack: WatchPathPack,
    val matches: Map<String, UUID>,
    val items: List<AfinityItem>,
    val seasons: List<AfinitySeason>,
    val lastPlayed: Map<UUID, LocalDateTime> = emptyMap(),
    val seasonFacts: WatchPathSeasonFacts = WatchPathSeasonFacts(),
    val episodes: List<AfinityEpisode> = emptyList(),
)

fun buildWatchPathStops(
    nodes: List<WatchPathNode>,
    matches: Map<String, UUID>,
    items: List<AfinityItem>,
    seasons: List<AfinitySeason>,
    marks: Set<String> = emptySet(),
    seasonFacts: WatchPathSeasonFacts = WatchPathSeasonFacts(),
    episodes: List<AfinityEpisode> = emptyList(),
): List<WatchPathStop> {
    val itemsById = items.associateBy { it.id }
    val seasonsBySeries = seasons.groupBy { seasonFacts.seriesOf(it) }
    val episodesBySeason = episodes.groupBy { seasonFacts.seriesOf(it) to it.parentIndexNumber }
    val repeatedTitles = WatchPathRules.repeatedTitles(nodes)
    return nodes.map { node ->
        val item = matches[node.key]?.let { itemsById[it] }
        val range = node.episodeRange
        val rangeEpisodes =
            if (item == null || range == null) null
            else node.seasons?.singleOrNull()?.let { episodesBySeason[item.id to it] }
        val progress =
            when {
                item == null -> WatchPathProgress(WatchPathStatus.MISSING)
                node.type == WatchPathNodeType.MOVIE ->
                    WatchPathRules.movieProgress(item.played, item.playbackPositionTicks)
                range != null && rangeEpisodes != null ->
                    WatchPathRules.rangeProgress(
                        range,
                        rangeEpisodes.map { WatchPathEpisodeState(it.indexNumber, it.played) },
                    )
                else ->
                    WatchPathRules.tvProgress(
                        node.seasons,
                        seasonsBySeries[item.id]?.map { season ->
                            WatchPathSeasonCount(
                                index = season.indexNumber,
                                episodes = season.episodeCount ?: 0,
                                unplayed = season.unplayedItemCount,
                                played = season.played,
                                missing = seasonFacts.isMissing(season),
                            )
                        },
                    )
            }
        val part = WatchPathRules.part(node, repeatedTitles)
        val seasonImages =
            if (item == null || part == null) null
            else
                seasonsBySeries[item.id]
                    ?.firstOrNull { it.indexNumber == part.season && it.images.primary != null }
                    ?.images
        WatchPathStop(
            node = node,
            item = item,
            progress = progress,
            markedElsewhere =
                WatchPathRules.isMarkedElsewhere(
                    progress.status,
                    marks.isNotEmpty() && WatchPathRules.markKey(node) in marks,
                ),
            part = part,
            seasonImages = seasonImages,
        )
    }
}
