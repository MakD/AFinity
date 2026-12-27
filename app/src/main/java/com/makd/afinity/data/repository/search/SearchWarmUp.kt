package com.makd.afinity.data.repository.search

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.di.ApplicationScope
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Singleton
class SearchWarmUp
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val appDataRepository: AppDataRepository,
    private val searchGenresRepository: SearchGenresRepository,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val started = AtomicBoolean(false)

    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            sessionManager.currentSession
                .map { session -> session?.let { "${it.serverId}_${it.userId}" } }
                .distinctUntilChanged()
                .collectLatest { account ->
                    if (account == null) return@collectLatest
                    searchGenresRepository.restore()
                    appDataRepository.loadedAccountKey.first { it == account }
                    appDataRepository.homeEssentialsReady.first { it }
                    if (sessionManager.isServerReachable.value) {
                        searchGenresRepository.refreshLibraries(
                            libraries = appDataRepository.libraries.value,
                            maxAge = MAX_AGE,
                        )
                    }
                }
        }
    }

    private companion object {
        val MAX_AGE = 24.hours
    }
}
