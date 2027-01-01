package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsNarrator
import com.makd.afinity.data.models.audiobookshelf.AbsUnconfirmedException
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsAdminNarratorsKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AbsNarratorChange(val narratorId: String, val isRemoval: Boolean)

data class AbsNarratorsUiState(
    val narrators: List<AbsNarrator>? = null,
    val failed: Boolean = false,
    val change: AbsNarratorChange? = null,
)

@HiltViewModel(assistedFactory = AbsNarratorsViewModel.Factory::class)
class AbsNarratorsViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    @param:Assisted private val navKey: AbsAdminNarratorsKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsAdminNarratorsKey): AbsNarratorsViewModel
    }

    private val _state = MutableStateFlow(AbsNarratorsUiState())
    val state: StateFlow<AbsNarratorsUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<AbsTermsMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<AbsTermsMessage> = _messages.asSharedFlow()

    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            merge(adminRepository.contentChanges, adminRepository.serverResyncs).collect {
                if (_state.value.change == null) load()
            }
        }
    }

    fun load() {
        _state.update { it.copy(failed = false) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch { fetch() }
    }

    private suspend fun fetch() {
        val narrators =
            adminRepository.getNarrators(navKey.libraryId).getOrNull()?.sortedBy {
                it.name.lowercase()
            }
        _state.update {
            it.copy(
                narrators = narrators ?: it.narrators,
                failed = narrators == null && it.narrators == null,
            )
        }
    }

    fun rename(narrator: AbsNarrator, name: String) =
        run(AbsNarratorChange(narrator.id, isRemoval = false)) {
            adminRepository.renameNarrator(navKey.libraryId, narrator, name)
        }

    fun remove(narrator: AbsNarrator) =
        run(AbsNarratorChange(narrator.id, isRemoval = true)) {
            adminRepository.removeNarrator(navKey.libraryId, narrator)
        }

    private fun run(change: AbsNarratorChange, command: suspend () -> Result<Int>) {
        if (_state.value.change != null) return
        _state.update { it.copy(change = change) }
        viewModelScope.launch {
            val message =
                command()
                    .fold(
                        onSuccess = { count ->
                            AbsTermsMessage(R.string.abs_terms_updated_fmt, itemCount = count)
                        },
                        onFailure = { error ->
                            if (error is AbsUnconfirmedException) {
                                AbsTermsMessage(R.string.abs_terms_no_answer)
                            } else {
                                AbsTermsMessage(
                                    R.string.session_command_failed,
                                    serverText = error.absServerMessage(),
                                )
                            }
                        },
                    )
            loadJob?.cancel()
            fetch()
            _state.update { it.copy(change = null) }
            _messages.tryEmit(message)
        }
    }
}
