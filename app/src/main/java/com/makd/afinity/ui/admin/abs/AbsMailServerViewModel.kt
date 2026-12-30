package com.makd.afinity.ui.admin.abs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_DEFAULT_MAIL_PORT
import com.makd.afinity.data.models.audiobookshelf.AbsMailServer
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

private const val MAX_PORT = 65_535

data class AbsMailServerForm(
    val host: String,
    val port: String,
    val isSecure: Boolean,
    val refusesUntrusted: Boolean,
    val username: String,
    val password: String,
    val fromAddress: String,
    val testAddress: String,
) {
    private val portNumber: Int?
        get() = if (port.isEmpty()) ABS_DEFAULT_MAIL_PORT else port.toIntOrNull()

    val isPortValid: Boolean
        get() = portNumber in 1..MAX_PORT

    fun toMailServer(): AbsMailServer =
        AbsMailServer(
            host = host.trim(),
            port = portNumber ?: 0,
            isSecure = isSecure,
            refusesUntrusted = refusesUntrusted,
            username = username.trim(),
            password = password,
            fromAddress = fromAddress.trim(),
            testAddress = testAddress.trim(),
        )

    fun updatedFrom(saved: AbsMailServerForm, latest: AbsMailServerForm): AbsMailServerForm =
        AbsMailServerForm(
            host = if (host == saved.host) latest.host else host,
            port = if (port == saved.port) latest.port else port,
            isSecure = if (isSecure == saved.isSecure) latest.isSecure else isSecure,
            refusesUntrusted =
                if (refusesUntrusted == saved.refusesUntrusted) latest.refusesUntrusted
                else refusesUntrusted,
            username = if (username == saved.username) latest.username else username,
            password = if (password == saved.password) latest.password else password,
            fromAddress = if (fromAddress == saved.fromAddress) latest.fromAddress else fromAddress,
            testAddress = if (testAddress == saved.testAddress) latest.testAddress else testAddress,
        )

    override fun toString(): String = "AbsMailServerForm(port=$port)"
}

private fun AbsMailServer.toForm(): AbsMailServerForm =
    AbsMailServerForm(
        host = host,
        port = port.toString(),
        isSecure = isSecure,
        refusesUntrusted = refusesUntrusted,
        username = username,
        password = password,
        fromAddress = fromAddress,
        testAddress = testAddress,
    )

data class AbsMailServerState(
    val saved: AbsMailServer? = null,
    val form: AbsMailServerForm? = null,
    val failed: Boolean = false,
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
    val message: AbsCommandError? = null,
) {
    val isDirty: Boolean
        get() = !isDone && form?.toMailServer() != saved?.toForm()?.toMailServer()

    val canSave: Boolean
        get() = isDirty && !isSaving && form?.isPortValid == true
}

@HiltViewModel
class AbsMailServerViewModel @Inject constructor(private val adminRepository: AbsAdminRepository) :
    ViewModel() {

    private var fetchJob: Job? = null

    var state by mutableStateOf(AbsMailServerState())
        private set

    init {
        fetch()
        viewModelScope.launch {
            merge(adminRepository.serverResyncs, adminRepository.emailChanges).collect { fetch() }
        }
    }

    fun retry() {
        state = state.copy(failed = false)
        fetch()
    }

    fun edit(change: (AbsMailServerForm) -> AbsMailServerForm) {
        val form = state.form ?: return
        if (!state.isSaving) state = state.copy(form = change(form))
    }

    fun consumeMessage() {
        state = state.copy(message = null)
    }

    fun save() {
        val from = state.saved ?: return
        val to = state.form?.toMailServer() ?: return
        if (!state.canSave) return
        state = state.copy(isSaving = true)
        viewModelScope.launch {
            val error = adminRepository.updateMailServer(from = from, to = to).exceptionOrNull()
            state =
                state.copy(
                    isSaving = false,
                    isDone = error == null,
                    message = error?.toCommandError(R.string.abs_notifications_save_failed),
                )
        }
    }

    private fun fetch() {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            adminRepository
                .getEmailSettings()
                .onSuccess { show(it.mailServer) }
                .onFailure { state = state.copy(failed = state.form == null) }
        }
    }

    private fun show(latest: AbsMailServer) {
        if (state.isDone) return
        val form = state.form
        val saved = state.saved
        state =
            state.copy(
                saved = latest,
                form =
                    if (form == null || saved == null) latest.toForm()
                    else form.updatedFrom(saved.toForm(), latest.toForm()),
                failed = false,
            )
    }
}
