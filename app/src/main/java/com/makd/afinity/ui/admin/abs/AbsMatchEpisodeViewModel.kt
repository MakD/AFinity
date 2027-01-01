package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeMatch
import com.makd.afinity.data.models.audiobookshelf.AbsFeedEpisode
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.PodcastEpisode
import com.makd.afinity.data.models.audiobookshelf.matchWith
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.navigation.AbsMatchEpisodeKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val RELOAD_DELAY = 500.milliseconds

data class AbsMatchEpisodeTarget(val podcast: LibraryItem, val episode: PodcastEpisode)

data class AbsMatchEpisodeUiState(
    val loadFailed: Boolean = false,
    val target: AbsMatchEpisodeTarget? = null,
    val title: String = "",
    val searching: Boolean = false,
    val hasSearched: Boolean = false,
    val searchFailed: Boolean = false,
    val results: List<AbsFeedEpisode> = emptyList(),
    val choice: AbsEpisodeMatch? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: AbsCommandError? = null,
    val message: AbsCommandError? = null,
) {
    val canSearch: Boolean
        get() = !searching && title.isNotBlank()
}

@OptIn(FlowPreview::class)
@HiltViewModel(assistedFactory = AbsMatchEpisodeViewModel.Factory::class)
class AbsMatchEpisodeViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val socketManager: AudiobookshelfSocketManager,
    @param:Assisted private val navKey: AbsMatchEpisodeKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsMatchEpisodeKey): AbsMatchEpisodeViewModel
    }

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    private val _uiState = MutableStateFlow(AbsMatchEpisodeUiState())
    val uiState: StateFlow<AbsMatchEpisodeUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch { socketManager.keepConnected() }
        viewModelScope.launch {
            socketManager.events
                .filter { it is AbsSocketEvent.ItemsChanged && it.affects(navKey.itemId) }
                .debounce(RELOAD_DELAY)
                .collect {
                    val state = _uiState.value
                    if (!state.saving && !state.saved) load()
                }
        }
    }

    fun retry() {
        _uiState.update { it.copy(loadFailed = false) }
        load()
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val podcast = audiobookshelfRepository.getItemDetails(navKey.itemId).getOrNull()
            val episode =
                podcast?.media?.episodes.orEmpty().firstOrNull { it.id == navKey.episodeId }
            if (podcast == null || episode == null) {
                _uiState.update { it.copy(loadFailed = it.target == null) }
                return@launch
            }
            val isFirstLoad = _uiState.value.target == null
            _uiState.update {
                it.copy(
                    loadFailed = false,
                    target = AbsMatchEpisodeTarget(podcast, episode),
                    title = if (isFirstLoad) episode.title else it.title,
                    choice = it.choice?.let { choice -> episode.matchWith(choice.episode) },
                )
            }
            if (isFirstLoad) search()
        }
    }

    fun setTitle(title: String) = _uiState.update { it.copy(title = title) }

    fun search() {
        val state = _uiState.value
        if (!state.canSearch) return
        _uiState.update {
            it.copy(
                searching = true,
                hasSearched = true,
                searchFailed = false,
                results = emptyList(),
            )
        }
        viewModelScope.launch {
            val result = adminRepository.findEpisodes(navKey.itemId, state.title.trim())
            _uiState.update {
                it.copy(
                    searching = false,
                    searchFailed = result.isFailure,
                    results = result.getOrNull().orEmpty(),
                )
            }
        }
    }

    fun choose(found: AbsFeedEpisode) {
        val episode = _uiState.value.target?.episode ?: return
        val match = episode.matchWith(found)
        _uiState.update {
            if (match.hasChanges) it.copy(choice = match, error = null)
            else it.copy(message = AbsCommandError(R.string.abs_match_episode_same))
        }
    }

    fun closeChoice() = _uiState.update {
        if (it.saving) it else it.copy(choice = null, error = null)
    }

    fun replace() {
        val state = _uiState.value
        val choice = state.choice ?: return
        if (state.saving || state.saved) return
        if (!choice.hasChanges) {
            _uiState.update { it.copy(saved = true) }
            return
        }
        _uiState.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val error =
                adminRepository
                    .updateEpisode(navKey.itemId, navKey.episodeId, choice.changes)
                    .exceptionOrNull()
            _uiState.update {
                it.copy(
                    saving = false,
                    saved = error == null,
                    error = error?.toCommandError(R.string.admin_metadata_save_failed),
                )
            }
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }
}
