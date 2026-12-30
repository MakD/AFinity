package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.admin.ServerFolder
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_TYPE_BOOK
import com.makd.afinity.data.models.audiobookshelf.AbsCreatedLibrary
import com.makd.afinity.data.models.audiobookshelf.AbsLibraryFormOptions
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.ui.admin.config.ConfigFormEditor
import com.makd.afinity.ui.admin.config.LoadedConfigForm
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

data class AbsAddLibraryUiState(
    val mediaType: String = ABS_MEDIA_TYPE_BOOK,
    val paths: List<String> = emptyList(),
    val timeZone: String? = null,
    val hasEarlierInput: Boolean = false,
    val isCreating: Boolean = false,
)

@HiltViewModel
class AbsAddLibraryViewModel @Inject constructor(private val adminRepository: AbsAdminRepository) :
    ViewModel() {

    private var formOptions: AbsLibraryFormOptions? = null
    private var carriedValues: Map<String, JsonElement> = emptyMap()

    private val _state = MutableStateFlow(AbsAddLibraryUiState())
    val state: StateFlow<AbsAddLibraryUiState> = _state.asStateFlow()

    private val _commandError = MutableSharedFlow<String?>(extraBufferCapacity = 1)
    val commandError: SharedFlow<String?> = _commandError.asSharedFlow()

    private val _created = MutableSharedFlow<AbsCreatedLibrary>(extraBufferCapacity = 1)
    val created: SharedFlow<AbsCreatedLibrary> = _created.asSharedFlow()

    private val _editor = MutableStateFlow(newEditor(ABS_MEDIA_TYPE_BOOK))
    val editor: StateFlow<ConfigFormEditor> = _editor.asStateFlow()

    suspend fun browseFolders(path: String?): Result<List<ServerFolder>> =
        adminRepository.getServerFolders(path)

    suspend fun validateSchedule(expression: String): Result<Unit> =
        adminRepository.validateSchedule(expression)

    fun setMediaType(mediaType: String) {
        if (mediaType == _state.value.mediaType) return
        val form = _editor.value.state.value
        if (form.document != null) carriedValues = form.carriedLibraryValues()
        _state.update {
            it.copy(mediaType = mediaType, hasEarlierInput = it.hasEarlierInput || form.isDirty)
        }
        _editor.value = newEditor(mediaType)
    }

    fun addPath(path: String) {
        _state.update { it.copy(paths = it.paths + path) }
    }

    fun removePath(path: String) {
        _state.update { it.copy(paths = it.paths - path) }
    }

    fun create() {
        val current = _state.value
        val form = _editor.value.state.value
        val document = form.document ?: return
        if (current.isCreating) return
        _state.update { it.copy(isCreating = true) }
        viewModelScope.launch {
            adminRepository
                .createLibrary(
                    library =
                        newAbsLibraryRequest(
                            document = document,
                            changes = form.changes,
                            mediaType = current.mediaType,
                            paths = current.paths,
                        ),
                    scanSchedule = form.choice(LIBRARY_SCHEDULE).ifBlank { null },
                )
                .onSuccess { _created.tryEmit(it) }
                .onFailure { error ->
                    _state.update { it.copy(isCreating = false) }
                    _commandError.tryEmit(error.absServerMessage())
                }
        }
    }

    private fun newEditor(mediaType: String): ConfigFormEditor {
        val startValues = carriedValues
        return ConfigFormEditor(
            scope = viewModelScope,
            loadForm = {
                loadOptions().map { options ->
                    LoadedConfigForm(
                        spec = absLibraryForm(mediaType, options),
                        document =
                            JsonObject(newAbsLibraryDocument(mediaType, options) + startValues),
                    )
                }
            },
            saveChanges = { Result.success(Unit) },
        )
    }

    private suspend fun loadOptions(): Result<AbsLibraryFormOptions> {
        formOptions?.let {
            return Result.success(it)
        }
        return adminRepository.getLibraryFormOptions().onSuccess { options ->
            formOptions = options
            _state.update { it.copy(timeZone = options.timeZone) }
        }
    }
}
