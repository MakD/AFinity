package com.makd.afinity.data.repository.livetv

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.livetv.AfinityProgram
import com.makd.afinity.data.models.livetv.ProgramCategory
import com.makd.afinity.data.repository.NoActiveSessionException
import com.makd.afinity.di.ApplicationScope
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

data class LiveTvRows(
    val onNow: LiveTvRow = LiveTvRow(),
    val upcoming: Map<ProgramCategory, LiveTvRow> = emptyMap(),
    val loadFailed: Boolean = false,
) {
    fun row(category: ProgramCategory?): LiveTvRow =
        if (category == null) onNow else upcoming[category] ?: LiveTvRow()
}

data class LiveTvRow(
    val programs: List<AfinityProgram> = emptyList(),
    val isPending: Boolean = true,
)

@Singleton
class LiveTvRowsRepository
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val liveTvRepository: LiveTvRepository,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private data class Owner(val serverId: String, val userId: UUID)

    private data class SavedRow(
        val programs: List<AfinityProgram>? = null,
        val failed: Boolean = false,
    )

    private data class SavedRows(
        val owner: Owner,
        val rows: Map<ProgramCategory?, SavedRow> = emptyMap(),
        val refreshedAt: Long = 0L,
    )

    private val categories: List<ProgramCategory?> = listOf(null) + ProgramCategory.entries
    private val refreshLock = Mutex()
    private val current = MutableStateFlow<SavedRows?>(null)
    private val isGuideOpening = MutableStateFlow(false)

    val rows: Flow<LiveTvRows> =
        combine(sessionManager.currentSession, current) { _, _ -> currentRows() }
            .distinctUntilChanged()

    fun currentRows(): LiveTvRows {
        val saved = savedRows() ?: return LiveTvRows()
        val now = LocalDateTime.now()
        return LiveTvRows(
            onNow = saved.rows[null].shownAt(now),
            upcoming = ProgramCategory.entries.associateWith { saved.rows[it].shownAt(now) },
            loadFailed = saved.allFailed(),
        )
    }

    suspend fun refresh(minAge: Duration = Duration.ZERO) {
        scope.launch { refreshLock.withLock { load(minAge) } }.join()
    }

    fun setGuideOpening(opening: Boolean) {
        isGuideOpening.value = opening
    }

    fun forgetFailure() {
        current.update { saved ->
            if (saved == null || !saved.allFailed()) saved
            else saved.copy(rows = saved.rows.mapValues { (_, row) -> row.copy(failed = false) })
        }
    }

    private suspend fun load(minAge: Duration) {
        isGuideOpening.first { !it }
        val owner = currentOwner() ?: return
        val age = System.currentTimeMillis() - (savedRows()?.refreshedAt ?: 0L)
        if (age.milliseconds < minAge) return
        current.update { saved -> saved?.takeIf { it.owner == owner } ?: SavedRows(owner) }

        coroutineScope {
            categories.forEach { category -> launch { loadRow(owner, category) } }
        }

        updateOwned(owner) { saved ->
            if (saved.allFailed()) saved else saved.copy(refreshedAt = System.currentTimeMillis())
        }
    }

    private suspend fun loadRow(owner: Owner, category: ProgramCategory?) {
        val result =
            if (category == null) liveTvRepository.getOnNowResult(ROW_LIMIT)
            else liveTvRepository.getUpcomingResult(category, ROW_LIMIT)
        result.exceptionOrNull()?.let { e ->
            if (e !is NoActiveSessionException) {
                Timber.e(e, "Failed to load Live TV row ${category ?: "ON_NOW"}")
            }
        }
        updateOwned(owner) { saved ->
            val row =
                result.fold(
                    onSuccess = { SavedRow(programs = it) },
                    onFailure = { (saved.rows[category] ?: SavedRow()).copy(failed = true) },
                )
            saved.copy(rows = saved.rows + (category to row))
        }
    }

    private fun updateOwned(owner: Owner, change: (SavedRows) -> SavedRows) {
        current.update { saved ->
            if (saved == null || saved.owner != owner || currentOwner() != owner) saved
            else change(saved)
        }
    }

    private fun SavedRow?.shownAt(now: LocalDateTime): LiveTvRow {
        val saved = this?.programs
        val running = saved.orEmpty().filter { it.endDate?.isAfter(now) != false }
        val isOutdated = saved == null || (saved.isNotEmpty() && running.isEmpty())
        return LiveTvRow(programs = running, isPending = isOutdated && this?.failed != true)
    }

    private fun SavedRows.allFailed(): Boolean = categories.all { rows[it]?.failed == true }

    private fun savedRows(): SavedRows? =
        currentOwner()?.let { owner ->
            current.value?.takeIf { it.owner == owner }
        }

    private fun currentOwner(): Owner? =
        sessionManager.currentSession.value?.let { Owner(it.serverId, it.userId) }

    private companion object {
        const val ROW_LIMIT = 12
    }
}
