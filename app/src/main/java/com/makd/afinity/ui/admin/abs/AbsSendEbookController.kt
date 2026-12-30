package com.makd.afinity.ui.admin.abs

import com.makd.afinity.R
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.models.audiobookshelf.AbsEreader
import com.makd.afinity.data.models.audiobookshelf.AbsUnconfirmedException
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

data class AbsSendEbookUiState(
    val ereaders: List<AbsEreader> = emptyList(),
    val ownNames: Set<String> = emptySet(),
    val canManageOwn: Boolean = false,
    val isAvailable: Boolean = false,
    val isOpen: Boolean = false,
    val picked: AbsEreader? = null,
    val isSending: Boolean = false,
    val error: AbsCommandError? = null,
    val message: AbsCommandError? = null,
)

private data class SendWork(
    val isOpen: Boolean = false,
    val pickedName: String? = null,
    val isSending: Boolean = false,
    val error: AbsCommandError? = null,
    val message: AbsCommandError? = null,
)

class AbsSendEbookController
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    offlineModeManager: OfflineModeManager,
    @param:Assisted private val scope: CoroutineScope,
    @param:Assisted private val itemId: String,
) {

    @AssistedFactory
    interface Factory {
        fun create(scope: CoroutineScope, itemId: String): AbsSendEbookController
    }

    private val work = MutableStateFlow(SendWork())

    val state: StateFlow<AbsSendEbookUiState> =
        combine(
                work,
                audiobookshelfRepository.currentAccount,
                offlineModeManager.isOffline,
            ) { current, account, isOffline ->
                val ereaders = account?.ereaders.orEmpty()
                val canManageOwn = account?.canManageOwnEreaders == true
                AbsSendEbookUiState(
                    ereaders = ereaders,
                    ownNames =
                        if (canManageOwn) {
                            account?.ownEreaders.orEmpty().map { it.name }.toSet()
                        } else {
                            emptySet()
                        },
                    canManageOwn = canManageOwn,
                    isAvailable = !isOffline && (ereaders.isNotEmpty() || canManageOwn),
                    isOpen = current.isOpen,
                    picked =
                        ereaders.firstOrNull { it.name == current.pickedName }
                            ?: ereaders.firstOrNull(),
                    isSending = current.isSending,
                    error = current.error,
                    message = current.message,
                )
            }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AbsSendEbookUiState())

    val editor =
        AbsEreaderEditor(
            scope = scope,
            saveEreader = { replacedName, ereader ->
                adminRepository
                    .saveOwnEreader(replacedName, ereader.name, ereader.email)
                    .onSuccess { pick(ereader.name) }
            },
            removeEreader = adminRepository::removeOwnEreader,
        )

    fun show() {
        work.update { it.copy(isOpen = true, error = null) }
        scope.launch { audiobookshelfRepository.refreshCurrentAccount() }
    }

    fun dismiss() = work.update { it.copy(isOpen = false, error = null) }

    fun pick(ereaderName: String) = work.update { it.copy(pickedName = ereaderName) }

    fun send(ereaderName: String) {
        if (work.value.isSending) return
        work.update { it.copy(isSending = true, pickedName = ereaderName, error = null) }
        scope.launch {
            val error = adminRepository.sendEbook(itemId, ereaderName).exceptionOrNull()
            work.update {
                when {
                    error == null -> it.finished(AbsCommandError(R.string.abs_send_ebook_sent))
                    error is AbsUnconfirmedException ->
                        it.finished(AbsCommandError(R.string.abs_email_no_answer))
                    else -> {
                        val failure = error.toCommandError(R.string.abs_send_ebook_failed)
                        if (it.isOpen) it.copy(isSending = false, error = failure)
                        else it.finished(failure)
                    }
                }
            }
        }
    }

    fun consumeMessage() = work.update { it.copy(message = null) }
}

private fun SendWork.finished(message: AbsCommandError): SendWork =
    copy(isOpen = false, isSending = false, error = null, message = message)
