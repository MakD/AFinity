package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsNewPodcast
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastResult
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastTitle
import com.makd.afinity.data.models.audiobookshelf.Folder
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.audiobookshelf.isFeedAddress
import com.makd.afinity.data.models.audiobookshelf.itemIdOf
import com.makd.afinity.data.models.audiobookshelf.toNewPodcast
import com.makd.afinity.data.models.audiobookshelf.toServerFileName
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsAddPodcastKey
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

private const val DEFAULT_REGION = "us"

data class AbsPodcastForm(
    val podcast: AbsNewPodcast,
    val episodeCount: Int,
    val pendingGenre: String = "",
)

data class AbsAddPodcastUiState(
    val library: Library? = null,
    val loadFailed: Boolean = false,
    val titles: List<AbsPodcastTitle> = emptyList(),
    val knownGenres: List<String> = emptyList(),
    val query: String = "",
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val searchFailed: Boolean = false,
    val results: List<AbsPodcastResult> = emptyList(),
    val readingFeed: String? = null,
    val form: AbsPodcastForm? = null,
    val folder: Folder? = null,
    val isAdding: Boolean = false,
    val addedItemId: String? = null,
    val error: AbsCommandError? = null,
) {
    val region: String
        get() = library?.settings?.podcastSearchRegion?.ifBlank { null } ?: DEFAULT_REGION

    val folders: List<Folder>
        get() = library?.folders.orEmpty()

    val canAdd: Boolean
        get() = folder != null && form?.podcast?.title?.toServerFileName()?.isNotEmpty() == true
}

@HiltViewModel(assistedFactory = AbsAddPodcastViewModel.Factory::class)
class AbsAddPodcastViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    @param:Assisted private val navKey: AbsAddPodcastKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsAddPodcastKey): AbsAddPodcastViewModel
    }

    private val _uiState = MutableStateFlow(AbsAddPodcastUiState())
    val uiState: StateFlow<AbsAddPodcastUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        load()
        viewModelScope.launch { adminRepository.contentChanges.collect { loadTitles() } }
    }

    fun load() {
        _uiState.update { it.copy(loadFailed = false) }
        viewModelScope.launch {
            adminRepository
                .getLibrary(navKey.libraryId)
                .onSuccess { library ->
                    _uiState.update {
                        it.copy(library = library, folder = library.folders?.firstOrNull())
                    }
                }
                .onFailure { _uiState.update { it.copy(loadFailed = true) } }
        }
        viewModelScope.launch { loadTitles() }
        viewModelScope.launch {
            adminRepository.getKnownNames(navKey.libraryId).onSuccess { known ->
                _uiState.update { it.copy(knownGenres = known.genres) }
            }
        }
    }

    private suspend fun loadTitles() {
        adminRepository.getPodcastTitles(navKey.libraryId).onSuccess { titles ->
            _uiState.update { it.copy(titles = titles) }
        }
    }

    fun setQuery(query: String) = _uiState.update { it.copy(query = query) }

    fun search() {
        val state = _uiState.value
        val term = state.query.trim()
        if (term.isEmpty() || state.library == null) return
        searchJob?.cancel()
        if (term.isFeedAddress()) {
            readFeed(term, result = null)
            return
        }
        _uiState.update {
            it.copy(
                isSearching = true,
                hasSearched = true,
                searchFailed = false,
                readingFeed = null,
                results = emptyList(),
            )
        }
        searchJob = viewModelScope.launch {
            val found = adminRepository.findPodcasts(term, state.region)
            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchFailed = found.isFailure,
                    results = found.getOrNull().orEmpty(),
                )
            }
        }
    }

    fun existingItemId(result: AbsPodcastResult): String? = _uiState.value.titles.itemIdOf(result)

    fun choose(result: AbsPodcastResult) {
        searchJob?.cancel()
        readFeed(result.feedUrl, result)
    }

    private fun readFeed(address: String, result: AbsPodcastResult?) {
        _uiState.update { it.copy(isSearching = false, readingFeed = address, error = null) }
        searchJob = viewModelScope.launch {
            val feed = adminRepository.readPodcastFeed(address)
            _uiState.update { state ->
                feed.fold(
                    onSuccess = { podcast ->
                        state.copy(
                            readingFeed = null,
                            form =
                                AbsPodcastForm(
                                    podcast = podcast.toNewPodcast(result, address),
                                    episodeCount = podcast.episodes.size,
                                ),
                        )
                    },
                    onFailure = { error ->
                        state.copy(
                            readingFeed = null,
                            error = error.toCommandError(R.string.abs_add_podcast_feed_failed),
                        )
                    },
                )
            }
        }
    }

    fun closeForm() = _uiState.update {
        if (it.isAdding) it else it.copy(form = null)
    }

    fun edit(change: AbsNewPodcast.() -> AbsNewPodcast) = updateForm {
        copy(podcast = podcast.change())
    }

    fun setPendingGenre(text: String) = updateForm { copy(pendingGenre = text) }

    fun addPendingGenre() = updateForm { withGenres(pendingGenre) }

    fun addGenre(genre: String) = updateForm { withGenres(genre) }

    fun removeGenre(genre: String) = edit { copy(genres = genres - genre) }

    fun setFolder(folder: Folder) = _uiState.update { it.copy(folder = folder) }

    fun add() {
        addPendingGenre()
        val state = _uiState.value
        val podcast = state.form?.podcast ?: return
        val folder = state.folder ?: return
        if (state.isAdding || !state.canAdd) return
        _uiState.update { it.copy(isAdding = true, error = null) }
        viewModelScope.launch {
            val result = adminRepository.addPodcast(podcast, folder, navKey.libraryId)
            _uiState.update { current ->
                result.fold(
                    onSuccess = { itemId -> current.copy(isAdding = false, addedItemId = itemId) },
                    onFailure = { error ->
                        current.copy(
                            isAdding = false,
                            error = error.toCommandError(R.string.abs_add_podcast_failed),
                        )
                    },
                )
            }
        }
    }

    fun consumeError() = _uiState.update { it.copy(error = null) }

    private fun AbsPodcastForm.withGenres(text: String): AbsPodcastForm =
        copy(
            podcast =
                podcast.copy(
                    genres = podcast.genres.withTypedNames(text, _uiState.value.knownGenres),
                ),
            pendingGenre = "",
        )

    private fun updateForm(change: AbsPodcastForm.() -> AbsPodcastForm) = _uiState.update {
        it.copy(form = it.form?.change())
    }
}
