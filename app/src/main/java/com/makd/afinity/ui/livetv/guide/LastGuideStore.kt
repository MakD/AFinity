package com.makd.afinity.ui.livetv.guide

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.livetv.AfinityProgram
import com.makd.afinity.ui.livetv.ChannelListQuery
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class GuideOwner(val serverId: String, val userId: UUID)

class LastGuide(
    val owner: GuideOwner,
    val query: ChannelListQuery,
    val isPartialList: Boolean,
    val start: LocalDateTime,
    private val channels: List<AfinityChannel>,
    private val programs: Map<UUID, List<AfinityProgram>>,
    private val days: List<LocalDate>,
) {
    fun toUiState(): LiveTvGuideUiState {
        val today = LocalDate.now()
        return LiveTvGuideUiState(
            epgChannels = channels,
            epgPrograms = programs,
            epgStartTime = currentHour(),
            days = days.filter { !it.isBefore(today) },
            scrollToTime = currentHalfHour(),
            isEpgLoading = false,
        )
    }
}

@Singleton
class LastGuideStore @Inject constructor(private val sessionManager: SessionManager) {
    private var lastGuide: LastGuide? = null

    fun currentOwner(): GuideOwner? =
        sessionManager.currentSession.value?.let { GuideOwner(it.serverId, it.userId) }

    fun find(owner: GuideOwner?, start: LocalDateTime): LastGuide? = lastGuide?.takeIf {
        it.owner == owner &&
            !start.isBefore(it.start) &&
            start.isBefore(it.start.plusHours(USABLE_HOURS))
    }

    fun save(
        owner: GuideOwner?,
        query: ChannelListQuery,
        isPartialList: Boolean,
        state: LiveTvGuideUiState,
    ) {
        if (owner == null || owner != currentOwner()) return
        if (state.selectedDay != LocalDate.now()) return
        val programs =
            state.epgChannels
                .take(KEPT_CHANNELS)
                .mapNotNull { channel -> state.epgPrograms[channel.id]?.let { channel.id to it } }
                .toMap()
        if (programs.isEmpty()) return
        lastGuide =
            LastGuide(
                owner = owner,
                query = query,
                isPartialList = isPartialList,
                start = state.epgStartTime,
                channels = state.epgChannels,
                programs = programs,
                days = state.days,
            )
    }

    private companion object {
        const val USABLE_HOURS = 12L
        const val KEPT_CHANNELS = 100
    }
}
