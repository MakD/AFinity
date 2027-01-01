package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsSeriesDetails
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsEditSeriesKey
import com.makd.afinity.ui.components.richtext.RichText
import com.makd.afinity.ui.components.richtext.richTextFromHtml
import com.makd.afinity.ui.components.richtext.toHtml
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class AbsEditSeriesUiState(
    val series: AbsSeriesDetails? = null,
    val loadFailed: Boolean = false,
    val name: String = "",
    val originalDescription: RichText = RichText(),
    val description: RichText = RichText(),
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val error: AbsCommandError? = null,
) {
    val isDirty: Boolean
        get() = series != null && (name.trim() != series.name || description != originalDescription)

    val canSave: Boolean
        get() = isDirty && name.isNotBlank()
}

@HiltViewModel(assistedFactory = AbsEditSeriesViewModel.Factory::class)
class AbsEditSeriesViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    @param:Assisted private val navKey: AbsEditSeriesKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsEditSeriesKey): AbsEditSeriesViewModel
    }

    private val _uiState = MutableStateFlow(AbsEditSeriesUiState())
    val uiState: StateFlow<AbsEditSeriesUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(loadFailed = false) }
        viewModelScope.launch {
            adminRepository
                .getSeriesDetails(navKey.seriesId)
                .onSuccess { series ->
                    val description = richTextFromHtml(series.description.orEmpty())
                    _uiState.update {
                        it.copy(
                            series = series,
                            name = series.name,
                            originalDescription = description,
                            description = description,
                        )
                    }
                }
                .onFailure { _uiState.update { it.copy(loadFailed = true) } }
        }
    }

    fun setName(name: String) = _uiState.update { it.copy(name = name) }

    fun setDescription(description: RichText) = _uiState.update {
        it.copy(description = description)
    }

    fun save() {
        val state = _uiState.value
        val series = state.series ?: return
        if (!state.canSave || state.isSaving) return
        val newName = state.name.trim()
        val changes = buildJsonObject {
            if (newName != series.name) put("name", newName)
            if (state.description != state.originalDescription) {
                put("description", state.description.toHtml())
            }
        }
        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val result = adminRepository.updateSeries(navKey.seriesId, changes)
            _uiState.update { current ->
                result.fold(
                    onSuccess = { current.copy(isSaved = true) },
                    onFailure = { error ->
                        current.copy(
                            isSaving = false,
                            error = error.toCommandError(R.string.abs_series_save_failed),
                        )
                    },
                )
            }
        }
    }

    fun consumeError() = _uiState.update { it.copy(error = null) }
}
