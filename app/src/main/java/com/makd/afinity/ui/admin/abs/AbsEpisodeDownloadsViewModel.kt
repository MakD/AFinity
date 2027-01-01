package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownloads
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsAdminEpisodeDownloadsKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AbsEpisodeDownloadsUiState(
    val downloads: AbsEpisodeDownloads? = null,
    val failed: Boolean = false,
    val clearingItemId: String? = null,
    val isClearing: Boolean = false,
    val clearError: AbsCommandError? = null,
    val message: AbsPodcastMessage? = null,
)

@HiltViewModel(assistedFactory = AbsEpisodeDownloadsViewModel.Factory::class)
class AbsEpisodeDownloadsViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    @param:Assisted private val navKey: AbsAdminEpisodeDownloadsKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsAdminEpisodeDownloadsKey): AbsEpisodeDownloadsViewModel
    }

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    private val _uiState = MutableStateFlow(AbsEpisodeDownloadsUiState())
    val uiState: StateFlow<AbsEpisodeDownloadsUiState> = _uiState.asStateFlow()

    private var observeJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            adminRepository.failedEpisodeDownloads.collect { download ->
                if (download.libraryId == navKey.libraryId) {
                    _uiState.update { it.copy(message = failedDownloadMessage(download.title)) }
                }
            }
        }
    }

    fun load() {
        _uiState.update { it.copy(failed = false) }
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            adminRepository.observeEpisodeDownloads(navKey.libraryId).collect { result ->
                _uiState.update { state ->
                    val downloads = result.getOrNull() ?: state.downloads
                    state.copy(downloads = downloads, failed = downloads == null)
                }
            }
        }
    }

    fun askToClear(itemId: String) = _uiState.update {
        it.copy(clearingItemId = itemId, clearError = null)
    }

    fun dismissClear() = _uiState.update {
        if (it.isClearing) it else it.copy(clearingItemId = null, clearError = null)
    }

    fun clear() {
        val state = _uiState.value
        val itemId = state.clearingItemId ?: return
        if (state.isClearing) return
        _uiState.update { it.copy(isClearing = true, clearError = null) }
        viewModelScope.launch {
            val error = adminRepository.clearEpisodeQueue(itemId).exceptionOrNull()
            _uiState.update {
                it.copy(
                    isClearing = false,
                    clearingItemId = itemId.takeIf { error != null },
                    clearError = error?.toCommandError(R.string.abs_podcast_clear_failed),
                )
            }
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }
}
