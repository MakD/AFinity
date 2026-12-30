package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsApiKey
import com.makd.afinity.data.models.audiobookshelf.AbsNewApiKey
import com.makd.afinity.data.models.audiobookshelf.AbsUnconfirmedException
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

data class AbsApiKeysUiState(
    val keys: List<AbsApiKey>? = null,
    val users: List<AbsUser> = emptyList(),
    val isRoot: Boolean = false,
    val createdKey: AbsApiKey? = null,
    val failed: Boolean = false,
    val isBusy: Boolean = false,
) {
    fun canChange(key: AbsApiKey): Boolean = isRoot || !key.actsAsRoot
}

data class AbsApiKeyMessage(@param:StringRes val textRes: Int, val serverText: String? = null)

private data class ApiKeyLoad(
    val keys: List<AbsApiKey>? = null,
    val createdKey: AbsApiKey? = null,
    val failed: Boolean = false,
    val isBusy: Boolean = false,
)

@HiltViewModel
class AbsApiKeysViewModel
@Inject
constructor(
    private val adminRepository: AbsAdminRepository,
    audiobookshelfRepository: AudiobookshelfRepository,
) : ViewModel() {

    private val loadState = MutableStateFlow(ApiKeyLoad())

    private val _messages = MutableSharedFlow<AbsApiKeyMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<AbsApiKeyMessage> = _messages.asSharedFlow()

    val state: StateFlow<AbsApiKeysUiState> =
        combine(
                loadState,
                adminRepository.users,
                audiobookshelfRepository.currentAccount,
            ) { loaded, users, account ->
                val everyone = users?.getOrNull()
                val isRoot = everyone?.any { it.isRoot && it.id == account?.absUserId } == true
                AbsApiKeysUiState(
                    keys = loaded.keys?.takeIf { everyone != null },
                    users =
                        everyone
                            .orEmpty()
                            .filter { isRoot || !it.isRoot }
                            .sortedBy { it.username.lowercase() },
                    isRoot = isRoot,
                    createdKey = loaded.createdKey,
                    failed = loaded.failed || users?.isFailure == true,
                    isBusy = loaded.isBusy,
                )
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                AbsApiKeysUiState(),
            )

    init {
        viewModelScope.launch { fetch() }
        viewModelScope.launch { adminRepository.serverResyncs.collect { fetch() } }
        viewModelScope.launch {
            adminRepository.users
                .mapNotNull { users -> users?.getOrNull()?.map { it.id }?.toSet() }
                .distinctUntilChanged()
                .drop(1)
                .collect { fetch() }
        }
    }

    fun retry() {
        loadState.update { it.copy(failed = false) }
        adminRepository.refresh()
        viewModelScope.launch { fetch() }
    }

    fun create(key: AbsNewApiKey) {
        runCommand {
            adminRepository.createApiKey(key).map { created ->
                loadState.update { it.copy(createdKey = created) }
            }
        }
    }

    fun dismissCreated() {
        loadState.update { it.copy(createdKey = null) }
    }

    fun change(key: AbsApiKey, userId: String?, isActive: Boolean) {
        runCommand {
            adminRepository.updateApiKey(
                keyId = key.id,
                userId = userId.takeIf { it != key.userId },
                isActive = isActive.takeIf { it != key.isActive },
            )
        }
    }

    fun delete(keyId: String) {
        runCommand { adminRepository.deleteApiKey(keyId) }
    }

    private fun runCommand(block: suspend () -> Result<Unit>) {
        if (loadState.value.isBusy) return
        loadState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                block().onFailure { _messages.tryEmit(it.toMessage()) }
                fetch()
            } finally {
                loadState.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun Throwable.toMessage(): AbsApiKeyMessage =
        if (this is AbsUnconfirmedException) AbsApiKeyMessage(R.string.abs_api_key_lost)
        else AbsApiKeyMessage(R.string.session_command_failed, absServerMessage())

    private suspend fun fetch() {
        adminRepository
            .getApiKeys()
            .onSuccess { keys ->
                loadState.update { state ->
                    state.copy(
                        keys = keys.sortedByDescending { it.createdAt.orEmpty() },
                        failed = false,
                    )
                }
            }
            .onFailure { loadState.update { it.copy(failed = it.keys == null) } }
    }
}
