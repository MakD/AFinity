package com.makd.afinity.ui.audiobookshelf.item.series

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.AbsFeedKind
import com.makd.afinity.data.models.audiobookshelf.AbsFeedTarget
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.SeriesItemsResult
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.navigation.AudiobookshelfSeriesKey
import com.makd.afinity.ui.admin.abs.AbsRssFeedController
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

private const val MAX_BOOKS = 100
private const val STOP_TIMEOUT_MS = 5_000L
private val RELOAD_DELAY = 1.seconds

@HiltViewModel(assistedFactory = AudiobookshelfSeriesViewModel.Factory::class)
class AudiobookshelfSeriesViewModel
@AssistedInject
constructor(
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val socketManager: AudiobookshelfSocketManager,
    private val adminRepository: AbsAdminRepository,
    rssFeedFactory: AbsRssFeedController.Factory,
    @param:Assisted private val navKey: AudiobookshelfSeriesKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AudiobookshelfSeriesKey): AudiobookshelfSeriesViewModel
    }

    private val _uiState = MutableStateFlow(AudiobookshelfSeriesUiState(name = navKey.seriesName))
    val uiState: StateFlow<AudiobookshelfSeriesUiState> = _uiState.asStateFlow()

    val currentConfig = audiobookshelfRepository.currentConfig

    val canEdit: StateFlow<Boolean> =
        audiobookshelfRepository.currentAccount
            .map { it?.permissions?.update == true }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val rssFeed: AbsRssFeedController =
        rssFeedFactory.create(viewModelScope, AbsFeedTarget(AbsFeedKind.SERIES, navKey.seriesId))

    init {
        loadSeriesItems()
        loadFeed()
        reloadOnServerChanges()
    }

    private fun loadFeed() {
        viewModelScope.launch {
            adminRepository
                .getSeriesFeed(navKey.libraryId, navKey.seriesId)
                .onSuccess(rssFeed::onLoaded)
        }
    }

    private fun loadSeriesItems() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            fetchBooks().onSuccess(::showBooks).onFailure { error ->
                _uiState.update { it.copy(isLoading = false, error = error.message) }
                Timber.e(error, "Failed to load series items")
            }
        }
    }

    @OptIn(FlowPreview::class)
    private fun reloadOnServerChanges() {
        viewModelScope.launch {
            socketManager.events
                .filter { it is AbsSocketEvent.ItemsChanged || it is AbsSocketEvent.SeriesChanged }
                .debounce(RELOAD_DELAY)
                .collect {
                    loadFeed()
                    fetchBooks().onSuccess { result ->
                        if (result.items.isNotEmpty()) showBooks(result)
                    }
                }
        }
    }

    private suspend fun fetchBooks(): Result<SeriesItemsResult> =
        audiobookshelfRepository.getSeriesItems(navKey.libraryId, navKey.seriesId, MAX_BOOKS)

    private fun showBooks(result: SeriesItemsResult) {
        val currentName =
            result.items.firstNotNullOfOrNull { book ->
                book.media.metadata.series?.find { it.id == navKey.seriesId }?.name
            }
        _uiState.update {
            it.copy(
                name = currentName ?: it.name,
                isLoading = false,
                books = result.items,
                totalBooks = result.totalBooks,
                error = null,
            )
        }
    }
}

data class AudiobookshelfSeriesUiState(
    val name: String,
    val isLoading: Boolean = false,
    val books: List<LibraryItem> = emptyList(),
    val totalBooks: Int = 0,
    val error: String? = null,
)
