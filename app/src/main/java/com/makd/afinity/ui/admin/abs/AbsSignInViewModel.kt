package com.makd.afinity.ui.admin.abs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsSignInSettings
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.ui.components.richtext.RichText
import com.makd.afinity.ui.components.richtext.richTextFromHtml
import com.makd.afinity.ui.components.richtext.toHtml
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

data class AbsSignInForm(val allowsPassword: Boolean, val message: RichText) {
    val messageHtml: String
        get() = if (message.isBlank) "" else message.toHtml()

    fun updatedFrom(
        saved: AbsSignInForm,
        latest: AbsSignInForm,
        allowsOpenId: Boolean,
    ): AbsSignInForm =
        AbsSignInForm(
            allowsPassword =
                if (allowsPassword == saved.allowsPassword || !allowsOpenId) latest.allowsPassword
                else allowsPassword,
            message = if (message == saved.message) latest.message else message,
        )
}

internal fun AbsSignInSettings.toForm(): AbsSignInForm =
    AbsSignInForm(allowsPassword = allowsPassword, message = richTextFromHtml(message))

data class AbsSignInState(
    val settings: AbsSignInSettings? = null,
    val saved: AbsSignInForm? = null,
    val form: AbsSignInForm? = null,
    val messageLoadCount: Int = 0,
    val failed: Boolean = false,
    val isSaving: Boolean = false,
    val message: AbsCommandError? = null,
) {
    val isDirty: Boolean
        get() = form != saved

    val turnsPasswordOff: Boolean
        get() = saved?.allowsPassword == true && form?.allowsPassword == false

    fun withLatest(latest: AbsSignInSettings): AbsSignInState {
        val latestForm = latest.toForm()
        val newForm =
            if (form == null || saved == null) latestForm
            else form.updatedFrom(saved, latestForm, latest.allowsOpenId)
        return copy(
            settings = latest,
            saved = latestForm,
            form = newForm,
            messageLoadCount =
                if (newForm.message == form?.message) messageLoadCount else messageLoadCount + 1,
            failed = false,
        )
    }
}

@HiltViewModel
class AbsSignInViewModel @Inject constructor(private val adminRepository: AbsAdminRepository) :
    ViewModel() {

    private var fetchJob: Job? = null

    var state by mutableStateOf(AbsSignInState())
        private set

    val hasLinkedAdmin: StateFlow<Boolean?> =
        adminRepository.users
            .map { result ->
                result?.getOrNull()?.any { it.isActive && it.isAdmin && it.hasOpenIDLink }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    init {
        fetch()
        viewModelScope.launch { adminRepository.serverResyncs.collect { fetch() } }
    }

    fun retry() {
        state = state.copy(failed = false)
        fetch()
    }

    fun setAllowsPassword(allowsPassword: Boolean) {
        val form = state.form ?: return
        if (!state.isSaving) {
            state = state.copy(form = form.copy(allowsPassword = allowsPassword))
        }
    }

    fun setMessage(message: RichText) {
        val form = state.form ?: return
        state = state.copy(form = form.copy(message = message))
    }

    fun consumeMessage() {
        state = state.copy(message = null)
    }

    fun save() {
        val from = state.saved ?: return
        val to = state.form ?: return
        if (state.isSaving || from == to) return
        state = state.copy(isSaving = true)
        viewModelScope.launch {
            val error =
                adminRepository
                    .updateSignInSettings(
                        allowsPassword = to.allowsPassword.takeIf { it != from.allowsPassword },
                        message = to.messageHtml.takeIf { to.message != from.message },
                    )
                    .exceptionOrNull()
            state =
                state.copy(
                    saved = if (error == null) to else state.saved,
                    isSaving = false,
                    message = error?.toCommandError(R.string.abs_notifications_save_failed),
                )
            fetch()
        }
    }

    private fun fetch() {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            adminRepository
                .getSignInSettings()
                .onSuccess { state = state.withLatest(it) }
                .onFailure { state = state.copy(failed = state.form == null) }
        }
    }
}
