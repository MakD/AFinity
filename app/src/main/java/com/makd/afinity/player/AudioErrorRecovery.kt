package com.makd.afinity.player

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import com.makd.afinity.util.NetworkConnectivityMonitor
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

@UnstableApi
class AudioErrorRecovery
@Inject
constructor(
    @ApplicationContext context: Context,
    private val addresses: AudioStreamAddresses,
    private val networkConnectivityMonitor: NetworkConnectivityMonitor,
) {
    private val audioManager = context.getSystemService(AudioManager::class.java)

    private var waitJob: Job? = null
    private var resumesWithoutPlayback = 0
    private var skipsWithoutPlayback = 0

    fun onPlaying() {
        resumesWithoutPlayback = 0
        skipsWithoutPlayback = 0
    }

    fun cancel() {
        waitJob?.cancel()
        waitJob = null
        onPlaying()
    }

    fun canSkip(): Boolean = ++skipsWithoutPlayback <= MAX_SKIPS

    fun resumeWhenServerAnswers(
        scope: CoroutineScope,
        player: ExoPlayer,
        error: PlaybackException,
    ): Boolean {
        waitJob?.cancel()
        val uri = player.currentMediaItem?.localConfiguration?.uri ?: return false
        if (uri.scheme != "http" && uri.scheme != "https") return false
        if (!isConnectionFailure(error) || resumesWithoutPlayback >= MAX_RESUMES) return false

        waitJob = scope.launch {
            val deadline = SystemClock.elapsedRealtime() + RESUME_WINDOW_MS
            var waitMs = FIRST_WAIT_MS
            while (SystemClock.elapsedRealtime() < deadline) {
                val networkChanged =
                    withTimeoutOrNull(waitMs.milliseconds) {
                        networkConnectivityMonitor.settledNetworkChanges.first()
                    } != null
                waitMs = if (networkChanged) FIRST_WAIT_MS else minOf(waitMs * 2, MAX_WAIT_MS)

                if (!isStillWaiting(player, error)) return@launch
                if (!networkConnectivityMonitor.isNetworkAvailable.value) continue
                if (!addresses.isServerAnswering(uri.toString())) continue
                if (!isStillWaiting(player, error)) return@launch

                Timber.d("Server answers again, resuming audio at ${player.currentPosition}ms")
                resumesWithoutPlayback++
                player.prepare()
                return@launch
            }
            Timber.d("Server did not answer in time, audio stays stopped")
        }
        return true
    }

    private fun isStillWaiting(player: ExoPlayer, error: PlaybackException): Boolean =
        player.playerError === error && player.playWhenReady && !audioManager.isMusicActive

    private fun isConnectionFailure(error: PlaybackException): Boolean =
        when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> true
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
                val cause = error.cause
                cause is HttpDataSource.InvalidResponseCodeException &&
                    (cause.responseCode in 502..504 || cause.responseCode in 520..530)
            }
            else -> false
        }

    private companion object {
        const val FIRST_WAIT_MS = 2_000L
        const val MAX_WAIT_MS = 30_000L
        const val RESUME_WINDOW_MS = 9 * 60_000L
        const val MAX_RESUMES = 3
        const val MAX_SKIPS = 5
    }
}
