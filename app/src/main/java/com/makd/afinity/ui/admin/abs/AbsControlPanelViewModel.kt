package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.AbsBackupJob
import com.makd.afinity.data.models.audiobookshelf.AbsServerTotals
import com.makd.afinity.data.models.audiobookshelf.AbsSession
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.data.repository.AudiobookshelfAccount
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AbsControlPanelViewModel
@Inject
constructor(
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val adminRepository: AbsAdminRepository,
) : ViewModel() {

    private val totalsRequests = MutableStateFlow(0)

    private val _stoppingTaskIds = MutableStateFlow<Set<String>>(emptySet())
    val stoppingTaskIds: StateFlow<Set<String>> = _stoppingTaskIds.asStateFlow()

    private val _commandError = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val commandError: SharedFlow<Unit> = _commandError.asSharedFlow()

    val account: StateFlow<AudiobookshelfAccount?> = audiobookshelfRepository.currentAccount

    val backupJob: StateFlow<AbsBackupJob?> = adminRepository.backupJob

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    val sessions: StateFlow<List<AbsSession>?> =
        adminRepository.openSessions
            .map { it?.getOrNull()?.withoutSharedLinks() }
            .whileSubscribed(
                adminRepository.openSessions.value?.getOrNull()?.withoutSharedLinks(),
            )

    val tasks: StateFlow<List<AbsTask>> =
        adminRepository.tasks
            .map { result -> result?.getOrNull().orEmpty().sortedForDisplay() }
            .whileSubscribed(
                adminRepository.tasks.value?.getOrNull().orEmpty().sortedForDisplay(),
            )

    val userCount: StateFlow<Int?> =
        adminRepository.users
            .map { it?.getOrNull()?.size }
            .whileSubscribed(adminRepository.users.value?.getOrNull()?.size)

    val libraryCount: StateFlow<Int?> =
        adminRepository.libraries
            .map { it?.getOrNull()?.size }
            .whileSubscribed(adminRepository.libraries.value?.getOrNull()?.size)

    val sessionsFailed: StateFlow<Boolean> =
        adminRepository.openSessions.map { it?.isFailure == true }.whileSubscribed(false)

    val tasksFailed: StateFlow<Boolean> =
        adminRepository.tasks.map { it?.isFailure == true }.whileSubscribed(false)

    val totals: StateFlow<AbsServerTotals?> =
        combine(
                account.filterNotNull().map { it.absUserId }.distinctUntilChanged(),
                adminRepository.tasks
                    .map { result -> result?.getOrNull().orEmpty().finishedIds() }
                    .distinctUntilChanged(),
                totalsRequests,
                adminRepository.contentChanges.runningFold(0) { count, _ -> count + 1 },
            ) { _, _, _, _ ->
            }
            .mapLatest { adminRepository.getServerTotals().getOrNull() }
            .filterNotNull()
            .whileSubscribed(null)

    init {
        viewModelScope.launch {
            val current = account.filterNotNull().first()
            if (current.serverVersion == null) audiobookshelfRepository.refreshCurrentAccount()
        }
    }

    fun retry() {
        adminRepository.refresh()
        totalsRequests.update { it + 1 }
    }

    fun stopTask(task: AbsTask) {
        val libraryId = task.cancellableLibraryId ?: return
        if (adminRepository.cancelScan(libraryId)) {
            _stoppingTaskIds.update { it + task.id }
        } else {
            _commandError.tryEmit(Unit)
        }
    }

    fun closeSession(sessionId: String) {
        viewModelScope.launch {
            adminRepository.closeSession(sessionId).onFailure { _commandError.tryEmit(Unit) }
        }
    }

    private fun List<AbsSession>.withoutSharedLinks(): List<AbsSession> = filterNot {
        it.isSharedLink
    }

    private fun List<AbsTask>.finishedIds(): Set<String> = filter {
        it.isFinished
    }
        .mapTo(mutableSetOf()) { it.id }

    private fun List<AbsTask>.sortedForDisplay(): List<AbsTask> =
        sortedWith(
            compareBy<AbsTask> { it.isFinished }
                .thenByDescending { if (it.isFinished) it.finishedAt ?: 0L else 0L }
                .thenBy { it.startedAt ?: 0L },
        )

    private fun <T> Flow<T>.whileSubscribed(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)
}
