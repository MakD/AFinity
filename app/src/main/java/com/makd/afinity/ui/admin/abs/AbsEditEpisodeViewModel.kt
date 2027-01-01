package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDetails
import com.makd.afinity.data.models.audiobookshelf.changesFrom
import com.makd.afinity.data.models.audiobookshelf.toDetails
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.navigation.AbsEditEpisodeKey
import com.makd.afinity.ui.components.richtext.RichText
import com.makd.afinity.ui.components.richtext.richTextFromHtml
import com.makd.afinity.ui.components.richtext.toHtml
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

data class AbsEditEpisodeUiState(
    val loadFailed: Boolean = false,
    val original: AbsEpisodeDetails? = null,
    val edited: AbsEpisodeDetails? = null,
    val originalDescription: RichText = RichText(),
    val description: RichText = RichText(),
    val feedAddress: String? = null,
    val loadCount: Int = 0,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val message: AbsCommandError? = null,
) {
    val isDirty: Boolean
        get() = edited != original || description != originalDescription
}

@OptIn(FlowPreview::class)
@HiltViewModel(assistedFactory = AbsEditEpisodeViewModel.Factory::class)
class AbsEditEpisodeViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val socketManager: AudiobookshelfSocketManager,
    @param:Assisted private val navKey: AbsEditEpisodeKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsEditEpisodeKey): AbsEditEpisodeViewModel
    }

    private val _uiState = MutableStateFlow(AbsEditEpisodeUiState())
    val uiState: StateFlow<AbsEditEpisodeUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch { socketManager.keepConnected() }
        viewModelScope.launch {
            socketManager.events
                .filter { it is AbsSocketEvent.ItemsChanged && it.affects(navKey.itemId) }
                .debounce(RELOAD_DELAY)
                .collect { if (canReload(_uiState.value)) load() }
        }
    }

    fun retry() {
        _uiState.update { it.copy(loadFailed = false) }
        load()
    }

    private fun canReload(state: AbsEditEpisodeUiState): Boolean =
        !state.isDirty && !state.saving && !state.saved

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val episode =
                audiobookshelfRepository
                    .getItemDetails(navKey.itemId)
                    .getOrNull()
                    ?.media
                    ?.episodes
                    ?.firstOrNull { it.id == navKey.episodeId }
            if (episode == null) {
                _uiState.update { it.copy(loadFailed = it.original == null) }
                return@launch
            }
            val details = episode.toDetails()
            val description = richTextFromHtml(episode.description.orEmpty())
            val feedAddress = episode.enclosure?.url?.ifBlank { null }
            _uiState.update { state ->
                val isUnchanged =
                    state.original == details && state.originalDescription == description
                when {
                    !canReload(state) -> state
                    isUnchanged -> state.copy(feedAddress = feedAddress)
                    else ->
                        state.copy(
                            loadFailed = false,
                            original = details,
                            edited = details,
                            originalDescription = description,
                            description = description,
                            feedAddress = feedAddress,
                            loadCount = state.loadCount + 1,
                        )
                }
            }
        }
    }

    fun edit(change: AbsEpisodeDetails.() -> AbsEpisodeDetails) = _uiState.update {
        it.copy(edited = it.edited?.change())
    }

    fun setDescription(description: RichText) = _uiState.update {
        it.copy(description = description)
    }

    fun save() {
        val state = _uiState.value
        val original = state.original ?: return
        val edited = state.edited ?: return
        if (state.saving || state.saved) return
        val newDescription = state.description.takeIf { it != state.originalDescription }?.toHtml()
        val changes = edited.changesFrom(original, newDescription)
        if (changes.isEmpty()) {
            _uiState.update { it.copy(saved = true) }
            return
        }
        _uiState.update { it.copy(saving = true, message = null) }
        viewModelScope.launch {
            val error =
                adminRepository
                    .updateEpisode(navKey.itemId, navKey.episodeId, changes)
                    .exceptionOrNull()
            _uiState.update {
                it.copy(
                    saving = false,
                    saved = error == null,
                    message = error?.toCommandError(R.string.admin_metadata_save_failed),
                )
            }
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }
}
