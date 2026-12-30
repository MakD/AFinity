package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.filter
import androidx.paging.insertSeparators
import androidx.paging.map
import com.makd.afinity.data.models.audiobookshelf.AbsSession
import com.makd.afinity.data.models.audiobookshelf.AbsSessionQuery
import com.makd.afinity.data.models.audiobookshelf.AbsSessionSort
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsAdminSessionsKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

sealed interface AbsSessionListItem {
    data class Day(val date: LocalDate) : AbsSessionListItem

    data class Entry(val session: AbsSession, val sort: AbsSessionSort) : AbsSessionListItem
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = AbsSessionsViewModel.Factory::class)
class AbsSessionsViewModel
@AssistedInject
constructor(
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val adminRepository: AbsAdminRepository,
    @Assisted navKey: AbsAdminSessionsKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsAdminSessionsKey): AbsSessionsViewModel
    }

    private val _query = MutableStateFlow(AbsSessionQuery(userId = navKey.userId))
    val query: StateFlow<AbsSessionQuery> = _query.asStateFlow()

    val users: StateFlow<List<AbsUser>> =
        adminRepository.users
            .map { it.sortedByName() }
            .whileSubscribed(adminRepository.users.value.sortedByName())

    private val _commandError = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val commandError: SharedFlow<Unit> = _commandError.asSharedFlow()

    private val refreshChannel = Channel<Unit>(Channel.CONFLATED)
    val historyRefreshes: Flow<Unit> = refreshChannel.receiveAsFlow()

    private val deletedIds = MutableStateFlow<Set<String>>(emptySet())
    private var knownOpenIds = emptySet<String>()

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    val canDelete: StateFlow<Boolean> =
        audiobookshelfRepository.currentAccount
            .map { it?.permissions?.delete == true }
            .whileSubscribed(
                audiobookshelfRepository.currentAccount.value?.permissions?.delete == true,
            )

    val openSessions: StateFlow<List<AbsSession>> =
        combine(adminRepository.openSessions, _query) { result, query ->
                result?.getOrNull().orEmpty().forPerson(query.userId)
            }
            .whileSubscribed(
                adminRepository.openSessions.value
                    ?.getOrNull()
                    .orEmpty()
                    .forPerson(_query.value.userId),
            )

    private val openIds: Flow<Set<String>> =
        adminRepository.openSessions
            .filterNotNull()
            .map { result -> result.getOrNull().orEmpty().map { it.id }.toSet() }
            .distinctUntilChanged()
            .onEach { ids ->
                if ((knownOpenIds - ids).isNotEmpty()) refreshChannel.trySend(Unit)
                knownOpenIds = ids
            }

    private val history: Flow<PagingData<AbsSessionListItem.Entry>> =
        _query
            .flatMapLatest { query ->
                adminRepository.getSessionsPaging(query).map { it.toEntries(query.sort) }
            }
            .cachedIn(viewModelScope)

    val items: Flow<PagingData<AbsSessionListItem>> =
        combine(history, openIds, deletedIds) { pagingData, open, deleted ->
            pagingData
                .filter { it.session.id !in open && it.session.id !in deleted }
                .withDayHeaders()
        }

    fun retryUsers() {
        adminRepository.refresh()
    }

    fun selectPerson(userId: String?) {
        _query.update { it.copy(userId = userId) }
    }

    fun setSort(sort: AbsSessionSort, descending: Boolean) {
        _query.update { it.copy(sort = sort, descending = descending) }
    }

    fun closeSession(sessionId: String) {
        viewModelScope.launch {
            adminRepository.closeSession(sessionId).onFailure { _commandError.tryEmit(Unit) }
        }
    }

    fun deleteSessions(sessionIds: Set<String>) {
        deletedIds.update { it + sessionIds }
        viewModelScope.launch {
            adminRepository
                .deleteSessions(sessionIds)
                .onSuccess { refreshChannel.trySend(Unit) }
                .onFailure {
                    deletedIds.update { it - sessionIds }
                    _commandError.tryEmit(Unit)
                }
        }
    }

    private fun Result<List<AbsUser>>?.sortedByName(): List<AbsUser> =
        this?.getOrNull().orEmpty().sortedBy { it.username.lowercase() }

    private fun List<AbsSession>.forPerson(userId: String?): List<AbsSession> = filter {
        userId == null || it.userId == userId
    }
        .sortedWith(
            compareByDescending<AbsSession> { it.isListening }
                .thenByDescending { it.startedAt ?: 0L },
        )

    private fun PagingData<AbsSession>.toEntries(
        sort: AbsSessionSort,
    ): PagingData<AbsSessionListItem.Entry> {
        val seen = HashSet<String>()
        return filter { seen.add(it.id) }.map { AbsSessionListItem.Entry(it, sort) }
    }

    private fun PagingData<AbsSessionListItem.Entry>.withDayHeaders():
        PagingData<AbsSessionListItem> =
        insertSeparators<AbsSessionListItem.Entry, AbsSessionListItem> { before, after ->
            val day = after?.dayOrNull()
            if (day != null && day != before?.dayOrNull()) AbsSessionListItem.Day(day) else null
        }

    private fun AbsSessionListItem.Entry.dayOrNull(): LocalDate? =
        if (sort == AbsSessionSort.LAST_UPDATE) {
            session.updatedAt?.toLocalDateTime()?.toLocalDate()
        } else {
            null
        }

    private fun <T> Flow<T>.whileSubscribed(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)
}
