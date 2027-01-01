package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.AbsNewUser
import com.makd.afinity.data.models.audiobookshelf.AbsSession
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

data class AbsUsersUiState(
    val users: List<AbsUser>? = null,
    val playingIds: Set<String> = emptySet(),
    val failed: Boolean = false,
) {
    val adminCount: Int
        get() = users.orEmpty().count { it.isAdmin }

    val disabledCount: Int
        get() = users.orEmpty().count { !it.isActive }
}

internal fun Result<List<AbsSession>>?.listeningUserIds(): Set<String> =
    this?.getOrNull().orEmpty().filter { it.isListening }.mapNotNull { it.userId }.toSet()

@HiltViewModel
class AbsUsersViewModel @Inject constructor(private val adminRepository: AbsAdminRepository) :
    ViewModel() {

    val state: StateFlow<AbsUsersUiState> =
        combine(adminRepository.users, adminRepository.openSessions, ::toUiState)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                toUiState(adminRepository.users.value, adminRepository.openSessions.value),
            )

    private val _commandError = MutableSharedFlow<String?>(extraBufferCapacity = 1)
    val commandError: SharedFlow<String?> = _commandError.asSharedFlow()

    private val _userCreated = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val userCreated: SharedFlow<String> = _userCreated.asSharedFlow()

    private var createJob: Job? = null

    fun retry() {
        adminRepository.refresh()
    }

    fun create(user: AbsNewUser) {
        if (createJob?.isActive == true) return
        createJob = viewModelScope.launch {
            adminRepository
                .createUser(user)
                .onSuccess { _userCreated.tryEmit(it.id) }
                .onFailure { _commandError.tryEmit(it.absServerMessage()) }
        }
    }

    private fun toUiState(
        users: Result<List<AbsUser>>?,
        openSessions: Result<List<AbsSession>>?,
    ): AbsUsersUiState =
        AbsUsersUiState(
            users = users?.getOrNull()?.sortedBy { it.username.lowercase() },
            playingIds = openSessions.listeningUserIds(),
            failed = users?.isFailure == true,
        )
}
