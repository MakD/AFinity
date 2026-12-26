package com.makd.afinity.data.repository.calendar

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.di.ApplicationScope
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Singleton
class CalendarWarmUp
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val appDataRepository: AppDataRepository,
    private val calendarRepository: CalendarRepository,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val started = AtomicBoolean(false)

    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            sessionManager.currentSession
                .map { session -> session?.let { CalendarOwner(it.serverId, it.userId) } }
                .distinctUntilChanged()
                .collectLatest { owner ->
                    if (owner == null) return@collectLatest
                    calendarRepository.restoreCalendar(owner)
                    appDataRepository.homeEssentialsReady.first { it }
                    if (sessionManager.isServerReachable.value) {
                        calendarRepository.lookUpMovieDates(owner)
                    }
                }
        }
    }
}
