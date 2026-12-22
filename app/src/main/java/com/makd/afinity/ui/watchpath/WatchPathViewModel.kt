package com.makd.afinity.ui.watchpath

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinityPersonImage
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.watchpath.WatchPathPack
import com.makd.afinity.data.models.watchpath.WatchPathStatus
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.watchpath.WatchPathArt
import com.makd.afinity.data.repository.watchpath.WatchPathNothingOwnedException
import com.makd.afinity.data.repository.watchpath.WatchPathPhase
import com.makd.afinity.data.repository.watchpath.WatchPathRepository
import com.makd.afinity.data.repository.watchpath.WatchPathRules
import com.makd.afinity.data.repository.watchpath.WatchPathSeasonFacts
import com.makd.afinity.data.repository.watchpath.WatchPathStop
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.navigation.WatchPathKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

sealed interface WatchPathEntry {
    val key: String

    data class Stop(val index: Int) : WatchPathEntry {
        override val key: String = "stop_$index"
    }

    data class Divider(val phaseIndex: Int) : WatchPathEntry {
        override val key: String = "phase_$phaseIndex"
    }
}

data class WatchPathPlayRequest(
    val itemId: UUID,
    val mediaSourceId: String,
    val startPositionMs: Long,
    val seasonId: UUID?,
)

data class WatchPathUiState(
    val pack: WatchPathPack? = null,
    val routeId: String = "",
    val matches: Map<String, UUID> = emptyMap(),
    val items: List<AfinityItem> = emptyList(),
    val seasons: List<AfinitySeason> = emptyList(),
    val seasonFacts: WatchPathSeasonFacts = WatchPathSeasonFacts(),
    val episodes: List<AfinityEpisode> = emptyList(),
    val marks: Set<String> = emptySet(),
    val missingArt: Map<String, WatchPathArt> = emptyMap(),
    val stops: List<WatchPathStop> = emptyList(),
    val phases: List<WatchPathPhase> = emptyList(),
    val entries: List<WatchPathEntry> = emptyList(),
    val characters: List<WatchPathCharacterState> = emptyList(),
    val nextIndex: Int? = null,
    val selectedEntry: Int = 0,
    val cast: Map<UUID, List<AfinityPerson>> = emptyMap(),
    val actorPortraits: Map<String, AfinityPersonImage> = emptyMap(),
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val isSavingPlaylist: Boolean = false,
    val isStartingPlayback: Boolean = false,
    val isMarking: Boolean = false,
) {
    val watchedCount: Int
        get() = stops.count { it.status == WatchPathStatus.WATCHED }

    val ownedCount: Int
        get() = stops.count { it.inLibrary }

    val selected: WatchPathEntry?
        get() = entries.getOrNull(selectedEntry)

    fun entryIndexOfStop(stopIndex: Int): Int = entries.indexOfFirst {
        it is WatchPathEntry.Stop && it.index == stopIndex
    }

    fun phaseOfStop(stopIndex: Int): Int = phases.indexOfFirst { stopIndex in it.start..it.end }
}

@HiltViewModel(assistedFactory = WatchPathViewModel.Factory::class)
class WatchPathViewModel
@AssistedInject
constructor(
    private val watchPathRepository: WatchPathRepository,
    private val itemStore: ItemStore,
    jellyseerrRepository: JellyseerrRepository,
    @param:Assisted private val navKey: WatchPathKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: WatchPathKey): WatchPathViewModel
    }

    private val packId: String = navKey.packId

    private val _uiState = MutableStateFlow(WatchPathUiState())
    val uiState: StateFlow<WatchPathUiState> =
        itemStore.project(viewModelScope, _uiState) { state ->
            val items = live(state.items)
            val seasons = live(state.seasons)
            val episodes = live(state.episodes)
            if (items === state.items && seasons === state.seasons && episodes === state.episodes)
                state
            else state.copy(items = items, seasons = seasons, episodes = episodes).derived()
        }

    val seerrAvailable: StateFlow<Boolean> = jellyseerrRepository.isAuthenticated

    private val _playRequests = MutableSharedFlow<WatchPathPlayRequest>()
    val playRequests = _playRequests.asSharedFlow()

    private val _messages = MutableSharedFlow<Int>()
    val messages = _messages.asSharedFlow()

    private var loadJob: Job? = null
    private var castJob: Job? = null
    private var artJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            watchPathRepository.markChanges.collect {
                val marks = watchPathRepository.marks()
                if (marks != _uiState.value.marks) {
                    _uiState.update { it.copy(marks = marks).derived() }
                }
            }
        }
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, hasError = false) }
            val pack = watchPathRepository.pack(packId)
            if (pack == null) {
                _uiState.update { it.copy(isLoading = false, hasError = true) }
                return@launch
            }
            watchPathRepository
                .snapshot(pack)
                .onSuccess { snapshot ->
                    val routeId =
                        _uiState.value.routeId.takeIf { it in pack.routes }
                            ?: watchPathRepository.routeFor(pack)
                    val next =
                        _uiState.value
                            .copy(
                                pack = pack,
                                routeId = routeId,
                                matches = snapshot.matches,
                                items = snapshot.items,
                                seasons = snapshot.seasons,
                                seasonFacts = snapshot.seasonFacts,
                                episodes = snapshot.episodes,
                                marks = watchPathRepository.marks(refresh = true),
                                isLoading = false,
                                hasError = false,
                            )
                            .derived()
                    _uiState.value = next.copy(selectedEntry = next.initialEntry())
                    loadCast()
                    loadArtwork()
                }
                .onFailure { e ->
                    if (e is CancellationException) throw e
                    Timber.e(e, "Failed to load watch path $packId")
                    _uiState.update { it.copy(isLoading = false, hasError = true) }
                }
        }
    }

    fun selectRoute(routeId: String) {
        val current = uiState.value
        if (routeId == current.routeId || current.pack?.routes?.containsKey(routeId) != true) return
        val next = _uiState.value.copy(routeId = routeId).derived()
        _uiState.value = next.copy(selectedEntry = next.initialEntry())
        loadCast()
        loadArtwork()
        viewModelScope.launch { watchPathRepository.saveRoute(current.pack, routeId) }
    }

    fun setMarked(stopIndex: Int, marked: Boolean) {
        val state = uiState.value
        val stop = state.stops.getOrNull(stopIndex) ?: return
        if (state.isMarking || stop.inLibrary) return
        val key = WatchPathRules.markKey(stop.node)
        val previous = _uiState.value.marks
        _uiState.update {
            it.copy(
                    marks = if (marked) it.marks + key else it.marks - key,
                    isMarking = true,
                )
                .derived()
        }
        viewModelScope.launch {
            watchPathRepository
                .setMarked(stop.node, marked)
                .onSuccess { marks -> _uiState.update { it.copy(marks = marks).derived() } }
                .onFailure {
                    _uiState.update { it.copy(marks = previous).derived() }
                    _messages.emit(R.string.watch_path_mark_failed)
                }
            _uiState.update { it.copy(isMarking = false) }
        }
    }

    fun select(entryIndex: Int) {
        val state = uiState.value
        if (entryIndex !in state.entries.indices || entryIndex == state.selectedEntry) return
        _uiState.update { it.copy(selectedEntry = entryIndex) }
    }

    fun selectStop(stopIndex: Int) {
        val entry = uiState.value.entryIndexOfStop(stopIndex)
        if (entry >= 0) select(entry)
    }

    fun play(stopIndex: Int) {
        val state = uiState.value
        val stop = state.stops.getOrNull(stopIndex) ?: return
        if (state.isStartingPlayback || stop.playableItem == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isStartingPlayback = true) }
            try {
                val target =
                    watchPathRepository.playTarget(
                        stop,
                        state.seasons,
                        state.seasonFacts,
                        state.episodes,
                    )
                val sourceId = target?.sources?.firstOrNull()?.id
                if (target == null || sourceId == null) {
                    _messages.emit(R.string.watch_path_play_failed)
                    return@launch
                }
                _playRequests.emit(
                    WatchPathPlayRequest(
                        itemId = target.id,
                        mediaSourceId = sourceId,
                        startPositionMs =
                            if (target.played) 0L else target.playbackPositionTicks / 10_000,
                        seasonId = (target as? AfinityEpisode)?.seasonId,
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to start watch path playback")
                _messages.emit(R.string.watch_path_play_failed)
            } finally {
                _uiState.update { it.copy(isStartingPlayback = false) }
            }
        }
    }

    fun savePlaylist() {
        val state = uiState.value
        val pack = state.pack ?: return
        if (state.isSavingPlaylist) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingPlaylist = true) }
            watchPathRepository
                .savePlaylist(pack, state.routeId, state.matches)
                .onSuccess { _messages.emit(R.string.watch_path_playlist_saved) }
                .onFailure { e ->
                    _messages.emit(
                        if (e is WatchPathNothingOwnedException) R.string.watch_path_nothing_owned
                        else R.string.watch_path_playlist_failed,
                    )
                }
            _uiState.update { it.copy(isSavingPlaylist = false) }
        }
    }

    private fun loadCast() {
        val state = _uiState.value
        val wanted =
            state.stops
                .filter { it.node.introduces.isNotEmpty() }
                .mapNotNull { it.item?.id }
                .filterNot { it in state.cast }
        castJob?.cancel()
        castJob = viewModelScope.launch {
            if (wanted.isNotEmpty()) {
                val cast = watchPathRepository.castFor(wanted)
                _uiState.update { it.copy(cast = it.cast + cast) }
            }
            fillPortraits()
        }
    }

    private suspend fun fillPortraits() {
        val state = _uiState.value
        val missing =
            state.characters
                .filter { c ->
                    val itemId = state.stops.getOrNull(c.stopIndex)?.item?.id
                    state.cast.portraitFor(itemId, c.character.actor) == null
                }
                .map { it.character.actor }
                .filterNot { it.trim().lowercase() in state.actorPortraits }
                .distinct()
        if (missing.isEmpty()) return
        val found = watchPathRepository.portraitsFor(missing)
        if (found.isNotEmpty())
            _uiState.update { it.copy(actorPortraits = it.actorPortraits + found) }
    }

    private fun loadArtwork() {
        val state = _uiState.value
        val wanted =
            state.stops
                .filterNot { it.inLibrary }
                .map { it.node }
                .filterNot { it.key in state.missingArt }
        if (wanted.isEmpty()) return
        artJob?.cancel()
        artJob = viewModelScope.launch {
            val art = watchPathRepository.artworkFor(wanted)
            if (art.isNotEmpty()) _uiState.update { it.copy(missingArt = it.missingArt + art) }
        }
    }
}

private fun WatchPathUiState.derived(): WatchPathUiState {
    val pack = pack ?: return this
    val view = deriveWatchPath(pack, routeId, matches, items, seasons, marks, seasonFacts, episodes)
    val entries = buildList {
        view.phases.forEachIndexed { phaseIndex, phase ->
            if (phase.name != null) add(WatchPathEntry.Divider(phaseIndex))
            for (i in phase.start..phase.end) add(WatchPathEntry.Stop(i))
        }
    }
    val selectedKey = this.entries.getOrNull(selectedEntry)?.key
    val keptSelection =
        selectedKey?.let { key -> entries.indexOfFirst { it.key == key } }?.takeIf { it >= 0 }
    return copy(
        stops = view.stops,
        phases = view.phases,
        entries = entries,
        characters = view.characters,
        nextIndex = view.nextIndex,
        selectedEntry =
            keptSelection ?: selectedEntry.coerceIn(0, (entries.size - 1).coerceAtLeast(0)),
    )
}

private fun WatchPathUiState.initialEntry(): Int {
    val stop =
        nextIndex
            ?: stops.indexOfLast { it.status == WatchPathStatus.WATCHED }.takeIf { it >= 0 }
            ?: 0
    return entryIndexOfStop(stop).coerceAtLeast(0)
}
