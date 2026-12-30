package com.makd.afinity.player.audiobookshelf

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.makd.afinity.data.models.audiobookshelf.AudioTrack
import com.makd.afinity.data.repository.SecurePreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber

data class AbsChapterPreview(val key: Long, val start: Double, val elapsedSeconds: Double?)

@OptIn(UnstableApi::class)
class AbsChapterPreviewPlayer
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val securePreferencesRepository: SecurePreferencesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: ExoPlayer? = null
    private var clockJob: Job? = null

    private val _preview = MutableStateFlow<AbsChapterPreview?>(null)
    val preview: StateFlow<AbsChapterPreview?> = _preview.asStateFlow()

    private val _failures =
        MutableSharedFlow<AbsChapterPreview>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    val failures: SharedFlow<AbsChapterPreview> = _failures.asSharedFlow()

    fun play(serverUrl: String, tracks: List<AudioTrack>, key: Long, start: Double): Boolean {
        stop()
        val upcoming = tracks.drop(tracks.indexOfLast { it.startOffset <= start }.coerceAtLeast(0))
        val items = upcoming.mapNotNull { track ->
            track.contentUrl?.let { MediaItem.fromUri(serverUrl.trimEnd('/') + it) }
        }
        if (upcoming.isEmpty() || items.size != upcoming.size) return false

        val request = AbsChapterPreview(key = key, start = start, elapsedSeconds = null)
        _preview.value = request
        val created = createPlayer()
        player = created
        created.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) startClock(created, upcoming, request)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) stopLater(created)
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    if (!playWhenReady) stopLater(created)
                }

                override fun onPlayerError(error: PlaybackException) {
                    Timber.w(error, "Chapter preview failed")
                    scope.launch {
                        if (player !== created) return@launch
                        stop()
                        _failures.tryEmit(request)
                    }
                }
            },
        )
        val offsetMs = ((start - upcoming.first().startOffset) * MS_PER_SECOND).toLong()
        created.setMediaItems(items, 0, offsetMs.coerceAtLeast(0L))
        created.prepare()
        created.playWhenReady = true
        return true
    }

    fun stop() {
        clockJob?.cancel()
        clockJob = null
        player?.release()
        player = null
        _preview.value = null
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private fun stopLater(target: ExoPlayer) {
        scope.launch { if (player === target) stop() }
    }

    private fun startClock(
        target: ExoPlayer,
        tracks: List<AudioTrack>,
        request: AbsChapterPreview,
    ) {
        clockJob?.cancel()
        clockJob = scope.launch {
            while (isActive && player === target) {
                val track = tracks.getOrNull(target.currentMediaItemIndex) ?: return@launch
                val position = track.startOffset + target.currentPosition / MS_PER_SECOND
                _preview.value =
                    request.copy(elapsedSeconds = (position - request.start).coerceAtLeast(0.0))
                delay(CLOCK_INTERVAL)
            }
        }
    }

    private fun createPlayer(): ExoPlayer {
        val token = securePreferencesRepository.getCachedAudiobookshelfToken()
        val http =
            DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(NETWORK_TIMEOUT_MS)
                .setReadTimeoutMs(NETWORK_TIMEOUT_MS)
                .setDefaultRequestProperties(
                    if (token == null) emptyMap() else mapOf("Authorization" to "Bearer $token"),
                )
        val renderers =
            DefaultRenderersFactory(context)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        return ExoPlayer.Builder(context, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(http))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    private companion object {
        const val MS_PER_SECOND = 1000.0
        const val NETWORK_TIMEOUT_MS = 15_000
        val CLOCK_INTERVAL = 250.milliseconds
    }
}
