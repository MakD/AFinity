package com.makd.afinity.ui.audiobookshelf.genre

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber

private val RELOAD_DELAY = 1.seconds

@HiltViewModel
class AudiobookshelfGenreResultsViewModel
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val socketManager: AudiobookshelfSocketManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AudiobookshelfGenreResultsUiState())
    val uiState: StateFlow<AudiobookshelfGenreResultsUiState> = _uiState.asStateFlow()

    private var currentGenre: String? = null

    init {
        reloadOnServerChanges()
    }

    fun loadGenreResults(genre: String) {
        if (genre == currentGenre && _uiState.value.audiobooks.isNotEmpty()) return
        currentGenre = genre

        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                showItems(fetchLibraries(genre).mapNotNull { it.getOrNull() }.flatten())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load genre results")
                _uiState.value =
                    _uiState.value.copy(
                        isLoading = false,
                        error = context.getString(R.string.error_load_content_generic),
                    )
            }
        }
    }

    @OptIn(FlowPreview::class)
    private fun reloadOnServerChanges() {
        viewModelScope.launch {
            socketManager.events
                .filter { it is AbsSocketEvent.ItemsChanged }
                .debounce(RELOAD_DELAY)
                .collect { reload() }
        }
    }

    private suspend fun reload() {
        val genre = currentGenre ?: return
        if (_uiState.value.isLoading) return
        try {
            val results = fetchLibraries(genre)
            if (results.isNotEmpty() && results.all { it.isSuccess }) {
                showItems(results.flatMap { it.getOrDefault(emptyList()) })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to refresh genre results")
        }
    }

    private suspend fun fetchLibraries(genre: String): List<Result<List<LibraryItem>>> {
        val libraries =
            audiobookshelfRepository.getLibrariesFlow().first().ifEmpty {
                audiobookshelfRepository.refreshLibraries().getOrDefault(emptyList())
            }
        return coroutineScope {
            libraries
                .map { library ->
                    async { audiobookshelfRepository.getLibraryItemsByGenre(library.id, genre) }
                }
                .awaitAll()
        }
    }

    private fun showItems(items: List<LibraryItem>) {
        val results = items.distinctBy { it.id }
        _uiState.value =
            _uiState.value.copy(
                audiobooks = results.filter { it.mediaType == "book" },
                podcasts = results.filter { it.mediaType == "podcast" },
                imageBase = audiobookshelfRepository.currentConfig.value?.imageBase,
                isLoading = false,
                error = null,
            )
    }
}

data class AudiobookshelfGenreResultsUiState(
    val audiobooks: List<LibraryItem> = emptyList(),
    val podcasts: List<LibraryItem> = emptyList(),
    val imageBase: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
)
