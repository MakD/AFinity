package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.AbsUserProgress
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsAdminUserProgressKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AbsUserProgressUiState(
    val progress: List<AbsUserProgress>? = null,
    val failed: Boolean = false,
)

@HiltViewModel(assistedFactory = AbsUserProgressViewModel.Factory::class)
class AbsUserProgressViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    @Assisted private val navKey: AbsAdminUserProgressKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsAdminUserProgressKey): AbsUserProgressViewModel
    }

    private val _state = MutableStateFlow(AbsUserProgressUiState())
    val state: StateFlow<AbsUserProgressUiState> = _state.asStateFlow()

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    fun load() {
        _state.update { it.copy(failed = false) }
        viewModelScope.launch {
            adminRepository
                .getUser(navKey.userId)
                .onSuccess { user ->
                    val newestFirst = user.mediaProgress.sortedByDescending { it.lastUpdate ?: 0L }
                    _state.update { it.copy(progress = newestFirst) }
                }
                .onFailure { _state.update { it.copy(failed = true) } }
        }
    }
}
