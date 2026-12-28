package com.makd.afinity.data.repository.livetv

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
class LiveTvWarmUp
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val appDataRepository: AppDataRepository,
    private val liveTvRepository: LiveTvRepository,
    private val liveTvRowsRepository: LiveTvRowsRepository,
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
                    appDataRepository.loadedAccountKey.first { it == account }
                    appDataRepository.homeEssentialsReady.first { it }
                    sessionManager.isServerReachable.first { it }
                    liveTvRepository.hasLiveTvAccessFlow.first { it }
                    liveTvRowsRepository.refresh()
                }
        }
    }
}
