package com.makd.afinity.ui.watchpath

import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinityPersonImage
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.watchpath.WatchPathCharacter
import com.makd.afinity.data.models.watchpath.WatchPathPack
import com.makd.afinity.data.models.watchpath.WatchPathStatus
import com.makd.afinity.data.repository.watchpath.WatchPathPhase
import com.makd.afinity.data.repository.watchpath.WatchPathRules
import com.makd.afinity.data.repository.watchpath.WatchPathSeasonFacts
import com.makd.afinity.data.repository.watchpath.WatchPathStop
import com.makd.afinity.data.repository.watchpath.buildWatchPathStops
import java.util.UUID

data class WatchPathCharacterState(
    val character: WatchPathCharacter,
    val stopIndex: Int,
    val met: Boolean,
    val missing: Boolean,
)

data class WatchPathView(
    val stops: List<WatchPathStop>,
    val phases: List<WatchPathPhase>,
    val characters: List<WatchPathCharacterState>,
    val nextIndex: Int?,
)

fun deriveWatchPath(
    pack: WatchPathPack,
    routeId: String,
    matches: Map<String, UUID>,
    items: List<AfinityItem>,
    seasons: List<AfinitySeason>,
    marks: Set<String> = emptySet(),
    seasonFacts: WatchPathSeasonFacts = WatchPathSeasonFacts(),
    episodes: List<AfinityEpisode> = emptyList(),
): WatchPathView {
    val nodes = WatchPathRules.routeNodes(pack, routeId)
    val stops = buildWatchPathStops(nodes, matches, items, seasons, marks, seasonFacts, episodes)
    val characters = stops.flatMapIndexed { index, stop ->
        stop.node.introduces.map { character ->
            WatchPathCharacterState(
                character = character,
                stopIndex = index,
                met = stop.status == WatchPathStatus.WATCHED,
                missing = !stop.inLibrary && !stop.markedElsewhere,
            )
        }
    }
    return WatchPathView(
        stops = stops,
        phases = WatchPathRules.phases(nodes),
        characters = characters,
        nextIndex = WatchPathRules.nextUp(stops.map { it.status }),
    )
}

fun Map<UUID, List<AfinityPerson>>.portraitFor(
    itemId: UUID?,
    actor: String,
    fallback: Map<String, AfinityPersonImage> = emptyMap(),
): AfinityPersonImage? =
    itemId
        ?.let { this[it] }
        ?.firstOrNull { it.name.equals(actor, ignoreCase = true) }
        ?.image
        ?.takeIf { it.uri != null } ?: fallback[actor.trim().lowercase()]
