package com.makd.afinity.ui.login

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.manager.AccountSwitchManager
import com.makd.afinity.data.manager.ForgetUserUseCase
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.manager.SwitchingAccount
import com.makd.afinity.data.models.server.Server
import com.makd.afinity.data.models.server.ServerAddress
import com.makd.afinity.data.models.user.User
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.JellyfinRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.auth.AuthRepository
import com.makd.afinity.data.repository.server.AddressResolutionResult
import com.makd.afinity.data.repository.server.JellyfinServerRepository
import com.makd.afinity.data.repository.server.ServerAddressResolver
import com.makd.afinity.navigation.LoginKey
import com.makd.afinity.util.LocalNetworkPermission
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.UserDto
import timber.log.Timber

internal fun userPictureUrl(serverUrl: String, userId: UUID, imageTag: String?): String? =
    imageTag?.let {
        "$serverUrl/Users/$userId/Images/Primary?tag=$it&maxWidth=252"
    }

@HiltViewModel(assistedFactory = LoginViewModel.Factory::class)
class LoginViewModel
@AssistedInject
constructor(
    @param:ApplicationContext private val context: Context,
    private val jellyfinRepository: JellyfinRepository,
    private val authRepository: AuthRepository,
    private val databaseRepository: DatabaseRepository,
    private val sessionManager: SessionManager,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val serverAddressResolver: ServerAddressResolver,
    private val forgetUser: ForgetUserUseCase,
    private val localNetworkPermission: LocalNetworkPermission,
    private val accountSwitchManager: AccountSwitchManager,
    @param:Assisted private val navKey: LoginKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: LoginKey): LoginViewModel
    }

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _serverUrl = MutableStateFlow("")
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private val _publicUsers = MutableStateFlow<List<User>>(emptyList())
    val publicUsers: StateFlow<List<User>> = _publicUsers.asStateFlow()

    private val _savedServers = MutableStateFlow<List<Server>>(emptyList())
    val savedServers: StateFlow<List<Server>> = _savedServers.asStateFlow()

    private val _savedUsers = MutableStateFlow<List<User>>(emptyList())
    val savedUsers: StateFlow<List<User>> = _savedUsers.asStateFlow()

    val signedInUserId: UUID?
        get() = sessionManager.currentSession.value?.userId

    private val _connectedServerUrl = MutableStateFlow("")

    private var quickConnectJob: Job? = null
    private var discoveryJob: Job? = null

    val loginState =
        combine(uiState, serverUrl, publicUsers) { ui, server, users ->
            LoginState(
                uiState = ui,
                serverUrl = server,
                publicUsers = users,
                hasServerUrl = server.isNotBlank(),
                isConnectedToServer =
                    server.isNotBlank() && !ui.isConnecting && ui.isConnectedToServer,
            )
        }

    init {
        loadSavedServers()

        val passedServerUrl = navKey.serverUrl

        if (!passedServerUrl.isNullOrBlank()) {
            Timber.d("Login initialized with passed server URL: $passedServerUrl")
            _serverUrl.value = passedServerUrl
            _uiState.value = _uiState.value.copy(showAddServerInput = true, isConnecting = true)
            viewModelScope.launch {
                val reachableUrl = findReachableAddress(passedServerUrl)
                if (_serverUrl.value == passedServerUrl) {
                    _serverUrl.value = reachableUrl
                    connectToServer()
                } else {
                    _uiState.update { it.copy(isConnecting = false) }
                }
            }
        } else {
            viewModelScope.launch {
                val currentUrl = jellyfinRepository.getBaseUrl()
                if (currentUrl.isNotBlank()) {
                    _serverUrl.value = currentUrl
                    _connectedServerUrl.value = currentUrl
                    jellyfinRepository.refreshServerInfo()
                    _uiState.value = _uiState.value.copy(isConnectedToServer = true)
                    loadPublicUsers()
                }
            }

            viewModelScope.launch {
                authRepository.isAuthenticated.collect { isAuthenticated ->
                    if (isAuthenticated) {
                        _uiState.value =
                            _uiState.value.copy(
                                isLoggedIn = true,
                                password = "",
                                isLoggingIn = false,
                            )
                    }
                }
            }
        }
    }

    fun loadSavedServers() {
        viewModelScope.launch {
            try {
                val servers = databaseRepository.getAllServers()
                _savedServers.value = servers
                Timber.d("Loaded ${servers.size} saved servers")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load saved servers")
            }
        }
    }

    fun setServerUrl(url: String) {
        val trimmedUrl = url.trim()
        val currentConnectedUrl = _connectedServerUrl.value

        _serverUrl.value = trimmedUrl

        val urlError =
            if (trimmedUrl.isNotBlank() && !isValidUrl(trimmedUrl)) {
                context.getString(R.string.error_invalid_url_format)
            } else {
                null
            }
        _uiState.update { it.copy(serverUrlError = urlError) }

        if (trimmedUrl.isBlank()) {
            clearServerConnection()
        } else if (currentConnectedUrl.isNotBlank() && trimmedUrl != currentConnectedUrl) {
            clearServerConnection()
        }
    }

    private fun isValidUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.isNotBlank() && !trimmed.contains(" ")
    }

    fun connectToServer() {
        val url = _serverUrl.value.trim()
        if (url.isBlank()) return

        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(isConnecting = true, isConnectedToServer = false, error = null)
            try {
                Timber.d("Validating Jellyfin server at: $url")
                when (val validationResult = jellyfinRepository.validateServer(url)) {
                    is JellyfinServerRepository.ServerConnectionResult.Success -> {
                        val workingUrl = validationResult.serverAddress
                        Timber.d("Server validation successful for: $workingUrl")
                        _serverUrl.value = workingUrl
                        _connectedServerUrl.value = workingUrl
                        jellyfinRepository.setBaseUrl(workingUrl)
                        jellyfinRepository.refreshServerInfo()
                        try {
                            val serverId = validationResult.server.id
                            val connected = validationResult.server
                            val saved = databaseRepository.getServer(serverId)
                            databaseRepository.insertServer(
                                if (saved != null) {
                                    connected.copy(
                                        name = saved.name.ifBlank { connected.name },
                                        address = saved.address.ifBlank { workingUrl },
                                    )
                                } else {
                                    connected
                                },
                            )
                            val savedAddress =
                                databaseRepository.getServerAddressByUrl(serverId, workingUrl)
                            if (savedAddress == null) {
                                databaseRepository.insertServerAddress(
                                    ServerAddress(
                                        id = UUID.randomUUID(),
                                        serverId = serverId,
                                        address = workingUrl,
                                    ),
                                )
                            }
                            Timber.d(
                                "Saved server to database: ${validationResult.server.name} (${validationResult.server.id})",
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.w(e, "Failed to save server to database, continuing anyway")
                        }
                        loadPublicUsers()
                        _uiState.value =
                            _uiState.value.copy(
                                isConnecting = false,
                                isConnectedToServer = true,
                                connectedServerId = validationResult.server.id,
                            )
                        Timber.d(
                            "Successfully connected to Jellyfin server: $workingUrl (${validationResult.server.name})",
                        )
                    }
                    is JellyfinServerRepository.ServerConnectionResult.Error -> {
                        Timber.w("Server validation failed for: $url - ${validationResult.message}")
                        _uiState.value =
                            _uiState.value.copy(
                                isConnecting = false,
                                isConnectedToServer = false,
                                error =
                                    context.getString(
                                        R.string.error_not_valid_jellyfin_fmt,
                                        validationResult.message,
                                    ),
                            )
                    }
                    JellyfinServerRepository.ServerConnectionResult
                        .LocalNetworkPermissionRequired -> {
                        Timber.w("Server validation blocked: local network permission missing")
                        _uiState.value =
                            _uiState.value.copy(
                                isConnecting = false,
                                isConnectedToServer = false,
                                needsLocalNetworkPermission = true,
                                error = context.getString(R.string.local_network_permission_needed),
                            )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        isConnecting = false,
                        isConnectedToServer = false,
                        error =
                            context.getString(
                                R.string.error_server_connect_failed_fmt,
                                e.message ?: context.getString(R.string.error_unknown),
                            ),
                    )
                Timber.e(e, "Failed to connect to server: $url")
            }
        }
    }

    private fun clearServerConnection() {
        _uiState.value =
            _uiState.value.copy(
                isConnecting = false,
                isConnectedToServer = false,
                connectedServerId = null,
                error = null,
            )
        _publicUsers.value = emptyList()
        _connectedServerUrl.value = ""
    }

    private suspend fun loadPublicUsers() {
        try {
            val users = jellyfinRepository.getPublicUsers(_connectedServerUrl.value)
            _publicUsers.value = users
            Timber.d("Loaded ${users.size} public users")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load public users")
        }
    }

    fun updateUsername(username: String) {
        _uiState.value = _uiState.value.copy(username = username, error = null)
    }

    fun updatePassword(password: String) {
        _uiState.value = _uiState.value.copy(password = password, error = null)
    }

    fun selectUser(user: User) {
        val isDifferentUser = _uiState.value.selectedUser?.id != user.id
        _uiState.value =
            _uiState.value.copy(
                selectedUser = user,
                username = user.name,
                password = if (isDifferentUser) "" else _uiState.value.password,
                error = null,
            )
    }

    fun selectSavedServer(server: Server, nearbyAddress: String?) {
        if (nearbyAddress == null) {
            selectServer(server)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isConnecting = true, error = null) }
            val savedAddressWorks =
                try {
                    serverAddressResolver.resolveAddress(server.id) is
                        AddressResolutionResult.Success
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Could not check the saved addresses of ${server.name}")
                    false
                }
            if (savedAddressWorks) {
                selectServer(server)
            } else {
                setServerUrl(nearbyAddress)
                connectToServer()
            }
        }
    }

    suspend fun loadSavedAccounts() {
        val serverId =
            _uiState.value.connectedServerId ?: findServerId(_connectedServerUrl.value) ?: return
        loadSavedUsers(serverId)
        _uiState.update {
            if (it.isConnectedToServer) it.copy(connectedServerId = serverId) else it
        }
    }

    private suspend fun findServerId(url: String): String? =
        try {
            databaseRepository
                .getAllServers()
                .firstOrNull { server ->
                    server.address.trimEnd('/') == url.trimEnd('/') ||
                        databaseRepository.getServerAddressByUrl(server.id, url) != null
                }
                ?.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Could not match the current address to a saved server")
            null
        }

    private suspend fun findReachableAddress(url: String): String {
        val serverId = findServerId(url) ?: return url
        return try {
            when (val result = serverAddressResolver.resolveAddress(serverId)) {
                is AddressResolutionResult.Success -> result.address
                else -> url
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Could not check the saved addresses for $url")
            url
        }
    }

    fun selectServer(server: Server) {
        viewModelScope.launch {
            try {
                _uiState.value =
                    _uiState.value.copy(
                        selectedServer = server,
                        showAddServerInput = false,
                        isConnecting = true,
                        error = null,
                    )

                Timber.d("Selecting server: ${server.name} (${server.address})")

                val resolvedUrl =
                    when (val result = serverAddressResolver.resolveAddress(server.id)) {
                        is AddressResolutionResult.Success -> result.address
                        is AddressResolutionResult.PermissionRequired -> server.address
                        is AddressResolutionResult.NoRoute -> server.address
                        is AddressResolutionResult.AllFailed -> server.address
                    }
                Timber.d("Resolved server URL: $resolvedUrl")

                jellyfinRepository.setBaseUrl(resolvedUrl)
                jellyfinRepository.refreshServerInfo()
                _serverUrl.value = resolvedUrl
                _connectedServerUrl.value = resolvedUrl

                loadSavedUsers(server.id)

                loadPublicUsers()

                _uiState.value =
                    _uiState.value.copy(
                        isConnecting = false,
                        isConnectedToServer = true,
                        connectedServerId = server.id,
                    )

                Timber.d("Successfully connected to saved server: ${server.name}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to connect to saved server: ${server.name}")
                _uiState.value =
                    _uiState.value.copy(
                        isConnecting = false,
                        isConnectedToServer = false,
                        error =
                            context.getString(
                                R.string.error_connect_to_server_fmt,
                                server.name,
                                e.message ?: "",
                            ),
                    )
            }
        }
    }

    fun forgetSavedUser(user: User) {
        viewModelScope.launch {
            forgetUser(user.serverId, user.id)
                .onSuccess { loadSavedUsers(user.serverId) }
                .onFailure { Timber.e(it, "Failed to forget saved user ${user.name}") }
        }
    }

    private suspend fun loadSavedUsers(serverId: String) {
        try {
            val allUsers = databaseRepository.getUsersForServer(serverId)
            val usersWithTokens = allUsers.filter { user ->
                val hasToken =
                    securePreferencesRepository.getServerUserToken(serverId, user.id) != null
                if (!hasToken) {
                    Timber.d("Excluding user ${user.name} from saved users (no token)")
                }
                hasToken
            }
            _savedUsers.value = usersWithTokens
            Timber.d(
                "Loaded ${usersWithTokens.size} saved users with tokens for server $serverId (${allUsers.size} total users)",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load saved users for server $serverId")
            _savedUsers.value = emptyList()
        }
    }

    fun loginWithSavedUser(user: User) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoggingIn = true, error = null)

            try {
                Timber.d("Attempting 1-tap login for saved user: ${user.name}")

                val token = securePreferencesRepository.getServerUserToken(user.serverId, user.id)

                if (token != null) {
                    val server = databaseRepository.getServer(user.serverId)
                    if (server == null) {
                        _uiState.value =
                            _uiState.value.copy(
                                isLoggingIn = false,
                                error = context.getString(R.string.error_server_not_found_login),
                            )
                        Timber.w(
                            "Server ${user.serverId} not found in database for user ${user.name}",
                        )
                        return@launch
                    }

                    val account =
                        SwitchingAccount(
                            serverId = user.serverId,
                            userId = user.id,
                            name = user.name,
                            serverName = server.name,
                            pictureUrl =
                                userPictureUrl(_serverUrl.value, user.id, user.primaryImageTag),
                        )
                    val result =
                        accountSwitchManager.signIn(account) { beforeCommit ->
                            sessionManager.startSession(
                                serverUrl = server.address,
                                serverId = user.serverId,
                                userId = user.id,
                                accessToken = token,
                                beforeCommit = beforeCommit,
                            )
                        }

                    if (result.isSuccess) {
                        discoveryJob?.cancel()
                        _uiState.value =
                            _uiState.value.copy(
                                isLoggingIn = false,
                                isLoggedIn = true,
                                password = "",
                            )
                        Timber.d("Successfully logged in with saved user: ${user.name}")
                    } else {
                        _uiState.value =
                            _uiState.value.copy(
                                isLoggingIn = false,
                                error =
                                    "Failed to start session: ${result.exceptionOrNull()?.message}",
                            )
                        Timber.e(
                            result.exceptionOrNull(),
                            "Failed to start session for user: ${user.name}",
                        )
                    }
                } else {
                    _uiState.value =
                        _uiState.value.copy(
                            isLoggingIn = false,
                            error = context.getString(R.string.error_session_expired_login),
                        )
                    Timber.w("No saved token found for user: ${user.name}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        isLoggingIn = false,
                        error =
                            context.getString(
                                R.string.error_login_failed_fmt,
                                e.message ?: context.getString(R.string.error_unknown),
                            ),
                    )
                Timber.e(e, "1-tap login failed for user: ${user.name}")
            }
        }
    }

    fun showAddNewServer() {
        _uiState.value = _uiState.value.copy(showAddServerInput = true, selectedServer = null)
        clearServerConnection()
    }

    fun login() {
        val currentState = _uiState.value

        if (currentState.username.isBlank()) {
            _uiState.value =
                currentState.copy(error = context.getString(R.string.error_username_required))
            return
        }

        viewModelScope.launch {
            _uiState.value = currentState.copy(isLoggingIn = true, error = null)

            try {
                val result =
                    authRepository.authenticateByName(
                        serverUrl = _connectedServerUrl.value,
                        username = currentState.username,
                        password = currentState.password,
                    )

                when (result) {
                    is AuthRepository.AuthResult.Success -> {
                        val sdkAuthResult = result.authResult

                        val token = sdkAuthResult.accessToken
                        val userId = sdkAuthResult.user?.id
                        val serverId =
                            sdkAuthResult.serverId
                                ?: _savedServers.value.find { it.address == _serverUrl.value }?.id
                                ?: ""

                        if (token != null && userId != null) {
                            val sessionResult =
                                startNewSession(sdkAuthResult.user, serverId, userId, token)

                            if (sessionResult.isSuccess) {
                                discoveryJob?.cancel()
                                _uiState.value =
                                    _uiState.value.copy(
                                        isLoggingIn = false,
                                        isLoggedIn = true,
                                        password = "",
                                    )
                                Timber.d("Successfully logged in user: ${currentState.username}")
                            } else {
                                _uiState.value =
                                    _uiState.value.copy(
                                        isLoggingIn = false,
                                        error =
                                            "Session start failed: ${sessionResult.exceptionOrNull()?.message}",
                                    )
                            }
                        } else {
                            _uiState.value =
                                _uiState.value.copy(
                                    isLoggingIn = false,
                                    error = context.getString(R.string.error_login_no_token),
                                )
                        }
                    }

                    is AuthRepository.AuthResult.Error -> {
                        _uiState.value =
                            _uiState.value.copy(isLoggingIn = false, error = result.message)
                        Timber.e("Login failed: ${result.message}")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        isLoggingIn = false,
                        error =
                            context.getString(
                                R.string.error_login_failed_fmt,
                                e.message ?: context.getString(R.string.error_unknown),
                            ),
                    )
                Timber.e(e, "Login failed for user: ${currentState.username}")
            }
        }
    }

    private suspend fun startNewSession(
        user: UserDto?,
        serverId: String,
        userId: UUID,
        accessToken: String,
    ): Result<Unit> {
        val serverUrl = _connectedServerUrl.value
        val account =
            SwitchingAccount(
                serverId = serverId,
                userId = userId,
                name = user?.name.orEmpty(),
                serverName = databaseRepository.getServer(serverId)?.name,
                pictureUrl = userPictureUrl(serverUrl, userId, user?.primaryImageTag),
            )
        return accountSwitchManager.signIn(account) { beforeCommit ->
            sessionManager.startSession(
                serverUrl = serverUrl,
                serverId = serverId,
                userId = userId,
                accessToken = accessToken,
                urlPreValidated = true,
                beforeCommit = beforeCommit,
            )
        }
    }

    fun startQuickConnect() {
        quickConnectJob?.cancel()
        quickConnectJob = viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(isLoggingIn = true, quickConnectCode = null, error = null)

            try {
                val quickConnectState =
                    authRepository.initiateQuickConnect(_connectedServerUrl.value)

                if (quickConnectState != null) {
                    _uiState.value =
                        _uiState.value.copy(
                            isLoggingIn = false,
                            quickConnectCode = quickConnectState.code,
                            quickConnectSecret = quickConnectState.secret,
                        )

                    pollQuickConnectStatus(quickConnectState.secret)
                } else {
                    _uiState.value =
                        _uiState.value.copy(
                            isLoggingIn = false,
                            error = context.getString(R.string.error_quick_connect_start),
                        )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        isLoggingIn = false,
                        error = context.getString(R.string.error_quick_connect_failed),
                    )
                Timber.e(e, "Failed to start QuickConnect")
            }
        }
    }

    fun keepQuickConnectReady() {
        if (quickConnectJob?.isActive == true) return
        quickConnectJob = viewModelScope.launch {
            try {
                renewQuickConnectUntilSignedIn()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Quick Connect stopped")
            }
            _uiState.update { it.copy(quickConnectCode = null, quickConnectSecret = null) }
        }
    }

    private suspend fun renewQuickConnectUntilSignedIn() {
        var failedAttempts = 0
        while (failedAttempts < QUICK_CONNECT_ATTEMPTS) {
            val request = authRepository.initiateQuickConnect(_connectedServerUrl.value)
            if (request == null) {
                failedAttempts++
                delay(QUICK_CONNECT_CHECK_INTERVAL)
                continue
            }
            failedAttempts = 0
            _uiState.update {
                it.copy(quickConnectCode = request.code, quickConnectSecret = request.secret)
            }
            if (
                awaitQuickConnectApproval(request.secret) && signInWithQuickConnect(request.secret)
            ) {
                return
            }
        }
    }

    fun stopQuickConnect() {
        quickConnectJob?.cancel()
        _uiState.update { it.copy(quickConnectCode = null, quickConnectSecret = null) }
    }

    private suspend fun awaitQuickConnectApproval(secret: String): Boolean {
        var missedChecks = 0
        repeat(QUICK_CONNECT_CHECKS) {
            delay(QUICK_CONNECT_CHECK_INTERVAL)
            val state = authRepository.getQuickConnectState(_connectedServerUrl.value, secret)
            if (state?.authenticated == true) return true
            missedChecks = if (state == null) missedChecks + 1 else 0
            if (missedChecks >= QUICK_CONNECT_ATTEMPTS) return false
        }
        return false
    }

    private suspend fun signInWithQuickConnect(secret: String): Boolean {
        when (
            val result =
                authRepository.authenticateWithQuickConnect(_connectedServerUrl.value, secret)
        ) {
            is AuthRepository.AuthResult.Success -> {
                val sdkAuthResult = result.authResult

                val token = sdkAuthResult.accessToken
                val userId = sdkAuthResult.user?.id
                val serverId =
                    sdkAuthResult.serverId
                        ?: _savedServers.value.find { it.address == _serverUrl.value }?.id
                        ?: ""

                if (token == null || userId == null) {
                    _uiState.value =
                        _uiState.value.copy(
                            isLoggingIn = false,
                            error = "QuickConnect succeeded but user ID or token was missing.",
                        )
                    return false
                }

                val sessionResult = startNewSession(sdkAuthResult.user, serverId, userId, token)

                if (sessionResult.isFailure) {
                    _uiState.value =
                        _uiState.value.copy(
                            isLoggingIn = false,
                            error =
                                "Session start failed: ${sessionResult.exceptionOrNull()?.message}",
                        )
                    return false
                }

                discoveryJob?.cancel()
                _uiState.value =
                    _uiState.value.copy(
                        isLoggingIn = false,
                        isLoggedIn = true,
                        password = "",
                        quickConnectCode = null,
                        quickConnectSecret = null,
                    )
                Timber.d("Successfully authenticated with QuickConnect")
                return true
            }

            is AuthRepository.AuthResult.Error -> {
                Timber.w("QuickConnect authentication failed: ${result.message}")
                _uiState.value =
                    _uiState.value.copy(
                        isLoggingIn = false,
                        error = context.getString(R.string.error_quick_connect_failed),
                        quickConnectCode = null,
                        quickConnectSecret = null,
                    )
                return false
            }
        }
    }

    private suspend fun pollQuickConnectStatus(secret: String) {
        try {
            repeat(120) {
                delay(1.seconds)

                val state = authRepository.getQuickConnectState(_connectedServerUrl.value, secret)
                if (state?.authenticated == true) {
                    signInWithQuickConnect(secret)
                    return
                }
            }

            _uiState.value =
                _uiState.value.copy(
                    isLoggingIn = false,
                    error = context.getString(R.string.error_quick_connect_timed_out),
                    quickConnectCode = null,
                    quickConnectSecret = null,
                )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.value =
                _uiState.value.copy(
                    isLoggingIn = false,
                    error = context.getString(R.string.error_quick_connect_failed),
                    quickConnectCode = null,
                    quickConnectSecret = null,
                )
            Timber.e(e, "QuickConnect polling failed")
        }
    }

    fun cancelAddServer() {
        _uiState.update { it.copy(showAddServerInput = false, error = null, isConnecting = false) }
        _serverUrl.value = ""
        clearServerConnection()
    }

    fun cancelQuickConnect() {
        quickConnectJob?.cancel()
        _uiState.value =
            _uiState.value.copy(
                isLoggingIn = false,
                quickConnectCode = null,
                quickConnectSecret = null,
                error = null,
            )
    }

    fun onLocalNetworkPermissionGranted() {
        localNetworkPermission.refresh()
        _uiState.value = _uiState.value.copy(needsLocalNetworkPermission = false)
        discoverServers()
    }

    fun recheckLocalNetworkPermission() {
        if (_uiState.value.needsLocalNetworkPermission && localNetworkPermission.isSatisfied()) {
            onLocalNetworkPermissionGranted()
        }
    }

    fun discoverServers() {
        discoveryJob?.cancel()
        if (!localNetworkPermission.isSatisfied()) {
            _uiState.value =
                _uiState.value.copy(
                    isDiscovering = false,
                    discoveredServers = emptyList(),
                    needsLocalNetworkPermission = true,
                )
            return
        }
        discoveryJob = viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    isDiscovering = true,
                    error = null,
                    discoveredServers = emptyList(),
                    needsLocalNetworkPermission = false,
                )

            try {
                jellyfinRepository.discoverServersFlow().collect { servers ->
                    _uiState.value =
                        _uiState.value.copy(
                            discoveredServers = servers,
                            isDiscovering = servers.isEmpty(),
                        )
                    Timber.d("Updated UI with ${servers.size} discovered servers")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isDiscovering = false, error = null)
                Timber.e(e, "Server discovery failed")
            } finally {
                _uiState.value =
                    _uiState.value.copy(
                        isDiscovering = false,
                        needsLocalNetworkPermission =
                            _uiState.value.discoveredServers.isEmpty() &&
                                !localNetworkPermission.isSatisfied(),
                    )
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    private companion object {
        const val QUICK_CONNECT_ATTEMPTS = 3
        const val QUICK_CONNECT_CHECKS = 270
        val QUICK_CONNECT_CHECK_INTERVAL = 2.seconds
    }
}

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val selectedUser: User? = null,
    val selectedServer: Server? = null,
    val connectedServerId: String? = null,
    val showAddServerInput: Boolean = false,
    val isLoggingIn: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isConnecting: Boolean = false,
    val isConnectedToServer: Boolean = false,
    val isDiscovering: Boolean = false,
    val discoveredServers: List<Server> = emptyList(),
    val needsLocalNetworkPermission: Boolean = false,
    val error: String? = null,
    val serverUrlError: String? = null,
    val quickConnectCode: String? = null,
    val quickConnectSecret: String? = null,
)

data class LoginState(
    val uiState: LoginUiState,
    val serverUrl: String,
    val publicUsers: List<User>,
    val hasServerUrl: Boolean,
    val isConnectedToServer: Boolean,
)
