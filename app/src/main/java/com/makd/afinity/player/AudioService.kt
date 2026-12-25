package com.makd.afinity.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaCodecList
import android.os.Bundle
import android.os.Handler
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.makd.afinity.MainActivity
import com.makd.afinity.R
import com.makd.afinity.cast.CastManager
import com.makd.afinity.data.image.ImageUrlResolver
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.music.RepeatMode
import com.makd.afinity.data.models.player.SeekStep
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.auth.AuthRepository
import com.makd.afinity.data.repository.music.MusicRepository
import com.makd.afinity.player.audiobook.JellyfinAudiobookReporter
import com.makd.afinity.player.audiobook.JellyfinAudiobookStarter
import com.makd.afinity.player.audiobookshelf.AbsPlaybackStarter
import com.makd.afinity.player.audiobookshelf.AudiobookPlayerSettings
import com.makd.afinity.player.audiobookshelf.AudiobookSource
import com.makd.afinity.player.audiobookshelf.AudiobookshelfEqualizerManager
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlaybackManager
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlayer
import com.makd.afinity.player.audiobookshelf.AudiobookshelfProgressSyncer
import com.makd.afinity.player.audiobookshelf.AudiobookshelfSkipSilenceManager
import com.makd.afinity.player.music.MusicEqualizerManager
import com.makd.afinity.player.music.MusicPlaybackManager
import com.makd.afinity.player.music.MusicProgressReporter
import com.makd.afinity.player.music.MusicQueueManager
import com.makd.afinity.player.music.RadioManager
import com.makd.afinity.widget.AudioWidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlin.math.pow
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

@UnstableApi
@AndroidEntryPoint
class AudioService : MediaLibraryService() {

    enum class ActiveEngine {
        NONE,
        ABS,
        MUSIC,
    }

    companion object {
        const val ACTION_ENGINE_ABS = "com.makd.afinity.player.ACTION_ENGINE_ABS"
        const val ACTION_ENGINE_MUSIC = "com.makd.afinity.player.ACTION_ENGINE_MUSIC"
        const val ACTION_STOP = "com.makd.afinity.player.ACTION_STOP"
        const val ACTION_PAUSE_FOR_CAST = "com.makd.afinity.player.ACTION_PAUSE_FOR_CAST"
        private const val DEFAULT_BUFFER_SIZE_MB = 64

        const val COMMAND_REWIND = "action_rewind"
        const val COMMAND_FORWARD = "action_forward"
        const val COMMAND_SHUFFLE_ALL = "action_shuffle_all"
        const val COMMAND_RESUME_MUSIC = "action_resume_music"
        const val COMMAND_PLAY_ABS_ITEM = "action_play_abs_item"
        const val ARG_ITEM_ID = "item_id"
        const val ARG_EPISODE_ID = "episode_id"
        private const val COMMAND_SHUFFLE = "action_shuffle"
        private const val COMMAND_REPEAT = "action_repeat"
        private const val SHUFFLE_ALL_TRACK_COUNT = 200

        private const val CHANNEL_ID = "afinity_audio_playback"
        private const val MUSIC_POSITION_SAVE_TICKS = 10
        private const val RESUME_PREVIEW_MEDIA_ID = "afinity_resume_preview"
        private const val RESUMPTION_SHUTDOWN_NOTIFICATION_ID = 4107
        private val RESUMPTION_TIMEOUT = 8.seconds

        private val ABS_AUDIO_ATTRIBUTES =
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .build()

        private val MUSIC_AUDIO_ATTRIBUTES =
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()
    }

    @Inject lateinit var absPlaybackManager: AudiobookshelfPlaybackManager
    @Inject lateinit var absPlayer: AudiobookshelfPlayer
    @Inject lateinit var absProgressSyncer: AudiobookshelfProgressSyncer
    @Inject lateinit var absEqualizerManager: AudiobookshelfEqualizerManager
    @Inject lateinit var absSkipSilenceManager: AudiobookshelfSkipSilenceManager
    @Inject lateinit var audiobookPlayerSettings: AudiobookPlayerSettings
    @Inject lateinit var musicPlaybackManager: MusicPlaybackManager
    @Inject lateinit var musicEqualizerManager: MusicEqualizerManager
    @Inject lateinit var musicQueueManager: MusicQueueManager
    @Inject lateinit var musicProgressReporter: MusicProgressReporter
    @Inject lateinit var radioManager: RadioManager
    @Inject lateinit var securePreferencesRepository: SecurePreferencesRepository
    @Inject lateinit var preferencesRepository: PreferencesRepository
    @Inject lateinit var sessionManager: SessionManager
    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var lastPlaybackStore: LastPlaybackStore
    @Inject lateinit var imageUrlResolver: ImageUrlResolver
    @Inject lateinit var absPlaybackStarter: AbsPlaybackStarter
    @Inject lateinit var jellyfinAudiobookStarter: JellyfinAudiobookStarter
    @Inject lateinit var jellyfinAudiobookReporter: JellyfinAudiobookReporter
    @Inject lateinit var musicRepository: MusicRepository
    @Inject lateinit var audioWidgetUpdater: AudioWidgetUpdater
    @Inject lateinit var castManager: CastManager
    @Inject lateinit var streamAddresses: AudioStreamAddresses
    @Inject lateinit var errorRecovery: AudioErrorRecovery

    private var mediaSession: MediaLibrarySession? = null
    private var exoPlayer: ExoPlayer? = null
    private val activeEngineRef = AtomicReference(ActiveEngine.NONE)
    var activeEngine: ActiveEngine
        get() = activeEngineRef.get()
        private set(value) {
            activeEngineRef.set(value)
        }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var positionUpdateJob: Job? = null
    private var musicQueueJob: Job? = null
    private var musicRearrangeJob: Job? = null
    private var skipSilenceJob: Job? = null

    @Volatile private var bufferSizeMb = DEFAULT_BUFFER_SIZE_MB

    override fun onCreate() {
        super.onCreate()
        audioWidgetUpdater.startIfWidgetsPlaced()
        createNotificationChannel()
        serviceScope.launch {
            preferencesRepository.getBufferSizeMbFlow().collect { bufferSizeMb = it }
        }
        initializePlayer(bufferSizeMb)
        serviceScope.launch {
            combine(audiobookPlayerSettings.seekBack, audiobookPlayerSettings.seekForward) {
                    back,
                    forward ->
                    back to forward
                }
                .drop(1)
                .collect {
                    if (activeEngine == ActiveEngine.ABS) {
                        mediaSession?.setCustomLayout(absCustomLayout())
                    }
                }
        }
    }

    private inner class AudiobookAwarePlayer(private val exo: ExoPlayer) : ForwardingPlayer(exo) {
        override fun play() {
            beforeResume()
            super.play()
        }

        override fun setPlayWhenReady(playWhenReady: Boolean) {
            if (playWhenReady) beforeResume()
            super.setPlayWhenReady(playWhenReady)
        }

        override fun seekTo(positionMs: Long) {
            afterExternalSeek()
            super.seekTo(positionMs)
        }

        override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
            afterExternalSeek()
            super.seekTo(mediaItemIndex, positionMs)
        }

        private fun beforeResume() {
            if (activeEngine != ActiveEngine.ABS || exo.playWhenReady) return
            absPlayer.applySmartRewind(exo)
        }

        private fun afterExternalSeek() {
            if (activeEngine == ActiveEngine.ABS) absPlayer.onExternalSeek()
        }
    }

    private fun createNotificationChannel() {
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.playback_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun initializePlayer(bufferSizeMb: Int) {
        val audioBufferSizeMb = minOf(bufferSizeMb, 16)
        val loadControl =
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(15_000, 300_000, 2_500, 5_000)
                .setTargetBufferBytes(audioBufferSizeMb * 1024 * 1024)
                .build()

        val renderersFactory =
            object : DefaultRenderersFactory(this) {
                    override fun buildAudioRenderers(
                        context: Context,
                        extensionRendererMode: Int,
                        mediaCodecSelector: MediaCodecSelector,
                        enableDecoderFallback: Boolean,
                        audioSink: AudioSink,
                        eventHandler: Handler,
                        eventListener: AudioRendererEventListener,
                        out: ArrayList<Renderer>,
                    ) {
                        val eac3SafeSelector =
                            MediaCodecSelector { mimeType, requiresSecure, requiresTunneling ->
                                val infos =
                                    MediaCodecUtil.getDecoderInfos(
                                        mimeType,
                                        requiresSecure,
                                        requiresTunneling,
                                    )
                                if (
                                    mimeType == MimeTypes.AUDIO_E_AC3_JOC ||
                                        mimeType == MimeTypes.AUDIO_E_AC3
                                )
                                    infos.filter { it.softwareOnly }
                                else infos
                            }
                        super.buildAudioRenderers(
                            context,
                            extensionRendererMode,
                            eac3SafeSelector,
                            enableDecoderFallback,
                            audioSink,
                            eventHandler,
                            eventListener,
                            out,
                        )
                    }
                }
                .setEnableDecoderFallback(true)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

        val retryPolicy =
            object : DefaultLoadErrorHandlingPolicy() {
                override fun getRetryDelayMsFor(
                    loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo,
                ): Long {
                    val e = loadErrorInfo.exception
                    if (
                        e is HttpDataSource.InvalidResponseCodeException &&
                            e.responseCode in 400..499
                    ) {
                        return C.TIME_UNSET
                    }
                    return minOf(1_000L shl loadErrorInfo.errorCount.coerceAtMost(5), 30_000L)
                }

                override fun getMinimumLoadableRetryCount(dataType: Int) = 3
            }

        exoPlayer =
            ExoPlayer.Builder(this, renderersFactory)
                .setAudioAttributes(MUSIC_AUDIO_ATTRIBUTES, true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .setLoadControl(loadControl)
                .setMediaSourceFactory(
                    DefaultMediaSourceFactory(
                            DynamicDataSourceFactory(
                                applicationContext,
                                sessionManager,
                                securePreferencesRepository,
                                activeEngineRef,
                                audiobookSource = { absPlaybackManager.playbackState.value.source },
                                streamAddresses = streamAddresses,
                            ),
                        )
                        .setLoadErrorHandlingPolicy(retryPolicy),
                )
                .build()
                .apply {
                    addListener(playerListener)
                    addAnalyticsListener(analyticsListener)
                }

        skipSilenceJob = serviceScope.launch {
            absSkipSilenceManager.isEnabled.collect { enabled ->
                exoPlayer?.skipSilenceEnabled = enabled && activeEngine == ActiveEngine.ABS
            }
        }

        val pendingIntent =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        mediaSession =
            MediaLibrarySession.Builder(
                    this,
                    AudiobookAwarePlayer(exoPlayer!!),
                    AudioServiceCallback(),
                )
                .setId("afinity_audio")
                .setSessionActivity(pendingIntent)
                .build()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(CHANNEL_ID)
                .setChannelName(R.string.playback_channel_name)
                .build()
                .apply { setSmallIcon(R.drawable.ic_launcher_monochrome) },
        )

        addSession(mediaSession!!)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_ENGINE_ABS -> {
                ensurePlayerInitialized()
                switchToAbs()
            }
            ACTION_ENGINE_MUSIC -> {
                ensurePlayerInitialized()
                switchToMusic()
            }
            ACTION_STOP -> tearDown()
            ACTION_PAUSE_FOR_CAST -> pauseForCast()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun ensurePlayerInitialized() {
        if (exoPlayer == null || mediaSession == null) {
            Timber.d("AudioService: re-initializing after tearDown")
            initializePlayer(bufferSizeMb)
        }
    }

    private fun switchToAbs() {
        if (activeEngine == ActiveEngine.ABS) {

            Timber.d("AudioService: switchToAbs() — already ABS, no-op")
            return
        }
        Timber.d(
            "AudioService: switchToAbs() from engine=$activeEngine — musicTrack=${musicPlaybackManager.state.value.currentTrack?.name}",
        )
        activeEngine = ActiveEngine.ABS
        exoPlayer?.repeatMode = Player.REPEAT_MODE_OFF
        exoPlayer?.setAudioAttributes(ABS_AUDIO_ATTRIBUTES, true)
        musicEqualizerManager.releaseEqualizer()
        exoPlayer
            ?.audioSessionId
            ?.takeIf { it != C.AUDIO_SESSION_ID_UNSET }
            ?.let { absEqualizerManager.attachToSession(it) }
        val posMs = exoPlayer?.currentPosition ?: 0L
        musicProgressReporter.onPlaybackStopped(posMs)
        musicPlaybackManager.clearPlayer()
        musicPlaybackManager.updateTrack(null)
        musicQueueJob?.cancel()
        musicRearrangeJob?.cancel()
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        mediaSession?.setCustomLayout(absCustomLayout())
    }

    private fun switchToMusic() {
        if (activeEngine == ActiveEngine.MUSIC) return
        Timber.d("AudioService: switching to Music engine")
        activeEngine = ActiveEngine.MUSIC
        exoPlayer?.setAudioAttributes(MUSIC_AUDIO_ATTRIBUTES, true)
        absEqualizerManager.releaseEqualizer()
        exoPlayer
            ?.audioSessionId
            ?.takeIf { it != C.AUDIO_SESSION_ID_UNSET }
            ?.let { musicEqualizerManager.attachToSession(it) }
        absProgressSyncer.stopSyncing()
        endJellyfinAudiobook()
        absPlaybackManager.clearSession()
        stopPositionUpdates()
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        musicPlaybackManager.setPlayer(exoPlayer!!)
        val savedRepeat = musicQueueManager.repeatMode
        musicPlaybackManager.updateRepeatMode(savedRepeat)
        exoPlayer?.repeatMode =
            when (savedRepeat) {
                RepeatMode.ONE -> Player.REPEAT_MODE_ONE
                RepeatMode.ALL -> Player.REPEAT_MODE_ALL
                RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            }
        startMusicQueueListener()
        startMusicRearrangeListener()
        mediaSession?.setCustomLayout(
            musicCustomLayout(
                musicQueueManager.shuffled.value,
                exoPlayer?.repeatMode ?: Player.REPEAT_MODE_OFF,
            ),
        )
    }

    private fun pauseForCast() {
        if (activeEngine != ActiveEngine.MUSIC) return
        Timber.d("AudioService: pausing music for Cast takeover")
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        musicQueueJob?.cancel()
        musicRearrangeJob?.cancel()
        activeEngine = ActiveEngine.NONE
    }

    private fun tearDown() {
        Timber.d("AudioService: tear down")
        errorRecovery.cancel()
        if (activeEngine == ActiveEngine.MUSIC) {
            musicProgressReporter.onPlaybackStopped(exoPlayer?.currentPosition ?: 0L)
        }
        endJellyfinAudiobook()
        absPlaybackManager.clearSession()
        musicPlaybackManager.clearPlayer()
        musicPlaybackManager.updateTrack(null)
        activeEngine = ActiveEngine.NONE
        mediaSession?.run {
            removeSession(this)
            player.release()
            release()
            mediaSession = null
        }
        exoPlayer = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private class DynamicDataSourceFactory(
        private val context: Context,
        private val sessionManager: SessionManager,
        private val securePreferencesRepository: SecurePreferencesRepository,
        private val activeEngineRef: AtomicReference<ActiveEngine>,
        private val audiobookSource: () -> AudiobookSource,
        private val streamAddresses: AudioStreamAddresses,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource {
            val engine = activeEngineRef.get()
            val headers =
                when {
                    engine == ActiveEngine.ABS && audiobookSource() == AudiobookSource.ABS -> {
                        val token = securePreferencesRepository.getCachedAudiobookshelfToken()
                        if (token != null) mapOf("Authorization" to "Bearer $token") else emptyMap()
                    }
                    else -> {
                        val token = sessionManager.getCurrentApiClient()?.accessToken ?: ""
                        mapOf("Authorization" to "MediaBrowser Token=\"$token\"")
                    }
                }
            val httpFactory =
                DefaultHttpDataSource.Factory()
                    .setAllowCrossProtocolRedirects(true)
                    .setConnectTimeoutMs(15_000)
                    .setReadTimeoutMs(15_000)
                    .setDefaultRequestProperties(headers)
            val dataSource = DefaultDataSource.Factory(context, httpFactory).createDataSource()
            return ResolvingDataSource(dataSource, streamAddresses)
        }
    }

    private val playerListener =
        object : Player.Listener {
            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                val player = exoPlayer ?: return
                when (activeEngine) {
                    ActiveEngine.ABS -> {
                        if (
                            isJellyfinAudiobook() &&
                                oldPosition.mediaItemIndex != newPosition.mediaItemIndex
                        ) {
                            jellyfinAudiobookReporter.onPartChanged(
                                oldIndex = oldPosition.mediaItemIndex,
                                oldPositionMs = oldPosition.positionMs,
                                newIndex = newPosition.mediaItemIndex,
                                ended = reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION,
                            )
                        }
                        updateAbsPosition(player)
                    }
                    ActiveEngine.MUSIC -> {
                        musicPlaybackManager.updatePosition(
                            positionMs = player.currentPosition,
                            bufferedPositionMs = player.bufferedPosition,
                            durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L,
                            discontinuity = reason != Player.DISCONTINUITY_REASON_INTERNAL,
                        )
                    }
                    ActiveEngine.NONE -> {}
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                when (activeEngine) {
                    ActiveEngine.ABS -> {
                        musicEqualizerManager.releaseEqualizer()
                        absEqualizerManager.attachToSession(audioSessionId)
                    }
                    ActiveEngine.MUSIC -> {
                        absEqualizerManager.releaseEqualizer()
                        musicEqualizerManager.attachToSession(audioSessionId)
                    }
                    else -> {}
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    errorRecovery.onPlaying()
                    recordNowPlayingDisplay()
                }
                when (activeEngine) {
                    ActiveEngine.ABS -> {
                        absPlaybackManager.updatePlayingState(isPlaying)
                        recordAbsPlayback()
                        if (isJellyfinAudiobook()) {
                            if (isPlaying) startPositionUpdates() else stopPositionUpdates()
                            jellyfinAudiobookReporter.onLocalPlayingChanged(isPlaying)
                        } else if (isPlaying) {
                            startPositionUpdates()
                            absProgressSyncer.startSyncing()
                        } else {
                            stopPositionUpdates()
                            serviceScope.launch { absProgressSyncer.syncNow() }
                            absProgressSyncer.stopSyncing()
                        }
                    }
                    ActiveEngine.MUSIC -> {
                        musicPlaybackManager.updatePlayingState(isPlaying)
                        val positionMs = exoPlayer?.currentPosition ?: 0L
                        if (isPlaying) {
                            currentSessionKey()?.let {
                                lastPlaybackStore.recordMusic(it, positionMs)
                            }
                            startPositionUpdates()
                            musicProgressReporter.startProgressUpdates(
                                getPositionMs = { musicPlaybackManager.state.value.positionMs },
                                isPaused = { !musicPlaybackManager.state.value.isPlaying },
                            )
                        } else {
                            lastPlaybackStore.recordMusicPosition(positionMs)
                            stopPositionUpdates()
                            musicProgressReporter.stopProgressUpdates()
                        }
                    }
                    ActiveEngine.NONE -> {}
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                when (activeEngine) {
                    ActiveEngine.ABS ->
                        when (state) {
                            Player.STATE_BUFFERING -> absPlaybackManager.updateBufferingState(true)
                            Player.STATE_READY -> absPlaybackManager.updateBufferingState(false)
                            Player.STATE_ENDED -> {
                                absPlaybackManager.updatePlayingState(false)
                                stopPositionUpdates()
                                val duration = absPlaybackManager.playbackState.value.duration
                                if (duration > 0) {
                                    absPlaybackManager.updatePosition(duration, duration)
                                }
                                absPlayer.closeSession()
                            }
                            Player.STATE_IDLE -> absPlaybackManager.updateBufferingState(false)
                        }
                    ActiveEngine.MUSIC ->
                        when (state) {
                            Player.STATE_BUFFERING ->
                                musicPlaybackManager.updateBufferingState(true)
                            Player.STATE_READY -> musicPlaybackManager.updateBufferingState(false)
                            Player.STATE_ENDED -> {
                                musicPlaybackManager.updatePlayingState(false)
                                stopPositionUpdates()
                                musicProgressReporter.onPlaybackStopped(
                                    exoPlayer?.currentPosition ?: 0L,
                                    isEnded = true,
                                )
                                musicPlaybackManager.stop()
                                startService(
                                    Intent(this@AudioService, AudioService::class.java)
                                        .setAction(ACTION_STOP),
                                )
                            }
                            Player.STATE_IDLE -> musicPlaybackManager.updateBufferingState(false)
                        }
                    ActiveEngine.NONE -> {}
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (mediaItem != null && activeEngine != ActiveEngine.NONE) {
                    recordNowPlayingDisplay()
                }
                if (activeEngine != ActiveEngine.MUSIC) return
                if (mediaItem == null) {
                    musicProgressReporter.onPlaybackStopped(
                        musicPlaybackManager.state.value.positionMs,
                    )
                    if (musicQueueManager.queue.value.isEmpty()) {
                        musicPlaybackManager.updateTrack(null)
                    }
                    return
                }
                musicProgressReporter.onTrackTransition(
                    previousPositionMs = musicPlaybackManager.state.value.positionMs,
                    previousEnded =
                        reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                            reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT,
                )
                val newIndex = exoPlayer?.currentMediaItemIndex ?: 0
                musicQueueManager.onTrackChanged(newIndex)
                lastPlaybackStore.recordMusicPosition(exoPlayer?.currentPosition ?: 0L)
                val track = musicQueueManager.currentTrack
                musicPlaybackManager.updateTrack(track)
                musicPlaybackManager.updateServerTranscode(
                    track != null && musicQueueManager.isServerTranscode(track.id),
                )
                if (track != null) {
                    applyNormalizationGain(track)
                    musicProgressReporter.onPlaybackStarted(
                        trackId = track.id,
                        playSessionId = musicQueueManager.playSessionIdFor(track.id),
                        playMethod = musicQueueManager.playMethodFor(track.id),
                    )
                }
                radioManager.onTrackChanged(track)
                resolveAroundCurrent()
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                if (activeEngine != ActiveEngine.MUSIC) return
                val mode =
                    when (repeatMode) {
                        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                        else -> RepeatMode.OFF
                    }
                musicPlaybackManager.updateRepeatMode(mode)
                musicQueueManager.saveRepeatMode(mode)
                val isShuffled = musicPlaybackManager.state.value.shuffled
                mediaSession?.setCustomLayout(musicCustomLayout(isShuffled, repeatMode))
            }

            override fun onPlayerError(error: PlaybackException) {
                when (activeEngine) {
                    ActiveEngine.ABS -> {
                        Timber.e(error, "ABS playback error")
                        absPlaybackManager.updatePlayingState(false)
                        absPlaybackManager.updateBufferingState(false)
                        absPlaybackManager.updatePlayerError(error.message ?: "Playback failed")
                        val player = exoPlayer ?: return
                        errorRecovery.resumeWhenServerAnswers(serviceScope, player, error)
                    }
                    ActiveEngine.MUSIC -> {
                        Timber.e(error, "Music playback error")
                        musicPlaybackManager.updateBufferingState(false)
                        val player = exoPlayer ?: return
                        if (errorRecovery.resumeWhenServerAnswers(serviceScope, player, error)) {
                            musicPlaybackManager.updatePlayingState(false)
                        } else if (player.hasNextMediaItem() && errorRecovery.canSkip()) {
                            player.seekToNextMediaItem()
                            player.prepare()
                        } else {
                            musicPlaybackManager.updatePlayingState(false)
                        }
                    }
                    ActiveEngine.NONE -> {}
                }
            }
        }

    private val analyticsListener =
        object : AnalyticsListener {
            override fun onAudioDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                val codecInfo =
                    MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.find {
                        it.name == decoderName
                    }
                val isHardwareAccelerated = codecInfo?.isHardwareAccelerated == true
                when (activeEngine) {
                    ActiveEngine.ABS ->
                        absPlaybackManager.updateAudioDecoder(decoderName, isHardwareAccelerated)
                    ActiveEngine.MUSIC ->
                        musicPlaybackManager.updateAudioDecoder(decoderName, isHardwareAccelerated)
                    else -> {}
                }
            }

            override fun onAudioInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?,
            ) {
                if (activeEngine == ActiveEngine.MUSIC) {
                    musicPlaybackManager.updateAudioCodec(format.sampleMimeType)
                }
            }
        }

    private fun startMusicQueueListener() {
        musicQueueJob?.cancel()
        musicQueueJob = serviceScope.launch {
            launch {
                musicQueueManager.shuffled.collect { shuffled ->
                    if (activeEngine != ActiveEngine.MUSIC) return@collect
                    val repeatMode = exoPlayer?.repeatMode ?: Player.REPEAT_MODE_OFF
                    mediaSession?.setCustomLayout(musicCustomLayout(shuffled, repeatMode))
                }
            }
            musicQueueManager.loadQueueEvents.collectLatest { event ->
                if (System.currentTimeMillis() - event.timestamp < 30_000L) {
                    val player = exoPlayer ?: return@collectLatest
                    if (event.newContext && player.repeatMode == Player.REPEAT_MODE_ONE) {
                        player.repeatMode = Player.REPEAT_MODE_OFF
                    }
                    player.setMediaItems(event.mediaItems, event.startIndex, event.startPositionMs)
                    player.prepare()
                    player.play()
                }
            }
        }
    }

    private fun startMusicRearrangeListener() {
        musicRearrangeJob?.cancel()
        musicRearrangeJob = serviceScope.launch {
            musicQueueManager.rearrangeQueueEvents.collect { event ->
                val player = exoPlayer ?: return@collect
                val currentIdx = player.currentMediaItemIndex
                if (player.mediaItemCount > currentIdx + 1) {
                    player.removeMediaItems(currentIdx + 1, player.mediaItemCount)
                }
                if (currentIdx > 0) {
                    player.removeMediaItems(0, currentIdx)
                }
                val itemsBefore = event.mediaItems.take(event.currentIndex)
                if (itemsBefore.isNotEmpty()) player.addMediaItems(0, itemsBefore)
                val itemsAfter = event.mediaItems.drop(event.currentIndex + 1)
                if (itemsAfter.isNotEmpty())
                    player.addMediaItems(event.currentIndex + 1, itemsAfter)
            }
        }
    }

    private fun resolveAroundCurrent() {
        val startIndex = exoPlayer?.currentMediaItemIndex ?: return
        serviceScope.launch {
            val queue = musicQueueManager.queue.value
            for (index in intArrayOf(startIndex, startIndex + 1)) {
                val track = queue.getOrNull(index) ?: continue
                if (!musicQueueManager.ensureResolved(track)) continue
                musicProgressReporter.updatePlayMethod(
                    track.id,
                    musicQueueManager.playMethodFor(track.id),
                )
                if (track.id == musicQueueManager.currentTrack?.id) {
                    musicPlaybackManager.updateServerTranscode(true)
                }
                val item = musicQueueManager.mediaItemFor(track)
                withContext(Dispatchers.Main) {
                    val player = exoPlayer ?: return@withContext
                    if (
                        index < player.mediaItemCount &&
                            player.getMediaItemAt(index).mediaId == track.id.toString()
                    ) {
                        Timber.d("Replacing media item $index with a transcoded stream")
                        player.replaceMediaItem(index, item)
                    }
                }
            }
        }
    }

    private fun startPositionUpdates() {
        stopPositionUpdates()
        positionUpdateJob = serviceScope.launch {
            var ticks = 0
            while (isActive) {
                val player = exoPlayer ?: break
                when (activeEngine) {
                    ActiveEngine.ABS -> updateAbsPosition(player)
                    ActiveEngine.MUSIC -> {
                        musicPlaybackManager.updatePosition(
                            positionMs = player.currentPosition,
                            bufferedPositionMs = player.bufferedPosition,
                            durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L,
                        )
                        if (++ticks % MUSIC_POSITION_SAVE_TICKS == 0) {
                            lastPlaybackStore.recordMusicPosition(player.currentPosition)
                        }
                    }
                    ActiveEngine.NONE -> break
                }
                delay(1.seconds)
            }
        }
    }

    private fun updateAbsPosition(player: ExoPlayer) {
        val state = absPlaybackManager.playbackState.value
        val idx = player.currentMediaItemIndex
        val posInItemSec = player.currentPosition / 1000.0
        val bufInItemSec = player.bufferedPosition / 1000.0

        var acc = 0.0
        for (i in 0 until idx) acc += state.audioTracks.getOrNull(i)?.duration ?: 0.0
        val totalPosition = acc + posInItemSec

        var bufAcc = 0.0
        for (i in 0 until idx) bufAcc += state.audioTracks.getOrNull(i)?.duration ?: 0.0
        val totalBuffered = bufAcc + bufInItemSec

        absPlaybackManager.updatePosition(totalPosition, totalBuffered)
    }

    private fun stopPositionUpdates() {
        positionUpdateJob?.cancel()
        positionUpdateJob = null
    }

    private fun applyNormalizationGain(track: AfinityTrack?) {
        val player = exoPlayer ?: return
        val gainDb =
            if (track != null && isPlayingSingleAlbum()) {
                track.albumNormalizationGain ?: track.normalizationGain
            } else {
                track?.normalizationGain
            }
        player.volume = if (gainDb == null) 1f else (10f.pow(gainDb / 20f)).coerceIn(0f, 1f)
    }

    private fun isPlayingSingleAlbum(): Boolean {
        val queue = musicQueueManager.queue.value
        if (queue.size < 2) return false
        val albumId = queue.first().albumId ?: return false
        return queue.all { it.albumId == albumId }
    }

    private fun absCustomLayout(): ImmutableList<CommandButton> {
        val back = audiobookPlayerSettings.seekBack.value
        val forward = audiobookPlayerSettings.seekForward.value
        return ImmutableList.of(
            CommandButton.Builder(back.notificationBackIcon())
                .setSessionCommand(SessionCommand(COMMAND_REWIND, Bundle.EMPTY))
                .setDisplayName(getString(R.string.cd_rewind_seconds_fmt, back.seconds))
                .setEnabled(true)
                .build(),
            CommandButton.Builder(forward.notificationForwardIcon())
                .setSessionCommand(SessionCommand(COMMAND_FORWARD, Bundle.EMPTY))
                .setDisplayName(getString(R.string.cd_forward_seconds_fmt, forward.seconds))
                .setEnabled(true)
                .build(),
        )
    }

    private fun SeekStep.notificationBackIcon(): Int =
        when (this) {
            SeekStep.FIVE -> CommandButton.ICON_SKIP_BACK_5
            SeekStep.TEN -> CommandButton.ICON_SKIP_BACK_10
            SeekStep.FIFTEEN -> CommandButton.ICON_SKIP_BACK_15
            SeekStep.THIRTY -> CommandButton.ICON_SKIP_BACK_30
        }

    private fun SeekStep.notificationForwardIcon(): Int =
        when (this) {
            SeekStep.FIVE -> CommandButton.ICON_SKIP_FORWARD_5
            SeekStep.TEN -> CommandButton.ICON_SKIP_FORWARD_10
            SeekStep.FIFTEEN -> CommandButton.ICON_SKIP_FORWARD_15
            SeekStep.THIRTY -> CommandButton.ICON_SKIP_FORWARD_30
        }

    private fun musicCustomLayout(
        shuffled: Boolean = false,
        repeatMode: Int = Player.REPEAT_MODE_OFF,
    ) =
        ImmutableList.of(
            CommandButton.Builder(
                    if (shuffled) CommandButton.ICON_SHUFFLE_ON else CommandButton.ICON_SHUFFLE_OFF,
                )
                .setSessionCommand(SessionCommand(COMMAND_SHUFFLE, Bundle.EMPTY))
                .setDisplayName(if (shuffled) "Shuffle On" else "Shuffle Off")
                .setEnabled(true)
                .build(),
            CommandButton.Builder(
                    when (repeatMode) {
                        Player.REPEAT_MODE_ONE -> CommandButton.ICON_REPEAT_ONE
                        Player.REPEAT_MODE_ALL -> CommandButton.ICON_REPEAT_ALL
                        else -> CommandButton.ICON_REPEAT_OFF
                    },
                )
                .setSessionCommand(SessionCommand(COMMAND_REPEAT, Bundle.EMPTY))
                .setDisplayName("Repeat")
                .setEnabled(true)
                .build(),
        )

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        ensurePlayerInitialized()
        return mediaSession
    }

    private inner class AudioServiceCallback : MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val allCommands =
                MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                    .add(SessionCommand(COMMAND_REWIND, Bundle.EMPTY))
                    .add(SessionCommand(COMMAND_FORWARD, Bundle.EMPTY))
                    .add(SessionCommand(COMMAND_SHUFFLE, Bundle.EMPTY))
                    .add(SessionCommand(COMMAND_REPEAT, Bundle.EMPTY))
                    .add(SessionCommand(COMMAND_SHUFFLE_ALL, Bundle.EMPTY))
                    .add(SessionCommand(COMMAND_RESUME_MUSIC, Bundle.EMPTY))
                    .add(SessionCommand(COMMAND_PLAY_ABS_ITEM, Bundle.EMPTY))
                    .build()
            val layout =
                if (activeEngine == ActiveEngine.MUSIC) {
                    musicCustomLayout(
                        musicQueueManager.shuffled.value,
                        exoPlayer?.repeatMode ?: Player.REPEAT_MODE_OFF,
                    )
                } else {
                    absCustomLayout()
                }
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                .setAvailableSessionCommands(allCommands)
                .setCustomLayout(layout)
                .build()
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootItem =
                MediaItem.Builder()
                    .setMediaId("afinity_root")
                    .setMediaMetadata(
                        MediaMetadata.Builder().setIsBrowsable(true).setIsPlayable(false).build(),
                    )
                    .build()
            return Futures.immediateFuture(LibraryResult.ofItem(rootItem, params))
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            val player =
                exoPlayer
                    ?: return Futures.immediateFuture(SessionResult(SessionError.ERROR_UNKNOWN))
            when (customCommand.customAction) {
                COMMAND_SHUFFLE_ALL -> {
                    serviceScope.launch { shuffleAll() }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                COMMAND_RESUME_MUSIC -> {
                    serviceScope.launch {
                        playResolved { resumeMusic(lastPlaybackStore.readMusicPosition()) }
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                COMMAND_PLAY_ABS_ITEM -> {
                    val itemId =
                        args.getString(ARG_ITEM_ID)
                            ?: return Futures.immediateFuture(
                                SessionResult(SessionError.ERROR_BAD_VALUE),
                            )
                    val episodeId = args.getString(ARG_EPISODE_ID)
                    serviceScope.launch { playResolved { resumeAudiobookItem(itemId, episodeId) } }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                COMMAND_REWIND -> {
                    val step = audiobookPlayerSettings.seekBack.value
                    val handled =
                        activeEngine == ActiveEngine.ABS && absPlayer.skipBackward(step.seconds)
                    if (!handled) player.seekTo(maxOf(0, player.currentPosition - step.millis))
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                COMMAND_FORWARD -> {
                    val step = audiobookPlayerSettings.seekForward.value
                    val handled =
                        activeEngine == ActiveEngine.ABS && absPlayer.skipForward(step.seconds)
                    if (!handled) {
                        val next =
                            if (player.duration != C.TIME_UNSET)
                                minOf(player.duration, player.currentPosition + step.millis)
                            else player.currentPosition + step.millis
                        player.seekTo(next)
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                COMMAND_SHUFFLE -> {
                    musicQueueManager.toggleShuffle(player.currentPosition)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                COMMAND_REPEAT -> {
                    player.repeatMode =
                        when (player.repeatMode) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                            else -> Player.REPEAT_MODE_OFF
                        }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val cast = castManager.castState.value
            if (cast.isMusicCasting || cast.isAbsCasting) {
                if (isForPlayback) {
                    castManager.play()
                    stopIfIdleAfterFailedResumption()
                }
                return Futures.immediateFailedFuture(
                    UnsupportedOperationException("Casting, resumption handled by the cast device"),
                )
            }
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch {
                val resumed =
                    try {
                        if (isForPlayback) {
                            withTimeoutOrNull(RESUMPTION_TIMEOUT) { resolveResumption() }
                        } else {
                            resolveResumptionPreview()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Playback resumption failed")
                        null
                    }
                if (resumed != null) {
                    future.set(resumed)
                } else {
                    future.setException(UnsupportedOperationException("Nothing to resume"))
                    if (isForPlayback) stopIfIdleAfterFailedResumption()
                }
            }
            return future
        }
    }

    private suspend fun resolveResumption(): MediaSession.MediaItemsWithStartPosition? {
        val last = lastPlaybackStore.read() ?: return null
        if (authRepository.ensureAuthenticationRestored() is AuthRepository.RestoreResult.Failed) {
            return null
        }
        if (last.sessionKey != currentSessionKey()) return null
        return when (last) {
            is LastPlayback.Music -> resumeMusic(last.positionMs)
            is LastPlayback.Abs -> resumeAbs(last.itemId, last.episodeId)
            is LastPlayback.JellyfinAudiobook -> resumeJellyfinAudiobook(last.itemId)
        }
    }

    private suspend fun resumeAudiobookItem(
        itemId: String,
        episodeId: String?,
    ): MediaSession.MediaItemsWithStartPosition? {
        val last = lastPlaybackStore.read()
        return if (last is LastPlayback.JellyfinAudiobook && last.itemId == itemId) {
            resumeJellyfinAudiobook(itemId)
        } else {
            resumeAbs(itemId, episodeId)
        }
    }

    private suspend fun resumeJellyfinAudiobook(
        itemId: String,
    ): MediaSession.MediaItemsWithStartPosition? {
        musicPlaybackManager.updateTrack(null)
        switchToAbs()
        val prepared = jellyfinAudiobookStarter.prepareForResumption(itemId) ?: return null
        return MediaSession.MediaItemsWithStartPosition(
            prepared.mediaItems,
            prepared.startIndex,
            prepared.startPositionMs,
        )
    }

    private fun isJellyfinAudiobook(): Boolean =
        activeEngine == ActiveEngine.ABS &&
            absPlaybackManager.playbackState.value.source == AudiobookSource.JELLYFIN

    private fun endJellyfinAudiobook() {
        val state = absPlaybackManager.playbackState.value
        if (state.source == AudiobookSource.JELLYFIN && state.sessionId != null) {
            jellyfinAudiobookReporter.end(state.currentTime)
        }
    }

    private suspend fun resumeMusic(positionMs: Long): MediaSession.MediaItemsWithStartPosition? {
        val queue = musicQueueManager.resumptionQueue() ?: return null
        absPlayer.releaseForEngineSwitch()
        switchToMusic()
        return MediaSession.MediaItemsWithStartPosition(
            queue.mediaItems,
            queue.startIndex,
            positionMs,
        )
    }

    private suspend fun resumeAbs(
        itemId: String,
        episodeId: String?,
    ): MediaSession.MediaItemsWithStartPosition? {
        musicPlaybackManager.updateTrack(null)
        switchToAbs()
        val prepared = absPlaybackStarter.prepareForResumption(itemId, episodeId) ?: return null
        return MediaSession.MediaItemsWithStartPosition(
            prepared.mediaItems,
            prepared.startIndex,
            prepared.startPositionMs,
        )
    }

    private suspend fun playResolved(
        resolve: suspend () -> MediaSession.MediaItemsWithStartPosition?,
    ) {
        if (authRepository.ensureAuthenticationRestored() is AuthRepository.RestoreResult.Failed) {
            return
        }
        val items = withTimeoutOrNull(RESUMPTION_TIMEOUT) { resolve() } ?: return
        ensurePlayerInitialized()
        val player = exoPlayer ?: return
        player.setMediaItems(items.mediaItems, items.startIndex, items.startPositionMs)
        player.prepare()
        player.play()
    }

    private suspend fun resolveResumptionPreview(): MediaSession.MediaItemsWithStartPosition? {
        if (!authRepository.hasValidSavedAuth()) return null
        if (lastPlaybackStore.read() == null) return null
        val display = lastPlaybackStore.readDisplay() ?: return null
        val item =
            MediaItem.Builder()
                .setMediaId(RESUME_PREVIEW_MEDIA_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(display.title)
                        .setArtist(display.subtitle)
                        .setArtworkUri(imageUrlResolver.resolve(display.artworkUri)?.toUri())
                        .setIsPlayable(true)
                        .setIsBrowsable(false)
                        .build(),
                )
                .build()
        return MediaSession.MediaItemsWithStartPosition(listOf(item), 0, C.TIME_UNSET)
    }

    private suspend fun shuffleAll() {
        if (authRepository.ensureAuthenticationRestored() is AuthRepository.RestoreResult.Failed) {
            return
        }
        val tracks = musicRepository.getRandomTracks(SHUFFLE_ALL_TRACK_COUNT)
        if (tracks.isEmpty()) {
            Timber.w("Shuffle all: no tracks returned")
            return
        }
        absPlayer.releaseForEngineSwitch()
        ensurePlayerInitialized()
        switchToMusic()
        radioManager.stopRadio()
        musicQueueManager.loadQueue(tracks, 0)
    }

    private fun stopIfIdleAfterFailedResumption() {
        val player = exoPlayer
        if (player != null && player.mediaItemCount > 0) return
        try {
            val notification =
                NotificationCompat.Builder(this, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_launcher_monochrome)
                    .setContentTitle(getString(R.string.app_name))
                    .setSilent(true)
                    .build()
            ServiceCompat.startForeground(
                this,
                RESUMPTION_SHUTDOWN_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (e: IllegalStateException) {
            Timber.w(e, "Could not enter foreground before stopping after failed resumption")
        }
        stopSelf()
    }

    private fun recordNowPlayingDisplay() {
        val metadata = exoPlayer?.currentMediaItem?.mediaMetadata ?: return
        val title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: return
        lastPlaybackStore.recordDisplay(
            title,
            metadata.artist?.toString()?.takeIf { it.isNotBlank() },
            metadata.artworkUri?.toString(),
        )
    }

    private fun currentSessionKey(): String? =
        sessionManager.currentSession.value?.let {
            LastPlaybackStore.sessionKey(it.serverId, it.userId)
        }

    private fun recordAbsPlayback() {
        val state = absPlaybackManager.playbackState.value
        val itemId = state.itemId ?: return
        val sessionKey = currentSessionKey() ?: return
        if (state.source == AudiobookSource.JELLYFIN) {
            lastPlaybackStore.recordJellyfinAudiobook(sessionKey, itemId)
        } else {
            lastPlaybackStore.recordAbs(sessionKey, itemId, state.episodeId)
        }
    }

    override fun onDestroy() {
        absEqualizerManager.releaseEqualizer()
        musicEqualizerManager.releaseEqualizer()
        if (activeEngine == ActiveEngine.MUSIC) {
            musicProgressReporter.onPlaybackStopped(exoPlayer?.currentPosition ?: 0L)
        }
        endJellyfinAudiobook()
        absPlaybackManager.clearSession()
        musicPlaybackManager.clearPlayer()
        musicPlaybackManager.updateTrack(null)
        mediaSession?.run {
            removeSession(this)
            player.release()
            release()
            mediaSession = null
        }
        stopPositionUpdates()
        musicQueueJob?.cancel()
        musicRearrangeJob?.cancel()
        skipSilenceJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }
}
