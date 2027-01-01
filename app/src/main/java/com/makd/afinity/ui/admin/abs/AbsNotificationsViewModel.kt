package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsNotification
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationLimits
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationSettings
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AbsNotificationsUiState(
    val settings: AbsNotificationSettings? = null,
    val failed: Boolean = false,
    val isBusy: Boolean = false,
)

@HiltViewModel
class AbsNotificationsViewModel
@Inject
constructor(private val adminRepository: AbsAdminRepository) : ViewModel() {

    private val _state = MutableStateFlow(AbsNotificationsUiState())
    val state: StateFlow<AbsNotificationsUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<AbsCommandError>(extraBufferCapacity = 4)
    val messages: SharedFlow<AbsCommandError> = _messages.asSharedFlow()

    private var fetchJob: Job? = null

    init {
        fetch()
        viewModelScope.launch {
            merge(adminRepository.serverResyncs, adminRepository.notificationChanges).collect {
                fetch()
            }
        }
    }

    fun retry() {
        _state.update { it.copy(failed = false) }
        fetch()
    }

    fun setAppriseAddress(address: String) = changeLimits { it.copy(appriseAddress = address) }

    fun setMaxFailedTries(tries: Int) = changeLimits { it.copy(maxFailedTries = tries) }

    fun setMaxQueue(messages: Int) = changeLimits { it.copy(maxQueue = messages) }

    fun setEnabled(notification: AbsNotification, isEnabled: Boolean) {
        val current = notification.toDraft()
        launchCommand {
            adminRepository.updateNotification(
                notificationId = notification.id,
                from = current,
                to = current.copy(isEnabled = isEnabled),
            )
        }
    }

    private fun changeLimits(change: (AbsNotificationLimits) -> AbsNotificationLimits) =
        launchCommand {
            adminRepository.changeNotificationLimits(change)
        }

    private fun launchCommand(command: suspend () -> Result<Unit>) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            command().onFailure {
                _messages.tryEmit(it.toCommandError(R.string.abs_notifications_save_failed))
            }
            fetch().join()
            _state.update { it.copy(isBusy = false) }
        }
    }

    private fun fetch(): Job {
        fetchJob?.cancel()
        return viewModelScope
            .launch {
                adminRepository
                    .getNotifications()
                    .onSuccess { response ->
                        _state.update { it.copy(settings = response.settings, failed = false) }
                    }
                    .onFailure { _state.update { it.copy(failed = it.settings == null) } }
            }
            .also { fetchJob = it }
    }
}
