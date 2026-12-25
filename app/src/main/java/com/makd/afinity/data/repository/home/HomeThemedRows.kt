package com.makd.afinity.data.repository.home

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.HomeRow
import com.makd.afinity.data.models.HomeTheme
import com.makd.afinity.data.models.HomeThemeSchedule
import com.makd.afinity.data.models.ThemedRow
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.di.ApplicationScope
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

@Singleton
class HomeThemedRows
@Inject
constructor(
    private val loader: ThemedRowLoader,
    private val sessionManager: SessionManager,
    private val homeLayoutPreferencesRepository: HomeLayoutPreferencesRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val seasonalSlot = Slot(HomeRow.SEASONAL, HomeThemeSchedule::seasonalAt)
    private val weekendSlot = Slot(HomeRow.WEEKEND, HomeThemeSchedule::weekendAt)
    private val slots = listOf(seasonalSlot, weekendSlot)

    val seasonal: StateFlow<ThemedRow> = seasonalSlot.shown.asStateFlow()
    val weekend: StateFlow<ThemedRow> = weekendSlot.shown.asStateFlow()

    @Volatile private var isStarted = false

    fun ensure(force: Boolean) {
        val sessionKey = sessionKey() ?: return
        isStarted = true
        slots.forEach { ensure(it, sessionKey, force) }
    }

    fun recheck() {
        if (isStarted) ensure(force = false)
    }

    fun onRowsShown(rows: Set<HomeRow>) {
        val sessionKey = sessionKey() ?: return
        slots.filter { it.row in rows }.forEach { ensure(it, sessionKey, force = false) }
    }

    fun updateItem(item: AfinityItem) {
        slots.forEach { slot ->
            slot.shown.update { row ->
                if (row.items.none { it.id == item.id }) row
                else row.copy(items = row.items.map { if (it.id == item.id) item else it })
            }
        }
    }

    fun removeItems(matches: (UUID) -> Boolean) {
        slots.forEach { slot ->
            slot.shown.update { row ->
                if (row.items.none { matches(it.id) }) row
                else row.copy(items = row.items.filterNot { matches(it.id) })
            }
        }
    }

    fun clear() {
        isStarted = false
        slots.forEach { slot ->
            slot.job?.cancel()
            slot.loadedPeriod = null
            slot.shown.value = ThemedRow()
        }
    }

    private fun ensure(slot: Slot, sessionKey: String, force: Boolean) {
        if (!force && slot.job?.isActive == true) return
        slot.job?.cancel()
        slot.job =
            scope.launch(Dispatchers.IO) {
                try {
                    refresh(slot, sessionKey, force)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to load the ${slot.row.key} row")
                }
            }
    }

    private suspend fun refresh(slot: Slot, sessionKey: String, force: Boolean) {
        if (slot.row in homeLayoutPreferencesRepository.getHiddenRows()) {
            slot.loadedPeriod = null
            return
        }
        val now = LocalDateTime.now()
        val period = Period(sessionKey, now.toLocalDate(), slot.themesAt(now))
        if (!force && slot.loadedPeriod == period) return

        slot.loadedPeriod = null
        if (slot.shown.value.theme !in period.themes) publish(slot, ThemedRow())
        for (theme in period.themes) {
            val items = itemsFor(slot, period, theme, force) ?: return
            if (items.isNotEmpty()) {
                publish(slot, ThemedRow(theme, items))
                slot.loadedPeriod = period
                return
            }
        }
        publish(slot, ThemedRow())
        slot.loadedPeriod = period
    }

    private suspend fun itemsFor(
        slot: Slot,
        period: Period,
        theme: HomeTheme,
        force: Boolean,
    ): List<AfinityItem>? {
        if (!force) {
            val cached = loader.cached(period.sessionKey, theme, period.date)
            if (cached?.isFresh == true) return cached.items
            if (cached != null && slot.shown.value.items.isEmpty()) {
                publish(slot, ThemedRow(theme, cached.items))
            }
        }
        return loader.load(period.sessionKey, theme, period.date)
    }

    private suspend fun publish(slot: Slot, row: ThemedRow) {
        currentCoroutineContext().ensureActive()
        slot.shown.value = row
    }

    private fun sessionKey(): String? {
        val session = sessionManager.currentSession.value ?: return null
        if (session.serverId.isBlank()) return null
        return "${session.serverId}_${session.userId}"
    }

    private data class Period(
        val sessionKey: String,
        val date: LocalDate,
        val themes: List<HomeTheme>,
    )

    private class Slot(val row: HomeRow, val themesAt: (LocalDateTime) -> List<HomeTheme>) {
        val shown = MutableStateFlow(ThemedRow())

        @Volatile var loadedPeriod: Period? = null

        @Volatile var job: Job? = null
    }
}
