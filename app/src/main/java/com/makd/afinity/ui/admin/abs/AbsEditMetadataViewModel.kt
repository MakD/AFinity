package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.AbsDetailField
import com.makd.afinity.data.models.audiobookshelf.AbsItemDetails
import com.makd.afinity.data.models.audiobookshelf.AbsSeriesEntry
import com.makd.afinity.data.models.audiobookshelf.FilterDataResponse
import com.makd.afinity.data.models.audiobookshelf.changesFrom
import com.makd.afinity.data.models.audiobookshelf.names
import com.makd.afinity.data.models.audiobookshelf.withNames
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.navigation.AbsEditMetadataKey
import com.makd.afinity.ui.components.richtext.RichText
import com.makd.afinity.ui.components.richtext.richTextFromHtml
import com.makd.afinity.ui.components.richtext.toHtml
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val RELOAD_DELAY = 500.milliseconds

data class AbsEditMetadataMessage(val serverText: String?)

data class AbsEditMetadataUiState(
    val loadFailed: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val original: AbsItemDetails? = null,
    val edited: AbsItemDetails? = null,
    val originalDescription: RichText = RichText(),
    val description: RichText = RichText(),
    val loadCount: Int = 0,
    val pendingNames: Map<AbsDetailField, String> = emptyMap(),
    val known: FilterDataResponse = FilterDataResponse(),
    val message: AbsEditMetadataMessage? = null,
) {
    val isDirty: Boolean
        get() =
            original != edited ||
                originalDescription != description ||
                pendingNames.values.any { it.isNotBlank() }
}

@OptIn(FlowPreview::class)
@HiltViewModel(assistedFactory = AbsEditMetadataViewModel.Factory::class)
class AbsEditMetadataViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val socketManager: AudiobookshelfSocketManager,
    @param:Assisted private val navKey: AbsEditMetadataKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsEditMetadataKey): AbsEditMetadataViewModel
    }

    private val _uiState = MutableStateFlow(AbsEditMetadataUiState())
    val uiState: StateFlow<AbsEditMetadataUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch { socketManager.keepConnected() }
        viewModelScope.launch {
            socketManager.events
                .filter { it is AbsSocketEvent.ItemsChanged && it.affects(navKey.itemId) }
                .debounce(RELOAD_DELAY)
                .collect { if (canReload(_uiState.value)) load() }
        }
    }

    fun retry() {
        _uiState.update { it.copy(loadFailed = false) }
        load()
    }

    private fun canReload(state: AbsEditMetadataUiState): Boolean =
        !state.isDirty && !state.saving && !state.saved

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val item = adminRepository.getEditableItem(navKey.itemId).getOrNull()
            if (item == null) {
                _uiState.update { it.copy(loadFailed = it.original == null) }
                return@launch
            }
            val description = richTextFromHtml(item.description)
            _uiState.update { state ->
                val isUnchanged =
                    state.original == item.details && state.originalDescription == description
                if (!canReload(state) || isUnchanged) {
                    state
                } else {
                    state.copy(
                        loadFailed = false,
                        original = item.details,
                        edited = item.details,
                        originalDescription = description,
                        description = description,
                        loadCount = state.loadCount + 1,
                    )
                }
            }
            adminRepository.getKnownNames(item.libraryId).onSuccess { known ->
                _uiState.update { it.copy(known = known) }
            }
        }
    }

    fun edit(change: AbsItemDetails.() -> AbsItemDetails) = _uiState.update {
        it.copy(edited = it.edited?.change())
    }

    fun setDescription(description: RichText) = _uiState.update {
        it.copy(description = description)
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
        val original = state.original ?: return
        val edited = state.edited ?: return
        if (state.saving) return
        val newDescription = state.description.takeIf { it != state.originalDescription }?.toHtml()
        val changes = edited.changesFrom(original, newDescription)
        if (changes.isEmpty()) {
            _uiState.update { it.copy(saved = true) }
            return
        }
        _uiState.update { it.copy(saving = true, message = null) }
        viewModelScope.launch {
            val result = adminRepository.updateItem(navKey.itemId, changes)
            _uiState.update { current ->
                result.fold(
                    onSuccess = { current.copy(saving = false, saved = true) },
                    onFailure = { error ->
                        current.copy(
                            saving = false,
                            message = AbsEditMetadataMessage(error.absServerMessage()),
                        )
                    },
                )
            }
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }

    private fun AbsEditMetadataUiState.withPendingAdded(
        field: AbsDetailField,
    ): AbsEditMetadataUiState {
        val details = edited ?: return this
        val names =
            details
                .names(field)
                .orEmpty()
                .withTypedNames(pendingNames[field].orEmpty(), known.knownNames(field))
        return copy(edited = details.withNames(field, names), pendingNames = pendingNames - field)
    }
}
