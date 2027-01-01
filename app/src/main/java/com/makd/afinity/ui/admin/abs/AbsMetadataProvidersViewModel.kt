package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsMetadataProvider
import com.makd.afinity.data.models.audiobookshelf.AbsNewMetadataProvider
import com.makd.afinity.data.models.audiobookshelf.AbsUnconfirmedException
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

data class AbsMetadataProvidersUiState(
    val providers: List<AbsMetadataProvider>? = null,
    val libraries: List<Library>? = null,
    val failed: Boolean = false,
    val isBusy: Boolean = false,
    val isAddOpen: Boolean = false,
    val addError: AbsCommandError? = null,
) {
    fun librariesUsing(provider: AbsMetadataProvider): List<String>? =
        libraries?.filter { it.provider == provider.searchKey }?.map { it.name }
}

private data class ProviderLoad(
    val providers: List<AbsMetadataProvider>? = null,
    val failed: Boolean = false,
    val isBusy: Boolean = false,
    val isAddOpen: Boolean = false,
    val addError: AbsCommandError? = null,
)

@HiltViewModel
class AbsMetadataProvidersViewModel
@Inject
constructor(private val adminRepository: AbsAdminRepository) : ViewModel() {

    private val loadState = MutableStateFlow(ProviderLoad())
    private var fetchJob: Job? = null

    private val _messages = MutableSharedFlow<AbsCommandError>(extraBufferCapacity = 4)
    val messages: SharedFlow<AbsCommandError> = _messages.asSharedFlow()

    val state: StateFlow<AbsMetadataProvidersUiState> =
        combine(loadState, adminRepository.libraries) { loaded, libraries ->
                AbsMetadataProvidersUiState(
                    providers = loaded.providers,
                    libraries = libraries?.getOrNull(),
                    failed = loaded.failed,
                    isBusy = loaded.isBusy,
                    isAddOpen = loaded.isAddOpen,
                    addError = loaded.addError,
                )
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                AbsMetadataProvidersUiState(),
            )

    init {
        fetch()
        viewModelScope.launch {
            merge(adminRepository.serverResyncs, adminRepository.metadataProviderChanges).collect {
                fetch()
            }
        }
    }

    fun retry() {
        loadState.update { it.copy(failed = false) }
        fetch()
    }

    fun openAdd() {
        loadState.update { it.copy(isAddOpen = true, addError = null) }
    }

    fun closeAdd() {
        loadState.update { it.copy(isAddOpen = false, addError = null) }
    }

    fun add(provider: AbsNewMetadataProvider) {
        loadState.update { it.copy(addError = null) }
        runCommand {
            adminRepository
                .addMetadataProvider(provider)
                .onSuccess { closeAdd() }
                .onFailure { error ->
                    loadState.update {
                        it.copy(addError = error.toMessage(R.string.abs_providers_add_failed))
                    }
                }
        }
    }

    fun remove(provider: AbsMetadataProvider) {
        runCommand {
            adminRepository.removeMetadataProvider(provider.id).onFailure {
                _messages.tryEmit(it.toMessage(R.string.session_command_failed))
            }
        }
    }

    private fun runCommand(block: suspend () -> Unit) {
        if (loadState.value.isBusy) return
        loadState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                block()
                fetch().join()
            } finally {
                loadState.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun Throwable.toMessage(@StringRes otherwise: Int): AbsCommandError =
        if (this is AbsUnconfirmedException) AbsCommandError(R.string.abs_providers_no_answer)
        else AbsCommandError(otherwise, absServerMessage())

    private fun fetch(): Job {
        fetchJob?.cancel()
        val job = viewModelScope.launch {
            adminRepository
                .getMetadataProviders()
                .onSuccess { providers ->
                    loadState.update { it.copy(providers = providers, failed = false) }
                }
                .onFailure { loadState.update { it.copy(failed = it.providers == null) } }
        }
        fetchJob = job
        return job
    }
}
