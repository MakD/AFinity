package com.makd.afinity.ui.admin.abs

import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastListEntry
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastListException
import com.makd.afinity.data.models.audiobookshelf.Folder
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsImportPodcastsKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AbsImportPodcastsUiState(
    val podcasts: List<AbsPodcastListEntry>? = null,
    val folders: List<Folder> = emptyList(),
    val folder: Folder? = null,
    val downloadsEpisodes: Boolean = false,
    val loadFailed: Boolean = false,
    val isNotAList: Boolean = false,
    val isImporting: Boolean = false,
    val isStarted: Boolean = false,
    val error: AbsCommandError? = null,
) {
    val canImport: Boolean
        get() = folder != null && !podcasts.isNullOrEmpty()
}

@HiltViewModel(assistedFactory = AbsImportPodcastsViewModel.Factory::class)
class AbsImportPodcastsViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    @param:Assisted private val navKey: AbsImportPodcastsKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsImportPodcastsKey): AbsImportPodcastsViewModel
    }

    private val _uiState = MutableStateFlow(AbsImportPodcastsUiState())
    val uiState: StateFlow<AbsImportPodcastsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(loadFailed = false) }
        viewModelScope.launch {
            val libraryRequest = async { adminRepository.getLibrary(navKey.libraryId) }
            val list = adminRepository.readPodcastList(navKey.source.toUri())
            val folders = libraryRequest.await().getOrNull()?.folders
            _uiState.update {
                it.copy(
                    podcasts = list.getOrNull().takeIf { folders != null },
                    folders = folders.orEmpty(),
                    folder = folders?.firstOrNull(),
                    isNotAList = list.exceptionOrNull() is AbsPodcastListException,
                    loadFailed = list.isFailure || folders == null,
                )
            }
        }
    }

    fun setFolder(folder: Folder) = _uiState.update { it.copy(folder = folder) }

    fun setDownloadsEpisodes(downloads: Boolean) = _uiState.update {
        it.copy(downloadsEpisodes = downloads)
    }

    fun start() {
        val state = _uiState.value
        val folder = state.folder ?: return
        if (state.isImporting || !state.canImport) return
        _uiState.update { it.copy(isImporting = true, error = null) }
        viewModelScope.launch {
            val result =
                adminRepository.importPodcastList(
                    feedUrls = state.podcasts.orEmpty().mapNotNull { it.feedUrl },
                    libraryId = navKey.libraryId,
                    folderId = folder.id,
                    downloadsEpisodes = state.downloadsEpisodes,
                )
            _uiState.update { current ->
                result.fold(
                    onSuccess = { current.copy(isStarted = true) },
                    onFailure = { error ->
                        current.copy(
                            isImporting = false,
                            error = error.toCommandError(R.string.abs_podcast_list_import_failed),
                        )
                    },
                )
            }
        }
    }

    fun consumeError() = _uiState.update { it.copy(error = null) }
}
