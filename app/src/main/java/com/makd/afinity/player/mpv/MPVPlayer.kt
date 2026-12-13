package com.makd.afinity.player.mpv

import android.content.Context
import android.content.res.AssetManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.media3.common.AdPlaybackState
import androidx.media3.common.AudioAttributes
import androidx.media3.common.BasePlayer
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.FlagSet
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.audio.AudioFocusRequestCompat
import androidx.media3.common.audio.AudioManagerCompat
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.Clock
import androidx.media3.common.util.ListenerSet
import androidx.media3.common.util.Size
import androidx.media3.common.util.Util
import com.makd.afinity.BuildConfig
import com.makd.afinity.data.repository.playback.PlaybackCompletion
import dev.jdtech.mpv.MPVLib
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import timber.log.Timber

@androidx.media3.common.util.UnstableApi
class MPVPlayer(
    context: Context,
    private val audioAttributes: AudioAttributes = AudioAttributes.DEFAULT,
    private val handleAudioFocus: Boolean = true,
    private var trackSelectionParameters: TrackSelectionParameters =
        TrackSelectionParameters.DEFAULT,
    private val seekBackIncrement: Long = C.DEFAULT_SEEK_BACK_INCREMENT_MS,
    private val seekForwardIncrement: Long = C.DEFAULT_SEEK_FORWARD_INCREMENT_MS,
    private val pauseAtEndOfMediaItems: Boolean = false,
    private val videoOutput: String = "gpu-next",
    private val audioOutput: String = "aaudio",
    private val hwDec: String = "mediacodec",
    private val bufferSizeMb: Int = 64,
    private val gpuApi: String = "opengl",
    private val hdrPassthrough: Boolean = true,
    private val toneMapping: String = "auto",
    private val hdrPeakDetection: Boolean = true,
    private val initialOptions: List<Pair<String, String>> = emptyList(),
) : BasePlayer(), MPVLib.EventObserver, AudioManager.OnAudioFocusChangeListener {

    @Volatile private var lib: MPVLib? = null
    private val calls = MpvCallQueue()
    private val mpv = MpvCalls()
    private val audioManager: AudioManager by lazy { context.getSystemService()!! }
    private var audioFocusCallback: () -> Unit = {}
    private var resumeOnFocusGain = false
    val isPausedForFocusLoss: Boolean
        get() = resumeOnFocusGain

    private lateinit var audioFocusRequest: AudioFocusRequestCompat
    private val handler = Handler(context.mainLooper)
    private val subtitleExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "mpv-subtitles").apply { isDaemon = true }
    }
    private val nativeLock = ReentrantReadWriteLock()
    private val subtitleGeneration = AtomicInteger()
    @Volatile private var effectiveVideoOutput: String = videoOutput
    @Volatile private var boundInputKeys: Set<String> = emptySet()

    private constructor(
        builder: Builder,
    ) : this(
        context = builder.context,
        audioAttributes = builder.audioAttributes,
        handleAudioFocus = builder.handleAudioFocus,
        trackSelectionParameters = builder.trackSelectionParameters,
        seekBackIncrement = builder.seekBackIncrementMs,
        seekForwardIncrement = builder.seekForwardIncrementMs,
        pauseAtEndOfMediaItems = builder.pauseAtEndOfMediaItems,
        videoOutput = builder.videoOutput,
        audioOutput = builder.audioOutput,
        hwDec = builder.hwDec,
        bufferSizeMb = builder.bufferSizeMb,
        gpuApi = builder.gpuApi,
        hdrPassthrough = builder.hdrPassthrough,
        toneMapping = builder.toneMapping,
        hdrPeakDetection = builder.hdrPeakDetection,
        initialOptions = builder.initialOptions,
    )

    class Builder(val context: Context) {
        var audioAttributes: AudioAttributes = AudioAttributes.DEFAULT
            private set

        var handleAudioFocus: Boolean = true
            private set

        var trackSelectionParameters: TrackSelectionParameters = TrackSelectionParameters.DEFAULT
            private set

        var seekBackIncrementMs: Long = C.DEFAULT_SEEK_BACK_INCREMENT_MS
            private set

        var seekForwardIncrementMs: Long = C.DEFAULT_SEEK_FORWARD_INCREMENT_MS
            private set

        var pauseAtEndOfMediaItems: Boolean = false
            private set

        var videoOutput: String = "gpu-next"
            private set

        var audioOutput: String = "aaudio"
            private set

        var hwDec: String = "mediacodec"
            private set

        var bufferSizeMb: Int = 64
            private set

        var gpuApi: String = "opengl"
            private set

        var hdrPassthrough: Boolean = true
            private set

        var toneMapping: String = "auto"
            private set

        var hdrPeakDetection: Boolean = true
            private set

        var initialOptions: List<Pair<String, String>> = emptyList()
            private set

        fun setAudioAttributes(audioAttributes: AudioAttributes, handleAudioFocus: Boolean) =
            apply {
                this.audioAttributes = audioAttributes
                this.handleAudioFocus = handleAudioFocus
            }

        fun setTrackSelectionParameters(trackSelectionParameters: TrackSelectionParameters) =
            apply {
                this.trackSelectionParameters = trackSelectionParameters
            }

        fun setSeekBackIncrementMs(seekBackIncrementMs: Long) = apply {
            this.seekBackIncrementMs = seekBackIncrementMs
        }

        fun setSeekForwardIncrementMs(seekForwardIncrementMs: Long) = apply {
            this.seekForwardIncrementMs = seekForwardIncrementMs
        }

        fun setPauseAtEndOfMediaItems(pauseAtEndOfMediaItems: Boolean) = apply {
            this.pauseAtEndOfMediaItems = pauseAtEndOfMediaItems
        }

        fun setVideoOutput(videoOutput: String) = apply { this.videoOutput = videoOutput }

        fun setAudioOutput(audioOutput: String) = apply { this.audioOutput = audioOutput }

        fun setHwDec(hwDec: String) = apply { this.hwDec = hwDec }

        fun setBufferSizeMb(sizeMb: Int) = apply { this.bufferSizeMb = sizeMb }

        fun setGpuApi(gpuApi: String) = apply { this.gpuApi = gpuApi }

        fun setHdrPassthrough(hdrPassthrough: Boolean) = apply {
            this.hdrPassthrough = hdrPassthrough
        }

        fun setToneMapping(toneMapping: String) = apply { this.toneMapping = toneMapping }

        fun setHdrPeakDetection(hdrPeakDetection: Boolean) = apply {
            this.hdrPeakDetection = hdrPeakDetection
        }

        fun setInitialOptions(initialOptions: List<Pair<String, String>>) = apply {
            this.initialOptions = initialOptions
        }

        fun build() = MPVPlayer(this)
    }

    private fun buildNative(context: Context) {
        val configDir = File(context.filesDir, "mpv")
        val cacheDir = File(context.cacheDir, "mpv")

        setupDirectories(context, configDir, cacheDir)

        val mpv =
            MPVLib.create(context) ?: throw IllegalStateException("MPVLib.create() returned null")
        try {
            configureAndStart(mpv, configDir, cacheDir)
        } catch (e: RuntimeException) {
            runCatching { mpv.destroy() }
            throw e
        }
        lib = mpv
    }

    private fun configureAndStart(mpv: MPVLib, configDir: File, cacheDir: File) {
        mpv.requestLogMessages(if (BuildConfig.DEBUG) "v" else "warn")

        val useVulkan = gpuApi == "vulkan"
        val effectiveHwDec = if (useVulkan && hwDec == "mediacodec") "mediacodec-copy" else hwDec

        Timber.d(
            "MPVPlayer init: vo=$videoOutput, ao=$audioOutput, hwdec=$effectiveHwDec, gpu-api=$gpuApi",
        )

        mpv.setOptionString("config", "yes")
        mpv.setOptionString("config-dir", configDir.path)
        for (opt in arrayOf("gpu-shader-cache-dir", "icc-cache-dir")) mpv.setOptionString(
            opt,
            cacheDir.path,
        )
        mpv.setOptionString("profile", "fast")
        mpv.setOptionString("vo", videoOutput)
        mpv.setOptionString("ao", audioOutput)
        mpv.setOptionString("gpu-api", gpuApi)
        mpv.setOptionString("gpu-context", if (useVulkan) "androidvk" else "android")
        if (!useVulkan) mpv.setOptionString("opengl-es", "yes")
        mpv.setOptionString("vid", "no")

        mpv.setOptionString("target-colorspace-hint", if (hdrPassthrough) "yes" else "no")
        if (toneMapping != "auto") mpv.setOptionString("tone-mapping", toneMapping)
        mpv.setOptionString("hdr-compute-peak", if (hdrPeakDetection) "auto" else "no")

        mpv.setOptionString("hwdec", effectiveHwDec)
        mpv.setOptionString("hwdec-codecs", "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1")

        mpv.setOptionString("tls-verify", "no")
        mpv.setOptionString("stop-playback-on-init-failure", "yes")

        mpv.setOptionString("cache", "auto")
        mpv.setOptionString("demuxer-max-bytes", "${bufferSizeMb}MiB")
        mpv.setOptionString("demuxer-max-back-bytes", "50MiB")
        mpv.setOptionString("cache-secs", "36000")
        mpv.setOptionString("demuxer-readahead-secs", "36000")

        mpv.setOptionString("sub-scale-with-window", "yes")
        mpv.setOptionString("sub-use-margins", "no")
        mpv.setOptionString("sub-auto", "exact")
        mpv.setOptionString("sub-visibility", "yes")

        mpv.setOptionString("force-window", "no")
        mpv.setOptionString("keep-open", "always")
        mpv.setOptionString("save-position-on-quit", "no")
        mpv.setOptionString("ytdl", "no")
        mpv.setOptionString("audio-set-media-role", "yes")

        for ((name, value) in initialOptions) mpv.setOptionString(name, value)

        mpv.init()

        effectiveVideoOutput =
            mpv.getPropertyString("vo")?.takeIf { it.isNotBlank() } ?: videoOutput
        boundInputKeys = readBoundInputKeys(configDir)

        val audioSessionId = audioManager.generateAudioSessionId()
        if (audioSessionId != AudioManager.ERROR) {
            mpv.setPropertyInt("audiotrack-session-id", audioSessionId)
            mpv.setPropertyInt("aaudio-session-id", audioSessionId)
        }

        mpv.addObserver(this)

        arrayOf(
                Property("track-list", MPVLib.MpvFormat.MPV_FORMAT_STRING),
                Property("paused", MPVLib.MpvFormat.MPV_FORMAT_FLAG),
                Property("paused-for-cache", MPVLib.MpvFormat.MPV_FORMAT_FLAG),
                Property("eof-reached", MPVLib.MpvFormat.MPV_FORMAT_FLAG),
                Property("seekable", MPVLib.MpvFormat.MPV_FORMAT_FLAG),
                Property("time-pos", MPVLib.MpvFormat.MPV_FORMAT_INT64),
                Property("duration", MPVLib.MpvFormat.MPV_FORMAT_INT64),
                Property("demuxer-cache-time", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE),
                Property("speed", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE),
                Property("playlist-count", MPVLib.MpvFormat.MPV_FORMAT_INT64),
                Property("playlist-current-pos", MPVLib.MpvFormat.MPV_FORMAT_INT64),
                Property("video-params/w", MPVLib.MpvFormat.MPV_FORMAT_INT64),
                Property("video-params/h", MPVLib.MpvFormat.MPV_FORMAT_INT64),
                Property("video-params/gamma", MPVLib.MpvFormat.MPV_FORMAT_STRING),
                Property("video-params/primaries", MPVLib.MpvFormat.MPV_FORMAT_STRING),
                Property("volume", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE),
                Property("mute", MPVLib.MpvFormat.MPV_FORMAT_FLAG),
            )
            .forEach { (name, format) -> mpv.observeProperty(name, format) }
    }

    private fun readBoundInputKeys(configDir: File): Set<String> {
        val inputConf = File(configDir, "input.conf")
        if (!inputConf.exists()) return emptySet()

        return try {
            inputConf
                .readLines()
                .mapNotNull { line ->
                    val trimmed = line.trim()
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) return@mapNotNull null
                    trimmed.substringBefore(' ').substringBefore('\t').takeIf { it.isNotEmpty() }
                }
                .toSet()
        } catch (e: IOException) {
            Timber.w("Could not read input.conf: ${e.message}")
            emptySet()
        }
    }

    fun sendGestureKeypress(zone: Int): Boolean = sendKeypress(GESTURE_KEYCODE_CENTER + zone)

    fun sendLongPressKeypress(): Boolean = sendKeypress(GESTURE_KEYCODE_LONG_PRESS)

    private fun sendKeypress(keycode: Int): Boolean {
        if (boundInputKeys.isEmpty()) return false

        val key = "0x%x".format(keycode)
        if (key !in boundInputKeys) return false

        mpv.command(arrayOf("keypress", key))
        return true
    }

    private fun setupDirectories(context: Context, configDir: File, cacheDir: File) {
        Timber.i("mpv config dir: $configDir, cache dir: $cacheDir")
        if (!configDir.exists()) configDir.mkdirs()
        if (!cacheDir.exists()) cacheDir.mkdirs()

        val mpvConf = File(configDir, "mpv.conf")
        if (!mpvConf.exists()) {
            try {
                context.assets
                    .open("mpv.conf", AssetManager.ACCESS_STREAMING)
                    .copyTo(FileOutputStream(mpvConf))
            } catch (e: Exception) {
                Timber.w("Could not copy mpv.conf: ${e.message}")
            }
        }

        writeFontsConf(context, configDir)
    }

    private fun writeFontsConf(context: Context, configDir: File) {
        val configFile = File(configDir, "fonts.conf")

        val fontcacheDir = File(context.cacheDir, "fontconfig")
        if (!fontcacheDir.exists()) fontcacheDir.mkdirs()

        val config =
            """
            <fontconfig>
                <dir>/system/fonts/</dir>
                <dir>/product/fonts/</dir>

                <cachedir>${fontcacheDir.path}</cachedir>

                <alias>
                    <family>serif</family>
                    <prefer><family>Noto Serif</family></prefer>
                </alias>

                <alias>
                    <family>sans-serif</family>
                    <prefer>
                        <family>Roboto</family>
                        <family>Noto Sans</family>
                        <family>Noto Sans Devanagari UI</family>
                        <family>Noto Sans Myanmar UI</family>
                        <family>Noto Sans Khmer UI</family>
                        <family>Noto Naskh Arabic UI</family>
                        <family>Noto Sans Kannada UI</family>
                        <family>Noto Sans Lao UI</family>
                        <family>Noto Sans Telugu UI</family>
                    </prefer>
                </alias>

                <alias>
                    <family>monospace</family>
                    <prefer><family>Droid Sans Mono</family></prefer>
                </alias>

            </fontconfig>
        """
                .trimIndent()

        try {
            if (configFile.exists() && configFile.readText() == config) return
            configFile.writeText(config)
        } catch (e: IOException) {
            Timber.w("Failed to write fonts.conf: $e")
        }
    }

    private val listeners: ListenerSet<Player.Listener> =
        ListenerSet(context.mainLooper, Clock.DEFAULT) { listener: Player.Listener, flags: FlagSet
            ->
            listener.onEvents(this, Player.Events(flags))
        }
    private val videoListeners = CopyOnWriteArraySet<Player.Listener>()

    @Volatile private var isReleased = false
    private var lastEndFileError = MPVLib.MpvError.MPV_ERROR_SUCCESS

    private var internalMediaItems = mutableListOf<MediaItem>()

    @Player.State private var playbackState: Int = STATE_IDLE
    private var currentPlayWhenReady: Boolean = false

    @Player.RepeatMode private val repeatMode: Int = REPEAT_MODE_OFF
    private var currentTracks: Tracks = Tracks.EMPTY
    private var playbackParameters: PlaybackParameters = PlaybackParameters.DEFAULT

    private var isPlayerReady: Boolean = false
    private var playerError: PlaybackException? = null
    private var isSeekable: Boolean = false
    private var currentMediaItemIndex: Int = 0
    private var currentPositionMs: Long? = null
    private var serverAuthOrigin: String? = null
    private var serverAuthToken: String? = null
    private var positionSampledAtMs: Long = 0L
    @Volatile private var lastPostedCacheTime: Double = Double.NEGATIVE_INFINITY
    private var currentDurationMs: Long? = null
    private var currentCacheDurationMs: Long? = null
    private var initialCommands = mutableListOf<Array<String>>()
    private var initialIndex: Int = 0
    private var initialSeekTo: Long = 0L
    private var oldMediaItem: MediaItem? = null
    private var currentVideoWidth: Int = 0
    private var currentVideoHeight: Int = 0
    private var currentSurfaceSize: Size = Size.UNKNOWN
    private var playlistCount: Long = 0L
    private var playlistPosition: Long = -1L
    private var buildFailed = false
    @Volatile private var volumePercent: Double = 100.0
    @Volatile private var muted: Boolean = false

    override fun eventProperty(property: String) {}

    override fun eventProperty(property: String, value: String) {
        val parsedTracks = if (property == "track-list") getTracks(value) else null
        handler.post {
            if (isReleased) return@post
            when (property) {
                "track-list" -> {
                    val newTracks = parsedTracks ?: return@post
                    currentTracks = newTracks
                    listeners.sendEvent(EVENT_TRACKS_CHANGED) { listener ->
                        listener.onTracksChanged(currentTracks)
                    }
                }
            }
        }
    }

    override fun eventProperty(property: String, value: Boolean) {
        if (property == "mute") {
            muted = value
            return
        }
        handler.post {
            if (isReleased) return@post
            when (property) {
                "paused" -> {
                    if (isPlayerReady) {
                        setPlayerStateAndNotifyIfChanged(
                            playWhenReady = !value,
                            playWhenReadyChangeReason = PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
                        )
                    }
                }

                "eof-reached" -> {
                    if (value && isPlayerReady) {
                        if (endedShortOfDuration()) {
                            Timber.w(
                                "MPV reached end of stream at ${currentPositionMs}ms of ${currentDurationMs}ms",
                            )
                            reportPlayerError(
                                "MPV stream ended before the end of the media",
                                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                            )
                            return@post
                        }
                        if (currentMediaItemIndex < (internalMediaItems.size - 1)) {
                            if (pauseAtEndOfMediaItems) {
                                setPlayerStateAndNotifyIfChanged(
                                    playWhenReady = false,
                                    playWhenReadyChangeReason =
                                        PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM,
                                    playbackState = STATE_READY,
                                )
                            } else {
                                prepareMediaItem(currentMediaItemIndex + 1)
                                playWhenReady = true
                            }
                        } else {
                            setPlayerStateAndNotifyIfChanged(
                                playWhenReady = false,
                                playWhenReadyChangeReason =
                                    PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM,
                                playbackState = STATE_ENDED,
                            )
                            resetInternalState()
                        }
                    }
                }

                "paused-for-cache" -> {
                    if (isPlayerReady) {
                        if (value) {
                            setPlayerStateAndNotifyIfChanged(playbackState = STATE_BUFFERING)
                        } else {
                            setPlayerStateAndNotifyIfChanged(playbackState = STATE_READY)
                        }
                    }
                }

                "seekable" -> {
                    isSeekable = value
                }
            }
        }
    }

    override fun eventProperty(property: String, value: Long) {
        handler.post {
            if (isReleased) return@post
            when (property) {
                "time-pos" -> {
                    if (playbackState != STATE_BUFFERING) {
                        currentPositionMs = value * 1000
                        positionSampledAtMs = SystemClock.elapsedRealtime()
                    }
                }

                "duration" -> {
                    currentDurationMs = value * 1000
                }

                "playlist-count" -> {
                    playlistCount = value
                    if (!isPlayerReady && value > 0) {
                        listeners.sendEvent(EVENT_TIMELINE_CHANGED) { listener ->
                            listener.onTimelineChanged(
                                currentTimeline,
                                TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED,
                            )
                        }
                    }
                }

                "playlist-current-pos" -> {
                    playlistPosition = value
                    if (value < 0) {
                        reportLoadFailureIfNeeded()
                        return@post
                    }
                    currentMediaItemIndex = value.toInt()
                    val newMediaItem = currentMediaItem
                    if (oldMediaItem?.mediaId != newMediaItem?.mediaId) {
                        oldMediaItem = newMediaItem
                        listeners.sendEvent(EVENT_MEDIA_ITEM_TRANSITION) { listener ->
                            listener.onMediaItemTransition(
                                newMediaItem,
                                MEDIA_ITEM_TRANSITION_REASON_AUTO,
                            )
                        }
                    }
                }

                "video-params/w" -> {
                    currentVideoWidth = value.toInt()
                    notifyVideoSizeChangedIfReady()
                }

                "video-params/h" -> {
                    currentVideoHeight = value.toInt()
                    notifyVideoSizeChangedIfReady()
                }
            }
        }
    }

    private fun notifyVideoSizeChangedIfReady() {
        if (currentVideoWidth > 0 && currentVideoHeight > 0) {
            val newSize = VideoSize(currentVideoWidth, currentVideoHeight)
            listeners.sendEvent(EVENT_VIDEO_SIZE_CHANGED) { listener ->
                listener.onVideoSizeChanged(newSize)
            }
        }
    }

    override fun eventProperty(property: String, value: Double) {
        if (property == "volume") {
            volumePercent = value
            return
        }
        if (property == "demuxer-cache-time") {
            if (kotlin.math.abs(value - lastPostedCacheTime) < CACHE_TIME_POST_STEP_S) return
            lastPostedCacheTime = value
        }
        handler.post {
            if (isReleased) return@post
            when (property) {
                "demuxer-cache-time" -> {
                    currentCacheDurationMs = (value * 1000).toLong()
                }

                "speed" -> {
                    playbackParameters = playbackParameters.withSpeed(value.toFloat())
                    listeners.sendEvent(EVENT_PLAYBACK_PARAMETERS_CHANGED) { listener ->
                        listener.onPlaybackParametersChanged(playbackParameters)
                    }
                }
            }
        }
    }

    override fun eventEndFile(reason: Int, error: Int) {
        Timber.d("MPV end-file: reason=$reason, error=$error")
        handler.post {
            if (isReleased) return@post
            lastEndFileError =
                if (reason == MPVLib.MpvEndFileReason.MPV_END_FILE_REASON_ERROR) error
                else MPVLib.MpvError.MPV_ERROR_SUCCESS
            reportLoadFailureIfNeeded()
            reportOutputFailureIfNeeded()
        }
    }

    override fun event(eventId: Int) {
        handler.post {
            if (isReleased) return@post
            when (eventId) {
                MPVLib.MpvEvent.MPV_EVENT_START_FILE -> {
                    if (!isPlayerReady) {
                        runSubtitleCommandsInBackground(initialCommands.toList())
                    }
                }

                MPVLib.MpvEvent.MPV_EVENT_SEEK -> {
                    setPlayerStateAndNotifyIfChanged(playbackState = STATE_BUFFERING)
                }

                MPVLib.MpvEvent.MPV_EVENT_PLAYBACK_RESTART -> {
                    if (!isPlayerReady) {
                        isPlayerReady = true
                        seekTo(C.TIME_UNSET)
                        if (playWhenReady) {
                            Timber.d("Starting playback...")
                            mpv.setPropertyBoolean("pause", false)
                        }
                        for (videoListener in videoListeners) {
                            videoListener.onRenderedFirstFrame()
                        }
                    } else {
                        setPlayerStateAndNotifyIfChanged(playbackState = STATE_READY)
                    }
                }
            }
        }
    }

    private fun runSubtitleCommandsInBackground(commands: List<Array<String>>) {
        if (commands.isEmpty()) return
        val generation = subtitleGeneration.get()
        subtitleExecutor.execute {
            for (command in commands) {
                nativeLock.read {
                    if (isReleased || generation != subtitleGeneration.get()) return@execute
                    lib?.command(command)
                }
            }
        }
    }

    private fun reportLoadFailureIfNeeded() {
        if (isPlayerReady || playbackState != STATE_BUFFERING) return
        if (playlistCount <= 0 || playlistPosition >= 0) return

        Timber.e("MPV could not load ${currentMediaItem?.mediaId} (mpv error $lastEndFileError)")
        val errorCode =
            outputFailureErrorCode(lastEndFileError)
                ?: if (lastEndFileError == MPVLib.MpvError.MPV_ERROR_NOTHING_TO_PLAY) {
                    PlaybackException.ERROR_CODE_DECODING_FAILED
                } else {
                    PlaybackException.ERROR_CODE_IO_UNSPECIFIED
                }
        reportPlayerError("MPV failed to load media", errorCode)
    }

    private fun reportOutputFailureIfNeeded() {
        if (!isPlayerReady) return
        val errorCode = outputFailureErrorCode(lastEndFileError) ?: return
        Timber.e("MPV output failed during playback (mpv error $lastEndFileError)")
        reportPlayerError("MPV output failed", errorCode)
    }

    private fun outputFailureErrorCode(mpvError: Int): Int? =
        when (mpvError) {
            MPVLib.MpvError.MPV_ERROR_VO_INIT_FAILED -> ERROR_CODE_VIDEO_OUTPUT_FAILED
            MPVLib.MpvError.MPV_ERROR_AO_INIT_FAILED -> ERROR_CODE_AUDIO_OUTPUT_FAILED
            else -> null
        }

    private fun endedShortOfDuration(): Boolean {
        val duration = currentDurationMs ?: return false
        val position = currentPositionMs ?: return false
        return duration > 0 && duration - position > PlaybackCompletion.END_OF_MEDIA_TOLERANCE_MS
    }

    private fun reportPlayerError(message: String, errorCode: Int) {
        val error = PlaybackException(message, null, errorCode)
        playerError = error
        setPlayerStateAndNotifyIfChanged(playbackState = STATE_IDLE)
        listeners.sendEvent(EVENT_PLAYER_ERROR) { listener -> listener.onPlayerError(error) }
    }

    private fun setPlayerStateAndNotifyIfChanged(
        playWhenReady: Boolean = getPlayWhenReady(),
        @Player.PlayWhenReadyChangeReason
        playWhenReadyChangeReason: Int = PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
        @Player.State playbackState: Int = getPlaybackState(),
    ) {
        val wasPlaying = isPlaying
        val positionWhilePlaying = if (wasPlaying) getCurrentPosition() else null
        if (playbackState != getPlaybackState()) {
            this.playbackState = playbackState
            listeners.queueEvent(EVENT_PLAYBACK_STATE_CHANGED) { listener ->
                listener.onPlaybackStateChanged(playbackState)
            }
        }
        if (playWhenReady != getPlayWhenReady()) {
            this.currentPlayWhenReady = playWhenReady
            listeners.queueEvent(EVENT_PLAY_WHEN_READY_CHANGED) { listener ->
                listener.onPlayWhenReadyChanged(playWhenReady, playWhenReadyChangeReason)
            }
        }
        if (wasPlaying != isPlaying) {
            if (positionWhilePlaying != null && positionWhilePlaying != C.TIME_UNSET) {
                currentPositionMs = positionWhilePlaying
            }
            positionSampledAtMs = SystemClock.elapsedRealtime()
            listeners.queueEvent(EVENT_IS_PLAYING_CHANGED) { listener ->
                listener.onIsPlayingChanged(isPlaying)
            }
        }
        listeners.flushEvents()
    }

    private val timeline: Timeline =
        object : Timeline() {
            override fun getWindowCount(): Int = internalMediaItems.size

            override fun getWindow(
                windowIndex: Int,
                window: Window,
                defaultPositionProjectionUs: Long,
            ): Window {
                val currentMediaItem =
                    internalMediaItems.getOrNull(windowIndex) ?: MediaItem.Builder().build()
                return window.set(
                    windowIndex,
                    currentMediaItem,
                    null,
                    C.TIME_UNSET,
                    C.TIME_UNSET,
                    C.TIME_UNSET,
                    isSeekable,
                    !isSeekable,
                    currentMediaItem.liveConfiguration,
                    C.TIME_UNSET,
                    Util.msToUs(currentDurationMs ?: C.TIME_UNSET),
                    windowIndex,
                    windowIndex,
                    C.TIME_UNSET,
                )
            }

            override fun getPeriodCount(): Int = internalMediaItems.size

            override fun getPeriod(periodIndex: Int, period: Period, setIds: Boolean): Period {
                return period.set(
                    null,
                    null,
                    periodIndex,
                    C.TIME_UNSET,
                    0,
                    AdPlaybackState.NONE,
                    false,
                )
            }

            override fun getIndexOfPeriod(uid: Any): Int = C.INDEX_UNSET

            override fun getUidOfPeriod(periodIndex: Int): Any = periodIndex as Any
        }

    override fun getApplicationLooper(): Looper = Looper.getMainLooper()

    override fun addListener(listener: Player.Listener) {
        listeners.add(listener)
        videoListeners.add(listener)
    }

    override fun removeListener(listener: Player.Listener) {
        listeners.remove(listener)
        videoListeners.remove(listener)
    }

    fun setServerAuth(baseUrl: String?, token: String?) {
        serverAuthOrigin = baseUrl?.let { originOf(it) }
        serverAuthToken = token?.takeIf { it.isNotBlank() }
    }

    private fun isServerUrl(url: String): Boolean {
        val origin = serverAuthOrigin ?: return false
        return serverAuthToken != null && originOf(url) == origin
    }

    private fun playbackUrl(url: String): String =
        if (isServerUrl(url)) withoutTokenQuery(url) else url

    private fun applyServerAuthFor(url: String?) {
        val token = serverAuthToken
        val header =
            if (token != null && url != null && isServerUrl(url)) {
                "Authorization: MediaBrowser Token=\"$token\""
            } else {
                ""
            }
        mpv.setPropertyString("http-header-fields", header)
    }

    override fun setMediaItems(mediaItems: MutableList<MediaItem>, resetPosition: Boolean) {
        mpv.command(arrayOf("playlist-clear"))
        mpv.command(arrayOf("playlist-remove", "current"))
        internalMediaItems = mediaItems
    }

    override fun setMediaItems(
        mediaItems: MutableList<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ) {
        mpv.command(arrayOf("playlist-clear"))
        mpv.command(arrayOf("playlist-remove", "current"))
        internalMediaItems = mediaItems
        initialIndex = startIndex
        initialSeekTo = startPositionMs
    }

    override fun addMediaItems(index: Int, mediaItems: MutableList<MediaItem>) {
        internalMediaItems.addAll(index, mediaItems)
        mediaItems.forEach { mediaItem ->
            mpv.command(
                arrayOf(
                    "loadfile",
                    playbackUrl("${mediaItem.localConfiguration?.uri}"),
                    "insert-at",
                    index.toString(),
                ),
            )
        }
    }

    override fun moveMediaItems(fromIndex: Int, toIndex: Int, newIndex: Int) {}

    override fun replaceMediaItems(
        fromIndex: Int,
        toIndex: Int,
        mediaItems: MutableList<MediaItem>,
    ) {}

    override fun removeMediaItems(fromIndex: Int, toIndex: Int) {}

    override fun prepare() {
        if (buildFailed) {
            reportBuildFailure()
            return
        }
        applyServerAuthFor(
            (internalMediaItems.getOrNull(initialIndex) ?: internalMediaItems.firstOrNull())
                ?.localConfiguration
                ?.uri
                ?.toString(),
        )
        internalMediaItems.forEachIndexed { index, mediaItem ->
            mpv.command(
                arrayOf(
                    "loadfile",
                    playbackUrl("${mediaItem.localConfiguration?.uri}"),
                    if (index == 0) "replace" else "append",
                ),
            )
        }

        internalMediaItems.getOrNull(initialIndex)?.let { mediaItem ->
            resetInternalState()
            mediaItem.localConfiguration?.subtitleConfigurations?.forEach { subtitle ->
                initialCommands.add(
                    arrayOf(
                        "sub-add",
                        playbackUrl("${subtitle.uri}"),
                        "auto",
                        "${subtitle.label}",
                        "${subtitle.language}",
                    ),
                )
            }
            if (initialIndex > 0) {
                mpv.command(arrayOf("playlist-play-index", "$initialIndex"))
            }
            setPlayerStateAndNotifyIfChanged(playbackState = STATE_BUFFERING)
        }
    }

    private fun prepareMediaItem(index: Int) {
        internalMediaItems.getOrNull(index)?.let { mediaItem ->
            resetInternalState()
            applyServerAuthFor(mediaItem.localConfiguration?.uri?.toString())
            mediaItem.localConfiguration?.subtitleConfigurations?.forEach { subtitle ->
                initialCommands.add(
                    arrayOf(
                        "sub-add",
                        playbackUrl("${subtitle.uri}"),
                        "auto",
                        "${subtitle.label}",
                        "${subtitle.language}",
                    ),
                )
            }
            if (currentMediaItemIndex != index) {
                mpv.command(arrayOf("playlist-play-index", "$index"))
            }
            setPlayerStateAndNotifyIfChanged(playbackState = STATE_BUFFERING)
        }
    }

    override fun getPlaybackState(): Int = playbackState

    override fun getPlaybackSuppressionReason(): Int = PLAYBACK_SUPPRESSION_REASON_NONE

    override fun getPlayerError(): PlaybackException? = playerError

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        resumeOnFocusGain = false
        if (currentPlayWhenReady != playWhenReady) {
            setPlayerStateAndNotifyIfChanged(
                playWhenReady = playWhenReady,
                playWhenReadyChangeReason = PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
            )
            if (isPlayerReady) {
                if (handleAudioFocus && playWhenReady) {
                    val res = AudioManagerCompat.requestAudioFocus(audioManager, audioFocusRequest)
                    if (res != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                        mpv.setPropertyBoolean("pause", true)
                    } else {
                        mpv.setPropertyBoolean("pause", false)
                    }
                } else {
                    mpv.setPropertyBoolean("pause", !playWhenReady)
                }
            }
        }
    }

    override fun getPlayWhenReady(): Boolean = currentPlayWhenReady

    override fun setRepeatMode(repeatMode: Int) {}

    override fun getRepeatMode(): Int = repeatMode

    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {}

    override fun getShuffleModeEnabled(): Boolean = false

    override fun isLoading(): Boolean = playbackState == STATE_BUFFERING

    override fun seekTo(
        mediaItemIndex: Int,
        positionMs: Long,
        @Player.Command seekCommand: Int,
        isRepeatingCurrentItem: Boolean,
    ) {
        if (mediaItemIndex == currentMediaItemIndex) {

            val seekTo = if (positionMs != C.TIME_UNSET) positionMs else initialSeekTo

            val targetMs =
                if (positionMs != C.TIME_UNSET) {
                    positionMs
                } else {
                    initialSeekTo
                }

            initialSeekTo =
                if (isPlayerReady) {
                    mpv.command(
                        arrayOf(
                            "seek",
                            "${seekTo.toDouble().div(C.MILLIS_PER_SECOND)}",
                            "absolute",
                        ),
                    )

                    currentPositionMs = targetMs
                    positionSampledAtMs = SystemClock.elapsedRealtime()

                    Timber.d("MPV seeking to $seekTo seconds")
                    0L
                } else {
                    Timber.d("MPV not ready, storing initial seek: $seekTo seconds")
                    seekTo
                }
        } else {
            prepareMediaItem(mediaItemIndex)
            play()
        }
    }

    override fun getSeekBackIncrement(): Long = seekBackIncrement

    override fun getSeekForwardIncrement(): Long = seekForwardIncrement

    override fun getMaxSeekToPreviousPosition(): Long = 0

    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {
        mpv.setPropertyDouble("speed", playbackParameters.speed.toDouble())
    }

    override fun getPlaybackParameters(): PlaybackParameters = playbackParameters

    override fun stop() {
        release()
    }

    override fun release() {
        if (isReleased) return
        postSurfaceDetach()
        isReleased = true
        handler.removeCallbacksAndMessages(null)
        listeners.release()
        videoListeners.clear()
        if (handleAudioFocus) {
            AudioManagerCompat.abandonAudioFocusRequest(audioManager, audioFocusRequest)
        }
        subtitleGeneration.incrementAndGet()
        subtitleExecutor.shutdown()
        calls.close("release") {
            val native = lib ?: return@close
            native.removeObserver(this)
            runCatching { native.command(arrayOf("stop")) }
            nativeLock.write {
                lib = null
                native.destroy()
            }
        }
    }

    override fun getCurrentTracks(): Tracks = currentTracks

    override fun getTrackSelectionParameters(): TrackSelectionParameters = trackSelectionParameters

    override fun setTrackSelectionParameters(parameters: TrackSelectionParameters) {
        trackSelectionParameters = parameters

        val disabledTrackTypes =
            parameters.disabledTrackTypes.map { MPVTrackType.fromMedia3TrackType(it) }

        val notOverriddenTypes =
            mutableSetOf(MPVTrackType.VIDEO, MPVTrackType.AUDIO, MPVTrackType.SUBTITLE)
        for ((key) in parameters.overrides) {
            val trackType = MPVTrackType.fromMedia3TrackType(key.type)
            notOverriddenTypes.remove(trackType)
            val id = key.getFormat(0).id ?: continue

            selectTrack(trackType, id)
        }
        for (notOverriddenType in notOverriddenTypes) {
            if (notOverriddenType in disabledTrackTypes) {
                selectTrack(notOverriddenType, "no")
            } else {
                selectTrack(notOverriddenType, "auto")
            }
        }

        listeners.sendEvent(EVENT_TRACK_SELECTION_PARAMETERS_CHANGED) { listener ->
            listener.onTrackSelectionParametersChanged(parameters)
        }
    }

    private fun selectTrack(trackType: MPVTrackType, id: String) {
        mpv.setPropertyString(trackType.propertyName, id)
    }

    fun addExternalSubtitle(uri: String, label: String?, language: String?) {
        if (isReleased) return
        runSubtitleCommandsInBackground(
            listOf(arrayOf("sub-add", uri, "auto", label.orEmpty(), language.orEmpty())),
        )
    }

    override fun getMediaMetadata(): MediaMetadata =
        currentMediaItem?.mediaMetadata ?: MediaMetadata.EMPTY

    override fun getPlaylistMetadata(): MediaMetadata = MediaMetadata.EMPTY

    override fun setPlaylistMetadata(mediaMetadata: MediaMetadata) {}

    override fun getCurrentTimeline(): Timeline = timeline

    override fun getCurrentPeriodIndex(): Int = currentMediaItemIndex

    override fun getCurrentMediaItemIndex(): Int = currentMediaItemIndex

    override fun getDuration(): Long = currentDurationMs ?: C.TIME_UNSET

    override fun getCurrentPosition(): Long {
        val reported = currentPositionMs ?: return C.TIME_UNSET
        if (!isPlaying) return reported
        val elapsed = SystemClock.elapsedRealtime() - positionSampledAtMs
        val advanced =
            (elapsed * playbackParameters.speed).toLong().coerceIn(0L, MAX_EXTRAPOLATION_MS)
        val duration = currentDurationMs
        return if (duration != null && duration > 0) {
            (reported + advanced).coerceAtMost(duration)
        } else {
            reported + advanced
        }
    }

    override fun getBufferedPosition(): Long =
        (currentCacheDurationMs ?: getCurrentPosition()).coerceAtMost(duration)

    override fun getTotalBufferedDuration(): Long =
        (bufferedPosition - currentPosition).coerceAtLeast(0)

    override fun isPlayingAd(): Boolean = false

    override fun getCurrentAdGroupIndex(): Int = C.INDEX_UNSET

    override fun getCurrentAdIndexInAdGroup(): Int = C.INDEX_UNSET

    override fun getContentPosition(): Long = currentPosition

    override fun getContentBufferedPosition(): Long = bufferedPosition

    override fun getAudioAttributes(): AudioAttributes = audioAttributes

    override fun setVolume(audioVolume: Float) {
        val percent = audioVolume * 100.0
        volumePercent = percent
        mpv.setPropertyDouble("volume", percent)
    }

    override fun getVolume(): Float = (volumePercent / 100.0).toFloat()

    override fun clearVideoSurface() {}

    override fun clearVideoSurface(surface: Surface?) {}

    override fun setVideoSurface(surface: Surface?) {}

    override fun setVideoSurfaceHolder(surfaceHolder: SurfaceHolder?) {}

    override fun clearVideoSurfaceHolder(surfaceHolder: SurfaceHolder?) {}

    override fun setVideoSurfaceView(surfaceView: SurfaceView?) {
        surfaceView?.holder?.addCallback(surfaceHolder)
    }

    override fun clearVideoSurfaceView(surfaceView: SurfaceView?) {
        surfaceView?.holder?.removeCallback(surfaceHolder)
    }

    override fun setVideoTextureView(textureView: TextureView?) {}

    override fun clearVideoTextureView(textureView: TextureView?) {}

    override fun getVideoSize(): VideoSize =
        if (currentVideoWidth > 0 && currentVideoHeight > 0) {
            VideoSize(currentVideoWidth, currentVideoHeight)
        } else {
            VideoSize.UNKNOWN
        }

    override fun getSurfaceSize(): Size = currentSurfaceSize

    override fun getCurrentCues(): CueGroup = CueGroup(emptyList(), 0)

    override fun getDeviceInfo(): DeviceInfo {
        return DeviceInfo.Builder(DeviceInfo.PLAYBACK_TYPE_LOCAL)
            .setMinVolume(0)
            .setMaxVolume(100)
            .build()
    }

    override fun getDeviceVolume(): Int = volumePercent.roundToInt()

    override fun isDeviceMuted(): Boolean = muted

    override fun mute() {
        setDeviceMuted(true, 0)
    }

    override fun unmute() {
        setDeviceMuted(false, 0)
    }

    @Deprecated("Deprecated in Java")
    override fun setDeviceVolume(volume: Int) {
        setDeviceVolume(volume, 0)
    }

    override fun setDeviceVolume(volume: Int, flags: Int) {
        volumePercent = volume.toDouble()
        mpv.setPropertyInt("volume", volume)
    }

    @Deprecated("Deprecated in Java", ReplaceWith("increaseDeviceVolume(flags)"))
    override fun increaseDeviceVolume() {
        increaseDeviceVolume(0)
    }

    override fun increaseDeviceVolume(flags: Int) {
        setDeviceVolume((getDeviceVolume() + 1).coerceAtMost(100), flags)
    }

    @Deprecated("Deprecated in Java", ReplaceWith("decreaseDeviceVolume(flags)"))
    override fun decreaseDeviceVolume() {
        decreaseDeviceVolume(0)
    }

    override fun decreaseDeviceVolume(flags: Int) {
        setDeviceVolume((getDeviceVolume() - 1).coerceAtLeast(0), flags)
    }

    @Deprecated("Deprecated in Java", ReplaceWith("setDeviceMuted(muted, flags)"))
    override fun setDeviceMuted(muted: Boolean) {
        setDeviceMuted(muted, 0)
    }

    override fun setDeviceMuted(muted: Boolean, flags: Int) {
        this.muted = muted
        mpv.setPropertyBoolean("mute", muted)
    }

    override fun setAudioAttributes(audioAttributes: AudioAttributes, handleAudioFocus: Boolean) {}

    override fun getAvailableCommands(): Player.Commands {
        return Player.Commands.Builder()
            .addAll(permanentAvailableCommands)
            .addIf(COMMAND_SEEK_TO_DEFAULT_POSITION, !isPlayingAd)
            .addIf(COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM, isCurrentMediaItemSeekable && !isPlayingAd)
            .addIf(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM, hasPreviousMediaItem() && !isPlayingAd)
            .addIf(
                COMMAND_SEEK_TO_PREVIOUS,
                !currentTimeline.isEmpty &&
                    (hasPreviousMediaItem() ||
                        !isCurrentMediaItemLive ||
                        isCurrentMediaItemSeekable) &&
                    !isPlayingAd,
            )
            .addIf(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, hasNextMediaItem() && !isPlayingAd)
            .addIf(
                COMMAND_SEEK_TO_NEXT,
                !currentTimeline.isEmpty &&
                    (hasNextMediaItem() || (isCurrentMediaItemLive && isCurrentMediaItemDynamic)) &&
                    !isPlayingAd,
            )
            .addIf(COMMAND_SEEK_TO_MEDIA_ITEM, !isPlayingAd)
            .addIf(COMMAND_SEEK_BACK, isCurrentMediaItemSeekable && !isPlayingAd)
            .addIf(COMMAND_SEEK_FORWARD, isCurrentMediaItemSeekable && !isPlayingAd)
            .build()
    }

    private fun resetInternalState() {
        isPlayerReady = false
        playerError = null
        isSeekable = false
        playbackState = STATE_IDLE
        currentPlayWhenReady = false
        currentPositionMs = null
        currentDurationMs = null
        currentCacheDurationMs = null
        lastPostedCacheTime = Double.NEGATIVE_INFINITY
        currentTracks = Tracks.EMPTY
        playbackParameters = PlaybackParameters.DEFAULT
        initialCommands.clear()
        subtitleGeneration.incrementAndGet()
    }

    override fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                playWhenReady = false
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                val resume = resumeOnFocusGain || getPlayWhenReady()
                playWhenReady = false
                resumeOnFocusGain = resume
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                volume = AUDIO_FOCUS_DUCKING
                audioFocusCallback = {
                    volume = 1F
                    audioFocusCallback = {}
                }
            }

            AudioManager.AUDIOFOCUS_GAIN -> {
                audioFocusCallback()
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    playWhenReady = true
                }
            }
        }
    }

    private val surfaceHolder =
        object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) = attachVideoSurface(holder.surface)

            override fun surfaceChanged(
                holder: SurfaceHolder,
                format: Int,
                width: Int,
                height: Int,
            ) = setVideoSurfaceSize(width, height)

            override fun surfaceDestroyed(holder: SurfaceHolder) = detachVideoSurface()
        }

    @Volatile private var videoSurfaceAttached = false

    fun attachVideoSurface(surface: Surface) {
        if (isReleased) return
        videoSurfaceAttached = true
        calls.post("attach surface") {
            val native = lib ?: return@post
            native.attachSurface(surface)
            native.setOptionString("force-window", "yes")
            native.setOptionString("vo", effectiveVideoOutput)
            native.setOptionString("vid", "auto")
        }
    }

    fun setVideoSurfaceSize(width: Int, height: Int) {
        if (isReleased) return
        currentSurfaceSize = Size(width, height)
        mpv.setPropertyString("android-surface-size", "${width}x$height")
    }

    fun detachVideoSurface() {
        if (!isReleased) postSurfaceDetach()
        if (!calls.awaitIdle(SURFACE_DETACH_TIMEOUT_MS)) {
            Timber.w("mpv did not let go of the surface within $SURFACE_DETACH_TIMEOUT_MS ms")
        }
    }

    private fun postSurfaceDetach() {
        if (!videoSurfaceAttached) return
        videoSurfaceAttached = false
        calls.post("detach surface") {
            val native = lib ?: return@post
            native.setOptionString("vid", "no")
            native.setOptionString("vo", "null")
            native.setOptionString("force-window", "no")
            native.detachSurface()
        }
    }

    fun setOption(name: String, value: String) {
        mpv.setPropertyString(name, value)
        Timber.d("MPV option set: $name = $value")
    }

    data class Stats(
        val demuxerCacheDuration: Int?,
        val videoBitrate: Int?,
        val fps: Double?,
        val hwdecCurrent: String?,
        val cacheSpeed: Int?,
        val pixelFormat: String?,
        val colorMatrix: String?,
        val gamma: String?,
        val targetGamma: String?,
        val avSync: Double?,
        val audioBitrate: Int?,
        val width: Int?,
        val height: Int?,
        val videoCodec: String?,
        val audioCodec: String?,
        val audioChannels: Int?,
        val audioSampleRate: Int?,
        val droppedFrames: Int?,
    )

    fun readStats(): Stats? =
        calls.read("stats") {
            val native = lib ?: return@read null
            Stats(
                demuxerCacheDuration = native.getPropertyInt("demuxer-cache-duration"),
                videoBitrate = native.getPropertyInt("video-bitrate"),
                fps =
                    native.getPropertyDouble("estimated-vf-fps")
                        ?: native.getPropertyDouble("container-fps"),
                hwdecCurrent = native.getPropertyString("hwdec-current"),
                cacheSpeed = native.getPropertyInt("cache-speed"),
                pixelFormat = native.getPropertyString("video-params/pixelformat"),
                colorMatrix = native.getPropertyString("video-params/colormatrix"),
                gamma = native.getPropertyString("video-params/gamma"),
                targetGamma = native.getPropertyString("video-target-params/gamma"),
                avSync = native.getPropertyDouble("avsync"),
                audioBitrate = native.getPropertyInt("audio-bitrate"),
                width = native.getPropertyInt("width"),
                height = native.getPropertyInt("height"),
                videoCodec = native.getPropertyString("video-codec"),
                audioCodec = native.getPropertyString("audio-codec"),
                audioChannels = native.getPropertyInt("audio-params/channel-count"),
                audioSampleRate = native.getPropertyInt("audio-params/samplerate"),
                droppedFrames = native.getPropertyInt("frame-drop-count"),
            )
        }

    private fun onBuildFailed() {
        if (isReleased) return
        buildFailed = true
        if (playbackState != STATE_IDLE) reportBuildFailure()
    }

    private fun reportBuildFailure() {
        reportPlayerError(
            "MPV could not be started",
            PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK,
        )
    }

    private inner class MpvCalls {
        fun command(command: Array<String>) =
            post("command ${command.firstOrNull()}") { it.command(command) }

        fun setPropertyString(name: String, value: String) =
            post("set $name") { it.setPropertyString(name, value) }

        fun setPropertyBoolean(name: String, value: Boolean) =
            post("set $name") { it.setPropertyBoolean(name, value) }

        fun setPropertyDouble(name: String, value: Double) =
            post("set $name") { it.setPropertyDouble(name, value) }

        fun setPropertyInt(name: String, value: Int) =
            post("set $name") { it.setPropertyInt(name, value) }

        private fun post(label: String, block: (MPVLib) -> Unit) {
            calls.post(label) { lib?.let(block) }
        }
    }

    init {
        calls.post("build") {
            try {
                buildNative(context)
            } catch (e: Throwable) {
                Timber.e(e, "MPV could not be started")
                handler.post { onBuildFailed() }
            }
        }
        if (handleAudioFocus) {
            audioFocusRequest =
                AudioFocusRequestCompat.Builder(AudioManagerCompat.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(audioAttributes)
                    .setOnAudioFocusChangeListener(this)
                    .build()
            val res = AudioManagerCompat.requestAudioFocus(audioManager, audioFocusRequest)
            if (res != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                mpv.setPropertyBoolean("pause", true)
            }
        }
    }

    companion object {
        const val ERROR_CODE_VIDEO_OUTPUT_FAILED = PlaybackException.CUSTOM_ERROR_CODE_BASE + 1
        const val ERROR_CODE_AUDIO_OUTPUT_FAILED = PlaybackException.CUSTOM_ERROR_CODE_BASE + 2
        private const val AUDIO_FOCUS_DUCKING = 0.5f
        private const val GESTURE_KEYCODE_CENTER = 0x10002
        private const val GESTURE_KEYCODE_LONG_PRESS = 0x10004
        private const val MAX_EXTRAPOLATION_MS = 999L
        private const val CACHE_TIME_POST_STEP_S = 0.5
        private const val SURFACE_DETACH_TIMEOUT_MS = 2_000L
        private val TOKEN_QUERY_KEYS = setOf("apikey", "api_key")

        private fun originOf(url: String): String? {
            val uri = url.toUri()
            val scheme = uri.scheme?.lowercase() ?: return null
            if (scheme != "http" && scheme != "https") return null
            val host = uri.host?.lowercase() ?: return null
            val port =
                when {
                    uri.port != -1 -> uri.port
                    scheme == "https" -> 443
                    else -> 80
                }
            return "$scheme://$host:$port"
        }

        private fun withoutTokenQuery(url: String): String {
            val queryStart = url.indexOf('?')
            if (queryStart < 0) return url
            val fragmentStart = url.indexOf('#', queryStart).let { if (it < 0) url.length else it }
            val kept =
                url.substring(queryStart + 1, fragmentStart).split('&').filter { parameter ->
                    parameter.isNotEmpty() &&
                        parameter.substringBefore('=').lowercase() !in TOKEN_QUERY_KEYS
                }
            val query = if (kept.isEmpty()) "" else kept.joinToString("&", prefix = "?")
            return url.substring(0, queryStart) + query + url.substring(fragmentStart)
        }

        private val permanentAvailableCommands: Player.Commands =
            Player.Commands.Builder()
                .addAll(
                    COMMAND_PLAY_PAUSE,
                    COMMAND_SET_SPEED_AND_PITCH,
                    COMMAND_GET_CURRENT_MEDIA_ITEM,
                    COMMAND_GET_METADATA,
                    COMMAND_CHANGE_MEDIA_ITEMS,
                    COMMAND_SET_VIDEO_SURFACE,
                    COMMAND_GET_TRACKS,
                    COMMAND_SET_TRACK_SELECTION_PARAMETERS,
                )
                .build()

        private fun JSONObject.optNullableString(name: String): String? {
            return if (this.has(name) && !this.isNull(name)) {
                this.getString(name)
            } else {
                null
            }
        }

        private fun JSONObject.optNullableDouble(name: String): Double? {
            return if (this.has(name) && !this.isNull(name)) {
                this.getDouble(name)
            } else {
                null
            }
        }

        private fun createTracksGroupfromMpvJson(json: JSONObject): Tracks.Group {
            val trackType = MPVTrackType.entries.first { it.type == json.optString("type") }

            val baseFormat =
                Format.Builder()
                    .setId(json.optInt("id"))
                    .setLabel(json.optNullableString("title"))
                    .setLanguage(json.optNullableString("lang"))
                    .setSelectionFlags(
                        (if (json.optBoolean("default")) C.SELECTION_FLAG_DEFAULT else 0) or
                            (if (json.optBoolean("forced")) C.SELECTION_FLAG_FORCED else 0),
                    )
                    .setCodecs(json.optNullableString("codec"))
                    .setCustomData(json.optNullableString("external-filename"))
                    .build()

            val format =
                when (trackType) {
                    MPVTrackType.VIDEO -> {
                        baseFormat
                            .buildUpon()
                            .setSampleMimeType("video/${baseFormat.codecs}")
                            .setWidth(json.optInt("demux-w", Format.NO_VALUE))
                            .setHeight(json.optInt("demux-h", Format.NO_VALUE))
                            .setFrameRate(
                                (json.optNullableDouble("demux-fps") ?: Format.NO_VALUE).toFloat(),
                            )
                            .build()
                    }

                    MPVTrackType.AUDIO -> {
                        baseFormat
                            .buildUpon()
                            .setSampleMimeType("audio/${baseFormat.codecs}")
                            .setChannelCount(json.optInt("demux-channel-count", Format.NO_VALUE))
                            .setSampleRate(json.optInt("demux-samplerate", Format.NO_VALUE))
                            .build()
                    }

                    MPVTrackType.SUBTITLE -> {
                        baseFormat
                            .buildUpon()
                            .setSampleMimeType("text/${baseFormat.codecs}")
                            .build()
                    }
                }

            val trackGroup = TrackGroup(format)

            return Tracks.Group(
                trackGroup,
                false,
                IntArray(trackGroup.length) { C.FORMAT_HANDLED },
                BooleanArray(trackGroup.length) { json.optBoolean("selected") },
            )
        }

        private fun getTracks(trackList: String): Tracks {
            var tracks = Tracks.EMPTY
            val trackGroups = mutableListOf<Tracks.Group>()
            try {
                val currentTrackList = JSONArray(trackList)
                for (index in 0 until currentTrackList.length()) {
                    val tracksGroup =
                        createTracksGroupfromMpvJson(currentTrackList.getJSONObject(index))
                    trackGroups.add(tracksGroup)
                }
                if (trackGroups.isNotEmpty()) {
                    tracks = Tracks(trackGroups)
                }
            } catch (_: JSONException) {}
            return tracks
        }
    }

    data class Property(val name: String, val format: Int)
}
