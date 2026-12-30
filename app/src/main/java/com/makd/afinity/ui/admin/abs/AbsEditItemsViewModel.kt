package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_BOOK_BATCH_FIELDS
import com.makd.afinity.data.models.audiobookshelf.ABS_PODCAST_BATCH_FIELDS
import com.makd.afinity.data.models.audiobookshelf.AbsDetailField
import com.makd.afinity.data.models.audiobookshelf.AbsEditableItem
import com.makd.afinity.data.models.audiobookshelf.AbsItemDetails
import com.makd.afinity.data.models.audiobookshelf.AbsSeriesEntry
import com.makd.afinity.data.models.audiobookshelf.FilterDataResponse
import com.makd.afinity.data.models.audiobookshelf.batchUpdateRequest
import com.makd.afinity.data.models.audiobookshelf.canBeAddedTo
import com.makd.afinity.data.models.audiobookshelf.names
import com.makd.afinity.data.models.audiobookshelf.withNames
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsEditItemsKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AbsEditItemsUiState(
    val items: List<AbsEditableItem>? = null,
    val loadFailed: Boolean = false,
    val ticked: Set<AbsDetailField> = emptySet(),
    val edit: AbsItemDetails = AbsItemDetails(isPodcast = false),
    val addsToExisting: Boolean = false,
    val pendingNames: Map<AbsDetailField, String> = emptyMap(),
    val known: FilterDataResponse = FilterDataResponse(),
    val isSaving: Boolean = false,
    val savedCount: Int? = null,
    val error: AbsCommandError? = null,
) {
    val isPodcast: Boolean
        get() = edit.isPodcast

    val fields: List<AbsDetailField>
        get() = if (isPodcast) ABS_PODCAST_BATCH_FIELDS else ABS_BOOK_BATCH_FIELDS

    fun clears(field: AbsDetailField, isEmpty: Boolean): Boolean =
        isEmpty && !(addsToExisting && field.canBeAddedTo)
}

@HiltViewModel(assistedFactory = AbsEditItemsViewModel.Factory::class)
class AbsEditItemsViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    @param:Assisted private val navKey: AbsEditItemsKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsEditItemsKey): AbsEditItemsViewModel
    }

    val requestedCount: Int = navKey.itemIds.size

    private val _uiState = MutableStateFlow(AbsEditItemsUiState())
    val uiState: StateFlow<AbsEditItemsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(loadFailed = false) }
        viewModelScope.launch {
            val items =
                adminRepository.getEditableItems(navKey.itemIds).getOrNull()?.takeIf {
                    it.isNotEmpty()
                }
            if (items == null) {
                _uiState.update { it.copy(loadFailed = true) }
                return@launch
            }
            _uiState.update {
                it.copy(
                    items = items,
                    edit = AbsItemDetails(isPodcast = items.first().details.isPodcast),
                )
            }
        }
        viewModelScope.launch {
            adminRepository.getKnownNames(navKey.libraryId).onSuccess { known ->
                _uiState.update { it.copy(known = known) }
            }
        }
    }

    fun setAddsToExisting(adds: Boolean) = _uiState.update { it.copy(addsToExisting = adds) }

    fun toggle(field: AbsDetailField) = _uiState.update {
        it.copy(ticked = if (field in it.ticked) it.ticked - field else it.ticked + field)
    }

    fun edit(change: AbsItemDetails.() -> AbsItemDetails) = _uiState.update {
        it.copy(edit = it.edit.change())
    }

    fun setPendingName(field: AbsDetailField, text: String) = _uiState.update {
        it.copy(pendingNames = it.pendingNames + (field to text))
    }

    fun addPendingName(field: AbsDetailField) = _uiState.update { it.withPendingAdded(field) }

    fun addName(field: AbsDetailField, name: String) = _uiState.update {
        it.copy(pendingNames = it.pendingNames + (field to name)).withPendingAdded(field)
    }

    fun removeName(field: AbsDetailField, name: String) = edit {
        withNames(field, names(field).orEmpty() - name)
    }

    fun setSeries(series: List<AbsSeriesEntry>) = edit { copy(series = series) }

    fun save() {
        _uiState.value.pendingNames.keys.forEach(::addPendingName)
        val state = _uiState.value
        val items = state.items ?: return
        if (state.isSaving || state.ticked.isEmpty()) return
        val updates = batchUpdateRequest(items, state.edit, state.ticked, state.addsToExisting)
        if (updates.isEmpty()) {
            _uiState.update { it.copy(savedCount = 0) }
            return
        }
        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val result =
                adminRepository.updateItems(
                    updates = updates,
                    changesSeries = AbsDetailField.SERIES in state.ticked,
                )
            _uiState.update { current ->
                result.fold(
                    onSuccess = { count -> current.copy(savedCount = count) },
                    onFailure = { error ->
                        current.copy(
                            isSaving = false,
                            error = error.toCommandError(R.string.admin_metadata_save_failed),
                        )
                    },
                )
            }
        }
    }

    fun consumeError() = _uiState.update { it.copy(error = null) }

    private fun AbsEditItemsUiState.withPendingAdded(field: AbsDetailField): AbsEditItemsUiState {
        val names =
            edit
                .names(field)
                .orEmpty()
                .withTypedNames(pendingNames[field].orEmpty(), known.knownNames(field))
        return copy(edit = edit.withNames(field, names), pendingNames = pendingNames - field)
    }
}
