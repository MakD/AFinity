package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEmailSettings
import com.makd.afinity.data.models.audiobookshelf.AbsUnconfirmedException
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

data class AbsEmailUiState(
    val settings: AbsEmailSettings? = null,
    val failed: Boolean = false,
    val isTesting: Boolean = false,
    val testError: AbsCommandError? = null,
    val message: AbsCommandError? = null,
)

@HiltViewModel
class AbsEmailViewModel @Inject constructor(private val adminRepository: AbsAdminRepository) :
    ViewModel() {

    private val _state = MutableStateFlow(AbsEmailUiState())
    val state: StateFlow<AbsEmailUiState> = _state.asStateFlow()

    val users: StateFlow<List<AbsUser>> =
        adminRepository.users
            .map { it?.getOrNull().orEmpty() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val editor =
        AbsEreaderEditor(
            scope = viewModelScope,
            saveEreader = adminRepository::saveEreader,
            removeEreader = adminRepository::removeEreader,
        )

    private var fetchJob: Job? = null

    init {
        fetch()
        viewModelScope.launch {
            merge(adminRepository.serverResyncs, adminRepository.emailChanges).collect { fetch() }
        }
    }

    fun retry() {
        _state.update { it.copy(failed = false) }
        fetch()
    }

    fun sendTest() {
        if (_state.value.isTesting) return
        _state.update { it.copy(isTesting = true) }
        viewModelScope.launch {
            val error = adminRepository.sendTestEmail().exceptionOrNull()
            _state.update {
                when (error) {
                    null ->
                        it.copy(
                            isTesting = false,
                            message = AbsCommandError(R.string.abs_email_test_sent),
                        )
                    is AbsUnconfirmedException ->
                        it.copy(
                            isTesting = false,
                            message = AbsCommandError(R.string.abs_email_no_answer),
                        )
                    else ->
                        it.copy(
                            isTesting = false,
                            testError = error.toCommandError(R.string.abs_email_test_failed),
                        )
                }
            }
        }
    }

    fun closeTestError() = _state.update { it.copy(testError = null) }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    private fun fetch() {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            adminRepository
                .getEmailSettings()
                .onSuccess { settings ->
                    _state.update { it.copy(settings = settings, failed = false) }
                }
                .onFailure { _state.update { it.copy(failed = it.settings == null) } }
        }
    }
}
