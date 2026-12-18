package com.makd.afinity.ui.audiobookshelf.item.series

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.navigation.AudiobookshelfSeriesKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

@HiltViewModel(assistedFactory = AudiobookshelfSeriesViewModel.Factory::class)
class AudiobookshelfSeriesViewModel
@AssistedInject
constructor(
    private val audiobookshelfRepository: AudiobookshelfRepository,
    @param:Assisted private val navKey: AudiobookshelfSeriesKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AudiobookshelfSeriesKey): AudiobookshelfSeriesViewModel
    }

    val seriesId: String = navKey.seriesId
    val seriesName: String = navKey.seriesName
    val libraryId: String = navKey.libraryId

    private val _uiState = MutableStateFlow(AudiobookshelfSeriesUiState())
    val uiState: StateFlow<AudiobookshelfSeriesUiState> = _uiState.asStateFlow()

    val currentConfig = audiobookshelfRepository.currentConfig

    init {
        loadSeriesItems()
    }

    private fun loadSeriesItems() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            audiobookshelfRepository
                .getSeriesItems(libraryId, seriesId, limit = 100)
                .fold(
                    onSuccess = { result ->
                        _uiState.value =
                            _uiState.value.copy(
                                isLoading = false,
                                books = result.items,
                                totalBooks = result.totalBooks,
                            )
                        Timber.d("Loaded ${result.totalBooks} books for series: $seriesName")
                    },
                    onFailure = { error ->
                        _uiState.value =
                            _uiState.value.copy(isLoading = false, error = error.message)
                        Timber.e(error, "Failed to load series items")
                    },
                )
        }
    }
}

data class AudiobookshelfSeriesUiState(
    val isLoading: Boolean = false,
    val books: List<LibraryItem> = emptyList(),
    val totalBooks: Int = 0,
    val error: String? = null,
)
