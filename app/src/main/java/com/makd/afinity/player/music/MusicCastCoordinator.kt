package com.makd.afinity.player.music

import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.cast.CastEvent
import com.makd.afinity.cast.CastManager
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.player.AudioService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Singleton
class MusicCastCoordinator
@Inject
constructor(
    private val castManager: CastManager,
    private val playbackManager: MusicPlaybackManager,
    private val queueManager: MusicQueueManager,
    private val sessionManager: SessionManager,
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val started = AtomicBoolean(false)

    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch(Dispatchers.Main.immediate) {
            castManager.castEvents.collect { event ->
                when (event) {
                    is CastEvent.Connected -> {
                        if (
                            playbackManager.state.value.currentTrack != null &&
                                !castManager.castState.value.isMusicCasting
                        ) {
                            castCurrentQueue()
                        }
                    }
                    is CastEvent.MusicCastDisconnected -> resumeFromCast(event.lastPositionMs)
                    else -> {}
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun resumeFromCast(lastPositionMs: Long) {
        if (queueManager.queue.value.isEmpty()) return
        queueManager.reloadQueue(lastPositionMs)
        context.startService(
            Intent(context, AudioService::class.java).setAction(AudioService.ACTION_ENGINE_MUSIC),
        )
    }

    @OptIn(UnstableApi::class)
    fun castCurrentQueue() {
        val loaded =
            loadQueueOnCast(
                queueManager.currentIndex.value,
                playbackManager.state.value.positionMs,
            )
        if (!loaded) return
        context.startService(
            Intent(context, AudioService::class.java).setAction(AudioService.ACTION_PAUSE_FOR_CAST),
        )
    }

    fun loadQueueOnCast(index: Int, positionMs: Long): Boolean {
        val tracks = queueManager.queue.value
        if (tracks.isEmpty()) return false
        val serverUrl = sessionManager.currentSession.value?.serverUrl ?: return false
        val token = sessionManager.getCurrentApiClient()?.accessToken ?: return false

        castManager.loadMusicQueue(
            tracks = tracks,
            startIndex = index,
            startPositionMs = positionMs,
            serverBaseUrl = serverUrl,
            token = token,
            repeatMode = playbackManager.state.value.repeatMode,
        )
        return true
    }
}
