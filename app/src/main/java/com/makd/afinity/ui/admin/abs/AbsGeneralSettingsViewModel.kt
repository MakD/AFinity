package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsCachePart
import com.makd.afinity.data.models.audiobookshelf.AbsItemFilesInUseException
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.data.models.audiobookshelf.AbsUnconfirmedException
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.ui.admin.config.ConfigFormEditor
import com.makd.afinity.ui.admin.config.LoadedConfigForm
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement

private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class AbsGeneralSettingsViewModel
@Inject
constructor(private val adminRepository: AbsAdminRepository) : ViewModel() {

    val editor =
        ConfigFormEditor(
            scope = viewModelScope,
            loadForm = ::loadForm,
            saveChanges = ::saveChanges,
        )

    val itemFilesTask: StateFlow<AbsTask?> =
        adminRepository.itemFilesTask.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            null,
        )

    private val _isClearingCache = MutableStateFlow(false)
    val isClearingCache: StateFlow<Boolean> = _isClearingCache.asStateFlow()

    private val _cacheMessages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val cacheMessages: SharedFlow<Int> = _cacheMessages.asSharedFlow()

    fun clearCache(part: AbsCachePart) {
        if (!_isClearingCache.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            val message =
                adminRepository
                    .clearCache(part)
                    .fold(
                        onSuccess = { R.string.abs_cache_cleared },
                        onFailure = { error ->
                            when (error) {
                                is AbsItemFilesInUseException -> R.string.abs_item_files_in_use
                                is AbsUnconfirmedException -> R.string.abs_cache_no_answer
                                else -> R.string.abs_cache_clear_failed
                            }
                        },
                    )
            _isClearingCache.value = false
            _cacheMessages.tryEmit(message)
        }
    }

    private suspend fun loadForm(): Result<LoadedConfigForm> =
        adminRepository.getGeneralSettings().map { general ->
            LoadedConfigForm(
                spec = absGeneralSettingsForm(general.coverProviders),
                document = absGeneralSettingsDocument(general.settings),
            )
        }

    private suspend fun saveChanges(changes: Map<String, JsonElement>): Result<Unit> {
        val document = checkNotNull(editor.state.value.document)
        return adminRepository.updateGeneralSettings(
            changes = absGeneralSettingsChanges(changes),
            sortingPrefixes = absSortingPrefixChange(document, changes),
        )
    }
}
