package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsAdminLibraryIssuesKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

data class AbsLibraryIssuesUiState(
    val items: List<LibraryItem>? = null,
    val failed: Boolean = false,
    val isRemoving: Boolean = false,
)

@HiltViewModel(assistedFactory = AbsLibraryIssuesViewModel.Factory::class)
class AbsLibraryIssuesViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    @Assisted private val navKey: AbsAdminLibraryIssuesKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsAdminLibraryIssuesKey): AbsLibraryIssuesViewModel
    }

    private val _state = MutableStateFlow(AbsLibraryIssuesUiState())
    val state: StateFlow<AbsLibraryIssuesUiState> = _state.asStateFlow()

    val libraryName: StateFlow<String?> =
        adminRepository.libraries
            .map { result ->
                result?.getOrNull().orEmpty().firstOrNull { it.id == navKey.libraryId }?.name
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val isLibraryBusy: StateFlow<Boolean> =
        adminRepository.tasks
            .map { tasks ->
                tasks?.getOrNull().orEmpty().any { it.cancellableLibraryId == navKey.libraryId }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    private val _commandError = MutableSharedFlow<String?>(extraBufferCapacity = 1)
    val commandError: SharedFlow<String?> = _commandError.asSharedFlow()

    private val _removed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val removed: SharedFlow<Unit> = _removed.asSharedFlow()

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            adminRepository.contentChanges.collect { if (!_state.value.isRemoving) load() }
        }
    }

    fun load() {
        _state.update { it.copy(failed = false) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            adminRepository
                .getItemsWithIssues(navKey.libraryId)
                .onSuccess { items -> _state.update { it.copy(items = items) } }
                .onFailure { _state.update { it.copy(failed = true) } }
        }
    }

    fun removeAll() {
        if (_state.value.isRemoving) return
        _state.update { it.copy(isRemoving = true) }
        viewModelScope.launch {
            adminRepository
                .deleteItemsWithIssues(navKey.libraryId)
                .onSuccess { _removed.tryEmit(Unit) }
                .onFailure {
                    _state.update { state -> state.copy(isRemoving = false) }
                    _commandError.tryEmit(it.absServerMessage())
                    load()
                }
        }
    }
}
