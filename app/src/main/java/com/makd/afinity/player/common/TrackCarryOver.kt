package com.makd.afinity.player.common

import com.makd.afinity.data.models.media.AfinityMediaStream
import kotlin.math.abs

data class TrackTraits(
    val language: String,
    val title: String = "",
    val codec: String = "",
    val channels: Int? = null,
    val isForced: Boolean = false,
    val isHearingImpaired: Boolean = false,
    val isExternal: Boolean = false,
    val ordinal: Int? = null,
)

sealed interface SubtitlePick {
    data object Off : SubtitlePick

    data class Track(val traits: TrackTraits) : SubtitlePick
}

object TrackCarryOver {

    fun traitsOf(streams: List<AfinityMediaStream>, streamIndex: Int): TrackTraits? {
        val ordinal = streams.indexOfFirst { it.index == streamIndex }.takeIf { it >= 0 }
        val stream = ordinal?.let { streams[it] } ?: return null
        return TrackTraits(
            language = stream.language,
            title = stream.title,
            codec = stream.codec,
            channels = stream.channels,
            isForced = stream.isForced,
            isHearingImpaired = stream.isHearingImpaired,
            isExternal = stream.isExternal,
            ordinal = ordinal,
        )
    }

    fun matchAudio(pick: TrackTraits, streams: List<AfinityMediaStream>): Int? =
        streams
            .withIndex()
            .filter { !it.value.isExternal && isSameTrackKind(pick, it) }
            .minWithOrNull(
                compareBy<IndexedValue<AfinityMediaStream>> { !hasSameTitle(pick, it.value) }
                    .thenBy { !hasSameLanguageTag(pick, it.value) }
                    .thenBy { it.value.channels != pick.channels }
                    .thenBy { !it.value.codec.equals(pick.codec, ignoreCase = true) }
                    .thenBy { ordinalDistance(pick, it) },
            )
            ?.value
            ?.index

    fun matchSubtitle(pick: TrackTraits, streams: List<AfinityMediaStream>): Int? =
        streams
            .withIndex()
            .filter { it.value.isForced == pick.isForced && isSameTrackKind(pick, it) }
            .minWithOrNull(
                compareBy<IndexedValue<AfinityMediaStream>> {
                        it.value.isHearingImpaired != pick.isHearingImpaired
                    }
                    .thenBy { !hasSameTitle(pick, it.value) }
                    .thenBy { !hasSameLanguageTag(pick, it.value) }
                    .thenBy { !it.value.codec.equals(pick.codec, ignoreCase = true) }
                    .thenBy { it.value.isExternal != pick.isExternal }
                    .thenBy { ordinalDistance(pick, it) },
            )
            ?.value
            ?.index

    fun isSameLanguage(pick: TrackTraits, language: String): Boolean {
        val picked = TrackSelection.normalizeLanguage(pick.language)
        return picked.isNotEmpty() && picked == TrackSelection.normalizeLanguage(language)
    }

    private fun isSameTrackKind(
        pick: TrackTraits,
        candidate: IndexedValue<AfinityMediaStream>,
    ): Boolean {
        if (TrackSelection.normalizeLanguage(pick.language).isNotEmpty()) {
            return isSameLanguage(pick, candidate.value.language)
        }
        if (pick.title.isNotBlank() && hasSameTitle(pick, candidate.value)) return true
        return TrackSelection.normalizeLanguage(candidate.value.language).isEmpty() &&
            candidate.index == pick.ordinal
    }

    private fun hasSameTitle(pick: TrackTraits, stream: AfinityMediaStream): Boolean =
        stream.title.trim().equals(pick.title.trim(), ignoreCase = true)

    private fun hasSameLanguageTag(pick: TrackTraits, stream: AfinityMediaStream): Boolean =
        stream.language.trim().equals(pick.language.trim(), ignoreCase = true)

    private fun ordinalDistance(
        pick: TrackTraits,
        candidate: IndexedValue<AfinityMediaStream>,
    ): Int = pick.ordinal?.let { abs(candidate.index - it) } ?: 0
}
