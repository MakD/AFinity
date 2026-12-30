package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.Author
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsAdminAuthorsKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AbsAuthorsUiState(val authors: List<Author>? = null, val failed: Boolean = false)

@HiltViewModel(assistedFactory = AbsAuthorsViewModel.Factory::class)
class AbsAuthorsViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    @param:Assisted private val navKey: AbsAdminAuthorsKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsAdminAuthorsKey): AbsAuthorsViewModel
    }

    private val _state = MutableStateFlow(AbsAuthorsUiState())
    val state: StateFlow<AbsAuthorsUiState> = _state.asStateFlow()

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            merge(
                    adminRepository.authorChanges,
                    adminRepository.contentChanges,
                    adminRepository.serverResyncs,
                )
                .collect { load() }
        }
    }

    fun load() {
        loadJob?.cancel()
        _state.update { it.copy(failed = false) }
        loadJob = viewModelScope.launch {
            val authors = adminRepository.getAuthors(navKey.libraryId).getOrNull()
            _state.update {
                it.copy(
                    authors = authors ?: it.authors,
                    failed = authors == null && it.authors == null,
                )
            }
        }
    }
}
