package com.makd.afinity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.repository.auth.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import timber.log.Timber

sealed class AuthenticationState {
    object Loading : AuthenticationState()

    object Authenticated : AuthenticationState()

    object NotAuthenticated : AuthenticationState()
}

@HiltViewModel
class AuthViewModel @Inject constructor(private val authRepository: AuthRepository) : ViewModel() {

    private val _authenticationState =
        MutableStateFlow<AuthenticationState>(
            if (authRepository.isAuthenticated.value && !authRepository.isSwitchingSession.value) {
                AuthenticationState.Authenticated
            } else {
                AuthenticationState.Loading
            },
        )
    val authenticationState: StateFlow<AuthenticationState> = _authenticationState.asStateFlow()

    init {
        checkAuthenticationState()

        observeAuthenticationChanges()
    }

    private fun checkAuthenticationState() {
        viewModelScope.launch {
            try {
                Timber.d("Checking authentication state...")

                when (val result = authRepository.ensureAuthenticationRestored()) {
                    is AuthRepository.RestoreResult.Success -> {
                        Timber.d("Authentication restored successfully")
                        _authenticationState.value = AuthenticationState.Authenticated
                    }
                    is AuthRepository.RestoreResult.Degraded -> {
                        Timber.w(
                            result.reason,
                            "Session restored in degraded state (server unreachable)",
                        )
                        _authenticationState.value = AuthenticationState.Authenticated
                    }
                    is AuthRepository.RestoreResult.Failed -> {
                        Timber.d("No valid saved authentication, user needs to login")
                        _authenticationState.value = AuthenticationState.NotAuthenticated
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error checking authentication state")
                _authenticationState.value = AuthenticationState.NotAuthenticated
            }
        }
    }

    private fun observeAuthenticationChanges() {
        viewModelScope.launch {
            combine(authRepository.isAuthenticated, authRepository.isSwitchingSession) {
                    isAuthenticated,
                    isSwitchingSession ->
                    isAuthenticated to isSwitchingSession
                }
                .collect { (isAuthenticated, isSwitchingSession) ->
                    if (isSwitchingSession) {
                        if (_authenticationState.value != AuthenticationState.Loading) {
                            Timber.d("Session switch started, showing loading state")
                            _authenticationState.value = AuthenticationState.Loading
                        }
                    } else if (
                        isAuthenticated &&
                            _authenticationState.value != AuthenticationState.Authenticated
                    ) {
                        Timber.d("User authenticated via auth repository")
                        _authenticationState.value = AuthenticationState.Authenticated
                    } else if (
                        !isAuthenticated &&
                            _authenticationState.value == AuthenticationState.Authenticated
                    ) {
                        Timber.d("User logged out via auth repository")
                        _authenticationState.value = AuthenticationState.NotAuthenticated
                    }
                }
        }
    }
}
