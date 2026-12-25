package com.makd.afinity.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.image.ImageRef
import com.makd.afinity.data.manager.AccountSwitchManager
import com.makd.afinity.data.manager.ForgetUserUseCase
import com.makd.afinity.data.manager.Session
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.manager.SwitchingAccount
import com.makd.afinity.data.manager.UserImageStore
import com.makd.afinity.data.models.server.Server
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

data class SessionSwitcherState(
    val sessionGroups: List<ServerSessionGroup> = emptyList(),
    val currentSession: Session? = null,
    val error: String? = null,
)

data class ServerSessionGroup(val server: Server, val sessions: List<UserSession>)

data class UserSession(
    val serverId: String,
    val serverName: String,
    val userId: UUID,
    val username: String,
    val userAvatar: String?,
    val isCurrent: Boolean,
)

@HiltViewModel
class SessionSwitcherViewModel
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val sessionManager: SessionManager,
    private val databaseRepository: DatabaseRepository,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val userImageStore: UserImageStore,
    private val forgetUser: ForgetUserUseCase,
    private val accountSwitchManager: AccountSwitchManager,
) : ViewModel() {

    private val _state = MutableStateFlow(SessionSwitcherState())
    val state: StateFlow<SessionSwitcherState> = _state.asStateFlow()

    init {
        observeData()
    }

    private fun observeData() {
        viewModelScope.launch {
            combine(databaseRepository.getAllServersFlow(), sessionManager.currentSession) {
                    servers,
                    currentSession ->
                    withContext(Dispatchers.IO) {
                        try {
                            val sessionGroups = servers.map { server ->
                                val tokens =
                                    securePreferencesRepository.getAllServerUserTokens().filter {
                                        it.serverId == server.id
                                    }

                                val userSessions = tokens.mapNotNull { token ->
                                    val user =
                                        databaseRepository.getUser(token.userId)
                                            ?: return@mapNotNull null
                                    val baseUrl = server.address.removeSuffix("/")

                                    val tag = user.primaryImageTag
                                    if (!tag.isNullOrBlank()) {
                                        viewModelScope.launch {
                                            userImageStore.cacheAvatar(user.id, baseUrl, tag)
                                        }
                                    }

                                    UserSession(
                                        serverId = server.id,
                                        serverName = server.name,
                                        userId = token.userId,
                                        username = token.username,
                                        userAvatar =
                                            tag?.let {
                                                userImageStore.localAvatar(user.id, it)
                                                    ?: ImageRef.jellyfin(
                                                        server.id,
                                                        "Users/${user.id}/Images/Primary?tag=$it",
                                                    )
                                            },
                                        isCurrent =
                                            currentSession?.serverId == server.id &&
                                                currentSession.userId == token.userId,
                                    )
                                }
                                ServerSessionGroup(server = server, sessions = userSessions)
                            }
                            sessionGroups to currentSession
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.e(e, "Error building session groups")
                            emptyList<ServerSessionGroup>() to currentSession
                        }
                    }
                }
                .collect { (groups, session) ->
                    _state.value =
                        _state.value.copy(sessionGroups = groups, currentSession = session)
                }
        }
    }

    fun switchSession(session: UserSession) {
        accountSwitchManager.switchTo(
            SwitchingAccount(
                serverId = session.serverId,
                userId = session.userId,
                name = session.username,
                serverName = session.serverName,
                pictureUrl = session.userAvatar,
            ),
        )
    }

    fun forgetSession(session: UserSession) {
        if (session.isCurrent) return
        viewModelScope.launch {
            forgetUser(session.serverId, session.userId).onFailure { error ->
                Timber.e(error, "Failed to forget ${session.username}")
                _state.value =
                    _state.value.copy(error = context.getString(R.string.forget_account_failed))
            }
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }
}
