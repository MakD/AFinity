package com.makd.afinity.ui.admin.abs

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.AbsLogLine
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.ui.admin.logs.ServerLogDocument
import com.makd.afinity.ui.admin.logs.ServerLogViewer
import com.makd.afinity.util.logging.LogSecretsCollector
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val STOP_TIMEOUT_MS = 5_000L
private const val FLUSH_INTERVAL_MS = 500L

data class AbsLogsUiState(
    val level: Int? = null,
    val isLive: Boolean = false,
    val isSavingLevel: Boolean = false,
)

private data class LogLevelState(val level: Int? = null, val isSaving: Boolean = false)

@HiltViewModel
class AbsLogsViewModel
@Inject
constructor(
    @ApplicationContext context: Context,
    private val adminRepository: AbsAdminRepository,
    logSecretsCollector: LogSecretsCollector,
) : ViewModel() {

    val viewer = ServerLogViewer(context, viewModelScope, logSecretsCollector)

    private val levelState = MutableStateFlow(LogLevelState())

    val state: StateFlow<AbsLogsUiState> =
        combine(levelState, adminRepository.isLive) { saved, isLive ->
                AbsLogsUiState(
                    level = saved.level,
                    isLive = isLive,
                    isSavingLevel = saved.isSaving,
                )
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                AbsLogsUiState(),
            )

    private val _saveFailures = MutableSharedFlow<String?>(extraBufferCapacity = 4)
    val saveFailures: SharedFlow<String?> = _saveFailures.asSharedFlow()

    private val reloads = Channel<Unit>(Channel.CONFLATED)
    private val buffer = AbsServerLogBuffer()
    private val bufferLock = Mutex()
    private var arrived = ArrayList<AbsLogLine>()
    private var isLoading = true
    private var flushJob: Job? = null

    init {
        viewModelScope.launch {
            adminRepository.serverLogLines.collect { line ->
                if (isLoading || viewer.document != null) {
                    arrived.add(line)
                    scheduleFlush()
                }
            }
        }
        viewModelScope.launch { adminRepository.serverResyncs.collect { load() } }
        viewModelScope.launch { reloads.receiveAsFlow().collectLatest { fetch() } }
        load()
    }

    fun load() {
        reloads.trySend(Unit)
    }

    fun setLevel(level: Int) {
        if (levelState.value.isSaving || levelState.value.level == level) return
        levelState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            adminRepository
                .setLogLevel(level)
                .onSuccess {
                    levelState.update { it.copy(level = level) }
                    if (viewer.document != null) {
                        change { withContext(Dispatchers.Default) { buffer.setLevel(level) } }
                    }
                    if (isLoading) load()
                }
                .onFailure { _saveFailures.tryEmit(it.absServerMessage()) }
            levelState.update { it.copy(isSaving = false) }
        }
    }

    private suspend fun fetch() {
        isLoading = true
        viewer.startLoading()
        val log = adminRepository.getServerLog().getOrNull()
        if (log == null) {
            isLoading = false
            if (viewer.document == null) {
                takeArrived()
                viewer.showFailure()
            } else {
                scheduleFlush()
            }
            return
        }
        change {
            val pending = takeArrived()
            withContext(Dispatchers.Default) { buffer.replace(log, pending) }
        }
        levelState.update { it.copy(level = log.level) }
        isLoading = false
        scheduleFlush()
    }

    private fun scheduleFlush() {
        if (isLoading || arrived.isEmpty() || flushJob?.isActive == true) return
        flushJob = viewModelScope.launch {
            delay(FLUSH_INTERVAL_MS.milliseconds)
            if (!isLoading) {
                change {
                    val pending = takeArrived()
                    withContext(Dispatchers.Default) { buffer.append(pending) }
                }
            }
            flushJob = null
            scheduleFlush()
        }
    }

    private suspend fun change(update: suspend () -> ServerLogDocument) {
        bufferLock.withLock { viewer.show(update()) }
    }

    private fun takeArrived(): List<AbsLogLine> {
        val taken = arrived
        arrived = ArrayList()
        return taken
    }
}
