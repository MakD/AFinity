package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.AbsRequestException
import com.makd.afinity.data.models.audiobookshelf.AbsSession
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.data.models.audiobookshelf.ListeningStats
import com.makd.afinity.data.repository.AudiobookshelfAccount
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsAdminUserKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.net.HttpURLConnection
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

data class AbsUserDetailUiState(
    val user: AbsUser? = null,
    val isSelf: Boolean = false,
    val isPlaying: Boolean = false,
    val failed: Boolean = false,
    val missing: Boolean = false,
    val progressCount: Int? = null,
    val listeningStats: ListeningStats? = null,
    val sessionCount: Int? = null,
    val latestSession: AbsSession? = null,
    val libraryIds: Set<String>? = null,
    val isBusy: Boolean = false,
) {
    val canEdit: Boolean
        get() = user != null && (!user.isRoot || isSelf)

    val canEditAccess: Boolean
        get() = user != null && !user.isRoot
}

@HiltViewModel(assistedFactory = AbsUserDetailViewModel.Factory::class)
class AbsUserDetailViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    audiobookshelfRepository: AudiobookshelfRepository,
    @Assisted navKey: AbsAdminUserKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsAdminUserKey): AbsUserDetailViewModel
    }

    private val userId = navKey.userId

    private val loaded = MutableStateFlow(AbsUserDetailUiState())

    private val _commandError = MutableSharedFlow<String?>(extraBufferCapacity = 1)
    val commandError: SharedFlow<String?> = _commandError.asSharedFlow()

    private val _deleted = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val deleted: SharedFlow<Unit> = _deleted.asSharedFlow()

    val state: StateFlow<AbsUserDetailUiState> =
        combine(
                loaded,
                adminRepository.users,
                adminRepository.openSessions,
                audiobookshelfRepository.currentAccount,
                ::withLiveValues,
            )
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                withLiveValues(
                    loaded.value,
                    adminRepository.users.value,
                    adminRepository.openSessions.value,
                    audiobookshelfRepository.currentAccount.value,
                ),
            )

    fun load() {
        loaded.update { it.copy(failed = false) }
        viewModelScope.launch {
            adminRepository
                .getUser(userId)
                .onSuccess { user ->
                    loaded.update {
                        it.copy(
                            user = user.copy(mediaProgress = emptyList()),
                            progressCount = user.mediaProgress.size,
                            missing = false,
                        )
                    }
                }
                .onFailure { error ->
                    val isMissing =
                        (error as? AbsRequestException)?.status == HttpURLConnection.HTTP_NOT_FOUND
                    loaded.update { it.copy(failed = !isMissing, missing = isMissing) }
                }
        }
        viewModelScope.launch {
            adminRepository.getUserListeningStats(userId).onSuccess { stats ->
                loaded.update { it.copy(listeningStats = stats) }
            }
        }
        viewModelScope.launch {
            adminRepository.getLatestSession(userId).onSuccess { page ->
                loaded.update {
                    it.copy(sessionCount = page.total, latestSession = page.sessions.firstOrNull())
                }
            }
        }
        viewModelScope.launch {
            adminRepository.getLibraries().onSuccess { libraries ->
                loaded.update { it.copy(libraryIds = libraries.map { it.id }.toSet()) }
            }
        }
    }

    fun rename(name: String) {
        val user = state.value.user ?: return
        val trimmed = name.trim()
        if (!state.value.canEdit || trimmed.isEmpty() || trimmed == user.username) return
        runCommand { adminRepository.renameUser(userId, trimmed) }
    }

    fun setEmail(email: String) {
        val user = state.value.user ?: return
        val trimmed = email.trim()
        if (!state.value.canEdit || trimmed.isEmpty() || trimmed == user.email) return
        runCommand { adminRepository.setUserEmail(userId, trimmed) }
    }

    fun setPassword(newPassword: String, currentPassword: String?) {
        if (!state.value.canEdit) return
        runCommand { adminRepository.setUserPassword(userId, newPassword, currentPassword) }
    }

    fun setActive(isActive: Boolean) {
        val current = state.value
        if (!current.canEditAccess || (current.isSelf && !isActive)) return
        runCommand { adminRepository.setUserActive(userId, isActive) }
    }

    fun unlinkOpenId() {
        if (!state.value.canEdit) return
        runCommand { adminRepository.unlinkUserOpenId(userId) }
    }

    fun delete() {
        val current = state.value
        if (!current.canEditAccess || current.isSelf) return
        runCommand { adminRepository.deleteUser(userId).onSuccess { _deleted.tryEmit(Unit) } }
    }

    private fun runCommand(block: suspend () -> Result<Any>) {
        if (loaded.value.isBusy) return
        loaded.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                block().onFailure { _commandError.tryEmit(it.absServerMessage()) }
            } finally {
                loaded.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun withLiveValues(
        details: AbsUserDetailUiState,
        users: Result<List<AbsUser>>?,
        openSessions: Result<List<AbsSession>>?,
        account: AudiobookshelfAccount?,
    ): AbsUserDetailUiState =
        details.copy(
            user = users?.getOrNull()?.firstOrNull { it.id == userId } ?: details.user,
            isSelf = account?.absUserId == userId,
            isPlaying = userId in openSessions.listeningUserIds(),
        )
}
