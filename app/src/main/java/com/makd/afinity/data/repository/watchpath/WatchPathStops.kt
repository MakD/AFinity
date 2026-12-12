package com.makd.afinity.data.repository.watchpath

import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.watchpath.WatchPathNode
import com.makd.afinity.data.models.watchpath.WatchPathNodeType
import com.makd.afinity.data.models.watchpath.WatchPathPack
import com.makd.afinity.data.models.watchpath.WatchPathStatus
import java.util.UUID

data class WatchPathStop(
    val node: WatchPathNode,
    val item: AfinityItem?,
    val progress: WatchPathProgress,
) {
    val status: WatchPathStatus
        get() = progress.status
}

data class WatchPathCard(
    val packId: String,
    val name: String,
    val total: Int,
    val watched: Int,
    val nextTitle: String?,
    val inProgress: Boolean,
    val backdropItem: AfinityItem?,
)

data class WatchPathSnapshot(
    val pack: WatchPathPack,
    val matches: Map<String, UUID>,
    val items: List<AfinityItem>,
    val seasons: List<AfinitySeason>,
)

fun buildWatchPathStops(
    nodes: List<WatchPathNode>,
    matches: Map<String, UUID>,
    items: List<AfinityItem>,
    seasons: List<AfinitySeason>,
): List<WatchPathStop> {
    val itemsById = items.associateBy { it.id }
    val seasonsBySeries = seasons.groupBy { it.seriesId }
    return nodes.map { node ->
        val item = matches[node.key]?.let { itemsById[it] }
        val progress =
            when {
                item == null -> WatchPathProgress(WatchPathStatus.MISSING)
                node.type == WatchPathNodeType.MOVIE ->
                    WatchPathRules.movieProgress(item.played, item.playbackPositionTicks)
                else ->
                    WatchPathRules.tvProgress(
                        node.seasons,
                        seasonsBySeries[item.id]?.map { season ->
                            WatchPathSeasonCount(
                                index = season.indexNumber,
                                episodes = season.episodeCount ?: 0,
                                unplayed = season.unplayedItemCount,
                                played = season.played,
                                missing = season.missing,
                            )
                        },
                    )
            }
        WatchPathStop(node, item, progress)
    }
}
