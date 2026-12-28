package com.makd.afinity.ui.surprise

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.manager.OfflineModeManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

data class SurpriseUiState(
    val scope: SurpriseScope? = null,
    val sources: SurpriseSources? = null,
    val selected: SurpriseType? = null,
    val picks: List<SurprisePick> = emptyList(),
    val isLoading: Boolean = false,
    val hasFailed: Boolean = false,
) {
    val types: List<SurpriseType>
        get() = sources?.types.orEmpty()

    val scopeName: String?
        get() =
            when (scope) {
                is SurpriseScope.JellyfinLibrary -> scope.name
                is SurpriseScope.AudiobookshelfLibrary -> scope.name
                SurpriseScope.Everything,
                null -> null
            }

    val isWatchable: Boolean
        get() =
            when (scope) {
                is SurpriseScope.JellyfinLibrary -> scope.types.all { it.isWatchable }
                SurpriseScope.Everything -> selected?.isWatchable == true
                is SurpriseScope.AudiobookshelfLibrary,
                null -> false
            }
}

@HiltViewModel
class SurpriseViewModel
@Inject
constructor(
    private val picker: SurprisePicker,
    offlineModeManager: OfflineModeManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SurpriseUiState())
    val uiState: StateFlow<SurpriseUiState> = _uiState.asStateFlow()

    val isOffline: StateFlow<Boolean> = offlineModeManager.isOffline

    private var sourcesJob: Job? = null
    private var pickJob: Job? = null

    fun open(scope: SurpriseScope) {
        stop()
        _uiState.value = SurpriseUiState(scope = scope, isLoading = true)
        if (scope != SurpriseScope.Everything) {
            shuffle()
            return
        }
        sourcesJob = viewModelScope.launch {
            val sources = picker.sources()
            _uiState.update { it.copy(sources = sources) }
            shuffle()
            if (
                sources.hasJellyfinBooks &&
                    SurpriseType.AUDIOBOOK !in sources.types &&
                    picker.hasJellyfinAudiobooks()
            ) {
                val types = (sources.types + SurpriseType.AUDIOBOOK).sorted()
                _uiState.update { it.copy(sources = sources.copy(types = types)) }
            }
        }
    }

    fun select(type: SurpriseType?) {
        if (_uiState.value.selected == type) return
        _uiState.update { it.copy(selected = type) }
        shuffle()
    }

    fun shuffle() {
        val state = _uiState.value
        val scope = state.scope ?: return
        pickJob?.cancel()
        _uiState.update { it.copy(isLoading = true) }
        pickJob = viewModelScope.launch {
            val answer = picker.pick(scope, state.sources, state.selected)
            answer.exceptionOrNull()?.let { Timber.w(it, "Failed to pick something random") }
            _uiState.update {
                it.copy(
                    picks = answer.getOrDefault(emptyList()),
                    isLoading = false,
                    hasFailed = answer.isFailure,
                )
            }
        }
    }

    fun close() {
        stop()
        _uiState.value = SurpriseUiState()
    }

    private fun stop() {
        sourcesJob?.cancel()
        pickJob?.cancel()
    }
}
