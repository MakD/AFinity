package com.makd.afinity.ui.music.player

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.cast.CastEvent
import com.makd.afinity.cast.CastManager
import com.makd.afinity.data.manager.AdminChangeBroadcaster
import com.makd.afinity.data.manager.AdminChangeKind
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.music.AfinityLyricLine
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.music.MusicPlaybackState
import com.makd.afinity.data.models.music.RadioMode
import com.makd.afinity.data.models.music.RadioSeed
import com.makd.afinity.data.models.music.RadioState
import com.makd.afinity.data.models.music.RepeatMode
import com.makd.afinity.data.models.player.MusicQuality
import com.makd.afinity.data.models.player.PlaybackStats
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.music.MusicRepository
import com.makd.afinity.data.repository.playback.PlaybackRepository
import com.makd.afinity.player.AudioService
import com.makd.afinity.player.common.EqualizerPreset
import com.makd.afinity.player.music.MusicEqualizerManager
import com.makd.afinity.player.music.MusicPlaybackManager
import com.makd.afinity.player.music.MusicQueueManager
import com.makd.afinity.player.music.RadioManager
import com.makd.afinity.ui.player.components.transcodeReasonRes
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.TranscodingInfo

@HiltViewModel
class MusicPlayerViewModel
@UnstableApi
@Inject
constructor(
    private val playbackManager: MusicPlaybackManager,
    private val queueManager: MusicQueueManager,
    private val musicRepository: MusicRepository,
    val castManager: CastManager,
    private val sessionManager: SessionManager,
    private val offlineModeManager: OfflineModeManager,
    private val radioManager: RadioManager,
    private val equalizerManager: MusicEqualizerManager,
    private val appDataRepository: AppDataRepository,
    private val playbackRepository: PlaybackRepository,
    preferencesRepository: PreferencesRepository,
    private val adminChangeBroadcaster: AdminChangeBroadcaster,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val playbackState: StateFlow<MusicPlaybackState> = playbackManager.state

    val currentTrackId: StateFlow<UUID?> =
        playbackState
            .map { it.currentTrack?.id }
            .distinctUntilChanged()
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                playbackState.value.currentTrack?.id,
            )
    val queue: StateFlow<List<AfinityTrack>> = queueManager.queue
    val currentIndex: StateFlow<Int> = queueManager.currentIndex
    val radioState: StateFlow<RadioState> = radioManager.radioState
    val equalizerState = equalizerManager.state
    val equalizerPresets = equalizerManager.availablePresets

    private val _showPlaybackStats = MutableStateFlow(false)
    val showPlaybackStats: StateFlow<Boolean> = _showPlaybackStats.asStateFlow()

    private val _playbackStats = MutableStateFlow(PlaybackStats())
    val playbackStats: StateFlow<PlaybackStats> = _playbackStats.asStateFlow()

    private var statsPollingJob: Job? = null

    private val _musicQuality = MutableStateFlow(queueManager.musicQuality)
    val musicQuality: StateFlow<MusicQuality> = _musicQuality.asStateFlow()

    val neverTranscode: StateFlow<Boolean> = queueManager.neverTranscode

    fun setMusicQuality(quality: MusicQuality) {
        queueManager.setSessionMusicQuality(quality)
        _musicQuality.value = queueManager.musicQuality
    }

    @UnstableApi
    fun togglePlaybackStats() {
        val willShow = !_showPlaybackStats.value
        _showPlaybackStats.value = willShow
        if (willShow) {
            startStatsPolling()
        } else {
            statsPollingJob?.cancel()
        }
    }

    private var lastTranscodingInfo: Pair<UUID, TranscodingInfo>? = null

    @UnstableApi
    private fun startStatsPolling() {
        statsPollingJob?.cancel()
        statsPollingJob = viewModelScope.launch {
            while (true) {
                if (_showPlaybackStats.value) {
                    _playbackStats.value = gatherPlaybackStats()
                }
                delay(1.seconds)
            }
        }
    }

    @UnstableApi
    private suspend fun gatherPlaybackStats(): PlaybackStats {
        val player =
            playbackManager.getPlayer()
                ?: return PlaybackStats(playerType = "Music Service (Initializing)")

        val audioFormat = player.audioFormat
        val bufferSeconds =
            ((player.bufferedPosition - player.currentPosition) / 1000L).coerceAtLeast(0)
        val bitrateKbps = (audioFormat?.bitrate ?: 0) / 1000f

        val uri = player.currentMediaItem?.localConfiguration?.uri
        val isLocal = uri?.scheme == "file"
        val trackId = playbackManager.state.value.currentTrack?.id
        val isServerTranscode = trackId != null && queueManager.isServerTranscode(trackId)

        val transcoding =
            if (trackId != null && isServerTranscode) {
                runCatching { playbackRepository.getTranscodingInfo() }
                    .getOrNull()
                    ?.also { lastTranscodingInfo = trackId to it }
                    ?: lastTranscodingInfo?.takeIf { it.first == trackId }?.second
            } else {
                lastTranscodingInfo = null
                null
            }

        val playMethod =
            when {
                isLocal -> context.getString(R.string.playback_stats_value_direct_play_local)
                isServerTranscode -> context.getString(R.string.playback_stats_value_transcoding)
                else -> context.getString(R.string.playback_stats_value_direct_play)
            }

        val streamCopy = context.getString(R.string.playback_stats_value_stream_copy)

        return PlaybackStats(
            playerType = "ExoPlayer (Music Service)",
            playMethod = playMethod,
            videoResolution = "0x0",
            container = transcoding?.container?.uppercase().orEmpty(),
            audioCodec = PlaybackStats.friendlyCodecName(audioFormat?.sampleMimeType),
            audioChannels = audioFormat?.channelCount ?: 0,
            audioSampleRate = audioFormat?.sampleRate ?: 0,
            bufferHealth =
                context.resources.getQuantityString(
                    R.plurals.playback_stats_value_seconds_fmt,
                    bufferSeconds.toInt(),
                    bufferSeconds,
                ),
            audioBitrate =
                if (bitrateKbps > 0) String.format(Locale.US, "%.0f kbps", bitrateKbps) else "",
            hwDec = playbackManager.currentAudioDecoder.value,
            transcodeOutput =
                transcoding?.bitrate?.takeIf { it > 0 }?.let { "${it / 1000} kbps" }.orEmpty(),
            transcodeAudio =
                when {
                    transcoding == null -> ""
                    transcoding.isAudioDirect -> streamCopy
                    else ->
                        listOfNotNull(
                                transcoding.audioCodec?.uppercase(),
                                transcoding.audioChannels?.takeIf { it > 0 }?.let { "${it}ch" },
                            )
                            .joinToString(" ")
                },
            transcodeHardware = transcoding?.hardwareAccelerationType?.serialName.orEmpty(),
            transcodeReasons =
                transcoding
                    ?.transcodeReasons
                    ?.map { context.getString(transcodeReasonRes(it)) }
                    ?.distinct()
                    .orEmpty(),
        )
    }

    fun setEqEnabled(enabled: Boolean) = equalizerManager.setEnabled(enabled)

    fun applyEqPreset(preset: EqualizerPreset) = equalizerManager.applyPreset(preset)

    fun setEqBandGain(index: Int, gainDb: Int) = equalizerManager.setBandGain(index, gainDb)

    fun setVolumeBoost(db: Int) = equalizerManager.setVolumeBoost(db)

    val isOffline: StateFlow<Boolean> =
        offlineModeManager.isOffline.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val isMusicCasting: StateFlow<Boolean> =
        castManager.castState
            .map { it.isMusicCasting }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val swipeToSkipEnabled: StateFlow<Boolean> =
        preferencesRepository
            .getMusicSwipeToSkipFlow()
            .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private val _lyrics = MutableStateFlow<List<AfinityLyricLine>>(emptyList())
    val lyrics: StateFlow<List<AfinityLyricLine>> = _lyrics.asStateFlow()

    private val _showLyrics = MutableStateFlow(false)
    val showLyrics: StateFlow<Boolean> = _showLyrics.asStateFlow()

    private val _lyricsLoading = MutableStateFlow(playbackState.value.currentTrack != null)
    val lyricsLoading: StateFlow<Boolean> = _lyricsLoading.asStateFlow()

    private var lyricsTrackId: UUID? = null

    init {
        viewModelScope.launch {
            _lyrics.subscriptionCount
                .map { it > 0 }
                .distinctUntilChanged()
                .collectLatest { observed ->
                    if (!observed) return@collectLatest
                    playbackState
                        .map { it.currentTrack?.id }
                        .distinctUntilChanged()
                        .collectLatest { trackId ->
                            when {
                                trackId == null -> {
                                    lyricsTrackId = null
                                    _lyrics.value = emptyList()
                                    _lyricsLoading.value = false
                                }
                                trackId != lyricsTrackId -> loadLyrics(trackId)
                            }
                        }
                }
        }
        viewModelScope.launch {
            adminChangeBroadcaster.changes.collect { change ->
                val trackId = playbackState.value.currentTrack?.id ?: return@collect
                if (
                    change.kind != AdminChangeKind.DELETED &&
                        change.itemId.equals(trackId.toString(), ignoreCase = true)
                ) {
                    if (_lyrics.subscriptionCount.value > 0) loadLyrics(trackId)
                    else lyricsTrackId = null
                }
            }
        }
        viewModelScope.launch {
            castManager.castEvents.collect { event ->
                when (event) {
                    is CastEvent.Connected -> {
                        if (playbackState.value.currentTrack != null && !isMusicCasting.value) {
                            castCurrentQueue()
                        }
                    }
                    is CastEvent.MusicCastDisconnected -> resumeFromCast(event.lastPositionMs)
                    else -> {}
                }
            }
        }
    }

    @UnstableApi
    private fun resumeFromCast(lastPositionMs: Long) {
        if (queueManager.queue.value.isEmpty()) return
        queueManager.reloadQueue(lastPositionMs)
        context.startService(
            Intent(context, AudioService::class.java).setAction(AudioService.ACTION_ENGINE_MUSIC),
        )
    }

    @UnstableApi
    fun castCurrentQueue() {
        val loaded =
            loadQueueOnCast(queueManager.currentIndex.value, playbackState.value.positionMs)
        if (!loaded) return
        context.startService(
            Intent(context, AudioService::class.java).setAction(AudioService.ACTION_PAUSE_FOR_CAST),
        )
    }

    private fun loadQueueOnCast(index: Int, positionMs: Long): Boolean {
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
            repeatMode = playbackState.value.repeatMode,
        )
        return true
    }

    private suspend fun loadLyrics(trackId: UUID) {
        _lyricsLoading.value = true
        val loaded = runCatching { musicRepository.getLyrics(trackId) }.getOrDefault(emptyList())
        currentCoroutineContext().ensureActive()
        _lyrics.value = loaded
        lyricsTrackId = trackId
        _lyricsLoading.value = false
    }

    fun playQueue(tracks: List<AfinityTrack>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        radioManager.stopRadio()
        queueManager.loadQueue(tracks, startIndex, shuffle = shuffle)
    }

    fun play() {
        if (isMusicCasting.value) castManager.play() else playbackManager.play()
    }

    fun pause() {
        if (isMusicCasting.value) castManager.pause() else playbackManager.pause()
    }

    fun togglePlayPause() {
        if (isMusicCasting.value) {
            if (castManager.castState.value.isPlaying) castManager.pause() else castManager.play()
        } else {
            if (playbackState.value.isPlaying) playbackManager.pause() else playbackManager.play()
        }
    }

    fun seekTo(positionMs: Long) {
        if (isMusicCasting.value) castManager.seekTo(positionMs)
        else playbackManager.seekTo(positionMs)
    }

    fun seekForward(amountMs: Long = 15_000L) {
        if (isMusicCasting.value) {
            val pos =
                (castManager.castState.value.currentPosition + amountMs).coerceAtMost(
                    playbackState.value.durationMs,
                )
            castManager.seekTo(pos)
        } else {
            val pos =
                (playbackState.value.positionMs + amountMs).coerceAtMost(
                    playbackState.value.durationMs,
                )
            playbackManager.seekTo(pos)
        }
    }

    fun seekBackward(amountMs: Long = 15_000L) {
        if (isMusicCasting.value) {
            val pos = (castManager.castState.value.currentPosition - amountMs).coerceAtLeast(0L)
            castManager.seekTo(pos)
        } else {
            val pos = (playbackState.value.positionMs - amountMs).coerceAtLeast(0L)
            playbackManager.seekTo(pos)
        }
    }

    fun skipNext() {
        if (isMusicCasting.value) {
            castManager.skipMusicTrack(forward = true)
        } else {
            playbackManager.skipToNext()
        }
    }

    fun skipPrevious() {
        if (isMusicCasting.value) {
            castManager.skipMusicTrack(forward = false)
        } else {
            playbackManager.skipToPrevious()
        }
    }

    fun skipToPreviousTrack() {
        if (isMusicCasting.value) {
            castManager.skipMusicTrack(forward = false)
        } else {
            playbackManager.getPlayer()?.seekToPreviousMediaItem()
        }
    }

    fun skipToIndex(index: Int) {
        if (isMusicCasting.value) {
            queueManager.setCurrentIndex(index)
            loadQueueOnCast(index, 0L)
        } else {
            playbackManager.seekToIndex(index)
            queueManager.setCurrentIndex(index)
        }
    }

    fun toggleShuffle() {
        val casting = isMusicCasting.value
        val positionMs =
            if (casting) castManager.castState.value.currentPosition
            else playbackState.value.positionMs
        queueManager.toggleShuffle(positionMs)
        if (casting) loadQueueOnCast(queueManager.currentIndex.value, positionMs)
    }

    fun cycleRepeatMode() {
        val next =
            when (playbackState.value.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
        playbackManager.updateRepeatMode(next)
        queueManager.saveRepeatMode(next)
        playbackManager.getPlayer()?.repeatMode =
            when (next) {
                RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                RepeatMode.ALL -> Player.REPEAT_MODE_ALL
                RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            }
        if (isMusicCasting.value) castManager.setMusicRepeatMode(next)
    }

    fun toggleLyrics() {
        _showLyrics.value = !_showLyrics.value
    }

    fun addNext(tracks: List<AfinityTrack>) = queueManager.addNext(tracks)

    fun addLast(tracks: List<AfinityTrack>) = queueManager.addLast(tracks)

    fun removeFromQueue(index: Int) = queueManager.removeAt(index)

    fun moveInQueue(from: Int, to: Int) = queueManager.moveTrack(from, to)

    fun clearQueue() = queueManager.clearQueue()

    fun playInstantMix(itemId: UUID, onEmpty: () -> Unit = {}) {
        viewModelScope.launch {
            val tracks = runCatching {
                musicRepository.getInstantMix(itemId)
            }
                .getOrDefault(emptyList())
            if (tracks.isNotEmpty()) playQueue(tracks) else onEmpty()
        }
    }

    fun startRadio(seed: RadioSeed, mode: RadioMode) {
        radioManager.startRadio(seed, mode)
    }

    fun toggleCurrentTrackFavorite() {
        val track = playbackState.value.currentTrack ?: return
        val newFav = !track.favorite
        val updated = track.copy(favorite = newFav)
        playbackManager.updateTrack(updated)
        queueManager.updateTrackInQueue(updated)
        viewModelScope.launch {
            runCatching { musicRepository.setFavorite(track.id, newFav) }
                .onSuccess { appDataRepository.updateTrackFavoriteStatus(track, newFav) }
                .onFailure {
                    playbackManager.updateTrack(track)
                    queueManager.updateTrackInQueue(track)
                }
        }
    }

    fun setSleepTimer(durationMs: Long) = playbackManager.setSleepTimer(durationMs)

    fun cancelSleepTimer() = playbackManager.cancelSleepTimer()
}
