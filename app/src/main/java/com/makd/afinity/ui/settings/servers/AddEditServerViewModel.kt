package com.makd.afinity.ui.settings.servers

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.server.Server
import com.makd.afinity.data.models.server.ServerAddress
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.server.JellyfinServerRepository
import com.makd.afinity.data.repository.server.ServerRepository
import com.makd.afinity.navigation.AddEditServerKey
import com.makd.afinity.util.LocalNetworkPermission
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

data class AddEditServerState(
    val serverId: String? = null,
    val serverUrl: String = "",
    val serverName: String = "",
    val isTestingConnection: Boolean = false,
    val connectionTestResult: ConnectionTestResult? = null,
    val isSaving: Boolean = false,
    val error: String? = null,
    val saveSuccess: Boolean = false,
    val duplicateServerDetected: Boolean = false,
    val duplicateServerName: String? = null,
    val needsLocalNetworkPermission: Boolean = false,
)

sealed class ConnectionTestResult {
    data class Success(val serverInfo: ServerInfo) : ConnectionTestResult()

    data class Error(val message: String) : ConnectionTestResult()
}

data class ServerInfo(val id: String, val name: String, val version: String, val address: String)

@HiltViewModel(assistedFactory = AddEditServerViewModel.Factory::class)
class AddEditServerViewModel
@AssistedInject
constructor(
    @param:ApplicationContext private val context: Context,
    private val serverRepository: ServerRepository,
    private val databaseRepository: DatabaseRepository,
    private val sessionManager: SessionManager,
    private val localNetworkPermission: LocalNetworkPermission,
    @param:Assisted private val navKey: AddEditServerKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AddEditServerKey): AddEditServerViewModel
    }

    private val serverId: String? = navKey.serverId

    fun onLocalNetworkPermissionGranted() {
        localNetworkPermission.refresh()
        _state.value =
            _state.value.copy(needsLocalNetworkPermission = false, connectionTestResult = null)
        testConnection()
    }

    private val _state = MutableStateFlow(AddEditServerState(serverId = serverId))
    val state: StateFlow<AddEditServerState> = _state.asStateFlow()

    init {
        serverId?.let { loadServer(it) }
    }

    private fun loadServer(serverId: String) {
        viewModelScope.launch {
            try {
                val server = databaseRepository.getServer(serverId)
                if (server != null) {
                    _state.value =
                        _state.value.copy(serverUrl = server.address, serverName = server.name)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error loading server")
                _state.value =
                    _state.value.copy(
                        error = context.getString(R.string.error_load_server_failed_fmt, e.message),
                    )
            }
        }
    }

    fun updateServerUrl(url: String) {
        _state.value =
            _state.value.copy(
                serverUrl = url,
                connectionTestResult = null,
                needsLocalNetworkPermission = false,
            )
    }

    fun updateServerName(name: String) {
        _state.value = _state.value.copy(serverName = name)
    }

    fun testConnection() {
        val url = _state.value.serverUrl.trim()
        if (url.isBlank()) {
            _state.value =
                _state.value.copy(
                    connectionTestResult =
                        ConnectionTestResult.Error(
                            context.getString(R.string.error_enter_server_url),
                        ),
                )
            return
        }

        viewModelScope.launch {
            try {
                _state.value =
                    _state.value.copy(
                        isTestingConnection = true,
                        connectionTestResult = null,
                        error = null,
                    )

                when (val result = serverRepository.testServerConnection(url)) {
                    is JellyfinServerRepository.ServerConnectionResult.Success -> {
                        val serverInfo =
                            ServerInfo(
                                id = result.server.id,
                                name = result.server.name,
                                version = result.version,
                                address = result.serverAddress,
                            )

                        val currentName = _state.value.serverName
                        _state.value =
                            _state.value.copy(
                                isTestingConnection = false,
                                serverUrl = result.serverAddress,
                                connectionTestResult = ConnectionTestResult.Success(serverInfo),
                                serverName = currentName.ifBlank { serverInfo.name },
                            )
                    }

                    is JellyfinServerRepository.ServerConnectionResult.Error -> {
                        _state.value =
                            _state.value.copy(
                                isTestingConnection = false,
                                connectionTestResult = ConnectionTestResult.Error(result.message),
                            )
                    }

                    JellyfinServerRepository.ServerConnectionResult
                        .LocalNetworkPermissionRequired -> {
                        _state.value =
                            _state.value.copy(
                                isTestingConnection = false,
                                connectionTestResult =
                                    ConnectionTestResult.Error(
                                        context.getString(R.string.local_network_permission_needed),
                                    ),
                                needsLocalNetworkPermission = true,
                            )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error testing connection")
                _state.value =
                    _state.value.copy(
                        isTestingConnection = false,
                        connectionTestResult =
                            ConnectionTestResult.Error(
                                context.getString(
                                    R.string.error_connection_test_failed_fmt,
                                    e.message ?: context.getString(R.string.error_unknown),
                                ),
                            ),
                    )
            }
        }
    }

    fun saveServer() {
        val currentState = _state.value
        val url = currentState.serverUrl.trim()
        val name = currentState.serverName.trim()

        if (url.isBlank()) {
            _state.value = _state.value.copy(error = context.getString(R.string.error_url_required))
            return
        }

        val testResult = currentState.connectionTestResult
        if (testResult !is ConnectionTestResult.Success) {
            _state.value =
                _state.value.copy(error = context.getString(R.string.error_test_connection_first))
            return
        }

        viewModelScope.launch {
            try {
                _state.value = _state.value.copy(isSaving = true, error = null)

                val serverInfo = testResult.serverInfo

                if (currentState.serverId != null) {
                    val existingServer = databaseRepository.getServer(currentState.serverId)
                    if (existingServer != null && existingServer.address != url) {
                        val oldAddressExists =
                            databaseRepository.getServerAddressByUrl(
                                currentState.serverId,
                                existingServer.address,
                            )
                        if (oldAddressExists == null) {
                            databaseRepository.insertServerAddress(
                                ServerAddress(
                                    id = UUID.randomUUID(),
                                    serverId = currentState.serverId,
                                    address = existingServer.address,
                                ),
                            )
                        }
                    }
                    val server =
                        Server(
                            id = currentState.serverId,
                            name = name.ifBlank { serverInfo.name },
                            version = serverInfo.version,
                            address = url,
                        )
                    databaseRepository.updateServer(server)
                    sessionManager.updateSessionServer(server)
                    Timber.d("Server updated: ${server.name}")
                } else {
                    val existingServer = databaseRepository.getServer(serverInfo.id)
                    if (existingServer != null) {
                        val addressExists =
                            databaseRepository.getServerAddressByUrl(serverInfo.id, url)
                        if (addressExists != null) {
                            _state.value =
                                _state.value.copy(
                                    isSaving = false,
                                    error = context.getString(R.string.address_already_saved),
                                )
                            return@launch
                        }
                        databaseRepository.insertServerAddress(
                            ServerAddress(
                                id = UUID.randomUUID(),
                                serverId = serverInfo.id,
                                address = url,
                            ),
                        )
                        Timber.d("Alternate address added to server: ${existingServer.name}")
                        _state.value =
                            _state.value.copy(
                                isSaving = false,
                                saveSuccess = true,
                                duplicateServerDetected = true,
                                duplicateServerName = existingServer.name,
                            )
                        return@launch
                    } else {
                        val server =
                            Server(
                                id = serverInfo.id,
                                name = name.ifBlank { serverInfo.name },
                                version = serverInfo.version,
                                address = url,
                            )
                        databaseRepository.insertServer(server)
                        databaseRepository.insertServerAddress(
                            ServerAddress(
                                id = UUID.randomUUID(),
                                serverId = serverInfo.id,
                                address = url,
                            ),
                        )
                        sessionManager.updateSessionServer(server)
                        Timber.d("Server saved: ${server.name}")
                    }
                }

                _state.value = _state.value.copy(isSaving = false, saveSuccess = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error saving server")
                _state.value =
                    _state.value.copy(
                        isSaving = false,
                        error = context.getString(R.string.error_save_server_failed_fmt, e.message),
                    )
            }
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }
}
