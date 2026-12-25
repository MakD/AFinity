package com.makd.afinity.player.music

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.music.MusicPlaybackState
import com.makd.afinity.data.models.music.RepeatMode
import com.makd.afinity.data.websocket.JellyfinWebSocketManager
import com.makd.afinity.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.api.GeneralCommand
import org.jellyfin.sdk.model.api.GeneralCommandType
import org.jellyfin.sdk.model.api.PlaystateCommand
import org.jellyfin.sdk.model.api.PlaystateRequest
import timber.log.Timber

private const val TICKS_PER_MILLISECOND = 10_000L
private const val REMOTE_SEEK_STEP_MS = 30_000L
private const val REMOTE_VOLUME_STEP = 10
private const val PREVIOUS_RESTART_THRESHOLD_MS = 3_000L

@Singleton
class MusicPlaybackManager
@Inject
constructor(
    @ApplicationScope private val scope: CoroutineScope,
    @ApplicationContext private val context: Context,
    jellyfinWebSocketManager: JellyfinWebSocketManager,
) {

    private val _state = MutableStateFlow(MusicPlaybackState())
    val state: StateFlow<MusicPlaybackState> = _state.asStateFlow()

    private val audioManager: AudioManager by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    private var isRemoteMuted = false
    private var volumeBeforeRemoteMute = 100

    init {
        scope.launch {
            jellyfinWebSocketManager.remotePlaystateCommands.collect { request ->
                if (exoPlayer == null) return@collect
                withContext(Dispatchers.Main) { applyRemotePlaystate(request) }
            }
        }
        scope.launch {
            jellyfinWebSocketManager.remoteGeneralCommands.collect { command ->
                if (exoPlayer == null) return@collect
                withContext(Dispatchers.Main) { applyRemoteGeneral(command) }
            }
        }
    }

    private fun applyRemotePlaystate(request: PlaystateRequest) {
        val player = exoPlayer ?: return
        when (request.command) {
            PlaystateCommand.PAUSE -> player.pause()
            PlaystateCommand.UNPAUSE -> play()
            PlaystateCommand.PLAY_PAUSE -> if (player.isPlaying) player.pause() else play()
            PlaystateCommand.STOP -> stop()
            PlaystateCommand.SEEK ->
                request.seekPositionTicks?.let { player.seekTo(it / TICKS_PER_MILLISECOND) }
            PlaystateCommand.REWIND -> seekRelative(-REMOTE_SEEK_STEP_MS)
            PlaystateCommand.FAST_FORWARD -> seekRelative(REMOTE_SEEK_STEP_MS)
            PlaystateCommand.NEXT_TRACK -> player.seekToNextMediaItem()
            PlaystateCommand.PREVIOUS_TRACK -> player.seekToPreviousMediaItem()
        }
    }

    private fun seekRelative(deltaMs: Long) {
        val player = exoPlayer ?: return
        val duration = player.duration
        val target = player.currentPosition.coerceAtLeast(0L) + deltaMs
        player.seekTo(if (duration > 0) target.coerceIn(0L, duration) else target.coerceAtLeast(0L))
    }

    private fun applyRemoteGeneral(command: GeneralCommand) {
        when (command.name) {
            GeneralCommandType.SET_VOLUME ->
                command.arguments["Volume"]?.toIntOrNull()?.let { setDeviceVolume(it) }
            GeneralCommandType.VOLUME_UP -> setDeviceVolume(getDeviceVolume() + REMOTE_VOLUME_STEP)
            GeneralCommandType.VOLUME_DOWN ->
                setDeviceVolume(getDeviceVolume() - REMOTE_VOLUME_STEP)
            GeneralCommandType.MUTE -> applyRemoteMute(true)
            GeneralCommandType.UNMUTE -> applyRemoteMute(false)
            GeneralCommandType.TOGGLE_MUTE -> applyRemoteMute(!isRemoteMuted)
            else -> Unit
        }
    }

    private fun applyRemoteMute(muted: Boolean) {
        if (muted) {
            volumeBeforeRemoteMute = getDeviceVolume()
            isRemoteMuted = true
            setDeviceVolume(0)
        } else {
            isRemoteMuted = false
            setDeviceVolume(volumeBeforeRemoteMute.coerceAtLeast(1))
        }
    }

    private fun getDeviceVolume(): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (max <= 0) return 0
        return (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / max).toInt()
    }

    private fun setDeviceVolume(percent: Int) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = (percent.coerceIn(0, 100) / 100f * max).toInt()
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
            .onFailure { Timber.w(it, "Failed to set device volume from remote command") }
    }

    private val _currentAudioDecoder = MutableStateFlow("Unknown")
    val currentAudioDecoder: StateFlow<String> = _currentAudioDecoder.asStateFlow()

    fun updateAudioDecoder(decoderName: String, isHardwareAccelerated: Boolean) {
        _currentAudioDecoder.value = if (isHardwareAccelerated) "H/W Dec" else "S/W Dec"
    }

    fun updateAudioCodec(sampleMimeType: String?) {
        _state.update { it.copy(audioCodec = sampleMimeType) }
    }

    fun updateServerTranscode(isServerTranscode: Boolean) {
        _state.update { it.copy(isServerTranscode = isServerTranscode) }
    }

    @Volatile private var exoPlayer: ExoPlayer? = null

    private var sleepTimerJob: Job? = null

    private val endOfTrackListener =
        object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (
                    !playWhenReady &&
                        reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                        _state.value.sleepTimerEndOfTrack
                ) {
                    exoPlayer?.pauseAtEndOfMediaItems = false
                    _state.update { it.copy(sleepTimerEndOfTrack = false) }
                }
            }
        }

    fun setPlayer(player: ExoPlayer) {
        exoPlayer?.removeListener(endOfTrackListener)
        exoPlayer = player
        player.addListener(endOfTrackListener)
        player.pauseAtEndOfMediaItems = _state.value.sleepTimerEndOfTrack
    }

    fun getPlayer(): ExoPlayer? = exoPlayer

    fun clearPlayer() {
        exoPlayer?.removeListener(endOfTrackListener)
        exoPlayer = null
    }

    fun updateTrack(track: AfinityTrack?) {
        _state.update {
            if (it.currentTrack?.id == track?.id) it.copy(currentTrack = track)
            else
                it.copy(
                    currentTrack = track,
                    audioCodec = null,
                    positionEpoch = it.positionEpoch + 1,
                )
        }
    }

    fun updatePlayingState(isPlaying: Boolean) {
        _state.update {
            if (it.isPlaying == isPlaying) return@update it
            val now = SystemClock.uptimeMillis()
            it.copy(
                isPlaying = isPlaying,
                positionMs = it.positionAt(now),
                positionSampledAtMs = now,
            )
        }
    }

    fun updateBufferingState(isBuffering: Boolean) {
        _state.update { it.copy(isBuffering = isBuffering) }
    }

    fun updatePosition(
        positionMs: Long,
        bufferedPositionMs: Long = 0L,
        durationMs: Long = 0L,
        discontinuity: Boolean = false,
    ) {
        _state.update {
            val trackDurationMs =
                it.currentTrack?.runtimeTicks?.div(10_000L)?.takeIf { ticks -> ticks > 0L }
            it.copy(
                positionMs = positionMs,
                bufferedPositionMs = bufferedPositionMs,
                durationMs = trackDurationMs ?: durationMs,
                positionSampledAtMs = SystemClock.uptimeMillis(),
                positionEpoch = if (discontinuity) it.positionEpoch + 1 else it.positionEpoch,
            )
        }
    }

    fun updateRepeatMode(mode: RepeatMode) {
        _state.update { it.copy(repeatMode = mode) }
    }

    fun updateShuffled(shuffled: Boolean) {
        _state.update { it.copy(shuffled = shuffled) }
    }

    fun play() {
        val player = exoPlayer ?: return
        if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) {
            player.prepare()
        }
        player.play()
    }

    fun pause() {
        exoPlayer?.pause()
    }

    fun stop() {
        exoPlayer?.let {
            it.removeListener(endOfTrackListener)
            it.stop()
            it.clearMediaItems()
        }
        exoPlayer = null
        _state.update {
            MusicPlaybackState(
                sleepTimerEndMs = it.sleepTimerEndMs,
                sleepTimerEndOfTrack = it.sleepTimerEndOfTrack,
            )
        }
    }

    fun seekTo(positionMs: Long) {
        val current = _state.value
        updatePosition(
            positionMs = positionMs,
            bufferedPositionMs = current.bufferedPositionMs,
            durationMs = current.durationMs,
            discontinuity = true,
        )
        exoPlayer?.seekTo(positionMs)
    }

    fun skipToNext() {
        exoPlayer?.seekToNextMediaItem()
    }

    fun skipToPrevious() {
        val player = exoPlayer ?: return
        if (player.currentPosition > PREVIOUS_RESTART_THRESHOLD_MS) {
            player.seekTo(0L)
        } else {
            player.seekToPreviousMediaItem()
        }
    }

    fun seekToIndex(index: Int, positionMs: Long = 0L) {
        exoPlayer?.seekTo(index, positionMs)
    }

    fun setSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _state.update { it.copy(sleepTimerEndMs = null, sleepTimerEndOfTrack = true) }
        scope.launch(Dispatchers.Main) { exoPlayer?.pauseAtEndOfMediaItems = true }
    }

    fun setSleepTimer(durationMs: Long) {
        sleepTimerJob?.cancel()
        clearEndOfTrackTimer()
        val endMs = System.currentTimeMillis() + durationMs
        _state.update { it.copy(sleepTimerEndMs = endMs) }
        sleepTimerJob = scope.launch {
            delay(durationMs.milliseconds)
            withContext(Dispatchers.Main) { exoPlayer?.pause() }
            _state.update { it.copy(sleepTimerEndMs = null) }
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        clearEndOfTrackTimer()
        _state.update { it.copy(sleepTimerEndMs = null) }
    }

    private fun clearEndOfTrackTimer() {
        if (!_state.value.sleepTimerEndOfTrack) return
        _state.update { it.copy(sleepTimerEndOfTrack = false) }
        scope.launch(Dispatchers.Main) { exoPlayer?.pauseAtEndOfMediaItems = false }
    }
}
