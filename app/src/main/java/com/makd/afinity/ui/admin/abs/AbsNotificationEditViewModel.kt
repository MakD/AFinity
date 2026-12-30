package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_TEST_EVENT
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationDraft
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationEvent
import com.makd.afinity.data.models.audiobookshelf.AbsNotificationsResponse
import com.makd.afinity.data.models.audiobookshelf.AbsTestResult
import com.makd.afinity.data.models.audiobookshelf.appriseServiceName
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsAdminNotificationKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

enum class AbsNotificationField {
    TITLE,
    MESSAGE,
}

enum class AbsNotificationWork {
    SAVING,
    TESTING,
    DELETING,
}

data class AbsNotificationForm(
    val eventName: String,
    val addresses: List<String>,
    val title: TextFieldValue,
    val message: TextFieldValue,
    val isEnabled: Boolean,
) {
    val services: List<String>
        get() = addresses.map(::appriseServiceName).filter { it.isNotEmpty() }.distinct()

    fun toDraft(): AbsNotificationDraft =
        AbsNotificationDraft(
            eventName = eventName,
            addresses = addresses,
            title = title.text.trim(),
            body = message.text.trim(),
            isEnabled = isEnabled,
        )

    override fun toString(): String = "AbsNotificationForm(eventName=$eventName)"
}

data class AbsNotificationEditState(
    val isNew: Boolean,
    val events: List<AbsNotificationEvent> = emptyList(),
    val hasServer: Boolean = false,
    val saved: AbsNotificationDraft? = null,
    val form: AbsNotificationForm? = null,
    val failed: Boolean = false,
    val work: AbsNotificationWork? = null,
    val isDone: Boolean = false,
    val message: AbsCommandError? = null,
) {
    val event: AbsNotificationEvent?
        get() = events.firstOrNull { it.name == form?.eventName }

    val isDirty: Boolean
        get() = form != null && form.toDraft() != saved?.trimmed()

    val canSave: Boolean
        get() = isDirty && form?.addresses?.isNotEmpty() == true

    val hasUnsavedChanges: Boolean
        get() =
            when {
                form == null || isDone -> false
                isNew ->
                    !form.isEnabled ||
                        form.addresses.isNotEmpty() ||
                        form.title.text != event?.defaults?.title.orEmpty() ||
                        form.message.text != event?.defaults?.body.orEmpty()
                else -> isDirty
            }

    @get:StringRes
    val testBlockedRes: Int?
        get() =
            when {
                isDirty -> R.string.abs_notifications_test_save_first
                form?.isEnabled != true -> R.string.abs_notifications_test_turned_off
                !hasServer -> R.string.abs_notifications_test_no_server
                else -> null
            }

    override fun toString(): String = "AbsNotificationEditState(isNew=$isNew, work=$work)"
}

@HiltViewModel(assistedFactory = AbsNotificationEditViewModel.Factory::class)
class AbsNotificationEditViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    @Assisted navKey: AbsAdminNotificationKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsAdminNotificationKey): AbsNotificationEditViewModel
    }

    private val notificationId = navKey.notificationId
    private var lastField = AbsNotificationField.MESSAGE
    private var fetchJob: Job? = null

    var state by mutableStateOf(AbsNotificationEditState(isNew = notificationId == null))
        private set

    init {
        fetch()
        viewModelScope.launch {
            merge(adminRepository.serverResyncs, adminRepository.notificationChanges).collect {
                fetch()
            }
        }
    }

    fun retry() {
        state = state.copy(failed = false)
        fetch()
    }

    fun setEvent(event: AbsNotificationEvent) = edit { form ->
        if (form.eventName == event.name) form
        else
            form.copy(
                eventName = event.name,
                title = event.defaults.title.toFieldValue(),
                message = event.defaults.body.toFieldValue(),
            )
    }

    fun setTitle(title: TextFieldValue) = edit { it.copy(title = title) }

    fun setMessage(message: TextFieldValue) = edit { it.copy(message = message) }

    fun setEnabled(isEnabled: Boolean) = edit { it.copy(isEnabled = isEnabled) }

    fun onFieldFocused(field: AbsNotificationField) {
        lastField = field
    }

    fun insertDetail(name: String) = edit { form ->
        val detail = "{{$name}}"
        when (lastField) {
            AbsNotificationField.TITLE -> form.copy(title = form.title.withInserted(detail))
            AbsNotificationField.MESSAGE -> form.copy(message = form.message.withInserted(detail))
        }
    }

    fun setAddress(current: String?, address: String) = edit { form ->
        form.copy(
            addresses =
                if (current == null) form.addresses + address
                else form.addresses.map { if (it == current) address else it },
        )
    }

    fun removeAddress(address: String) = edit { it.copy(addresses = it.addresses - address) }

    fun consumeMessage() {
        state = state.copy(message = null)
    }

    fun save() {
        val draft = state.form?.toDraft() ?: return
        if (!state.canSave) return
        work(AbsNotificationWork.SAVING) {
            val saved = state.saved
            val result =
                if (notificationId == null || saved == null) {
                    adminRepository.createNotification(draft)
                } else {
                    adminRepository.updateNotification(notificationId, from = saved, to = draft)
                }
            state =
                result.fold(
                    onSuccess = { state.copy(isDone = true) },
                    onFailure = {
                        state.copy(
                            message = it.toCommandError(R.string.abs_notifications_save_failed),
                        )
                    },
                )
        }
    }

    fun delete() {
        val id = notificationId ?: return
        work(AbsNotificationWork.DELETING) {
            state =
                adminRepository
                    .deleteNotification(id)
                    .fold(
                        onSuccess = { state.copy(isDone = true) },
                        onFailure = {
                            state.copy(
                                message =
                                    it.toCommandError(R.string.abs_notifications_delete_failed),
                            )
                        },
                    )
        }
    }

    fun sendTest() {
        val id = notificationId ?: return
        val isTestEvent = state.form?.eventName == ABS_TEST_EVENT
        test {
            if (isTestEvent) adminRepository.fireTestEvent(id, shouldFail = false)
            else adminRepository.testNotification(id)
        }
    }

    fun testFailedTry() {
        val id = notificationId ?: return
        test(refusedRes = R.string.abs_notifications_test_counted) {
            adminRepository.fireTestEvent(id, shouldFail = true)
        }
    }

    private fun test(
        @StringRes refusedRes: Int = R.string.abs_notifications_test_refused,
        send: suspend () -> Result<AbsTestResult>,
    ) {
        if (state.testBlockedRes != null) return
        work(AbsNotificationWork.TESTING) {
            val message =
                send()
                    .fold(
                        onSuccess = {
                            AbsCommandError(
                                when (it) {
                                    AbsTestResult.SENT -> R.string.abs_notifications_test_sent
                                    AbsTestResult.REFUSED -> refusedRes
                                    AbsTestResult.WAITING -> R.string.abs_notifications_test_waiting
                                },
                            )
                        },
                        onFailure = { it.toCommandError(R.string.abs_notifications_test_failed) },
                    )
            state = state.copy(message = message)
        }
    }

    private fun work(kind: AbsNotificationWork, block: suspend () -> Unit) {
        if (state.work != null) return
        state = state.copy(work = kind)
        viewModelScope.launch {
            try {
                block()
            } finally {
                state = state.copy(work = null)
            }
        }
    }

    private fun edit(change: (AbsNotificationForm) -> AbsNotificationForm) {
        val form = state.form ?: return
        if (state.work != AbsNotificationWork.SAVING) state = state.copy(form = change(form))
    }

    private fun fetch() {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            adminRepository.getNotifications().onSuccess(::show).onFailure {
                state = state.copy(failed = state.form == null)
            }
        }
    }

    private fun show(response: AbsNotificationsResponse) {
        if (state.isDone) return
        val events = response.data.events
        val latest =
            response.settings.notifications.firstOrNull { it.id == notificationId }?.toDraft()
        state =
            when {
                notificationId != null && latest == null -> state.copy(isDone = true)
                else ->
                    state.copy(
                        events = events,
                        hasServer = response.settings.isReady,
                        saved = latest,
                        form = formFor(latest, events),
                        failed = false,
                    )
            }
    }

    private fun formFor(
        latest: AbsNotificationDraft?,
        events: List<AbsNotificationEvent>,
    ): AbsNotificationForm {
        val form = state.form
        val saved = state.saved
        return when {
            latest == null -> form ?: newForm(events)
            form == null || saved == null -> latest.toForm()
            else -> form.updatedFrom(saved, latest)
        }
    }

    private fun newForm(events: List<AbsNotificationEvent>): AbsNotificationForm {
        val event = events.firstOrNull { it.name == ABS_TEST_EVENT } ?: events.firstOrNull()
        return AbsNotificationDraft(
                eventName = event?.name ?: ABS_TEST_EVENT,
                addresses = emptyList(),
                title = event?.defaults?.title.orEmpty(),
                body = event?.defaults?.body.orEmpty(),
                isEnabled = true,
            )
            .toForm()
    }
}

private fun AbsNotificationDraft.trimmed(): AbsNotificationDraft =
    copy(title = title.trim(), body = body.trim())

private fun AbsNotificationDraft.toForm(): AbsNotificationForm =
    AbsNotificationForm(
        eventName = eventName,
        addresses = addresses,
        title = title.toFieldValue(),
        message = body.toFieldValue(),
        isEnabled = isEnabled,
    )

private fun AbsNotificationForm.updatedFrom(
    saved: AbsNotificationDraft,
    latest: AbsNotificationDraft,
): AbsNotificationForm =
    copy(
        eventName = if (eventName == saved.eventName) latest.eventName else eventName,
        addresses = if (addresses == saved.addresses) latest.addresses else addresses,
        title = title.updatedFrom(saved.title, latest.title),
        message = message.updatedFrom(saved.body, latest.body),
        isEnabled = if (isEnabled == saved.isEnabled) latest.isEnabled else isEnabled,
    )

private fun TextFieldValue.updatedFrom(saved: String, latest: String): TextFieldValue =
    if (text == saved && saved != latest) latest.toFieldValue() else this

private fun String.toFieldValue(): TextFieldValue = TextFieldValue(this, TextRange(length))

internal fun TextFieldValue.withInserted(insert: String): TextFieldValue =
    TextFieldValue(
        text = text.replaceRange(selection.min, selection.max, insert),
        selection = TextRange(selection.min + insert.length),
    )
