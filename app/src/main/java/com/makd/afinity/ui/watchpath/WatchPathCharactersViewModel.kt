package com.makd.afinity.ui.watchpath

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinityPersonImage
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.watchpath.WatchPathPack
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.watchpath.WatchPathRepository
import com.makd.afinity.data.repository.watchpath.WatchPathSeasonFacts
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.navigation.WatchPathCharactersKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

data class WatchPathCharacterGroup(
    val name: String?,
    val characters: List<WatchPathCharacterState>,
) {
    val metCount: Int
        get() = characters.count { it.met }
}

data class WatchPathCharactersUiState(
    val pack: WatchPathPack? = null,
    val routeId: String = "",
    val matches: Map<String, UUID> = emptyMap(),
    val items: List<AfinityItem> = emptyList(),
    val seasons: List<AfinitySeason> = emptyList(),
    val seasonFacts: WatchPathSeasonFacts = WatchPathSeasonFacts(),
    val episodes: List<AfinityEpisode> = emptyList(),
    val marks: Set<String> = emptySet(),
    val view: WatchPathView? = null,
    val groups: List<WatchPathCharacterGroup> = emptyList(),
    val cast: Map<UUID, List<AfinityPerson>> = emptyMap(),
    val actorPortraits: Map<String, AfinityPersonImage> = emptyMap(),
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
) {
    val metCount: Int
        get() = groups.sumOf { it.metCount }

    val totalCount: Int
        get() = groups.sumOf { it.characters.size }
}

@HiltViewModel(assistedFactory = WatchPathCharactersViewModel.Factory::class)
class WatchPathCharactersViewModel
@AssistedInject
constructor(
    private val watchPathRepository: WatchPathRepository,
    private val itemStore: ItemStore,
    jellyseerrRepository: JellyseerrRepository,
    @param:Assisted private val navKey: WatchPathCharactersKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: WatchPathCharactersKey): WatchPathCharactersViewModel
    }

    private val packId: String = navKey.packId
    private val requestedRoute: String = navKey.routeId

    private val _uiState = MutableStateFlow(WatchPathCharactersUiState())
    val uiState: StateFlow<WatchPathCharactersUiState> =
        itemStore.project(viewModelScope, _uiState) { state ->
            val items = live(state.items)
            val seasons = live(state.seasons)
            val episodes = live(state.episodes)
            if (items === state.items && seasons === state.seasons && episodes === state.episodes)
                state
            else state.copy(items = items, seasons = seasons, episodes = episodes).derived()
        }

    val seerrAvailable: StateFlow<Boolean> = jellyseerrRepository.isAuthenticated

    private var loadJob: Job? = null

    init {
        load()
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
            val snapshot =
                watchPathRepository.cachedSnapshot(pack)
                    ?: watchPathRepository.snapshot(pack).getOrElse { e ->
                        if (e is CancellationException) throw e
                        Timber.e(e, "Failed to load watch path characters for $packId")
                        _uiState.update { it.copy(isLoading = false, hasError = true) }
                        return@launch
                    }
            val routeId = requestedRoute.takeIf { it in pack.routes } ?: pack.routes.keys.first()
            val next =
                WatchPathCharactersUiState(
                        pack = pack,
                        routeId = routeId,
                        matches = snapshot.matches,
                        items = snapshot.items,
                        seasons = snapshot.seasons,
                        seasonFacts = snapshot.seasonFacts,
                        episodes = snapshot.episodes,
                        marks = watchPathRepository.marks(),
                        isLoading = false,
                    )
                    .derived()
            _uiState.value = next
            val debutIds =
                next.view
                    ?.stops
                    .orEmpty()
                    .filter { it.node.introduces.isNotEmpty() }
                    .mapNotNull { it.item?.id }
            val cast = watchPathRepository.castFor(debutIds)
            _uiState.update { it.copy(cast = cast) }
            val stops = next.view?.stops.orEmpty()
            val missing =
                next.view
                    ?.characters
                    .orEmpty()
                    .filter { c ->
                        cast.portraitFor(
                            stops.getOrNull(c.stopIndex)?.item?.id,
                            c.character.actor,
                        ) == null
                    }
                    .map { it.character.actor }
                    .distinct()
            if (missing.isNotEmpty()) {
                val found = watchPathRepository.portraitsFor(missing)
                if (found.isNotEmpty()) _uiState.update { it.copy(actorPortraits = found) }
            }
        }
    }
}

private fun WatchPathCharactersUiState.derived(): WatchPathCharactersUiState {
    val pack = pack ?: return this
    val view = deriveWatchPath(pack, routeId, matches, items, seasons, marks, seasonFacts, episodes)
    val groupOf = { stopIndex: Int -> view.stops.getOrNull(stopIndex)?.node?.group }
    val groups =
        view.characters
            .groupBy { groupOf(it.stopIndex) }
            .map { (name, characters) -> WatchPathCharacterGroup(name, characters) }
    return copy(view = view, groups = groups)
}
