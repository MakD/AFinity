package com.makd.afinity.data.manager

import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.di.ApplicationScope
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber

data class SwitchingAccount(
    val serverId: String,
    val userId: UUID,
    val name: String,
    val serverName: String?,
    val pictureUrl: String?,
) {
    val key: String
        get() = accountKey(serverId, userId)
}

fun accountKey(serverId: String, userId: UUID): String = "${serverId}_$userId"

enum class AccountSwitchPhase {
    CHANGING,
    LOADED,
    FAILED,
}

class AccountSwitch internal constructor(val account: SwitchingAccount, val isSignIn: Boolean) {
    private val screenLeft = CompletableDeferred<Unit>()
    private val _phase = MutableStateFlow(AccountSwitchPhase.CHANGING)
    val phase: StateFlow<AccountSwitchPhase> = _phase.asStateFlow()

    fun onScreenLeft() {
        screenLeft.complete(Unit)
    }

    internal suspend fun awaitScreenLeft() = screenLeft.await()

    internal fun moveTo(phase: AccountSwitchPhase) {
        _phase.value = phase
    }
}

@Singleton
class AccountSwitchManager
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val appDataRepository: AppDataRepository,
    private val preferencesRepository: PreferencesRepository,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val _current = MutableStateFlow<AccountSwitch?>(null)
    val current: StateFlow<AccountSwitch?> = _current.asStateFlow()

    fun switchTo(account: SwitchingAccount) {
        val switch = begin(account, isSignIn = false) ?: return
        scope.launch {
            change(switch) { beforeCommit ->
                sessionManager.switchUser(account.serverId, account.userId, beforeCommit)
            }
        }
    }

    suspend fun signIn(
        account: SwitchingAccount,
        start: suspend (beforeCommit: suspend () -> Unit) -> Result<Unit>,
    ): Result<Unit> {
        val opensHome = preferencesRepository.getOnboardingFirstRunDone()
        val switch = if (opensHome) begin(account, isSignIn = true) else null
        if (switch == null) return start {}
        return scope.async { change(switch, start) }.await()
    }

    fun finish(switch: AccountSwitch) {
        _current.compareAndSet(switch, null)
    }

    private fun begin(account: SwitchingAccount, isSignIn: Boolean): AccountSwitch? {
        val switch = AccountSwitch(account, isSignIn)
        return switch.takeIf { _current.compareAndSet(null, it) }
    }

    private suspend fun change(
        switch: AccountSwitch,
        start: suspend (beforeCommit: suspend () -> Unit) -> Result<Unit>,
    ): Result<Unit> {
        var outcome: Result<Unit>? = null
        try {
            outcome = start(switch::awaitScreenLeft)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            outcome = Result.failure(e)
        } finally {
            if (outcome == null) switch.moveTo(AccountSwitchPhase.FAILED)
        }
        val result = outcome
        result
            .onSuccess {
                scope.launch {
                    appDataRepository.loadedAccountKey.first { it == switch.account.key }
                    switch.moveTo(AccountSwitchPhase.LOADED)
                }
            }
            .onFailure { error ->
                Timber.e(error, "Failed to switch account")
                switch.moveTo(AccountSwitchPhase.FAILED)
            }
        return result
    }
}
