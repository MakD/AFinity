package com.makd.afinity.ui.livetv.guide

import android.util.LruCache
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.livetv.AfinityProgram
import com.makd.afinity.data.models.livetv.LiveTvViewOptions
import com.makd.afinity.data.repository.NoActiveSessionException
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.livetv.LiveTvRepository
import com.makd.afinity.data.repository.livetv.LiveTvRowsRepository
import com.makd.afinity.ui.livetv.ChannelListQuery
import com.makd.afinity.ui.livetv.ProgramRecorder
import com.makd.afinity.ui.livetv.VisibleRefresh
import com.makd.afinity.ui.livetv.cachedChannelsFor
import com.makd.afinity.ui.livetv.channelListQuery
import com.makd.afinity.ui.livetv.getChannelsFor
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

data class LiveTvGuideUiState(
    val epgChannels: List<AfinityChannel> = emptyList(),
    val epgPrograms: Map<UUID, List<AfinityProgram>> = emptyMap(),
    val epgStartTime: LocalDateTime = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS),
    val epgHours: Int = GUIDE_HOURS,
    val days: List<LocalDate> = emptyList(),
    val scrollToTime: LocalDateTime? = null,
    val isEpgLoading: Boolean = true,
    val isWindowLoading: Boolean = false,
    val loadFailed: Boolean = false,
) {
    val selectedDay: LocalDate
        get() = epgStartTime.toLocalDate()
}

const val GUIDE_HOURS = 24

internal fun currentHour(): LocalDateTime = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS)

internal fun currentHalfHour(): LocalDateTime {
    val now = LocalDateTime.now()
    val hour = now.truncatedTo(ChronoUnit.HOURS)
    return if (now.minute >= 30) hour.plusMinutes(30) else hour
}

@OptIn(FlowPreview::class)
@HiltViewModel
class LiveTvGuideViewModel
@Inject
constructor(
    private val liveTvRepository: LiveTvRepository,
    private val preferencesRepository: PreferencesRepository,
    private val liveTvRowsRepository: LiveTvRowsRepository,
    private val lastGuideStore: LastGuideStore,
    sessionManager: SessionManager,
) : ViewModel() {

    private val owner = lastGuideStore.currentOwner()
    private val lastGuide = lastGuideStore.find(owner, currentHour())

    private val _uiState = MutableStateFlow(lastGuide?.toUiState() ?: LiveTvGuideUiState())
    val uiState: StateFlow<LiveTvGuideUiState> = _uiState.asStateFlow()

    val viewOptions: StateFlow<LiveTvViewOptions> =
        preferencesRepository
            .getLiveTvViewOptionsFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = LiveTvViewOptions(),
            )

    val canManageLiveTv: StateFlow<Boolean> =
        sessionManager.currentSession
            .map { it?.canManageLiveTv == true }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false,
            )

    private val programDetails = LruCache<UUID, AfinityProgram>(DETAILS_CACHE_SIZE)

    val recorder =
        ProgramRecorder(viewModelScope, liveTvRepository) {
            programDetails.evictAll()
            refreshBlocks()
        }

    private var requestedStart: LocalDateTime = _uiState.value.epgStartTime
    private var pendingScrollTo: LocalDateTime? = if (lastGuide == null) currentHalfHour() else null
    private var loadJob: Job? = null
    private var channelsQuery: ChannelListQuery? = lastGuide?.query
    private var isPartialList = lastGuide?.isPartialList == true
    private var needsChannelCheck = lastGuide != null
    private var allChannelsJob: Job? = null
    private var allChannelsQuery: ChannelListQuery? = null
    private var allChannelsFailed = false
    private var daysJob: Job? = null
    private var daysLoaded = false
    private var windowPending = true
    private var timerChangesJob: Job? = null
    private var neededBlocks: IntRange = 0..0
    private var firstVisibleChannel = 0
    private val blockJobs = mutableMapOf<Int, Job>()
    private val loadedBlocks = mutableSetOf<Int>()
    private val staleBlocks = mutableSetOf<Int>()
    private val failedBlocks = mutableSetOf<Int>()

    private val refresh =
        VisibleRefresh(viewModelScope, REFRESH_INTERVAL) {
            val running = loadJob?.takeIf { it.isActive }
            when {
                running != null -> running.join()
                windowPending -> startLoad().join()
                else -> {
                    ensureAllChannels()
                    refreshBlocks()
                }
            }
        }

    private val hasFailures: Boolean
        get() = failedBlocks.isNotEmpty() || allChannelsFailed

    init {
        viewModelScope.launch {
            preferencesRepository
                .getLiveTvViewOptionsFlow()
                .map { it.channelListQuery(includeCategories = true) }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    _uiState.update { it.copy(isWindowLoading = true, loadFailed = false) }
                    startLoad()
                }
        }
    }

    fun setScreenVisible(visible: Boolean) = refresh.setVisible(visible)

    fun refreshAfterTimerChanges() {
        if (timerChangesJob?.isActive == true) return
        timerChangesJob = viewModelScope.launch {
            liveTvRepository.timerChanges.debounce(TIMER_CHANGE_DEBOUNCE).collect {
                if (!windowPending) refreshBlocks()
            }
        }
    }

    suspend fun getProgramDetails(programId: UUID): AfinityProgram? =
        programDetails[programId]
            ?: liveTvRepository.getProgramResult(programId).getOrNull()?.also {
                programDetails.put(programId, it)
            }

    fun applyViewOptions(options: LiveTvViewOptions) {
        viewModelScope.launch { preferencesRepository.setLiveTvViewOptions(options) }
    }

    fun retry() {
        _uiState.update {
            it.copy(
                isEpgLoading = it.epgChannels.isEmpty(),
                isWindowLoading = windowPending && it.epgChannels.isNotEmpty(),
                loadFailed = false,
            )
        }
        if (windowPending) {
            startLoad()
        } else {
            ensureAllChannels()
            ensureBlocks(neededBlocks)
        }
    }

    override fun onCleared() {
        liveTvRowsRepository.setGuideOpening(false)
        val query = channelsQuery ?: return
        lastGuideStore.save(owner, query, isPartialList, _uiState.value)
    }

    fun onVisibleChannelsChanged(first: Int, last: Int) {
        firstVisibleChannel = first
        val blocks = blockOf(first - PREFETCH_ROWS)..blockOf(last + PREFETCH_ROWS)
        if (blocks == neededBlocks) return
        neededBlocks = blocks
        blockJobs.forEach { (block, job) -> if (block !in blocks) job.cancel() }
        if (!windowPending) ensureBlocks(blocks)
    }

    fun jumpToNow() {
        val now = LocalDateTime.now()
        val state = _uiState.value
        val loadedEnd = state.epgStartTime.plusHours(state.epgHours.toLong())
        val todayLoaded =
            requestedStart == state.epgStartTime &&
                !now.isBefore(state.epgStartTime) &&
                now.isBefore(loadedEnd)
        if (todayLoaded) {
            _uiState.update { it.copy(scrollToTime = currentHalfHour()) }
        } else {
            requestWindow(dayStart(now.toLocalDate()), currentHalfHour())
        }
    }

    fun selectDay(day: LocalDate, timeOfDay: LocalTime) {
        val start = dayStart(day)
        val target = day.atTime(timeOfDay).let { if (it.isBefore(start)) start else it }
        requestWindow(start, target)
    }

    fun onScrollConsumed() {
        _uiState.update { it.copy(scrollToTime = null) }
    }

    private fun requestWindow(start: LocalDateTime, scrollTo: LocalDateTime?) {
        requestedStart = start
        pendingScrollTo = scrollTo
        _uiState.update { it.copy(isWindowLoading = true, loadFailed = false) }
        startLoad()
    }

    private fun startLoad(): Job {
        loadJob?.cancel()
        blockJobs.values.forEach { it.cancel() }
        blockJobs.clear()
        windowPending = true
        val start = requestedStart
        return viewModelScope.launch { loadWindow(start) }.also { loadJob = it }
    }

    private suspend fun loadWindow(start: LocalDateTime) {
        try {
            val query =
                preferencesRepository
                    .getLiveTvViewOptionsFlow()
                    .first()
                    .channelListQuery(includeCategories = true)
            if (_uiState.value.epgPrograms.isEmpty()) liveTvRowsRepository.setGuideOpening(true)
            val reused =
                _uiState.value.epgChannels.takeIf { it.isNotEmpty() && channelsQuery == query }
            val cached = if (reused == null) liveTvRepository.cachedChannelsFor(query) else null
            val channels =
                reused
                    ?: cached
                    ?: getFirstChannels(query).getOrElse { e ->
                        onLoadFailed(e)
                        return
                    }
            val isPartial =
                if (reused != null) isPartialList
                else cached == null && liveTvRepository.cachedChannelsFor(query) == null

            if (channels.isEmpty()) {
                Timber.w("EPG: No channels found.")
                liveTvRowsRepository.setGuideOpening(false)
                ensureDays()
                channelsQuery = query
                isPartialList = isPartial
                windowPending = false
                loadedBlocks.clear()
                staleBlocks.clear()
                failedBlocks.clear()
                _uiState.update {
                    it.copy(
                        epgChannels = emptyList(),
                        epgPrograms = emptyMap(),
                        epgStartTime = start,
                        isEpgLoading = false,
                        isWindowLoading = false,
                        loadFailed = false,
                    )
                }
                return
            }

            if (_uiState.value.epgChannels.isEmpty()) {
                showWindow(channels, start, query, isPartial)
            }
            val firstRows = firstRowsOf(channels)
            val hasFirstRows =
                _uiState.value.let { state ->
                    state.epgStartTime == start && firstRows.all { it.id in state.epgPrograms }
                }
            if (!hasFirstRows) {
                val from = firstHourOf(start)
                val programs =
                    fetchPrograms(firstRows, from, from.plusHours(FIRST_HOURS)).getOrElse { e ->
                        onLoadFailed(e)
                        return
                    }
                showWindow(channels, start, query, isPartial, programs)
            }
            liveTvRowsRepository.setGuideOpening(false)
            ensureDays()
            if (isPartial) loadAllChannels(query)

            val lastBlock = (channels.size - 1) / BLOCK_SIZE
            val firstWanted = neededBlocks.first.coerceAtMost(lastBlock)
            val wanted = firstWanted..neededBlocks.last.coerceIn(firstWanted, lastBlock)
            val results = coroutineScope {
                wanted
                    .map { block -> async { block to fetchBlock(block, channels, start) } }
                    .awaitAll()
            }
            val loaded =
                results
                    .mapNotNull { (block, result) -> result.getOrNull()?.let { block to it } }
                    .toMap()
            if (loaded.isEmpty()) {
                onLoadFailed(results.firstNotNullOf { it.second.exceptionOrNull() })
                return
            }
            results.forEach { (block, result) ->
                result.exceptionOrNull()?.let { e -> logBlockFailure(block, e) }
            }

            val scrollTo = pendingScrollTo
            pendingScrollTo = null
            channelsQuery = query
            isPartialList = isPartial
            windowPending = false

            val current = _uiState.value
            val sameWindow = current.epgStartTime == start && current.epgChannels == channels
            if (!sameWindow) {
                loadedBlocks.clear()
                staleBlocks.clear()
                failedBlocks.clear()
            }
            loadedBlocks += loaded.keys
            staleBlocks -= loaded.keys
            failedBlocks -= loaded.keys
            failedBlocks += wanted.filter { it !in loaded }
            val programs =
                loaded.values.fold(emptyMap<UUID, List<AfinityProgram>>()) { all, block ->
                    all + block
                }

            _uiState.update {
                it.copy(
                    epgChannels = if (sameWindow) it.epgChannels else channels,
                    epgPrograms = it.programsFor(start).withUpdates(programs),
                    epgStartTime = start,
                    scrollToTime = scrollTo ?: it.scrollToTime,
                    isEpgLoading = false,
                    isWindowLoading = false,
                    loadFailed = hasFailures,
                )
            }
            ensureBlocks(neededBlocks)
            if (cached != null || (needsChannelCheck && !isPartial)) {
                needsChannelCheck = false
                val shown = _uiState.value.epgChannels
                viewModelScope.launch { revalidateChannels(query, shown) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onLoadFailed(e)
        }
    }

    private fun showWindow(
        channels: List<AfinityChannel>,
        start: LocalDateTime,
        query: ChannelListQuery,
        isPartial: Boolean,
        programs: Map<UUID, List<AfinityProgram>> = emptyMap(),
    ) {
        val scrollTo = pendingScrollTo
        pendingScrollTo = null
        channelsQuery = query
        isPartialList = isPartial
        loadedBlocks.clear()
        staleBlocks.clear()
        failedBlocks.clear()
        _uiState.update {
            it.copy(
                epgChannels = channels,
                epgPrograms = it.programsFor(start).withUpdates(programs),
                epgStartTime = start,
                scrollToTime = scrollTo ?: it.scrollToTime,
                isEpgLoading = false,
                isWindowLoading = false,
                loadFailed = false,
            )
        }
    }

    private fun firstRowsOf(channels: List<AfinityChannel>): List<AfinityChannel> {
        val lastStart = (channels.size - FIRST_ROWS).coerceAtLeast(0)
        return channels.drop(firstVisibleChannel.coerceIn(0, lastStart)).take(FIRST_ROWS)
    }

    private fun firstHourOf(start: LocalDateTime): LocalDateTime {
        val shown = pendingScrollTo ?: _uiState.value.scrollToTime ?: return start
        val lastStart = start.plusHours(GUIDE_HOURS - FIRST_HOURS)
        return shown.truncatedTo(ChronoUnit.HOURS).coerceIn(start, lastStart)
    }

    private fun LiveTvGuideUiState.programsFor(
        start: LocalDateTime,
    ): Map<UUID, List<AfinityProgram>> = if (epgStartTime == start) epgPrograms else emptyMap()

    private fun Map<UUID, List<AfinityProgram>>.withUpdates(
        programs: Map<UUID, List<AfinityProgram>>,
    ): Map<UUID, List<AfinityProgram>> {
        val changed = programs.filter { (id, list) -> this[id] != list }
        return if (changed.isEmpty()) this else this + changed
    }

    private suspend fun getFirstChannels(query: ChannelListQuery): Result<List<AfinityChannel>> =
        liveTvRepository
            .getChannelsFor(query, withCurrentProgram = false, limit = BLOCK_SIZE)
            .map { first -> liveTvRepository.cachedChannelsFor(query) ?: first }

    private fun ensureAllChannels() {
        if (isPartialList) channelsQuery?.let { loadAllChannels(it) }
    }

    private fun loadAllChannels(query: ChannelListQuery) {
        if (allChannelsJob?.isActive == true && allChannelsQuery == query) return
        allChannelsJob?.cancel()
        allChannelsQuery = query
        allChannelsFailed = false
        allChannelsJob = viewModelScope.launch {
            val result = liveTvRepository.getChannelsFor(query, withCurrentProgram = false)
            while (loadJob?.isActive == true) loadJob?.join()
            if (channelsQuery != query || !isPartialList) return@launch
            result
                .onSuccess { showAllChannels(it) }
                .onFailure { e ->
                    if (e !is NoActiveSessionException) Timber.e(e, "Failed to load all channels")
                    allChannelsFailed = true
                    _uiState.update { it.copy(loadFailed = true) }
                }
        }
    }

    private fun showAllChannels(all: List<AfinityChannel>) {
        val state = _uiState.value
        val byId = all.associateBy { it.id }
        val shownIds = state.epgChannels.mapTo(mutableSetOf()) { it.id }
        val channels =
            state.epgChannels.mapNotNull { byId[it.id] } + all.filter { it.id !in shownIds }

        isPartialList = false
        blockJobs.values.forEach { it.cancel() }
        blockJobs.clear()
        val complete =
            channels.chunked(BLOCK_SIZE).mapIndexedNotNull { block, inBlock ->
                block.takeIf { inBlock.all { it.id in state.epgPrograms } }
            }
        loadedBlocks.clear()
        loadedBlocks += complete
        staleBlocks.retainAll(loadedBlocks)
        failedBlocks.clear()

        _uiState.update { it.copy(epgChannels = channels, loadFailed = hasFailures) }
        if (!windowPending) ensureBlocks(neededBlocks)
    }

    private suspend fun revalidateChannels(query: ChannelListQuery, shown: List<AfinityChannel>) {
        val fresh =
            liveTvRepository.getChannelsFor(query, withCurrentProgram = false).getOrNull() ?: return
        if (channelsQuery != query || _uiState.value.epgChannels !== shown || fresh == shown) return
        channelsQuery = null
        startLoad()
    }

    private fun ensureBlocks(blocks: IntRange) {
        val state = _uiState.value
        val channels = state.epgChannels
        if (channels.isEmpty()) return
        val lastBlock = (channels.size - 1) / BLOCK_SIZE
        for (block in blocks.first..minOf(blocks.last, lastBlock)) {
            if (block in loadedBlocks && block !in staleBlocks) continue
            if (blockJobs[block]?.isActive == true) continue
            blockJobs[block] = viewModelScope.launch {
                loadBlock(block, channels, state.epgStartTime)
            }
        }
    }

    private suspend fun refreshBlocks() {
        staleBlocks += loadedBlocks
        ensureBlocks(neededBlocks)
        blockJobs.values.toList().forEach { it.join() }
    }

    private suspend fun loadBlock(
        block: Int,
        channels: List<AfinityChannel>,
        start: LocalDateTime,
    ) {
        val result = fetchBlock(block, channels, start)
        val state = _uiState.value
        if (state.epgChannels !== channels || state.epgStartTime != start) return
        result
            .onSuccess { programs ->
                loadedBlocks += block
                staleBlocks -= block
                failedBlocks -= block
                _uiState.update {
                    it.copy(
                        epgPrograms = it.epgPrograms.withUpdates(programs),
                        loadFailed = hasFailures,
                    )
                }
            }
            .onFailure { e ->
                logBlockFailure(block, e)
                failedBlocks += block
                _uiState.update { it.copy(loadFailed = true) }
            }
    }

    private suspend fun fetchBlock(
        block: Int,
        channels: List<AfinityChannel>,
        start: LocalDateTime,
    ): Result<Map<UUID, List<AfinityProgram>>> =
        fetchPrograms(
            channels = channels.drop(block * BLOCK_SIZE).take(BLOCK_SIZE),
            from = start,
            to = start.plusHours(GUIDE_HOURS.toLong()),
        )

    private suspend fun fetchPrograms(
        channels: List<AfinityChannel>,
        from: LocalDateTime,
        to: LocalDateTime,
    ): Result<Map<UUID, List<AfinityProgram>>> {
        val ids = channels.map { it.id }
        return liveTvRepository
            .getGuideProgramsResult(channelIds = ids, windowStart = from, windowEnd = to)
            .map { programs ->
                val byChannel = programs.groupBy { it.channelId }
                ids.associateWith { byChannel[it].orEmpty() }
            }
    }

    private fun blockOf(channelIndex: Int): Int = channelIndex.coerceAtLeast(0) / BLOCK_SIZE

    private fun logBlockFailure(block: Int, e: Throwable) {
        if (e !is NoActiveSessionException) Timber.e(e, "Failed to load guide block $block")
    }

    private fun ensureDays() {
        if (daysLoaded || daysJob?.isActive == true) return
        daysJob = viewModelScope.launch {
            val days = loadDays()
            daysLoaded = true
            _uiState.update { it.copy(days = days) }
        }
    }

    private suspend fun loadDays(): List<LocalDate> {
        val today = LocalDate.now()
        val dataEnd = liveTvRepository.getGuideDataEnd() ?: return listOf(today)
        val lastDay =
            if (dataEnd.toLocalTime() == LocalTime.MIDNIGHT) dataEnd.toLocalDate().minusDays(1)
            else dataEnd.toLocalDate()
        if (lastDay.isBefore(today)) return listOf(today)
        return generateSequence(today) { it.plusDays(1) }
            .takeWhile { !it.isAfter(lastDay) }
            .toList()
    }

    private fun dayStart(day: LocalDate): LocalDateTime =
        if (day == LocalDate.now()) currentHour() else day.atStartOfDay()

    private fun onLoadFailed(e: Throwable) {
        if (e !is NoActiveSessionException) Timber.e(e, "Failed to load EPG data")
        liveTvRowsRepository.setGuideOpening(false)
        _uiState.update {
            it.copy(isEpgLoading = false, isWindowLoading = false, loadFailed = true)
        }
    }

    private companion object {
        val REFRESH_INTERVAL = 60.seconds
        const val BLOCK_SIZE = 100
        const val PREFETCH_ROWS = 30
        const val FIRST_ROWS = 30
        const val FIRST_HOURS = 6L
        const val DETAILS_CACHE_SIZE = 100
        val TIMER_CHANGE_DEBOUNCE = 1.seconds
    }
}
