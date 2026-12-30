package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_TYPE_PODCAST
import com.makd.afinity.data.models.audiobookshelf.AbsMatchRules
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val STOP_TIMEOUT_MS = 5_000L
private val ORDER_CONFIRM_TIMEOUT = 5.seconds

data class AbsLibraryRow(
    val id: String,
    val name: String,
    val icon: String?,
    val isPodcast: Boolean,
    val folderCount: Int,
    val issueCount: Int,
    val task: AbsTask?,
    val isStopping: Boolean,
    val isRemoving: Boolean,
) {
    val isMatching: Boolean
        get() = task?.action == AbsTask.ACTION_LIBRARY_MATCH
}

data class AbsLibrariesUiState(
    val libraries: List<AbsLibraryRow>? = null,
    val failed: Boolean = false,
    val canReorder: Boolean = false,
) {
    val scanningCount: Int
        get() = libraries.orEmpty().count { it.task?.action == AbsTask.ACTION_LIBRARY_SCAN }
}

data class AbsMatchRequest(
    val libraryId: String,
    val libraryName: String,
    val rules: AbsMatchRules? = null,
)

private data class LibraryOrder(val ids: List<String>, val isSaving: Boolean = false)

private data class LocalEdits(
    val order: LibraryOrder? = null,
    val stoppingTaskIds: Set<String> = emptySet(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AbsLibrariesViewModel @Inject constructor(private val adminRepository: AbsAdminRepository) :
    ViewModel() {

    private val edits = MutableStateFlow(LocalEdits())

    private val issueCounts: Flow<Map<String, Int>> =
        combine(
                adminRepository.libraries
                    .map { it?.getOrNull().orEmpty().map { library -> library.id } }
                    .distinctUntilChanged(),
                adminRepository.tasks.map { it.finishedLibraryTaskIds() }.distinctUntilChanged(),
                adminRepository.contentChanges.runningFold(0) { count, _ -> count + 1 },
            ) { libraryIds, _, _ ->
                libraryIds
            }
            .mapLatest(::loadIssueCounts)
            .runningFold(emptyMap<String, Int>()) { known, loaded -> known + loaded }

    val state: StateFlow<AbsLibrariesUiState> =
        combine(
                adminRepository.libraries,
                adminRepository.tasks,
                issueCounts,
                adminRepository.removingLibraryIds,
                edits,
                ::toUiState,
            )
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                toUiState(
                    adminRepository.libraries.value,
                    adminRepository.tasks.value,
                    emptyMap(),
                    adminRepository.removingLibraryIds.value,
                    edits.value,
                ),
            )

    private val _matchRequest = MutableStateFlow<AbsMatchRequest?>(null)
    val matchRequest: StateFlow<AbsMatchRequest?> = _matchRequest.asStateFlow()

    private val _commandError = MutableSharedFlow<String?>(extraBufferCapacity = 1)
    val commandError: SharedFlow<String?> = _commandError.asSharedFlow()

    private val _libraryRemoved = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val libraryRemoved: SharedFlow<Unit> = _libraryRemoved.asSharedFlow()

    private var matchRulesJob: Job? = null

    fun retry() {
        adminRepository.refresh()
    }

    fun scan(libraryId: String) {
        runCommand { adminRepository.scanLibrary(libraryId) }
    }

    fun stop(task: AbsTask) {
        val libraryId = task.cancellableLibraryId ?: return
        if (adminRepository.cancelScan(libraryId)) {
            edits.update { it.copy(stoppingTaskIds = it.stoppingTaskIds + task.id) }
        } else {
            _commandError.tryEmit(null)
        }
    }

    fun openMatch(libraryId: String) {
        val library =
            adminRepository.libraries.value?.getOrNull()?.firstOrNull { it.id == libraryId }
                ?: return
        _matchRequest.value = AbsMatchRequest(libraryId = library.id, libraryName = library.name)
        matchRulesJob?.cancel()
        matchRulesJob = viewModelScope.launch {
            adminRepository
                .getMatchRules(library)
                .onSuccess { rules -> _matchRequest.update { it?.copy(rules = rules) } }
                .onFailure {
                    _matchRequest.value = null
                    _commandError.tryEmit(it.absServerMessage())
                }
        }
    }

    fun dismissMatch() {
        matchRulesJob?.cancel()
        _matchRequest.value = null
    }

    fun confirmMatch() {
        val libraryId = _matchRequest.value?.libraryId ?: return
        dismissMatch()
        runCommand { adminRepository.matchLibrary(libraryId) }
    }

    fun remove(libraryId: String) {
        viewModelScope.launch {
            adminRepository
                .deleteLibrary(libraryId)
                .onSuccess { _libraryRemoved.tryEmit(Unit) }
                .onFailure { _commandError.tryEmit(it.absServerMessage()) }
        }
    }

    fun move(fromId: String, toId: String) {
        val shownIds = state.value.libraries.orEmpty().map { it.id }
        edits.update { current ->
            if (current.order?.isSaving == true) return@update current
            val ids = (current.order?.ids ?: shownIds).toMutableList()
            val from = ids.indexOf(fromId)
            val to = ids.indexOf(toId)
            if (from < 0 || to < 0) return@update current
            ids.add(to, ids.removeAt(from))
            current.copy(order = LibraryOrder(ids))
        }
    }

    fun commitOrder() {
        val order = edits.value.order ?: return
        if (order.isSaving) return
        if (order.ids == adminRepository.libraries.value.libraryIds()) {
            edits.update { it.copy(order = null) }
            return
        }
        edits.update { it.copy(order = order.copy(isSaving = true)) }
        viewModelScope.launch {
            adminRepository
                .reorderLibraries(order.ids)
                .onSuccess {
                    withTimeoutOrNull(ORDER_CONFIRM_TIMEOUT) {
                        adminRepository.libraries.first { it.libraryIds() == order.ids }
                    }
                }
                .onFailure { _commandError.tryEmit(it.absServerMessage()) }
            edits.update { it.copy(order = null) }
        }
    }

    private fun runCommand(command: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            command().onFailure { _commandError.tryEmit(it.absServerMessage()) }
        }
    }

    private suspend fun loadIssueCounts(libraryIds: List<String>): Map<String, Int> =
        coroutineScope {
            libraryIds
                .map { id -> async { id to adminRepository.getIssueCount(id).getOrNull() } }
                .awaitAll()
                .mapNotNull { (id, count) -> count?.let { id to it } }
                .toMap()
        }

    private fun Result<List<Library>>?.libraryIds(): List<String> =
        this?.getOrNull().orEmpty().map { it.id }

    private fun Result<List<AbsTask>>?.finishedLibraryTaskIds(): Set<String> =
        this?.getOrNull()
            .orEmpty()
            .filter { it.isFinished && it.data?.libraryId != null }
            .map { it.id }
            .toSet()

    private fun toUiState(
        libraries: Result<List<Library>>?,
        tasks: Result<List<AbsTask>>?,
        issueCounts: Map<String, Int>,
        removingIds: Set<String>,
        edits: LocalEdits,
    ): AbsLibrariesUiState {
        val order = edits.order
        val loaded = libraries?.getOrNull()
        val sorted =
            if (order == null) {
                loaded
            } else {
                loaded?.sortedBy { library ->
                    order.ids.indexOf(library.id).takeIf { it >= 0 } ?: Int.MAX_VALUE
                }
            }
        val running =
            tasks
                ?.getOrNull()
                .orEmpty()
                .filter { it.cancellableLibraryId != null }
                .associateBy {
                    it.cancellableLibraryId
                }
        return AbsLibrariesUiState(
            libraries =
                sorted?.map { library ->
                    val task = running[library.id]
                    AbsLibraryRow(
                        id = library.id,
                        name = library.name,
                        icon = library.icon,
                        isPodcast = library.mediaType == ABS_MEDIA_TYPE_PODCAST,
                        folderCount = library.folders.orEmpty().size,
                        issueCount = issueCounts[library.id] ?: 0,
                        task = task,
                        isStopping = task != null && task.id in edits.stoppingTaskIds,
                        isRemoving = library.id in removingIds,
                    )
                },
            failed = libraries?.isFailure == true,
            canReorder =
                loaded.orEmpty().size > 1 && removingIds.isEmpty() && order?.isSaving != true,
        )
    }
}
