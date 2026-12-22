package com.makd.afinity.ui.tv.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.livetv.AfinityProgram
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.livetv.LiveTvRepository
import com.makd.afinity.ui.livetv.cachedChannelsFor
import com.makd.afinity.ui.livetv.channelListQuery
import com.makd.afinity.ui.livetv.getChannelsFor
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber

data class TvChannelBannerState(
    val channel: AfinityChannel,
    val current: AfinityProgram? = null,
    val next: AfinityProgram? = null,
)

@HiltViewModel
class TvChannelSwitchViewModel
@Inject
constructor(
    private val liveTvRepository: LiveTvRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val _banner = MutableStateFlow<TvChannelBannerState?>(null)
    val banner: StateFlow<TvChannelBannerState?> = _banner.asStateFlow()

    private val _switches = MutableSharedFlow<AfinityChannel>(extraBufferCapacity = 1)
    val switches: SharedFlow<AfinityChannel> = _switches.asSharedFlow()

    private var channels: List<AfinityChannel> = emptyList()
    private val programs = mutableMapOf<UUID, List<AfinityProgram>>()
    private var target: AfinityChannel? = null
    private var loadJob: Job? = null
    private var tuneJob: Job? = null
    private var hideJob: Job? = null
    private var programsJob: Job? = null

    fun prepare() {
        if (channels.isEmpty() && loadJob?.isActive != true) {
            loadJob = viewModelScope.launch { loadChannels() }
        }
    }

    fun step(currentId: UUID, offset: Int) {
        if (channels.isEmpty()) {
            prepare()
            return
        }
        val from = channels.indexOfFirst { it.id == (target?.id ?: currentId) }
        val channel = channels[if (from < 0) 0 else (from + offset).mod(channels.size)]
        target = channel
        showBanner(channel)
        tuneJob?.cancel()
        tuneJob = viewModelScope.launch {
            delay(TuneDelay)
            target = null
            if (channel.id != currentId) _switches.emit(channel)
        }
    }

    fun hideBanner() {
        hideJob?.cancel()
        if (target == null) _banner.value = null
    }

    private suspend fun loadChannels() {
        val query =
            preferencesRepository
                .getLiveTvViewOptionsFlow()
                .first()
                .channelListQuery(includeCategories = false)
        channels =
            liveTvRepository.cachedChannelsFor(query)
                ?: liveTvRepository
                    .getChannelsFor(query, withCurrentProgram = false)
                    .onFailure { Timber.w(it, "Failed to load channels for the channel keys") }
                    .getOrDefault(emptyList())
    }

    private fun showBanner(channel: AfinityChannel) {
        _banner.value = bannerFor(channel)
        hideJob?.cancel()
        hideJob = viewModelScope.launch {
            delay(BannerDuration)
            _banner.value = null
        }
        programsJob?.cancel()
        if (channel.id in programs) return
        programsJob = viewModelScope.launch {
            delay(ProgramsDelay)
            val now = LocalDateTime.now()
            liveTvRepository
                .getGuideProgramsResult(listOf(channel.id), now, now.plusHours(PROGRAM_HOURS))
                .onSuccess { loaded ->
                    programs[channel.id] = loaded
                    if (_banner.value?.channel?.id == channel.id) {
                        _banner.value = bannerFor(channel)
                    }
                }
                .onFailure { Timber.w(it, "Failed to load programs for ${channel.id}") }
        }
    }

    private fun bannerFor(channel: AfinityChannel): TvChannelBannerState {
        val now = LocalDateTime.now()
        val upcoming = programs[channel.id].orEmpty().filter { it.endDate?.isAfter(now) == true }
        val current = upcoming.firstOrNull { it.isCurrentlyAiring(now) }
        return TvChannelBannerState(
            channel = channel,
            current = current,
            next = upcoming.firstOrNull { it.startDate?.isAfter(now) == true },
        )
    }

    private companion object {
        val TuneDelay = 700.milliseconds
        val BannerDuration = 6.seconds
        val ProgramsDelay = 150.milliseconds
        const val PROGRAM_HOURS = 8L
    }
}
