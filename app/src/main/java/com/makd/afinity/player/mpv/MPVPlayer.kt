package com.makd.afinity.player.mpv

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.AssetManager
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.Display
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import androidx.core.content.ContextCompat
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
import com.edde746.mpv.EndFileReason
import com.edde746.mpv.GpuVoPolicy
import com.edde746.mpv.LogLevel
import com.edde746.mpv.MediaCodecQuery
import com.edde746.mpv.MpvError
import com.edde746.mpv.MpvEvent
import com.edde746.mpv.MpvPlaceholderSurface
import com.edde746.mpv.MpvPlayer as MpvSession
import com.edde746.mpv.MpvPlayerConfig
import com.edde746.mpv.PropertyChange
import com.edde746.mpv.PropertyFormat
import com.edde746.mpv.VideoRectPolicy
import com.makd.afinity.BuildConfig
import com.makd.afinity.data.repository.playback.PlaybackCompletion
import com.makd.afinity.player.hdrTypes
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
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
    private val handleAudioBecomingNoisy: Boolean = false,
    private val wakeMode: Int = C.WAKE_MODE_NONE,
    private val videoOutput: String = VIDEO_OUTPUT_PLANE,
    private val audioOutput: String = "aaudio",
    private val hwDec: String = "mediacodec",
    private val bufferSizeMb: Int = 64,
    private val hdrPassthrough: Boolean = true,
    private val toneMapping: String = "auto",
    private val hdrPeakDetection: Boolean = true,
    private val initialOptions: List<Pair<String, String>> = emptyList(),
) : BasePlayer(), AudioManager.OnAudioFocusChangeListener {

    private val appContext: Context = context.applicationContext
    @Volatile private var lib: MpvSession? = null
    private val calls = MpvCallQueue()
    private val mpv = MpvCalls()
    private val audioManager: AudioManager by lazy { context.getSystemService()!! }
    private var audioFocusCallback: () -> Unit = {}
    private var resumeOnFocusGain = false
    val isPausedForFocusLoss: Boolean
        get() = resumeOnFocusGain

    private lateinit var audioFocusRequest: AudioFocusRequestCompat
    private val handler = Handler(context.mainLooper)
    private val becomingNoisyReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                    pauseForBecomingNoisy()
                }
            }
        }
    private var becomingNoisyRegistered = false
    private val wakeLock: PowerManager.WakeLock? by lazy {
        appContext
            .getSystemService<PowerManager>()
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
            ?.apply { setReferenceCounted(false) }
    }
    @Suppress("DEPRECATION")
    private val wifiLock: WifiManager.WifiLock? by lazy {
        appContext
            .getSystemService<WifiManager>()
            ?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, WAKE_LOCK_TAG)
            ?.apply { setReferenceCounted(false) }
    }
    private val subtitleExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "mpv-subtitles").apply { isDaemon = true }
    }
    private val nativeLock = ReentrantReadWriteLock()
    private val subtitleGeneration = AtomicInteger()

    val usesVideoPlane: Boolean = videoOutput == VIDEO_OUTPUT_PLANE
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
        handleAudioBecomingNoisy = builder.handleAudioBecomingNoisy,
        wakeMode = builder.wakeMode,
        videoOutput = builder.videoOutput,
        audioOutput = builder.audioOutput,
        hwDec = builder.hwDec,
        bufferSizeMb = builder.bufferSizeMb,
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

        var handleAudioBecomingNoisy: Boolean = false
            private set

        var wakeMode: Int = C.WAKE_MODE_NONE
            private set

        var videoOutput: String = VIDEO_OUTPUT_PLANE
            private set

        var audioOutput: String = "aaudio"
            private set

        var hwDec: String = "mediacodec"
            private set

        var bufferSizeMb: Int = 64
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

        fun setHandleAudioBecomingNoisy(handleAudioBecomingNoisy: Boolean) = apply {
            this.handleAudioBecomingNoisy = handleAudioBecomingNoisy
        }

        fun setWakeMode(wakeMode: Int) = apply { this.wakeMode = wakeMode }

        fun setVideoOutput(videoOutput: String) = apply { this.videoOutput = videoOutput }

        fun setAudioOutput(audioOutput: String) = apply { this.audioOutput = audioOutput }

        fun setHwDec(hwDec: String) = apply { this.hwDec = hwDec }

        fun setBufferSizeMb(sizeMb: Int) = apply { this.bufferSizeMb = sizeMb }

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
        val userConf = readConfigLines(configDir, "mpv.conf")
        val placeholderSurface = MpvPlaceholderSurface.create()
        val session =
            try {
                MpvSession.create(context, callbacks) { configure(configDir, cacheDir, userConf) }
            } catch (e: Throwable) {
                placeholderSurface.close()
                throw e
            }
        try {
            start(session, configDir)
        } catch (e: RuntimeException) {
            runCatching { session.close() }
            placeholderSurface.close()
            throw e
        }
        placeholder = placeholderSurface
        lib = session
        if (needsGlRendering(userConf)) setGpuVoRequirement(GpuVoPolicy.REASON_SHADERS, true)
        syncSurfaces()
    }

    private fun MpvPlayerConfig.configure(configDir: File, cacheDir: File, userConf: List<String>) {
        setLogLevel(if (BuildConfig.DEBUG) "v" else "warn")

        val effectiveHwDec = if (hwDec == "mediacodec") "mediacodec,mediacodec-copy" else hwDec
        val vo = if (usesVideoPlane) "mediacodec,gpu" else videoOutput

        Timber.d("MPVPlayer init: vo=$vo, ao=$audioOutput, hwdec=$effectiveHwDec")

        setOption("config", "yes")
        setOption("config-dir", configDir.path)
        for (opt in arrayOf("gpu-shader-cache-dir", "icc-cache-dir")) setOption(opt, cacheDir.path)
        setOption("profile", "fast")
        setOption("vo", vo)
        setOption("ao", audioOutput)
        setOption("gpu-context", "android")
        setOption("opengl-es", "yes")

        setOption("target-colorspace-hint", if (hdrPassthrough) "yes" else "no")
        if (toneMapping != "auto") setOption("tone-mapping", toneMapping)
        setOption("hdr-compute-peak", if (hdrPeakDetection) "auto" else "no")

        setOption("hwdec", effectiveHwDec)
        setOption("hwdec-codecs", HWDEC_CODECS)
        setOption("vd-lavc-o", decoderOptions(null, 0.0))
        for ((name, value) in DECODER_QUEUE_OPTIONS) setOption(name, value)
        setOption("vd-lavc-film-grain", "cpu")
        for ((name, value) in osdPlaneOptions()) setOption(name, value)

        setOption("tls-verify", "no")
        setOption("stop-playback-on-init-failure", "yes")

        setOption("cache", "auto")
        setOption("demuxer-max-bytes", "${bufferSizeMb}MiB")
        setOption("demuxer-max-back-bytes", "50MiB")
        setOption("cache-secs", "36000")
        setOption("demuxer-readahead-secs", "36000")

        setOption("sub-scale-with-window", "no")
        setOption("sub-auto", "exact")
        setOption("sub-visibility", "yes")

        setOption("keep-open", "always")
        setOption("save-position-on-quit", "no")
        setOption("ytdl", "no")
        val usedScripts =
            builtinScriptsUsedByConfig(userConf + readConfigLines(configDir, "input.conf"))
        if (usedScripts.isNotEmpty()) Timber.i("mpv config uses built-in scripts: $usedScripts")
        for (name in UNUSED_BUILTIN_SCRIPT_OPTIONS) {
            setOption(name, if (name in usedScripts) "yes" else "no")
        }
        if (userConf.any { it.substringBefore('=').trim() == "profile-cond" }) {
            setOption("load-auto-profiles", "yes")
        }
        setOption("audio-set-media-role", "yes")

        for ((name, value) in initialOptions) setOption(name, value)
    }

    private fun start(session: MpvSession, configDir: File) {
        boundInputKeys = readBoundInputKeys(configDir)
        operatingRatePinned =
            initialOptions.any { it.first == DecoderOperatingRate.OPTION } ||
                configSetsOption(configDir, DecoderOperatingRate.OPTION)

        val audioSessionId = audioManager.generateAudioSessionId()
        if (audioSessionId != AudioManager.ERROR) {
            for (name in arrayOf("audiotrack-session-id", "aaudio-session-id")) {
                runCatching { session.setProperty(name, audioSessionId) }
                    .onFailure { Timber.w("mpv did not take $name: ${it.message}") }
            }
        }

        arrayOf(
                Property("track-list", PropertyFormat.String),
                Property("paused", PropertyFormat.Flag),
                Property("paused-for-cache", PropertyFormat.Flag),
                Property("seeking", PropertyFormat.Flag),
                Property("eof-reached", PropertyFormat.Flag),
                Property("seekable", PropertyFormat.Flag),
                Property("time-pos", PropertyFormat.Int64),
                Property("duration", PropertyFormat.Int64),
                Property("demuxer-cache-time", PropertyFormat.Double),
                Property("speed", PropertyFormat.Double),
                Property("pause", PropertyFormat.Flag),
                Property("container-fps", PropertyFormat.Double),
                Property("playlist-count", PropertyFormat.Int64),
                Property("playlist-current-pos", PropertyFormat.Int64),
                Property("video-params/w", PropertyFormat.Int64),
                Property("video-params/h", PropertyFormat.Int64),
                Property("video-params/gamma", PropertyFormat.String),
                Property("video-params/primaries", PropertyFormat.String),
                Property("volume", PropertyFormat.Double),
                Property("mute", PropertyFormat.Flag),
                Property("dwidth", PropertyFormat.Int64),
                Property("dheight", PropertyFormat.Int64),
                Property("hwdec-current", PropertyFormat.String),
                Property("current-vo", PropertyFormat.String),
                Property("vo-format-rejected", PropertyFormat.Flag),
                Property("audio-out-params/format", PropertyFormat.String),
            )
            .forEach { (name, format) -> session.observeProperty(name, format) }
    }

    private fun builtinScriptsUsedByConfig(lines: List<String>): Set<String> = buildSet {
        for (line in lines) {
            for ((script, option) in BUILTIN_SCRIPT_BINDINGS) {
                if (
                    line.contains("script-binding $script/") ||
                        line.contains("script-message-to $script ")
                ) {
                    add(option)
                }
            }
        }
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

    private fun readConfigLines(configDir: File, name: String): List<String> {
        val file = File(configDir, name)
        if (!file.exists()) return emptyList()
        return try {
            file.readLines().mapNotNull { line ->
                line.trim().removePrefix("--").takeUnless { it.isEmpty() || it.startsWith("#") }
            }
        } catch (e: IOException) {
            Timber.w("Could not read $name: ${e.message}")
            emptyList()
        }
    }

    private fun needsGlRendering(userConf: List<String>): Boolean = userConf.any { line ->
        val name = line.substringBefore('=').trim()
        val value = line.substringAfter('=', "yes").substringBefore('#').trim()
        when (name) {
            in GL_SHADER_OPTIONS -> value.isNotEmpty() && value != "\"\""
            "deband" -> value != "no"
            "profile" -> value.split(',').any { it.trim() in GL_QUALITY_PROFILES }
            else -> false
        }
    }

    private fun configSetsOption(configDir: File, option: String): Boolean {
        val mpvConf = File(configDir, "mpv.conf")
        if (!mpvConf.exists()) return false
        return try {
            var inMainSection = true
            mpvConf.readLines().any { raw ->
                val line = raw.trim()
                if (line.startsWith("[")) {
                    inMainSection = line.removePrefix("[").substringBefore("]").trim() == "default"
                    return@any false
                }
                if (!inMainSection || line.isEmpty() || line.startsWith("#")) return@any false
                line.removePrefix("--").substringBefore('=').substringBefore(' ').trim() == option
            }
        } catch (e: IOException) {
            Timber.w("Could not read mpv.conf: ${e.message}")
            false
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
    private var lastEndFileError: MpvError? = null

    private var internalMediaItems = mutableListOf<MediaItem>()

    @Player.State private var playbackState: Int = STATE_IDLE
    private var currentPlayWhenReady: Boolean = false

    @Player.RepeatMode private val repeatMode: Int = REPEAT_MODE_OFF
    private var currentTracks: Tracks = Tracks.EMPTY
    private var playbackParameters: PlaybackParameters = PlaybackParameters.DEFAULT

    private var isPlayerReady: Boolean = false
    private var playerError: PlaybackException? = null
    private var isSeekable: Boolean = false
    private var pausedForCache: Boolean = false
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

    private val callbacks =
        object : MpvSession.Listener {
            override fun onPropertyChange(change: PropertyChange) {
                when (change) {
                    is PropertyChange.Str -> onStringProperty(change.name, change.value)
                    is PropertyChange.Flag -> onFlagProperty(change.name, change.value)
                    is PropertyChange.Int64 -> onLongProperty(change.name, change.value)
                    is PropertyChange.Double -> onDoubleProperty(change.name, change.value)
                    is PropertyChange.None -> Unit
                }
            }

            override fun onEvent(event: MpvEvent) {
                when (event) {
                    is MpvEvent.StartFile -> onStartFile()
                    is MpvEvent.FileLoaded -> onFileLoaded()
                    is MpvEvent.EndFile -> onEndFile(event)
                    is MpvEvent.PlaybackRestart -> onPlaybackRestart()
                    is MpvEvent.LogMessage -> onLogMessage(event)
                    else -> Unit
                }
            }

            override fun onHook(player: MpvSession, name: String, id: Long) {
                if (name != "on_preloaded") {
                    player.continueHook(id)
                    return
                }
                calls.post("decode routing") {
                    try {
                        if (lib === player) applyDecodeRouting(player)
                    } finally {
                        player.continueHook(id)
                    }
                }
            }
        }

    private fun onLogMessage(message: MpvEvent.LogMessage) {
        val line = "[${message.prefix}] ${message.text}"
        when (message.level) {
            LogLevel.Fatal,
            LogLevel.Error -> Timber.tag("mpv").e(line)
            LogLevel.Warn -> Timber.tag("mpv").w(line)
            LogLevel.Info -> Timber.tag("mpv").i(line)
            else -> Timber.tag("mpv").v(line)
        }
    }

    private fun onStringProperty(property: String, value: String) {
        when (property) {
            "hwdec-current" -> {
                calls.post("software render route") { onHwdecCurrent(value) }
                return
            }
            "video-params/gamma" -> {
                calls.post("tone-map route") {
                    videoGamma = value
                    applyToneMapRoute()
                }
                return
            }
            "current-vo" -> {
                Timber.d("mpv current-vo=$value")
                return
            }
            "audio-out-params/format" -> {
                val passthrough = isMpvPassthroughFormat(value)
                handler.post {
                    if (!isReleased) onAudioPassthroughChanged?.invoke(passthrough)
                }
                return
            }
        }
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

    private fun onFlagProperty(property: String, value: Boolean) {
        if (property == "mute") {
            muted = value
            return
        }
        if (property == "pause") {
            calls.post("frame rate vote") {
                if (value) {
                    frameRateVote.onStopped()
                } else {
                    frameRateVote.onStarted()
                    schedulePresentedRateMeasurement()
                }
            }
            return
        }
        if (property == "vo-format-rejected") {
            if (value) {
                calls.post("rejected format route") {
                    setGpuVoRequirement(GpuVoPolicy.REASON_FORMAT_REJECTED, true)
                }
            }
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

                "seeking" -> {
                    if (!isPlayerReady) return@post
                    if (value) {
                        if (playbackState == STATE_READY) {
                            setPlayerStateAndNotifyIfChanged(playbackState = STATE_BUFFERING)
                        }
                    } else if (playbackState == STATE_BUFFERING && !pausedForCache) {
                        setPlayerStateAndNotifyIfChanged(playbackState = STATE_READY)
                    }
                }

                "paused-for-cache" -> {
                    pausedForCache = value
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

    private fun onLongProperty(property: String, value: Long) {
        if (property == "dwidth" || property == "dheight") {
            calls.post("display size") {
                if (property == "dwidth") displayWidth = value.toInt()
                else displayHeight = value.toInt()
                notifyHostVideoSize()
            }
            return
        }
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

    private fun onDoubleProperty(property: String, value: Double) {
        if (property == "volume") {
            volumePercent = value
            return
        }
        if (property == "container-fps") {
            calls.post("frame rate vote") { frameRateVote.onMediaFrameRate(value.toFloat()) }
            return
        }
        if (property == "speed") {
            calls.post("playback speed") {
                frameRateVote.onPlaybackSpeed(value.toFloat())
                decoderSpeed = value
                lib?.let { applyOperatingRate(it) }
            }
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

    private fun onEndFile(event: MpvEvent.EndFile) {
        Timber.d(
            "MPV end-file: reason=${event.reason}, error=${event.error} ${event.errorMessage.orEmpty()}",
        )
        handler.post {
            if (isReleased) return@post
            lastEndFileError = if (event.reason == EndFileReason.Error) event.error else null
            reportLoadFailureIfNeeded()
            reportOutputFailureIfNeeded()
        }
    }

    private fun onStartFile() {
        calls.post("new file routes") { resetFileRoutes() }
    }

    private fun onFileLoaded() {
        handler.post {
            if (isReleased) return@post
            if (!isPlayerReady) {
                runSubtitleCommandsInBackground(initialCommands.toList())
            }
        }
    }

    private fun onPlaybackRestart() {
        handler.post {
            if (isReleased) return@post
            schedulePresentedRateMeasurement()
            if (!isPlayerReady) {
                isPlayerReady = true
                if (initialSeekTo > 0L) {
                    seekTo(C.TIME_UNSET)
                } else {
                    setPlayerStateAndNotifyIfChanged(playbackState = STATE_READY)
                }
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

    private val measurePresentedRate = Runnable {
        calls.post("presented rate") {
            val p = lib ?: return@post
            if (p.getFlag("pause") != false) return@post
            frameRateVote.onPresentedRateFactor(
                PresentedFrameRate.rateFactor(
                    containerFps = p.getDouble("container-fps") ?: 0.0,
                    estimatedFps = p.getDouble("estimated-vf-fps"),
                    deinterlaceActive = p.getFlag("deinterlace-active") == true,
                ),
            )
        }
    }

    private fun schedulePresentedRateMeasurement() {
        handler.removeCallbacks(measurePresentedRate)
        handler.postDelayed(measurePresentedRate, PRESENTED_RATE_SETTLE_MS)
    }

    private fun runSubtitleCommandsInBackground(commands: List<Array<String>>) {
        if (commands.isEmpty()) return
        val generation = subtitleGeneration.get()
        subtitleExecutor.execute {
            for (command in commands) {
                nativeLock.read {
                    if (isReleased || generation != subtitleGeneration.get()) return@execute
                    try {
                        lib?.command(*command)
                    } catch (e: RuntimeException) {
                        Timber.w("mpv ${command.firstOrNull()} failed: ${e.message}")
                    }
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
                ?: if (lastEndFileError == MpvError.NothingToPlay) {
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

    private fun outputFailureErrorCode(mpvError: MpvError?): Int? =
        when (mpvError) {
            MpvError.VoInitFailed -> ERROR_CODE_VIDEO_OUTPUT_FAILED
            MpvError.AoInitFailed -> ERROR_CODE_AUDIO_OUTPUT_FAILED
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
        updatePlaybackHolds()
    }

    private fun pauseForBecomingNoisy() {
        if (isReleased || !currentPlayWhenReady) return
        resumeOnFocusGain = false
        setPlayerStateAndNotifyIfChanged(
            playWhenReady = false,
            playWhenReadyChangeReason = PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY,
        )
        mpv.setPropertyBoolean("pause", true)
    }

    private fun updatePlaybackHolds() {
        val active = !isReleased && currentPlayWhenReady
        val stayAwake = active && (playbackState == STATE_READY || playbackState == STATE_BUFFERING)
        if (handleAudioBecomingNoisy) setBecomingNoisyRegistered(active)
        if (wakeMode != C.WAKE_MODE_NONE) setWakeLockHeld(stayAwake)
        if (wakeMode == C.WAKE_MODE_NETWORK) setWifiLockHeld(stayAwake)
    }

    private fun setBecomingNoisyRegistered(registered: Boolean) {
        if (registered == becomingNoisyRegistered) return
        becomingNoisyRegistered = registered
        if (registered) {
            ContextCompat.registerReceiver(
                appContext,
                becomingNoisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        } else {
            runCatching { appContext.unregisterReceiver(becomingNoisyReceiver) }
        }
    }

    private fun setWifiLockHeld(held: Boolean) {
        val lock = wifiLock ?: return
        if (held && !lock.isHeld) {
            lock.acquire()
        } else if (!held && lock.isHeld) {
            lock.release()
        }
    }

    @SuppressLint("WakelockTimeout")
    private fun setWakeLockHeld(held: Boolean) {
        val lock = wakeLock ?: return
        if (held && !lock.isHeld) {
            lock.acquire()
        } else if (!held && lock.isHeld) {
            lock.release()
        }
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
        mpv.command(arrayOf("stop"))
        internalMediaItems = mediaItems
    }

    override fun setMediaItems(
        mediaItems: MutableList<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ) {
        mpv.command(arrayOf("stop"))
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
        val startMs = initialSeekTo
        initialSeekTo = 0L
        internalMediaItems.forEachIndexed { index, mediaItem ->
            val url = playbackUrl("${mediaItem.localConfiguration?.uri}")
            val mode = if (index == 0) "replace" else "append"
            val command =
                if (index == initialIndex && startMs > 0L) {
                    arrayOf(
                        "loadfile",
                        url,
                        mode,
                        "-1",
                        "start=${startMs.toDouble() / C.MILLIS_PER_SECOND}",
                    )
                } else {
                    arrayOf("loadfile", url, mode)
                }
            mpv.command(command)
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
                    if (isSeekable)
                        setPlayerStateAndNotifyIfChanged(playbackState = STATE_BUFFERING)

                    Timber.d("MPV seeking to $seekTo ms")
                    0L
                } else {
                    Timber.d("MPV not ready, storing initial seek: $seekTo ms")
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
        isReleased = true
        updatePlaybackHolds()
        host = null
        handler.removeCallbacksAndMessages(null)
        listeners.release()
        videoListeners.clear()
        if (handleAudioFocus) {
            AudioManagerCompat.abandonAudioFocusRequest(audioManager, audioFocusRequest)
        }
        subtitleGeneration.incrementAndGet()
        subtitleExecutor.shutdown()
        calls.close("release") {
            frameRateVote.onStopped()
            frameRateVote.onSurfaceChanged(null)
            val native = lib
            val letGo = native == null || letGoOfHostSurfaces(native)
            if (letGo) hostSurfacesReleased.countDown()
            try {
                if (native != null) {
                    runCatching { native.command("stop") }
                    nativeLock.write { lib = null }
                    native.close()
                }
                placeholder?.close()
                placeholder = null
            } finally {
                hostSurfacesReleased.countDown()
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
        pausedForCache = false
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
        updatePlaybackHolds()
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

    interface VideoHost {
        fun onVideoSize(width: Int, height: Int)

        fun onGpuVo(active: Boolean)
    }

    @Volatile private var host: VideoHost? = null

    fun bindHost(host: VideoHost?) {
        this.host = host.takeUnless { isReleased }
        host?.onVideoSize(hostVideoWidth, hostVideoHeight)
        host?.onGpuVo(gpuVoActive)
    }

    @Volatile private var videoSurface: Surface? = null
    @Volatile private var osdSurface: Surface? = null
    @Volatile private var videoGeneration = 0L
    @Volatile private var osdGeneration = 0L
    private var placeholder: MpvPlaceholderSurface? = null
    private var attachedVideo: Surface? = null
    private var attachedVideoGeneration = 0L
    private var attachedOsd: Surface? = null
    private var attachedOsdGeneration = 0L
    private var surfaceSizeValue: String? = null
    private var appliedSurfaceSize: String? = null
    private var videoRectValue: String? = null
    private var appliedVideoRect: String? = null
    private var videoOutputFailed = false
    private val hostSurfacesReleased = CountDownLatch(1)
    private val gpuVoReasons = mutableSetOf<String>()
    private var backgroundVid: String? = null
    private val parkBackgroundVideo = Runnable {
        calls.post("background video off") { parkVideoInBackground() }
    }
    @Volatile private var routeReasons: List<String> = emptyList()
    private var appliedGpuVo: String? = null
    @Volatile private var gpuVoActive = !usesVideoPlane
    private val hwdecHoldReasons = mutableSetOf<String>()
    private var parkedHwdec: String? = null
    private var pendingDoviProfile: Int? = null
    private var dolbyVisionDecoder = false
    private var videoGamma: String? = null
    private var displayWidth = 0
    private var displayHeight = 0
    @Volatile private var hostVideoWidth = 0
    @Volatile private var hostVideoHeight = 0
    private val frameRateVote =
        SurfaceFrameRateVote(displayRefreshRates = { displayRefreshRates(appContext) })
    private var operatingRatePinned = false
    private var decoderFps = 0.0
    private var decoderMaxFps: Int? = null
    private var decoderSpeed = 1.0
    private var appliedOperatingRate = 0

    fun attachVideoSurface(surface: Surface) {
        if (isReleased) return
        videoGeneration += 1
        videoSurface = surface
        calls.post("surface attach") { syncSurfaces() }
    }

    fun setVideoSurfaceSize(width: Int, height: Int) {
        if (isReleased || width <= 0 || height <= 0) return
        currentSurfaceSize = Size(width, height)
        val value = "${width}x$height"
        calls.post("surface size") {
            surfaceSizeValue = value
            applySurfaceSize()
        }
    }

    fun detachVideoSurface() {
        videoSurface = null
        handOff("surface detach")
    }

    fun attachOsdSurface(surface: Surface) {
        if (isReleased) return
        osdGeneration += 1
        osdSurface = surface
        calls.post("OSD attach") {
            syncSurfaces()
            if (appliedGpuVo != GpuVoPolicy.targetFor(gpuVoReasons)) applyGpuVoTarget()
        }
    }

    fun detachOsdSurface() {
        osdSurface = null
        handOff("OSD detach")
    }

    fun setVideoRect(rect: VideoRectPolicy.Rect) {
        if (isReleased) return
        val value = rect.propertyValue()
        calls.post("video rectangle") {
            videoRectValue = value
            applyVideoRect()
        }
    }

    private fun handOff(reason: String) {
        if (isReleased) {
            awaitHostSurfacesReleased()
            return
        }
        calls.post(reason) { syncSurfaces() }
        if (!calls.awaitIdle(SURFACE_DETACH_TIMEOUT_MS)) {
            Timber.w("mpv did not let go of the surface within $SURFACE_DETACH_TIMEOUT_MS ms")
        }
    }

    private fun awaitHostSurfacesReleased() {
        try {
            if (!hostSurfacesReleased.await(SURFACE_DETACH_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                Timber.w("mpv did not let go of the surface within $SURFACE_DETACH_TIMEOUT_MS ms")
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun syncSurfaces() {
        val p = lib ?: return
        val placeholderSurface = placeholder?.surface ?: return
        if (videoOutputFailed) return
        val real = videoSurface?.takeIf { it.isValid }
        val video = real ?: placeholderSurface
        val videoGen = if (real != null) videoGeneration else 0L
        val wasReal = attachedVideo != null && attachedVideo !== placeholderSurface
        val osd =
            if (real != null && appliedGpuVo == null && usesVideoPlane)
                osdSurface?.takeIf { it.isValid }
            else null
        val osdGen = osdGeneration
        val videoChanged = video !== attachedVideo || videoGen != attachedVideoGeneration
        val changed =
            videoChanged || osd !== attachedOsd || (osd != null && osdGen != attachedOsdGeneration)
        if (changed) {
            try {
                parkingVideoForRebuild(p) { p.attachSurfaces(video, osd, videoGen, osdGen) }
            } catch (e: RuntimeException) {
                failVideoOutput(e)
                return
            }
            attachedVideo = video
            attachedVideoGeneration = videoGen
            attachedOsd = osd
            attachedOsdGeneration = osdGen
            appliedSurfaceSize = null
            appliedVideoRect = null
            Timber.d(
                "mpv surfaces: video=${if (real != null) "real#$videoGen" else "placeholder"} " +
                    "osd=${if (osd != null) "#$osdGen" else "none"}",
            )
        }
        frameRateVote.onSurfaceChanged(real, osd)
        if (real == null) {
            if (wasReal) {
                handler.removeCallbacks(parkBackgroundVideo)
                handler.postDelayed(parkBackgroundVideo, BACKGROUND_VIDEO_DELAY_MS)
            }
            return
        }
        handler.removeCallbacks(parkBackgroundVideo)
        restoreBackgroundVideo(p)
        applySurfaceSize()
        applyVideoRect()
        if (
            videoChanged && appliedGpuVo == null && displayWidth > 0 && p.getFlag("pause") == true
        ) {
            runCatching { p.command("seek", "0", "relative+exact") }
        }
    }

    private fun parkVideoInBackground() {
        val p = lib ?: return
        if (backgroundVid != null || videoSurface?.isValid == true) return
        val vid = p.getString("vid")?.takeIf { it != "no" } ?: return
        val id = p.getString("current-tracks/video/id") ?: vid
        try {
            p.setProperty("vid", "no")
            backgroundVid = id
            Timber.d("mpv video off while in background (vid=$id)")
        } catch (e: RuntimeException) {
            Timber.w(e, "mpv could not turn video off in background")
        }
    }

    private fun restoreBackgroundVideo(p: MpvSession) {
        val vid = backgroundVid ?: return
        backgroundVid = null
        if (p.getString("vid") != "no") return
        runCatching { p.setProperty("vid", vid) }
            .onFailure { Timber.w(it, "mpv could not turn video back on") }
    }

    private fun letGoOfHostSurfaces(p: MpvSession): Boolean {
        val placeholderSurface = placeholder?.surface ?: return false
        if ((attachedVideo == null || attachedVideo === placeholderSurface) && attachedOsd == null)
            return true
        return try {
            p.attachSurfaces(placeholderSurface, null, 0L, attachedOsdGeneration)
            attachedVideo = placeholderSurface
            attachedOsd = null
            true
        } catch (e: RuntimeException) {
            Timber.w(
                e,
                "mpv could not move to the placeholder; the host's surfaces wait for its close",
            )
            false
        }
    }

    private fun failVideoOutput(error: RuntimeException) {
        Timber.e(error, "mpv video output failed")
        videoOutputFailed = true
        handler.post {
            if (isReleased) return@post
            reportPlayerError("MPV video output failed", ERROR_CODE_VIDEO_OUTPUT_FAILED)
        }
    }

    private fun applySurfaceSize() {
        val p = lib ?: return
        if (attachedVideo == null || attachedVideo === placeholder?.surface) return
        val size = surfaceSizeValue ?: return
        if (size == appliedSurfaceSize) return
        runCatching { p.setProperty("android-surface-size", size) }
        appliedSurfaceSize = size
    }

    private fun applyVideoRect() {
        val p = lib ?: return
        if (appliedGpuVo != null || attachedOsd == null) return
        val rect = videoRectValue ?: return
        if (rect == appliedVideoRect) return
        runCatching { p.setProperty("vo-mediacodec-video-rect", rect) }
        appliedVideoRect = rect
    }

    private fun notifyHostVideoSize() {
        val width = displayWidth
        val height = displayHeight
        if (width <= 0 || height <= 0) return
        hostVideoWidth = width
        hostVideoHeight = height
        handler.post { host?.onVideoSize(width, height) }
    }

    private fun setGpuVoRequirement(reason: String, active: Boolean) {
        if (!usesVideoPlane) return
        val changed = if (active) gpuVoReasons.add(reason) else gpuVoReasons.remove(reason)
        if (!changed) return
        routeReasons = gpuVoReasons.sorted()
        Timber.i(
            "mpv video route: ${appliedGpuVo ?: "mediacodec"} -> " +
                "${GpuVoPolicy.targetFor(gpuVoReasons) ?: "mediacodec"} (reasons=$gpuVoReasons)",
        )
        applyGpuVoTarget()
    }

    private fun applyGpuVoTarget() {
        val target = GpuVoPolicy.targetFor(gpuVoReasons)
        if (target == appliedGpuVo || videoOutputFailed) return
        val p = lib ?: return
        val placeholderSurface = placeholder?.surface ?: return
        val video = attachedVideo ?: placeholderSurface
        val onReal = video !== placeholderSurface
        val osd = if (target == null && onReal) osdSurface?.takeIf { it.isValid } else null
        val currentHost = host
        if (target == null && onReal && osd == null && currentHost != null) {
            gpuVoActive = false
            handler.post { host?.onGpuVo(false) }
            return
        }
        try {
            parkingVideoForRebuild(p) {
                p.attachSurfaces(
                    video,
                    osd,
                    attachedVideoGeneration,
                    attachedOsdGeneration,
                    target ?: "mediacodec",
                )
            }
        } catch (e: RuntimeException) {
            failVideoOutput(e)
            return
        }
        attachedOsd = osd
        frameRateVote.onSurfaceChanged(video.takeIf { onReal }, osd)
        appliedGpuVo = target
        appliedSurfaceSize = null
        appliedVideoRect = null
        gpuVoActive = target != null
        if (
            target != null &&
                backgroundVid == null &&
                p.getString("vid").let { it == null || it == "no" }
        ) {
            runCatching { p.setProperty("vid", "auto") }
        }
        applySurfaceSize()
        applyVideoRect()
        val active = target != null
        handler.post { host?.onGpuVo(active) }
    }

    private fun parkingVideoForRebuild(p: MpvSession, rebuild: () -> Unit) {
        val park =
            GpuVoPolicy.needsParkedRebuild(
                p.getString("current-tracks/video/codec"),
                p.getString("hwdec"),
                MediaCodecQuery.bigOceanAv1,
            )
        val vid = if (park) p.getString("vid")?.toLongOrNull() else null
        if (vid == null) return rebuild()
        p.setProperty("vid", "no")
        try {
            rebuild()
        } finally {
            p.setProperty("vid", vid.toString())
        }
    }

    private fun resetFileRoutes() {
        val p = lib ?: return
        for (reason in PER_FILE_REASONS) {
            holdHwdec(p, reason, false)
            setGpuVoRequirement(reason, false)
        }
        videoGamma = null
        pendingDoviProfile = null
        dolbyVisionDecoder = false
        if (backgroundVid != null) backgroundVid = "auto"
        frameRateVote.onMediaFrameRate(0f)
        frameRateVote.onPresentedRateFactor(1f)
    }

    private fun applyDecodeRouting(p: MpvSession) {
        val tracks = videoTracks(p.getString("track-list"))
        val vid = p.getString("vid")
        val pendingVid = if (vid == null || vid == "auto") p.getString("pending-vid") else null
        val id = GpuVoPolicy.pendingVideoTrackId(vid, pendingVid, tracks.map { it.id })
        val track = tracks.firstOrNull { it.id == id }
        val softwareChosen = hwDec == "no"

        val doviProfile = track?.doviProfile
        pendingDoviProfile = doviProfile
        val candidates = MediaCodecQuery.dvDecoderCandidates
        val p5Decoder = GpuVoPolicy.nativeDvDecoder(candidates, 5)
        val displayDv = Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION in displayHdrTypes()
        val dvOptions =
            GpuVoPolicy.dvDecoderOptions(
                "auto",
                displayDv,
                doviProfile,
                nativeP5Decoder = p5Decoder != null,
            )
        decoderFps = track?.fps ?: 0.0
        decoderMaxFps =
            MediaCodecQuery.mimeTypeForCodec(track?.codec)?.let { mime ->
                MediaCodecQuery.maxDecoderFrameRate(mime, track?.width ?: 0, track?.height ?: 0)
            }
        runCatching { p.setProperty("vd-lavc-o", decoderOptions(dvOptions, decoderFps)) }
            .onFailure { Timber.w("mpv did not take the decoder options: ${it.message}") }
        applyOperatingRate(p)
        dolbyVisionDecoder =
            dvOptions.dolbyVision && GpuVoPolicy.nativeDvDecoder(candidates, doviProfile) != null
        val reshape =
            GpuVoPolicy.needsDvReshaping(
                doviProfile,
                "auto",
                nativeP5Decoder = p5Decoder != null,
                softwareDecode = softwareChosen,
            )
        if (doviProfile != null) {
            Timber.i(
                "mpv DV routing: profile=$doviProfile displayDv=$displayDv " +
                    "dolby_vision=${if (dvOptions.dolbyVision) 1 else 0} dv_p7_mode=${dvOptions.p7Mode}",
            )
        }
        holdHwdec(p, GpuVoPolicy.REASON_DV_RESHAPE, reshape)
        setGpuVoRequirement(GpuVoPolicy.REASON_DV_RESHAPE, reshape)

        val softwareDecode =
            GpuVoPolicy.needsSoftwareDecode(
                codec = track?.codec,
                codecProfile = track?.codecProfile,
                hardwareHigh10 = MediaCodecQuery.hardwareAvcHigh10,
                hardwareHevcMain10 = MediaCodecQuery.hardwareHevcMain10,
                hardwareAv1 = MediaCodecQuery.hardwareAv1,
            )
        Timber.i(
            "mpv decode routing: track=$id codec=${track?.codec} profile=${track?.codecProfile} " +
                "software=$softwareDecode hwdec=$hwDec",
        )
        holdHwdec(p, GpuVoPolicy.REASON_CODEC_SW_DECODE, softwareDecode)
        setGpuVoRequirement(GpuVoPolicy.REASON_CODEC_SW_DECODE, softwareDecode)
        setGpuVoRequirement(GpuVoPolicy.REASON_HWDEC_OFF, hwDec != "mediacodec")
    }

    private fun applyOperatingRate(p: MpvSession) {
        if (operatingRatePinned) return
        val rate = DecoderOperatingRate.rate(decoderFps, decoderSpeed, decoderMaxFps)
        if (rate == appliedOperatingRate) return
        runCatching { p.setProperty(DecoderOperatingRate.OPTION, rate) }
            .onSuccess {
                appliedOperatingRate = rate
                Timber.i(
                    "mpv decoder operating rate $rate " +
                        "(fps=$decoderFps speed=$decoderSpeed max=${decoderMaxFps ?: "unknown"})",
                )
            }
            .onFailure { Timber.w("mpv did not take the operating rate: ${it.message}") }
    }

    private fun onHwdecCurrent(value: String) {
        val p = lib ?: return
        if (!GpuVoPolicy.needsSoftwareRender(value)) return
        if (value == "no") holdHwdec(p, GpuVoPolicy.REASON_HW_DECODE_FAILURE, true)
        setGpuVoRequirement(GpuVoPolicy.REASON_SW_DECODE, true)
        if (GpuVoPolicy.softwareDecodeNeedsDvReshaping(pendingDoviProfile, "auto", value)) {
            setGpuVoRequirement(GpuVoPolicy.REASON_DV_RESHAPE, true)
        }
    }

    private fun applyToneMapRoute() {
        val gamma = videoGamma ?: return
        val needed =
            GpuVoPolicy.needsToneMapping(
                gamma,
                displayHdrTypes(),
                dolbyVisionDecoder,
                hdrOutput = hdrPassthrough,
                conversionMode = "auto",
                sdkInt = Build.VERSION.SDK_INT,
            )
        setGpuVoRequirement(GpuVoPolicy.REASON_TONE_MAP, needed)
    }

    private fun holdHwdec(p: MpvSession, reason: String, hold: Boolean) {
        val changed = if (hold) hwdecHoldReasons.add(reason) else hwdecHoldReasons.remove(reason)
        if (!changed) return
        if (hold && parkedHwdec == null) {
            parkedHwdec = p.getString("hwdec") ?: "no"
            runCatching { p.setProperty("hwdec", "no") }
        } else if (!hold && hwdecHoldReasons.isEmpty()) {
            parkedHwdec?.let { value -> runCatching { p.setProperty("hwdec", value) } }
            parkedHwdec = null
        }
    }

    private fun displayHdrTypes(): IntArray {
        val display =
            appContext
                .getSystemService(DisplayManager::class.java)
                ?.getDisplay(Display.DEFAULT_DISPLAY) ?: return IntArray(0)
        return display.hdrTypes()
    }

    private fun osdPlaneOptions(): Map<String, String> {
        val soc =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Build.SOC_MANUFACTURER.takeUnless { it == Build.UNKNOWN }
            } else {
                null
            }
        val hardware = Build.HARDWARE.lowercase()
        val vendor =
            soc?.lowercase()
                ?: when {
                    Regex("mt\\d{4}[a-z]?").matches(hardware) -> "mediatek"
                    hardware == "amlogic" || hardware.startsWith("meson") -> "amlogic"
                    else -> null
                }
        val tv = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        return buildMap {
            if (tv && (vendor == "amlogic" || vendor == "mediatek")) {
                put("vo-mediacodec-osd-vsync-delay", "1")
            }
            if (
                vendor == "amlogic" && !Build.MANUFACTURER.equals("Amazon", ignoreCase = true) ||
                    tv && Build.MANUFACTURER.equals("Sony", ignoreCase = true)
            ) {
                put("vo-mediacodec-letterbox-fill", "no")
            }
        }
    }

    fun setOption(name: String, value: String) {
        mpv.setPropertyString(name, value)
        Timber.d("MPV option set: $name = $value")
    }

    private var subtitleRaise = 0f
    private var restingSubtitlePosition: Double? = null
    private var restingSubtitleOverride: String? = null

    fun raiseSubtitles(videoHeightFraction: Float) {
        if (subtitleRaise == videoHeightFraction) return
        subtitleRaise = videoHeightFraction
        calls.post("raise subtitles") {
            val native = lib ?: return@post
            if (videoHeightFraction > 0f) {
                val resting =
                    restingSubtitlePosition ?: native.getDouble("sub-pos") ?: DEFAULT_SUB_POSITION
                restingSubtitlePosition = resting
                if (
                    restingSubtitleOverride == null &&
                        native.getString("current-tracks/sub/codec") in IMAGE_SUBTITLE_CODECS &&
                        native.getString("sub-ass-override") == "no"
                ) {
                    restingSubtitleOverride = "no"
                    native.setProperty("sub-ass-override", "yes")
                }
                native.setProperty(
                    "sub-pos",
                    (resting - videoHeightFraction * 100.0).coerceAtLeast(0.0),
                )
            } else {
                restingSubtitlePosition?.let { native.setProperty("sub-pos", it) }
                restingSubtitleOverride?.let { native.setProperty("sub-ass-override", it) }
                restingSubtitlePosition = null
                restingSubtitleOverride = null
            }
        }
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
        val videoOutput: String?,
        val routeReasons: List<String>,
        val displayFps: Double?,
    )

    fun readStats(): Stats? =
        calls.read("stats") {
            val native = lib ?: return@read null
            Stats(
                demuxerCacheDuration = native.getInt("demuxer-cache-duration"),
                videoBitrate = native.getInt("video-bitrate"),
                fps = native.getDouble("estimated-vf-fps") ?: native.getDouble("container-fps"),
                hwdecCurrent = native.getString("hwdec-current"),
                cacheSpeed = native.getInt("cache-speed"),
                pixelFormat = native.getString("video-params/pixelformat"),
                colorMatrix = native.getString("video-params/colormatrix"),
                gamma = native.getString("video-params/gamma"),
                targetGamma = native.getString("video-target-params/gamma"),
                avSync = native.getDouble("avsync"),
                audioBitrate = native.getInt("audio-bitrate"),
                width = native.getInt("width"),
                height = native.getInt("height"),
                videoCodec = native.getString("video-codec"),
                audioCodec = native.getString("audio-codec"),
                audioChannels = native.getInt("audio-params/channel-count"),
                audioSampleRate = native.getInt("audio-params/samplerate"),
                droppedFrames = native.getInt("frame-drop-count"),
                videoOutput = native.getString("current-vo"),
                routeReasons = routeReasons,
                displayFps = native.getDouble("display-fps")?.takeIf { it > 0.0 },
            )
        }

    var onAudioPassthroughChanged: ((Boolean) -> Unit)? = null

    fun setAudioSpdif(codecs: String) = mpv.setPropertyString("audio-spdif", codecs)

    fun outputGamma(): String? =
        calls.read("output gamma") {
            val native = lib ?: return@read null
            if (native.getString("current-vo") == VIDEO_OUTPUT_PLANE) videoGamma
            else native.getString("video-target-params/gamma")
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
            post("command ${command.firstOrNull()}") { it.command(*command) }

        fun setPropertyString(name: String, value: String) =
            post("set $name") { it.setProperty(name, value) }

        fun setPropertyBoolean(name: String, value: Boolean) =
            post("set $name") { it.setProperty(name, value) }

        fun setPropertyDouble(name: String, value: Double) =
            post("set $name") { it.setProperty(name, value) }

        fun setPropertyInt(name: String, value: Int) =
            post("set $name") { it.setProperty(name, value) }

        private fun post(label: String, block: (MpvSession) -> Unit) {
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
        private const val WAKE_LOCK_TAG = "AFinity:MpvPlayback"
        private const val GESTURE_KEYCODE_CENTER = 0x10002
        private const val GESTURE_KEYCODE_LONG_PRESS = 0x10004
        private const val MAX_EXTRAPOLATION_MS = 999L
        private const val CACHE_TIME_POST_STEP_S = 0.5
        private const val SURFACE_DETACH_TIMEOUT_MS = 2_000L
        private const val BACKGROUND_VIDEO_DELAY_MS = 1_000L
        private const val PRESENTED_RATE_SETTLE_MS = 600L
        const val VIDEO_OUTPUT_PLANE = "mediacodec"
        private const val DEFAULT_SUB_POSITION = 100.0
        private val IMAGE_SUBTITLE_CODECS =
            setOf("hdmv_pgs_subtitle", "dvd_subtitle", "dvb_subtitle", "xsub")

        private const val HWDEC_CODECS = "h264,hevc,mpeg2video,vp8,vp9,av1"

        private val GL_SHADER_OPTIONS =
            setOf(
                "glsl-shaders",
                "glsl-shader",
                "glsl-shaders-append",
                "glsl-shaders-add",
                "glsl-shaders-pre",
            )

        private val GL_QUALITY_PROFILES = setOf("high-quality", "gpu-hq")

        private val UNUSED_BUILTIN_SCRIPT_OPTIONS =
            listOf(
                "load-stats-overlay",
                "load-console",
                "load-auto-profiles",
                "load-select",
                "load-positioning",
                "load-commands",
                "load-context-menu",
            )

        private val BUILTIN_SCRIPT_BINDINGS =
            mapOf(
                "stats" to "load-stats-overlay",
                "console" to "load-console",
                "select" to "load-select",
                "positioning" to "load-positioning",
                "commands" to "load-commands",
                "context_menu" to "load-context-menu",
            )

        private val DECODER_QUEUE_OPTIONS =
            listOf(
                "vd-queue-enable" to "yes",
                "vd-queue-max-samples" to "12",
                "vd-queue-max-secs" to "0.5",
                "vd-queue-max-bytes" to "48MiB",
            )

        private val PER_FILE_REASONS =
            listOf(
                GpuVoPolicy.REASON_DV_RESHAPE,
                GpuVoPolicy.REASON_CODEC_SW_DECODE,
                GpuVoPolicy.REASON_HWDEC_OFF,
                GpuVoPolicy.REASON_SW_DECODE,
                GpuVoPolicy.REASON_HW_DECODE_FAILURE,
                GpuVoPolicy.REASON_FORMAT_REJECTED,
                GpuVoPolicy.REASON_TONE_MAP,
            )

        private fun decoderOptions(dv: GpuVoPolicy.DvDecoderOptions?, fps: Double): String =
            buildList {
                add("ndk_codec=0")
                add("async=1")
                add("priority=0")
                if (fps > 0.0) add("frame_rate=${String.format(Locale.ROOT, "%.3f", fps)}")
                if (dv != null) {
                    add("dolby_vision=${if (dv.dolbyVision) 1 else 0}")
                    add("dv_p7_mode=${dv.p7Mode}")
                }
            }
            .joinToString(",")

        private data class VideoTrack(
            val id: Long,
            val codec: String?,
            val codecProfile: String?,
            val doviProfile: Int?,
            val fps: Double?,
            val width: Int,
            val height: Int,
        )

        private fun videoTracks(trackList: String?): List<VideoTrack> {
            if (trackList.isNullOrEmpty()) return emptyList()
            return try {
                val tracks = JSONArray(trackList)
                (0 until tracks.length()).mapNotNull { index ->
                    val track = tracks.getJSONObject(index)
                    if (track.optString("type") != "video") return@mapNotNull null
                    VideoTrack(
                        id = track.optLong("id"),
                        codec = track.optNullableString("codec"),
                        codecProfile = track.optNullableString("codec-profile"),
                        doviProfile =
                            if (track.has("dolby-vision-profile")) {
                                track.optInt("dolby-vision-profile")
                            } else {
                                null
                            },
                        fps = track.optNullableDouble("demux-fps")?.takeIf { it > 0.0 },
                        width = track.optInt("demux-w", 0),
                        height = track.optInt("demux-h", 0),
                    )
                }
            } catch (_: JSONException) {
                emptyList()
            }
        }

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

    data class Property(val name: String, val format: PropertyFormat)
}
