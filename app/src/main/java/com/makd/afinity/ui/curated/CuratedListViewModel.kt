package com.makd.afinity.ui.curated

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.curated.CuratedList
import com.makd.afinity.data.models.curated.CuratedListPage
import com.makd.afinity.data.models.curated.CuratedListTitle
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.curated.CuratedListRepository
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.navigation.CuratedListKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

@HiltViewModel(assistedFactory = CuratedListViewModel.Factory::class)
class CuratedListViewModel
@AssistedInject
constructor(
    private val curatedListRepository: CuratedListRepository,
    private val itemStore: ItemStore,
    jellyseerrRepository: JellyseerrRepository,
    @param:Assisted private val navKey: CuratedListKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: CuratedListKey): CuratedListViewModel
    }

    private val list: CuratedList? = CuratedList.fromId(navKey.listId)

    private val _uiState = MutableStateFlow(CuratedListUiState(list = list))
    val uiState: StateFlow<CuratedListUiState> =
        itemStore.project(viewModelScope, _uiState) { state ->
            val items = live(state.items)
            if (items === state.items) state else state.copy(items = items)
        }

    val isSeerrConnected: StateFlow<Boolean> = jellyseerrRepository.isAuthenticated

    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        loadJob?.cancel()
        if (list == null) {
            _uiState.update { it.copy(isLoading = false, hasError = true) }
            return
        }
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, hasError = false) }
            try {
                curatedListRepository.savedPage(list)?.let(::show)
                show(curatedListRepository.loadPage(list))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load list ${list.id}")
                _uiState.update { it.copy(isLoading = false, hasError = it.titles.isEmpty()) }
            }
        }
    }

    private fun show(page: CuratedListPage) {
        _uiState.update {
            it.copy(
                titles = page.titles,
                items = page.items,
                isLoading = false,
                hasError = false,
            )
        }
    }
}

data class CuratedListUiState(
    val list: CuratedList? = null,
    val titles: List<CuratedListTitle> = emptyList(),
    val items: List<AfinityItem> = emptyList(),
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
)
