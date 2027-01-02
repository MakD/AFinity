package com.makd.afinity.ui.player

import android.app.Application
import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.display.DisplayManager
import android.media.MediaCodecList
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.view.Display
import android.view.SurfaceView
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ExtractorsFactory
import com.makd.afinity.BuildConfig
import com.makd.afinity.R
import com.makd.afinity.cast.CastEvent
import com.makd.afinity.cast.CastManager
import com.makd.afinity.data.manager.DeviceFeatures
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.manager.PlaybackStateManager
import com.makd.afinity.data.manager.RemoteMessage
import com.makd.afinity.data.manager.RemoteMessageManager
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.manager.isConnectionFailure
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.livetv.ChannelType
import com.makd.afinity.data.models.livetv.LiveTvPlaybackInfo
import com.makd.afinity.data.models.mdblist.MdbListRating
import com.makd.afinity.data.models.media.AfinityChapter
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityImages
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMediaStream
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinitySegment
import com.makd.afinity.data.models.media.AfinitySegmentType
import com.makd.afinity.data.models.media.AfinitySource
import com.makd.afinity.data.models.media.AfinitySourceType
import com.makd.afinity.data.models.media.AfinitySources
import com.makd.afinity.data.models.media.AfinityTrickplayInfo
import com.makd.afinity.data.models.media.closestTo
import com.makd.afinity.data.models.media.forSource
import com.makd.afinity.data.models.media.missingChaptersVersionId
import com.makd.afinity.data.models.media.runtimeTicksFor
import com.makd.afinity.data.models.media.toAfinityTrickplayInfoMap
import com.makd.afinity.data.models.player.AssRenderMode
import com.makd.afinity.data.models.player.GestureConfig
import com.makd.afinity.data.models.player.MpvAudioOutput
import com.makd.afinity.data.models.player.MpvHdrOutput
import com.makd.afinity.data.models.player.PlaybackStats
import com.makd.afinity.data.models.player.PlayerEvent
import com.makd.afinity.data.models.player.SLEEP_TIMER_EXTEND_MINUTES
import com.makd.afinity.data.models.player.SLEEP_TIMER_PROMPT_THRESHOLD_MS
import com.makd.afinity.data.models.player.SeekStep
import com.makd.afinity.data.models.player.SkipMode
import com.makd.afinity.data.models.player.SleepTimerMode
import com.makd.afinity.data.models.player.StreamDecision
import com.makd.afinity.data.models.player.SubtitleOutlineStyle
import com.makd.afinity.data.models.player.SubtitlePreferences
import com.makd.afinity.data.models.player.SurroundPassthrough
import com.makd.afinity.data.models.player.VideoQuality
import com.makd.afinity.data.models.player.VideoZoomMode
import com.makd.afinity.data.models.server.ConnectionType
import com.makd.afinity.data.models.subtitles.DeviceSubtitle
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.admin.ServerAdminRepository
import com.makd.afinity.data.repository.download.JellyfinDownloadRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.media.VersionDetailsLoader
import com.makd.afinity.data.repository.metadata.ItemRatingsLoader
import com.makd.afinity.data.repository.playback.PlaybackCompletion
import com.makd.afinity.data.repository.playback.PlaybackRepository
import com.makd.afinity.data.repository.playback.TranscodingUrl
import com.makd.afinity.data.repository.segments.SegmentsRepository
import com.makd.afinity.data.repository.server.ServerRepository
import com.makd.afinity.data.repository.subtitles.AddedSubtitle
import com.makd.afinity.data.repository.subtitles.DeviceSubtitleStore
import com.makd.afinity.data.repository.subtitles.SubtitleLanguageCodes
import com.makd.afinity.data.repository.subtitles.SubtitleScope
import com.makd.afinity.data.repository.subtitles.SubtitleSearchRepository
import com.makd.afinity.data.repository.userdata.UserDataRepository
import com.makd.afinity.data.websocket.JellyfinWebSocketManager
import com.makd.afinity.player.ServerStreamAuth
import com.makd.afinity.player.ServerStreamHttp
import com.makd.afinity.player.VideoPlayerPresence
import com.makd.afinity.player.VideoSleepTimerStore
import com.makd.afinity.player.VideoStreamCache
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlayer
import com.makd.afinity.player.common.SubtitlePick
import com.makd.afinity.player.common.TrackCarryOver
import com.makd.afinity.player.common.TrackMapping
import com.makd.afinity.player.common.TrackSelection
import com.makd.afinity.player.common.TrackTraits
import com.makd.afinity.player.dovi.DolbyVisionStripExtractorsFactory
import com.makd.afinity.player.exoHdrSignal
import com.makd.afinity.player.exoMaxBufferMb
import com.makd.afinity.player.isShowingHdr
import com.makd.afinity.player.mpv.MPVPlayer
import com.makd.afinity.player.mpv.MpvPassthroughRoute
import com.makd.afinity.player.mpv.supportedMpvSpdifCodecs
import com.makd.afinity.player.mpvHdrSignal
import com.makd.afinity.player.profile.DeviceCodecs
import com.makd.afinity.player.tv.TvFrameRateMatcher
import com.makd.afinity.player.tv.tvRenderersFactory
import com.makd.afinity.ui.player.components.TRICKPLAY_PREVIEW_FRACTION
import com.makd.afinity.ui.player.components.TrickplayPreviewMaxSize
import com.makd.afinity.ui.player.utils.VolumeManager
import com.makd.afinity.util.NetworkConnectivityMonitor
import com.makd.afinity.util.formatFileSize
import com.makd.afinity.util.redactUrl
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.peerless2012.ass.media.AssHandler
import io.github.peerless2012.ass.media.AssHandlerConfig
import io.github.peerless2012.ass.media.kt.withAssMkvSupport
import io.github.peerless2012.ass.media.kt.withAssSupport
import io.github.peerless2012.ass.media.parser.AssSubtitleParserFactory
import io.github.peerless2012.ass.media.type.AssRenderType
import java.time.LocalDateTime
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.GeneralCommandType
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PlayMethod
import org.jellyfin.sdk.model.api.PlaystateCommand
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.jellyfin.sdk.model.api.SubtitlePlaybackMode
import org.jellyfin.sdk.model.api.TranscodeReason
import org.jellyfin.sdk.model.api.TranscodingInfo
import org.jellyfin.sdk.model.api.VideoRangeType
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import timber.log.Timber

private const val MAX_PENDING_TRACK_ATTEMPTS = 10
private const val DEVICE_SUBTITLE_IDENTITY_TIMEOUT_MS = 2_000L
private const val TICKS_PER_MILLISECOND = 10_000L
private const val REMOTE_SEEK_STEP_MS = 30_000L
private const val REMOTE_VOLUME_STEP = 10
private const val VERSION_POSITION_TIMEOUT_MS = 3_000L
private val PAUSE_REPORT_SETTLE = 1.seconds
private val PAUSED_REPORT_INTERVAL_DIRECT = 2.minutes
private val PAUSED_REPORT_INTERVAL_SERVER_STREAM = 15.seconds

@UnstableApi
@HiltViewModel
class PlayerViewModel
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val application: Application,
    private val exoCache: VideoStreamCache,
    private val playbackRepository: PlaybackRepository,
    private val playbackStateManager: PlaybackStateManager,
    val castManager: CastManager,
    private val mediaRepository: MediaRepository,
    private val itemRatingsLoader: ItemRatingsLoader,
    private val versionDetailsLoader: VersionDetailsLoader,
    private val segmentsRepository: SegmentsRepository,
    private val preferencesRepository: PreferencesRepository,
    private val playlistManager: PlaylistManager,
    private val downloadRepository: JellyfinDownloadRepository,
    private val appDataRepository: AppDataRepository,
    private val apiClient: ApiClient,
    private val audiobookshelfPlayer: AudiobookshelfPlayer,
    private val musicPlaybackManager: com.makd.afinity.player.music.MusicPlaybackManager,
    private val offlineModeManager: OfflineModeManager,
    private val sessionManager: SessionManager,
    private val jellyfinWebSocketManager: JellyfinWebSocketManager,
    private val remoteMessageManager: RemoteMessageManager,
    private val networkConnectivityMonitor: NetworkConnectivityMonitor,
    private val serverRepository: ServerRepository,
    private val serverAdminRepository: ServerAdminRepository,
    private val subtitleSearchRepository: SubtitleSearchRepository,
    private val deviceSubtitleStore: DeviceSubtitleStore,
    private val userDataRepository: UserDataRepository,
    private val videoSleepTimer: VideoSleepTimerStore,
    private val videoPlayerPresence: VideoPlayerPresence,
    private val deviceFeatures: DeviceFeatures,
) : ViewModel(), Player.Listener {

    lateinit var player: Player
        private set

    val isPlayerCreated: Boolean
        get() = ::player.isInitialized

    private val createdAtMs = SystemClock.elapsedRealtime()
    private var firstFrameRendered = false

    private fun logStartPhase(phase: String) {
        if (!BuildConfig.DEBUG || firstFrameRendered) return
        Timber.d("PlayerStart +%d ms: %s", SystemClock.elapsedRealtime() - createdAtMs, phase)
    }

    private var assHandler: AssHandler? = null

    val assOverlayHandler: AssHandler?
        get() = assHandler?.takeIf { it.renderType == AssRenderType.OVERLAY_OPEN_GL }

    val isAssActive: Boolean
        get() = assHandler != null

    private var frameRateMatcher: TvFrameRateMatcher? = null
    private var mpvPassthroughRoute: MpvPassthroughRoute? = null

    private var videoMediaSession: androidx.media3.session.MediaSession? = null

    var syncPlayInterceptor: SyncPlayInterceptor? = null

    // Set by PlayerScreen while an in-window panel is open; keyboard shortcuts step aside then.
    var isOverlayPanelOpen = false

    var isSeekBarFocused = false

    private var hasStoppedPlayback = false
    private var startedItemId: UUID? = null
    private var lastLoadAttempt: LoadAttempt? = null
    private var lastLiveAttempt: PlayerEvent.LoadLiveChannel? = null
    private var retryResumesCurrentItem = false
    private var autoRetryJob: Job? = null
    private var playbackErrorJob: Job? = null
    private var versionChaptersJob: Job? = null
    private var connectionErrorShown = false
    private val networkChangedAtMs = MutableStateFlow<Long?>(null)
    private var retriedNetworkChangeMs: Long? = null
    private var currentSessionId: String? = null
    private var currentLivePlaybackInfo: LiveTvPlaybackInfo? = null
    private var liveFallbackRequested = false
    private var isChangingLiveChannel = false
    private var currentStreamDecision: StreamDecision? = null
    private var sessionVideoQuality: VideoQuality? = null
    private var forceTranscodeFallback = false
    private var sessionAllowTranscoding: Boolean? = null
    private var currentTranscodingInfo: TranscodingInfo? = null
    @Volatile private var streamAuth: ServerStreamAuth? = null
    private val volumeManager: VolumeManager by lazy { VolumeManager(context) }

    private var isRemoteMuted: Boolean = false
    private var volumeBeforeRemoteMute: Int = 100

    private val _closePlayerEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val closePlayerEvent: SharedFlow<Unit> = _closePlayerEvent.asSharedFlow()

    private val _liveStreamFailedEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val liveStreamFailedEvent: SharedFlow<Unit> = _liveStreamFailedEvent.asSharedFlow()

    private val _liveRetuneEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val liveRetuneEvent: SharedFlow<Unit> = _liveRetuneEvent.asSharedFlow()

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _playbackProgress = MutableStateFlow(PlaybackProgress())
    val playbackProgress: StateFlow<PlaybackProgress> = _playbackProgress.asStateFlow()

    val playlistState: StateFlow<PlaylistState> = playlistManager.playlistState

    val gestureConfig = GestureConfig()

    private var exoVideoDecoder: String = "Unknown"
    private var exoDecoderName: String = ""
    private var exoDroppedFrames = 0
    private var exoNetworkBitrate = 0L

    private var controlsHideJob: Job? = null
    private var statsPollingJob: Job? = null
    private var speedBeforeLongPress: Float? = null
    private var chapterSkipGestureEnabled: Boolean = false
    private var holdSpeedGestureEnabled: Boolean = true
    private var currentMediaSegments: List<AfinitySegment> = emptyList()
    private var segmentCheckingJob: Job? = null
    private var segmentMonitorWarm = false
    private var segmentMonitorColdUntilMs = 0L
    private var skipButtonHideJob: Job? = null
    private var undoSkipHideJob: Job? = null
    private var lastShownSegmentKey: String? = null
    private var lastSegmentPollPositionMs: Long = -1L

    private var sleepTimerJob: Job? = null
    private var sleepTimerFadeJob: Job? = null
    private var sleepTimerCloseJob: Job? = null
    private var sleepTimerDeadlineMs: Long = 0L
    private var sleepTimerStopPoint: SleepTimerStopPoint? = null
    private var volumeBeforeSleepFade: Float? = null

    private var progressReportingJob: Job? = null
    private var progressReportingEnabled = false
    private var pausedReportingJob: Job? = null
    private var pendingMainItemOptions: MainItemPlaybackOptions? = null
    private var attachToCastItemId: UUID? = null
    private var queueInitJob: Job? = null
    private var playStartGeneration = 0
    private var pendingAudioStreamIndex: Int? = null
    private var pendingSubtitleStreamIndex: Int? = null
    private var sideLoadedSubtitleUris: Map<Int, String> = emptyMap()
    private var deviceSubtitles: Map<Int, DeviceSubtitle> = emptyMap()
    private var pendingDeviceSubtitleFile: String? = null
    private var pickedAudio: TrackTraits? = null
    private var pickedSubtitle: SubtitlePick? = null
    private var pendingTrackResolveAttempts = 0
    private var currentItem: AfinityItem? = null
    val currentPlayingItemId: UUID?
        get() = currentItem?.id

    private val trickplayLoader =
        TrickplayThumbnailLoader(viewModelScope, mediaRepository) { bitmap ->
            updateUiState {
                it.copy(showTrickplayPreview = true, trickplayPreviewImage = bitmap.asImageBitmap())
            }
        }
    private var trickplayLoadJob: Job? = null
    private val fallbackTrickplay = HashMap<UUID, Map<String, List<AfinityTrickplayInfo>>?>()
    private var ratingsItemId: UUID? = null
    private val additionalPartsChecked = HashSet<UUID>()
    @Volatile private var segmentsCache: Pair<String, List<AfinitySegment>>? = null
    private val trickplayTargetWidthPx: Int by lazy {
        val metrics = context.resources.displayMetrics
        val longSide = maxOf(metrics.widthPixels, metrics.heightPixels)
        minOf(
            (TrickplayPreviewMaxSize.value * metrics.density).toInt(),
            (longSide * TRICKPLAY_PREVIEW_FRACTION).toInt(),
        )
    }
    private var currentZoomMode: VideoZoomMode = VideoZoomMode.FIT
    private var isVideoPortrait: Boolean = false
    private var isOrientationOverridden: Boolean = false
    private var suppressNextControlShow = false

    var enterPictureInPicture: (() -> Unit)? = null
    var updatePipParams: (() -> Unit)? = null
    private val screenAspectRatio: Float by lazy {
        val metrics = context.resources.displayMetrics
        metrics.widthPixels.toFloat() / metrics.heightPixels.toFloat()
    }

    private val SKIP_BUTTON_TIMEOUT_MS = 8000L
    private val SKIP_BUTTON_MIN_DURATION_MS = 3000L
    private val AUTO_SKIP_MIN_DURATION_MS = 1000L
    private val SEGMENT_MONITOR_SETTLE_MS = 2000L
    private val SEGMENT_POLL_INTERVAL_MS = 250L
    private val AUTO_SKIP_END_MARGIN_MS = 1000L
    private val UNDO_SKIP_TIMEOUT_MS = 5000L

    init {
        videoPlayerPresence.opened()
        castManager.videoRemoteAttached = true
        observeNetworkChanges()
        viewModelScope.launch {
            Timber.d("PlayerViewModel: starting async player init")
            initializePlayer()
            Timber.d("PlayerViewModel: player ready, starting observers and loops")
            logStartPhase("player built")
            updateUiState { it.copy(isPlayerReady = true) }
            restoreSleepTimer()
            launch {
                appDataRepository.sessionCleared.collect {
                    Timber.d("Session cleared, stopping playback")
                    stopPlayback()
                    player.stop()
                    player.clearMediaItems()
                    videoSleepTimer.clear()
                    updateUiState { PlayerUiState() }
                }
            }
            launch { observeRemotePlaystateCommands() }
            launch { observeRemoteGeneralCommands() }
            launch {
                remoteMessageManager.message.collect { message ->
                    updateUiState { it.copy(remoteMessage = message) }
                }
            }
            startPositionUpdateLoop()
            startProgressReporting()
            startHdrWatch()
            initializeVideoZoomMode()
            initializeLogoAutoHide()
            initializePauseScreen()
            initializeSeekSteps()
            initializeChapterSkipGesture()
            initializeSwapGestureIndicators()
            initializeSwipeGestures()
            initializeBackgroundPlay()
            observeCastState()
            observeServerUrlChanges()
        }
    }

    private fun observeNetworkChanges() {
        viewModelScope.launch {
            networkConnectivityMonitor.settledNetworkChanges.collect {
                networkChangedAtMs.value = SystemClock.elapsedRealtime()
            }
        }
    }

    private fun observeServerUrlChanges() {
        viewModelScope.launch {
            var previousKey: String? = null
            var previousUrl: String? = null
            sessionManager.currentSession.collect { session ->
                val newKey = session?.let { "${it.serverId}_${it.userId}" }
                val newUrl = session?.serverUrl
                if (
                    newKey != null &&
                        newKey == previousKey &&
                        previousUrl != null &&
                        newUrl != previousUrl
                ) {
                    migrateStreamToNewUrl()
                }
                previousKey = newKey
                previousUrl = newUrl
            }
        }
    }

    private suspend fun migrateStreamToNewUrl() {
        if (castManager.isCasting) return
        val state = _uiState.value
        if (connectionErrorShown) {
            Timber.d("Server URL changed while a connection error was shown, retrying playback")
            retryLoad()
            return
        }
        if (state.isLiveChannel) return
        val item = currentItem ?: return
        val sourceId = state.currentMediaSourceId ?: return
        val source = item.sources.firstOrNull { it.id == sourceId } ?: return
        if (source.type == AfinitySourceType.LOCAL) return

        val jfAudioIndex = state.audioStreamIndex
        val jfSubIndex = state.subtitleStreamIndex

        val position = player.currentPosition
        Timber.d("Server URL changed mid-playback, migrating stream at ${position}ms")
        suppressNextControlShow = true
        updateUiState { it.copy(isLoading = true) }
        loadMedia(
            item = item,
            mediaSourceId = sourceId,
            audioStreamIndex = jfAudioIndex,
            subtitleStreamIndex = jfSubIndex,
            startPositionMs = position,
        )
    }

    private fun initializeVideoZoomMode() {
        viewModelScope.launch {
            try {
                currentZoomMode = preferencesRepository.getDefaultVideoZoomMode()
                updateUiState { it.copy(videoZoomMode = currentZoomMode) }
                applyZoomMode(currentZoomMode)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load default video zoom mode, using FIT")
                currentZoomMode = VideoZoomMode.FIT
                updateUiState { it.copy(videoZoomMode = currentZoomMode) }
                applyZoomMode(VideoZoomMode.FIT)
            }
        }
    }

    private fun initializeLogoAutoHide() {
        viewModelScope.launch {
            val logoAutoHide = preferencesRepository.getLogoAutoHide()
            updateUiState { it.copy(logoAutoHide = logoAutoHide) }
        }
    }

    private fun initializePauseScreen() {
        viewModelScope.launch {
            val pauseScreenEnabled = preferencesRepository.getPauseScreenEnabled()
            val pauseScreenDelaySeconds = preferencesRepository.getPauseScreenDelaySeconds()
            updateUiState {
                it.copy(
                    pauseScreenEnabled = pauseScreenEnabled,
                    pauseScreenDelaySeconds = pauseScreenDelaySeconds,
                )
            }
        }
    }

    private fun initializeSeekSteps() {
        viewModelScope.launch {
            val seekBackStep = preferencesRepository.getSeekBackStep()
            val seekForwardStep = preferencesRepository.getSeekForwardStep()
            updateUiState {
                it.copy(seekBackStep = seekBackStep, seekForwardStep = seekForwardStep)
            }
        }
    }

    private fun initializeChapterSkipGesture() {
        viewModelScope.launch {
            chapterSkipGestureEnabled = preferencesRepository.getChapterSkipGesture()
            holdSpeedGestureEnabled = preferencesRepository.getHoldSpeedGestureEnabled()
        }
    }

    private fun initializeSwapGestureIndicators() {
        viewModelScope.launch {
            val swapGestureIndicators = preferencesRepository.getSwapGestureIndicators()
            updateUiState { it.copy(swapGestureIndicators = swapGestureIndicators) }
        }
    }

    private fun initializeSwipeGestures() {
        viewModelScope.launch {
            val seekGestureEnabled = preferencesRepository.getSeekGestureEnabled()
            val brightnessGestureEnabled = preferencesRepository.getBrightnessGestureEnabled()
            val volumeGestureEnabled = preferencesRepository.getVolumeGestureEnabled()
            updateUiState {
                it.copy(
                    seekGestureEnabled = seekGestureEnabled,
                    brightnessGestureEnabled = brightnessGestureEnabled,
                    volumeGestureEnabled = volumeGestureEnabled,
                )
            }
        }
    }

    private fun observeCastState() {
        viewModelScope.launch {
            var wasConnected = castManager.castState.value.isConnected
            castManager.castState.collect { castState ->
                updateUiState { it.copy(isCasting = castState.isConnected) }
                if (castState.isConnected && !wasConnected) {
                    startCasting()
                }
                wasConnected = castState.isConnected
            }
        }
        viewModelScope.launch {
            castManager.castEvents.collect { event ->
                when (event) {
                    is CastEvent.Connected -> {
                        Timber.d("Cast connected to: ${event.deviceName}")
                    }
                    is CastEvent.Disconnected -> {
                        Timber.d("Cast disconnected, last position: ${event.lastPositionMs}ms")
                        if (event.lastPositionMs > 0) {
                            player.seekTo(event.lastPositionMs)
                        }
                        updateUiState { it.copy(isCasting = false) }
                        trackLocalPlaybackSession()
                        startProgressReporting()
                    }
                    is CastEvent.PlaybackStarted -> {
                        Timber.d("Cast playback started")
                    }
                    is CastEvent.PlaybackFinished -> onCastPlaybackFinished(event.itemId)
                    is CastEvent.PlaybackError -> {
                        Timber.e("Cast error: ${event.message}")
                        updateUiState { it.copy(isCasting = false) }
                    }
                    is CastEvent.MusicCastDisconnected -> {}
                    is CastEvent.AbsCastDisconnected -> {}
                }
            }
        }
    }

    fun startCasting(startPositionOverride: Long? = null) {
        val item = currentItem ?: return
        val playingSourceId = _uiState.value.currentMediaSourceId
        val mediaSource =
            item.sources.firstOrNull { it.id == playingSourceId }
                ?: item.sources.firstOrNull { it.type == AfinitySourceType.REMOTE }
                ?: item.sources.firstOrNull()
                ?: return
        val serverBaseUrl = apiClient.baseUrl ?: return
        val startPositionMs = startPositionOverride ?: player.currentPosition
        Timber.d("startCasting: captured position=${startPositionMs}ms for ${item.name}")

        stopProgressReporting()
        player.pause()

        viewModelScope.launch {
            val enableHevc = preferencesRepository.getCastHevcEnabled()
            val maxBitrate = preferencesRepository.getCastMaxBitrate()

            castManager.loadMedia(
                item = item,
                serverBaseUrl = serverBaseUrl,
                mediaSourceId = mediaSource.id,
                audioStreamIndex = _uiState.value.audioStreamIndex,
                subtitleStreamIndex =
                    TrackMapping.serverSubtitleIndex(_uiState.value.subtitleStreamIndex),
                startPositionMs = startPositionMs,
                maxBitrate = maxBitrate,
                enableHevc = enableHevc,
            )
        }
    }

    fun stopCasting() {
        castManager.disconnect()
        updateUiState { it.copy(isCasting = false) }
    }

    fun stopCastPlayback() {
        hasStoppedPlayback = true
        stopProgressReporting()
        castManager.stop()
    }

    private fun trackLocalPlaybackSession() {
        val item = currentItem ?: return
        val sessionId = currentSessionId ?: return
        playbackStateManager.trackPlaybackSession(
            sessionId = sessionId,
            itemId = item.id,
            mediaSourceId =
                _uiState.value.currentMediaSourceId ?: item.sources.firstOrNull()?.id ?: "",
            liveStreamId = currentLivePlaybackInfo?.liveStreamId,
        )
    }

    private fun onCastPlaybackFinished(itemId: UUID) {
        if (currentItem?.id != itemId) return
        hasStoppedPlayback = true
        playlistManager.markCurrentItemAsPlayed()
        advanceAfterItemEnd()
    }

    fun dismissCastChooser() {
        updateUiState { it.copy(showCastChooser = false) }
    }

    private fun initializeBackgroundPlay() {
        viewModelScope.launch {
            preferencesRepository.getPipBackgroundPlayFlow().collect { enabled ->
                updateUiState { it.copy(pipBackgroundPlay = enabled) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.getPipGestureEnabledFlow().collect { enabled ->
                updateUiState { it.copy(pipGestureEnabled = enabled) }
                updatePipParams?.invoke()
            }
        }
    }

    fun currentVolume(): Int = volumeManager.getCurrentVolume()

    fun currentBrightness(): Float =
        _uiState.value.brightnessLevel.takeIf { it >= 0f } ?: getSystemBrightness()

    private fun getSystemBrightness(): Float {
        return try {
            val brightness =
                Settings.System.getInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                )
            (brightness / 255.0f).coerceIn(0f, 1f)
        } catch (e: Settings.SettingNotFoundException) {
            Timber.e(e, "System brightness setting not found. Returning default brightness.")
            0.5f
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to get system brightness. Returning default brightness.")
            0.5f
        }
    }

    private var positionUpdateJob: Job? = null

    private fun startPositionUpdateLoop() {
        if (positionUpdateJob?.isActive == true) return
        positionUpdateJob = viewModelScope.launch {
            while (true) {
                delay(100.milliseconds)
                val isMpvLive = player is MPVPlayer && _uiState.value.isLiveChannel
                if (!player.isPlaying && !isMpvLive) {
                    updatePlayerState()
                    break
                }
                if (!_uiState.value.isSeeking) {
                    updatePlayerState()
                    trickplayLoader.onPlayhead(player.currentPosition)
                }
            }
        }
    }

    private fun startProgressReporting() {
        progressReportingEnabled = true
        if (!::player.isInitialized || player.playWhenReady) {
            startProgressLoop()
        } else {
            onLocalPlaybackPaused()
        }
    }

    private fun stopProgressReporting() {
        progressReportingEnabled = false
        progressReportingJob?.cancel()
        progressReportingJob = null
        pausedReportingJob?.cancel()
        pausedReportingJob = null
    }

    private fun startProgressLoop() {
        pausedReportingJob?.cancel()
        pausedReportingJob = null
        progressReportingJob?.cancel()
        progressReportingJob = viewModelScope.launch {
            while (true) {
                delay(5.seconds)
                reportPeriodicProgress()
            }
        }
    }

    private fun onLocalPlaybackPaused() {
        progressReportingJob?.cancel()
        progressReportingJob = null
        if (!progressReportingEnabled || hasStoppedPlayback) return
        pausedReportingJob?.cancel()
        pausedReportingJob = viewModelScope.launch {
            delay(PAUSE_REPORT_SETTLE)
            while (true) {
                reportPeriodicProgress()
                delay(pausedReportInterval())
            }
        }
    }

    private fun pausedReportInterval(): Duration {
        val isDirectPlay =
            currentLivePlaybackInfo == null &&
                !_uiState.value.isLiveChannel &&
                currentStreamDecision?.playMethod == PlayMethod.DIRECT_PLAY
        return if (isDirectPlay) PAUSED_REPORT_INTERVAL_DIRECT
        else PAUSED_REPORT_INTERVAL_SERVER_STREAM
    }

    private suspend fun reportPeriodicProgress() {
        val item = currentItem ?: return
        if (_uiState.value.isPlayingIntro) return
        val sessionId = currentSessionId ?: return
        val positionMs = localPositionMs()
        try {
            val positionTicks = positionMs * 10000
            val isPaused = !player.isPlaying
            playbackStateManager.updatePlaybackPosition(positionMs)
            val sourceId =
                _uiState.value.currentMediaSourceId ?: item.sources.firstOrNull()?.id ?: ""
            val jfAudioIndex = _uiState.value.audioStreamIndex
            val jfSubIndex =
                TrackMapping.serverSubtitleIndex(_uiState.value.subtitleStreamIndex)
                    ?: TrackSelection.NO_SUBTITLE

            val livePlaybackInfo = currentLivePlaybackInfo
            playbackRepository.reportPlaybackProgress(
                itemId = item.id,
                sessionId = sessionId,
                positionTicks = positionTicks,
                isPaused = isPaused,
                audioStreamIndex = jfAudioIndex,
                subtitleStreamIndex = jfSubIndex,
                playMethod =
                    livePlaybackInfo?.playMethod
                        ?: (currentStreamDecision?.playMethod ?: PlayMethod.DIRECT_PLAY).serialName,
                liveStreamId = livePlaybackInfo?.liveStreamId,
                repeatMode = "RepeatNone",
                mediaSourceId = livePlaybackInfo?.mediaSourceId ?: sourceId.ifEmpty { null },
            )
            Timber.d(
                "Reported progress: ${positionMs}ms, paused: $isPaused, audio: $jfAudioIndex, sub: $jfSubIndex",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to report periodic progress")
        }
    }

    private suspend fun initializePlayer() {
        Timber.d("PlayerViewModel: reading useExoPlayer preference")
        val useExoPlayer = preferencesRepository.useExoPlayer.first()
        Timber.d("PlayerViewModel: useExoPlayer=$useExoPlayer, creating player")

        player =
            if (useExoPlayer) {
                createExoPlayer()
            } else {
                createMPVPlayer()
            }

        player.addListener(this@PlayerViewModel)
        videoMediaSession =
            androidx.media3.session.MediaSession.Builder(context, player)
                .setId("afinity_video")
                .build()
        Timber.d("Player initialized: ${player.javaClass.simpleName}")
    }

    private suspend fun createExoPlayer(): ExoPlayer {
        val audioAttributes =
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .setUsage(C.USAGE_MEDIA)
                .build()

        val preferredAudioLang = resolvePreferredAudioLanguage()

        val trackSelector = DefaultTrackSelector(context)
        trackSelector.setParameters(
            trackSelector
                .buildUponParameters()
                .setTunnelingEnabled(!deviceFeatures.tvPlayback)
                .setAllowInvalidateSelectionsOnRendererCapabilitiesChange(deviceFeatures.tvPlayback)
                .apply {
                    if (preferredAudioLang.isNotEmpty()) {
                        setPreferredAudioLanguage(preferredAudioLang)
                    }
                    setIgnoredTextSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                },
        )

        val bufferSizeMb = preferencesRepository.getBufferSizeMb()
        val safeExoRamBufferMb = bufferSizeMb.coerceAtMost(context.exoMaxBufferMb())

        val loadControl =
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
                    Int.MAX_VALUE,
                    500,
                    1500,
                )
                .setTargetBufferBytes(safeExoRamBufferMb * 1024 * 1024)
                .setPrioritizeTimeOverSizeThresholds(false)
                .build()

        val bandwidthMeter = DefaultBandwidthMeter.getSingletonInstance(context)
        val upstreamFactory =
            ServerStreamHttp.dataSourceFactory(STREAM_TIMEOUT_MS) { streamAuth }
                .setTransferListener(bandwidthMeter)
        refreshStreamAuthHeader()

        val cacheKeyFactory = CacheKeyFactory { dataSpec -> streamCacheKey(dataSpec.uri) }

        val cacheDataSourceFactory =
            CacheDataSource.Factory()
                .setCache(exoCache.get())
                .setUpstreamDataSourceFactory(upstreamFactory)
                .setCacheKeyFactory(cacheKeyFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val dataSourceFactory = DefaultDataSource.Factory(context, cacheDataSourceFactory)

        val assRenderMode = preferencesRepository.getAssRenderMode()
        val handler =
            when (assRenderMode) {
                AssRenderMode.OFF -> null
                AssRenderMode.CUES -> AssHandler(AssRenderType.CUES)
                AssRenderMode.OVERLAY ->
                    AssHandler(
                        AssRenderType.OVERLAY_OPEN_GL,
                        AssHandlerConfig(maxRenderPixels = 1920 * 1080),
                    )
            }
        assHandler = handler

        val baseRenderersFactory =
            if (deviceFeatures.tvPlayback) {
                tvRenderersFactory(
                    context,
                    preferencesRepository.getSurroundPassthroughFlow().first(),
                )
            } else {
                DefaultRenderersFactory(context)
                    .setExtensionRendererMode(
                        DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER,
                    )
            }

        val stripsDolbyVisionProfile7 =
            withContext(Dispatchers.Default) { DeviceCodecs.capabilities.stripsDolbyVisionProfile7 }
        val withDolbyVisionStrip: (ExtractorsFactory) -> ExtractorsFactory = { factory ->
            if (stripsDolbyVisionProfile7) DolbyVisionStripExtractorsFactory(factory) else factory
        }

        val mediaSourceFactory: DefaultMediaSourceFactory
        val renderersFactory: RenderersFactory
        if (handler != null) {
            val assParserFactory = AssSubtitleParserFactory(handler)
            mediaSourceFactory =
                DefaultMediaSourceFactory(
                        dataSourceFactory,
                        withDolbyVisionStrip(
                            DefaultExtractorsFactory().withAssMkvSupport(assParserFactory, handler),
                        ),
                    )
                    .setSubtitleParserFactory(assParserFactory)
            renderersFactory = baseRenderersFactory.withAssSupport(handler)
        } else {
            mediaSourceFactory =
                DefaultMediaSourceFactory(
                    dataSourceFactory,
                    withDolbyVisionStrip(DefaultExtractorsFactory()),
                )
            renderersFactory = baseRenderersFactory
        }

        return ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setBandwidthMeter(bandwidthMeter)
            .setAudioAttributes(audioAttributes, true)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setSeekBackIncrementMs(10000)
            .setSeekForwardIncrementMs(10000)
            .setPauseAtEndOfMediaItems(true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                handler?.init(this)
                if (deviceFeatures.tvPlayback) {
                    frameRateMatcher = TvFrameRateMatcher(context, this)
                }
                addAnalyticsListener(
                    object : AnalyticsListener {
                        override fun onAudioTrackInitialized(
                            eventTime: AnalyticsListener.EventTime,
                            audioTrackConfig: AudioSink.AudioTrackConfig,
                        ) {
                            onAudioPassthroughChanged(
                                !Util.isEncodingLinearPcm(audioTrackConfig.encoding),
                            )
                        }

                        override fun onAudioDisabled(
                            eventTime: AnalyticsListener.EventTime,
                            decoderCounters: DecoderCounters,
                        ) {
                            onAudioPassthroughChanged(false)
                        }

                        override fun onVideoDecoderInitialized(
                            eventTime: AnalyticsListener.EventTime,
                            decoderName: String,
                            initializedTimestampMs: Long,
                            initializationDurationMs: Long,
                        ) {
                            val codecList = MediaCodecList(MediaCodecList.ALL_CODECS)
                            val codecInfo = codecList.codecInfos.find { it.name == decoderName }

                            exoVideoDecoder =
                                if (codecInfo?.isHardwareAccelerated == true) "H/W Dec"
                                else "S/W Dec"
                            exoDecoderName = decoderName
                        }

                        override fun onDroppedVideoFrames(
                            eventTime: AnalyticsListener.EventTime,
                            droppedFrames: Int,
                            elapsedMs: Long,
                        ) {
                            exoDroppedFrames += droppedFrames
                        }

                        override fun onBandwidthEstimate(
                            eventTime: AnalyticsListener.EventTime,
                            totalLoadTimeMs: Int,
                            totalBytesLoaded: Long,
                            bitrateEstimate: Long,
                        ) {
                            exoNetworkBitrate = bitrateEstimate
                        }
                    },
                )
            }
    }

    fun attachVideoSurface(surfaceView: SurfaceView) {
        frameRateMatcher?.attach(surfaceView)
    }

    private fun onAudioPassthroughChanged(passthrough: Boolean) {
        if (!deviceFeatures.tvPlayback || _uiState.value.isAudioPassthrough == passthrough) return
        if (passthrough) applyPlaybackSpeed(1f)
        updateUiState { it.copy(isAudioPassthrough = passthrough) }
    }

    private fun applyPlaybackSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        frameRateMatcher?.onPlaybackSpeed(speed)
        updateUiState { it.copy(playbackSpeed = speed) }
    }

    private fun matchFrameRate(tracks: Tracks) {
        val matcher = frameRateMatcher ?: return
        val videoGroup =
            tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.isSelected } ?: return
        val stream =
            if (_uiState.value.isLiveChannel) null
            else currentMediaStreams(MediaStreamType.VIDEO).firstOrNull()
        val rate =
            if (stream?.isInterlaced == true) 0f
            else stream?.frameRate ?: videoGroup.mediaTrackGroup.getFormat(0).frameRate
        matcher.onFrameRate(rate)
    }

    var mpvVideoOutputValue: String = MPVPlayer.VIDEO_OUTPUT_PLANE
        private set

    private suspend fun createMPVPlayer(): MPVPlayer {
        val audioAttributes =
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .setUsage(C.USAGE_MEDIA)
                .build()

        val hwDec = preferencesRepository.getMpvHwDec()
        val vo = preferencesRepository.getMpvVideoOutput()
        val ao = preferencesRepository.getMpvAudioOutput()
        val subs = preferencesRepository.getSubtitlePreferences()
        val audioLang = resolvePreferredAudioLanguage()
        val subtitleLang = resolvePreferredSubtitleLanguage()
        val (mpvHwDec, mpvVideoOutput, mpvAudioOutput, subtitlePrefs, preferredAudioLang) =
            MpvPrefsSnapshot(hwDec.value, vo.value, ao.value, subs, audioLang)
        val preferredSubtitleLang = subtitleLang.ifBlank { audioLang }

        mpvVideoOutputValue = mpvVideoOutput

        val bufferSizeMb = preferencesRepository.getBufferSizeMb()
        val hdrOutput = preferencesRepository.getMpvHdrOutput()
        updateUiState { it.copy(mpvHdrOutput = hdrOutput == MpvHdrOutput.AUTO) }
        val toneMapping = preferencesRepository.getMpvToneMapping()
        val hdrPeakDetection = preferencesRepository.getMpvHdrPeakDetection()
        val passthroughCodecs =
            if (
                deviceFeatures.tvPlayback &&
                    ao == MpvAudioOutput.AUDIOTRACK &&
                    preferencesRepository.getSurroundPassthroughFlow().first() ==
                        SurroundPassthrough.AUTO
            ) {
                withContext(Dispatchers.Default) { supportedMpvSpdifCodecs(context) }
            } else null

        val initialOptions = buildList {
            passthroughCodecs?.takeIf { it.isNotEmpty() }?.let { add("audio-spdif" to it) }
            add("sub-ass-override" to "no")
            add("sub-ass-force-margins" to "no")
            add("sub-use-margins" to "no")
            add("sub-color" to SubtitlePreferences.colorToMpvHex(subtitlePrefs.textColor))
            add("sub-font-size" to subtitlePrefs.toMpvFontSize().toString())
            add("sub-bold" to if (subtitlePrefs.bold) "yes" else "no")
            add("sub-italic" to if (subtitlePrefs.italic) "yes" else "no")

            when (subtitlePrefs.outlineStyle) {
                SubtitleOutlineStyle.OUTLINE -> {
                    add("sub-border-style" to "outline-and-shadow")
                    add("sub-border-size" to subtitlePrefs.outlineSize.toString())
                    add(
                        "sub-border-color" to
                            SubtitlePreferences.colorToMpvHex(subtitlePrefs.outlineColor),
                    )
                    add("sub-shadow-offset" to "0")
                    add("sub-shadow-color" to "#00000000")
                }

                SubtitleOutlineStyle.DROP_SHADOW -> {
                    add("sub-border-style" to "outline-and-shadow")
                    add("sub-border-size" to "0")
                    add("sub-border-color" to "#00000000")
                    add("sub-shadow-offset" to subtitlePrefs.outlineSize.toString())
                    add(
                        "sub-shadow-color" to
                            SubtitlePreferences.colorToMpvHex(subtitlePrefs.outlineColor),
                    )
                }

                SubtitleOutlineStyle.BACKGROUND_BOX -> {
                    add("sub-border-style" to "background-box")
                    add(
                        "sub-back-color" to
                            SubtitlePreferences.colorToMpvHex(subtitlePrefs.backgroundColor),
                    )
                    add("sub-spacing" to "0.5")
                }

                else -> {
                    add("sub-border-style" to "outline-and-shadow")
                    add("sub-border-size" to "0")
                    add("sub-border-color" to "#00000000")
                    add("sub-shadow-offset" to "0")
                    add("sub-shadow-color" to "#00000000")
                }
            }

            add("sub-align-y" to subtitlePrefs.verticalPosition.mpvValue)
            add("sub-align-x" to subtitlePrefs.horizontalAlignment.mpvValue)

            TrackSelection.languageAliases(preferredAudioLang)
                .takeIf { it.isNotEmpty() }
                ?.let { add("alang" to it.joinToString(",")) }
            TrackSelection.languageAliases(preferredSubtitleLang)
                .takeIf { it.isNotEmpty() }
                ?.let { add("slang" to it.joinToString(",")) }
            add("subs-with-matching-audio" to "yes")
            add("subs-fallback" to "no")
        }

        val mpvPlayer =
            MPVPlayer.Builder(application)
                .setAudioAttributes(audioAttributes, true)
                .setSeekBackIncrementMs(10000)
                .setSeekForwardIncrementMs(10000)
                .setPauseAtEndOfMediaItems(true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .setVideoOutput(mpvVideoOutput)
                .setAudioOutput(mpvAudioOutput)
                .setHwDec(mpvHwDec)
                .setBufferSizeMb(bufferSizeMb)
                .setHdrPassthrough(hdrOutput == MpvHdrOutput.AUTO)
                .setToneMapping(toneMapping.value)
                .setHdrPeakDetection(hdrPeakDetection)
                .setInitialOptions(initialOptions)
                .build()

        if (passthroughCodecs != null) {
            mpvPlayer.onAudioPassthroughChanged = ::onAudioPassthroughChanged
            mpvPassthroughRoute?.stop()
            mpvPassthroughRoute =
                MpvPassthroughRoute(context, viewModelScope, passthroughCodecs) { codecs ->
                        mpvPlayer.setAudioSpdif(codecs)
                    }
                    .also { it.start() }
        }

        return mpvPlayer
    }

    override fun onRenderedFirstFrame() {
        logStartPhase("first frame rendered")
        firstFrameRendered = true
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        updatePlayerState()
    }

    override fun onPlayerError(error: PlaybackException) {
        Timber.e(error, "Player error")
        if (isChangingLiveChannel) return
        val livePlayMethod = currentLivePlaybackInfo?.playMethod
        if (
            livePlayMethod != null &&
                livePlayMethod != PlayMethod.TRANSCODE.serialName &&
                !liveFallbackRequested
        ) {
            liveFallbackRequested = true
            _liveStreamFailedEvent.tryEmit(Unit)
            return
        }
        val isPassthroughFailure = isPassthroughFailure(error)
        if (!isPassthroughFailure && retryWithTranscodeFallback(error)) return
        val isLive = _uiState.value.isLiveChannel
        retryResumesCurrentItem = !isLive
        if (isPassthroughFailure) {
            showPlaybackError(context.getString(R.string.player_error_surround_passthrough))
            return
        }
        val outputFailureMessage =
            when (error.errorCode) {
                MPVPlayer.ERROR_CODE_VIDEO_OUTPUT_FAILED -> R.string.player_error_video_output
                MPVPlayer.ERROR_CODE_AUDIO_OUTPUT_FAILED -> R.string.player_error_audio_output
                else -> null
            }
        if (outputFailureMessage != null) {
            showPlaybackError(context.getString(outputFailureMessage))
            return
        }
        if (
            !isConnectionFailure(error) &&
                error.errorCode != PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
        ) {
            showPlaybackError(context.getString(R.string.error_unexpected))
            return
        }
        showStreamFailure(isLive, connectionLost = isConnectionFailure(error))
    }

    private fun showStreamFailure(isLive: Boolean, connectionLost: Boolean = false) {
        val isLocal =
            _uiState.value.currentItem
                ?.sources
                ?.firstOrNull { it.id == _uiState.value.currentMediaSourceId }
                ?.type == AfinitySourceType.LOCAL
        playbackErrorJob?.cancel()
        playbackErrorJob = viewModelScope.launch {
            val streamFailed = !isLocal && isServerReachable()
            val message =
                context.getString(
                    when {
                        isLocal -> R.string.player_error_media_load
                        !streamFailed -> R.string.player_error_connection
                        isLive -> R.string.player_error_live_channel_unavailable
                        else -> R.string.player_error_stream_failed
                    },
                )
            showPlaybackError(
                message = message,
                isConnectionError = !isLocal && (connectionLost || !streamFailed),
            )
            if (streamFailed) appendServerFailureReason(message, isLive)
        }
    }

    private suspend fun appendServerFailureReason(message: String, isLive: Boolean) {
        if (sessionManager.currentSession.value?.isAdmin != true) return
        val mediaSourceId =
            (if (isLive) currentLivePlaybackInfo?.mediaSourceId
            else _uiState.value.currentMediaSourceId) ?: return
        val reason =
            withTimeoutOrNull(FAILURE_REASON_TIMEOUT_MS.milliseconds) {
                serverAdminRepository.getTranscodeFailureReason(
                    mediaSourceId,
                    LocalDateTime.now().minusMinutes(FAILURE_LOG_WINDOW_MINUTES),
                )
            } ?: return
        if (_uiState.value.errorMessage != message) return
        updateUiState {
            it.copy(
                errorMessage =
                    context.getString(R.string.player_error_server_reason_fmt, message, reason),
            )
        }
    }

    private suspend fun isServerReachable(): Boolean {
        if (!networkConnectivityMonitor.isNetworkAvailable.value) return false
        val baseUrl = apiClient.baseUrl ?: return false
        return serverRepository.pingServer(baseUrl, SERVER_PING_TIMEOUT_MS)
    }

    private fun isConnectionFailure(error: PlaybackException): Boolean =
        error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT

    private fun showPlaybackError(
        message: String,
        canPlayAnyway: Boolean = false,
        isConnectionError: Boolean = false,
    ) {
        connectionErrorShown = isConnectionError
        updateUiState {
            it.copy(
                isLoading = false,
                showError = true,
                errorMessage = message,
                canPlayAnywayWithTranscoding = canPlayAnyway,
            )
        }
        when {
            canPlayAnyway -> Unit
            isConnectionError -> armConnectionRetry()
            else -> armAutoRetry()
        }
    }

    private fun clearPlaybackError() {
        connectionErrorShown = false
        autoRetryJob?.cancel()
        playbackErrorJob?.cancel()
        updateUiState {
            it.copy(showError = false, errorMessage = null, canPlayAnywayWithTranscoding = false)
        }
    }

    private fun armConnectionRetry() {
        autoRetryJob?.cancel()
        autoRetryJob = viewModelScope.launch {
            networkChangedAtMs.filterNotNull().collectLatest { changedAt ->
                val isRecent = SystemClock.elapsedRealtime() - changedAt < RECENT_NETWORK_CHANGE_MS
                if (isRecent && changedAt != retriedNetworkChangeMs) {
                    retryOnceServerAnswers(changedAt)
                }
            }
        }
    }

    private suspend fun retryOnceServerAnswers(changedAt: Long) {
        repeat(CONNECTION_RETRY_CHECKS) {
            delay(AUTO_RETRY_SETTLE_MS.milliseconds)
            if (isServerReachable()) {
                Timber.d("Server answers after a network change, retrying playback")
                retriedNetworkChangeMs = changedAt
                retryLoad()
                return
            }
        }
    }

    private fun armAutoRetry() {
        autoRetryJob?.cancel()
        autoRetryJob = viewModelScope.launch {
            var sawOffline = !networkConnectivityMonitor.isNetworkAvailable.value
            networkConnectivityMonitor.isNetworkAvailable.collect { available ->
                if (!available) {
                    sawOffline = true
                } else if (sawOffline) {
                    delay(AUTO_RETRY_SETTLE_MS.milliseconds)
                    if (networkConnectivityMonitor.isNetworkAvailable.value) retryLoad()
                }
            }
        }
    }

    private fun retryLoad() {
        clearPlaybackError()
        updateUiState { it.copy(isLoading = true) }
        viewModelScope.launch {
            val live = lastLiveAttempt
            val attempt = lastLoadAttempt
            val canResume =
                retryResumesCurrentItem &&
                    currentItem != null &&
                    _uiState.value.currentMediaSourceId != null
            retryResumesCurrentItem = false
            when {
                canResume -> reloadAtCurrentPosition()
                live != null -> _liveRetuneEvent.tryEmit(Unit)
                attempt == null -> updateUiState { it.copy(isLoading = false) }
                attempt.item.sources.isEmpty() -> playQueueItem(attempt.item)
                else ->
                    loadMedia(
                        item = attempt.item,
                        mediaSourceId = attempt.mediaSourceId,
                        audioStreamIndex = attempt.audioStreamIndex,
                        subtitleStreamIndex = attempt.subtitleStreamIndex,
                        startPositionMs = attempt.startPositionMs,
                    )
            }
        }
    }

    private fun retryWithTranscodeFallback(error: PlaybackException): Boolean {
        if (!isDecodeFailure(error)) return false
        return forceTranscodeRetry("Direct play failed (${error.errorCodeName})")
    }

    private fun forceTranscodeRetry(reason: String): Boolean {
        if (forceTranscodeFallback) return false
        if (_uiState.value.isLiveChannel) return false
        if (currentStreamDecision !is StreamDecision.DirectPlay) return false

        val state = _uiState.value
        val item = currentItem ?: return false
        val sourceId = state.currentMediaSourceId ?: return false
        val source = item.sources.firstOrNull { it.id == sourceId }
        if (source?.type == AfinitySourceType.LOCAL) return false

        Timber.w("$reason; re-negotiating with transcoding forced")
        forceTranscodeFallback = true
        val resumePosition = player.currentPosition.coerceAtLeast(0L)
        viewModelScope.launch {
            loadMedia(
                item = item,
                mediaSourceId = sourceId,
                audioStreamIndex = state.audioStreamIndex,
                subtitleStreamIndex = state.subtitleStreamIndex,
                startPositionMs = resumePosition,
            )
        }
        return true
    }

    private fun isPassthroughFailure(error: PlaybackException): Boolean {
        if (!deviceFeatures.tvPlayback) return false
        val format =
            when (val cause = error.cause) {
                is AudioSink.InitializationException -> cause.format
                is AudioSink.WriteException -> cause.format
                else -> return false
            }
        return format.sampleMimeType != MimeTypes.AUDIO_RAW
    }

    private fun isDecodeFailure(error: PlaybackException): Boolean =
        error.errorCode in
            setOf(
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
                PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
            )

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) {
            updateUiState { it.copy(isLoading = false) }
            if (_uiState.value.showControls) {
                startControlsAutoHide()
            }
            startPositionUpdateLoop()
            resumeSegmentMonitoring()
        } else {
            segmentCheckingJob?.cancel()
            segmentCheckingJob = null
        }
        updatePlayerState()
        updatePipParams?.invoke()
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        updatePlayerState()
        if (segmentMonitorWarm && currentMediaSegments.isNotEmpty() && !player.isPlaying) {
            viewModelScope.launch { updateCurrentSegment() }
        }
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
            progressReportingJob?.cancel()
            progressReportingJob = null
            if (endedShortOfDuration()) {
                Timber.w(
                    "Item reported ended at ${player.currentPosition}ms of ${player.duration}ms, treating as a stream failure",
                )
                retryResumesCurrentItem = true
                showStreamFailure(isLive = false)
            } else {
                reportCurrentItemStopped(isEnded = true)
                playlistManager.markCurrentItemAsPlayed()
                advanceAfterItemEnd()
            }
        } else if (!playWhenReady) {
            onLocalPlaybackPaused()
        } else if (progressReportingEnabled) {
            startProgressLoop()
        }
        updatePlayerState()
    }

    private fun endedShortOfDuration(): Boolean {
        if (_uiState.value.isLiveChannel || _uiState.value.isPlayingIntro) return false
        val duration = player.duration
        if (duration == C.TIME_UNSET || duration <= 0L) return false
        val position = player.currentPosition.coerceAtLeast(0L)
        return duration - position > PlaybackCompletion.END_OF_MEDIA_TOLERANCE_MS
    }

    private suspend fun awaitQueue(needed: Boolean) {
        val job = queueInitJob ?: return
        if (needed && job.isActive) job.join()
    }

    private fun advanceAfterItemEnd() {
        viewModelScope.launch {
            awaitQueue(needed = !playlistManager.hasNext())
            val isIntro = _uiState.value.isPlayingIntro
            val autoPlay = preferencesRepository.getAutoPlay()
            val stopAtItemEnd =
                !isIntro && _uiState.value.sleepTimerMode is SleepTimerMode.EndOfItem
            val nextItem =
                if ((isIntro || autoPlay) && !stopAtItemEnd && playlistManager.canAutoAdvance()) {
                    playlistManager.next()
                } else null
            when {
                nextItem != null -> {
                    Timber.d("Episode ended, auto-advancing to: ${nextItem.name}")
                    playQueueItem(nextItem)
                }

                stopAtItemEnd -> {
                    Timber.d("Item ended with an end-of-item sleep timer armed")
                    sleepTimerStopPoint = SleepTimerStopPoint.ITEM_END
                    onSleepTimerExpired()
                }

                !_uiState.value.isLiveChannel -> {
                    Timber.d("Playback ended with no next item, closing player")
                    _closePlayerEvent.tryEmit(Unit)
                }
            }
        }
    }

    private var lastKnownPosition = 0L
    private var lastKnownDuration = 0L
    private var mpvStreamActiveTime = 0L
    private var mpvLiveAutoHideTriggered = false
    private var lastValidPositionMs = 0L

    private fun localPositionMs(): Long {
        val position = player.currentPosition
        if (position >= 0L) lastValidPositionMs = position
        return lastValidPositionMs
    }

    private fun updatePlayerState() {
        val rawPosition = player.currentPosition
        if (rawPosition >= 0L) lastValidPositionMs = rawPosition
        val position = rawPosition.coerceAtLeast(0)
        val duration = player.duration.coerceAtLeast(0)
        val isPlaying = player.isPlaying
        val playbackState = player.playbackState
        val isLiveChannel = _uiState.value.isLiveChannel
        val isMpv = player is MPVPlayer
        val wasActuallyPlaying = _uiState.value.isPlaying

        val isActuallyPlaying =
            if (isMpv && isLiveChannel) {
                val positionAdvancing = position > lastKnownPosition && position > 0
                val durationAdvancing = duration > lastKnownDuration && duration > 0
                val streamActive = positionAdvancing || durationAdvancing

                if (streamActive || isPlaying) {
                    mpvStreamActiveTime = System.currentTimeMillis()
                    true
                } else {
                    val recentlyActive = System.currentTimeMillis() - mpvStreamActiveTime < 10000
                    recentlyActive && duration > 0
                }
            } else {
                isPlaying
            }

        if (
            isMpv &&
                isLiveChannel &&
                isActuallyPlaying &&
                !wasActuallyPlaying &&
                !mpvLiveAutoHideTriggered
        ) {
            mpvLiveAutoHideTriggered = true
            if (_uiState.value.showControls) {
                startControlsAutoHide()
            }
        }

        val isBuffering = !isActuallyPlaying && playbackState == Player.STATE_BUFFERING
        val isPausedState = !isActuallyPlaying && playbackState == Player.STATE_READY
        val playWhenReady = player.playWhenReady

        lastKnownPosition = position
        lastKnownDuration = duration

        val bufferedPosition = player.bufferedPosition.coerceAtLeast(0)

        _playbackProgress.value =
            PlaybackProgress(currentPosition = position, bufferedPosition = bufferedPosition)

        val current = _uiState.value
        if (
            current.isPlaying != isActuallyPlaying ||
                current.isPaused != isPausedState ||
                current.isBuffering != isBuffering ||
                current.playWhenReady != playWhenReady ||
                current.duration != duration
        ) {
            _uiState.value =
                current.copy(
                    isPlaying = isActuallyPlaying,
                    isPaused = isPausedState,
                    isBuffering = isBuffering,
                    playWhenReady = playWhenReady,
                    duration = duration,
                )
        }
    }

    private suspend fun observeRemotePlaystateCommands() {
        jellyfinWebSocketManager.remotePlaystateCommands.collect { request ->
            if (!::player.isInitialized) return@collect
            when (request.command) {
                PlaystateCommand.PAUSE -> handlePlayerEvent(PlayerEvent.Pause)
                PlaystateCommand.UNPAUSE -> handlePlayerEvent(PlayerEvent.Play)
                PlaystateCommand.PLAY_PAUSE ->
                    handlePlayerEvent(if (player.isPlaying) PlayerEvent.Pause else PlayerEvent.Play)
                PlaystateCommand.STOP -> handlePlayerEvent(PlayerEvent.Stop)
                PlaystateCommand.SEEK ->
                    request.seekPositionTicks?.let {
                        handlePlayerEvent(PlayerEvent.Seek(it / TICKS_PER_MILLISECOND))
                    }
                PlaystateCommand.REWIND ->
                    handlePlayerEvent(PlayerEvent.SeekRelative(-REMOTE_SEEK_STEP_MS))
                PlaystateCommand.FAST_FORWARD ->
                    handlePlayerEvent(PlayerEvent.SeekRelative(REMOTE_SEEK_STEP_MS))
                PlaystateCommand.NEXT_TRACK -> onNextEpisode()
                PlaystateCommand.PREVIOUS_TRACK -> onPreviousEpisode()
            }
        }
    }

    private suspend fun observeRemoteGeneralCommands() {
        jellyfinWebSocketManager.remoteGeneralCommands.collect { command ->
            if (!::player.isInitialized) return@collect
            when (command.name) {
                GeneralCommandType.SET_VOLUME ->
                    command.arguments["Volume"]?.toIntOrNull()?.let {
                        handlePlayerEvent(PlayerEvent.SetVolume(it.coerceIn(0, 100)))
                    }
                GeneralCommandType.VOLUME_UP ->
                    handlePlayerEvent(
                        PlayerEvent.SetVolume(
                            (volumeManager.getCurrentVolume() + REMOTE_VOLUME_STEP).coerceIn(
                                0,
                                100,
                            ),
                        ),
                    )
                GeneralCommandType.VOLUME_DOWN ->
                    handlePlayerEvent(
                        PlayerEvent.SetVolume(
                            (volumeManager.getCurrentVolume() - REMOTE_VOLUME_STEP).coerceIn(
                                0,
                                100,
                            ),
                        ),
                    )
                GeneralCommandType.MUTE -> applyRemoteMute(true)
                GeneralCommandType.UNMUTE -> applyRemoteMute(false)
                GeneralCommandType.TOGGLE_MUTE -> applyRemoteMute(!isRemoteMuted)
                GeneralCommandType.SET_AUDIO_STREAM_INDEX ->
                    command.arguments["Index"]?.toIntOrNull()?.let {
                        handlePlayerEvent(PlayerEvent.SwitchToTrack(C.TRACK_TYPE_AUDIO, it))
                    }
                GeneralCommandType.SET_SUBTITLE_STREAM_INDEX ->
                    command.arguments["Index"]?.toIntOrNull()?.let {
                        handlePlayerEvent(PlayerEvent.SwitchToTrack(C.TRACK_TYPE_TEXT, it))
                    }
                GeneralCommandType.DISPLAY_MESSAGE -> Unit
                else -> Timber.d("Ignoring unsupported remote command ${command.name}")
            }
        }
    }

    private fun applyRemoteMute(muted: Boolean) {
        if (muted) {
            volumeBeforeRemoteMute = volumeManager.getCurrentVolume()
            isRemoteMuted = true
            handlePlayerEvent(PlayerEvent.SetVolume(0))
        } else {
            isRemoteMuted = false
            handlePlayerEvent(PlayerEvent.SetVolume(volumeBeforeRemoteMute.coerceIn(1, 100)))
        }
    }

    fun handlePlayerEvent(event: PlayerEvent) {
        viewModelScope.launch {
            if (syncPlayInterceptor?.handle(event) == true) return@launch
            when (event) {
                is PlayerEvent.Play ->
                    if (_uiState.value.sleepTimerExpired) resumeFromSleepTimer() else player.play()
                is PlayerEvent.Pause -> player.pause()
                is PlayerEvent.Seek -> {
                    player.seekTo(event.positionMs)
                    checkSegmentAfterPausedSeek(event.positionMs)
                }
                is PlayerEvent.SeekRelative -> {
                    showControls()
                    val duration = player.duration
                    val target = player.currentPosition.coerceAtLeast(0) + event.deltaMs
                    val newPos =
                        if (duration > 0) target.coerceIn(0, duration) else target.coerceAtLeast(0)
                    player.seekTo(newPos)
                    checkSegmentAfterPausedSeek(newPos)
                }

                is PlayerEvent.SetVolume -> {
                    volumeManager.setVolume(event.volume)

                    updateUiState {
                        it.copy(showVolumeIndicator = true, volumeLevel = event.volume)
                    }

                    volumeHideJob?.cancel()
                    volumeHideJob = viewModelScope.launch {
                        delay(2.seconds)
                        updateUiState { it.copy(showVolumeIndicator = false) }
                    }
                }

                is PlayerEvent.SetBrightness -> {
                    /* Handle at UI level */
                }

                is PlayerEvent.SetPlaybackSpeed -> {
                    if (!_uiState.value.isAudioPassthrough) applyPlaybackSpeed(event.speed)
                }

                is PlayerEvent.SwitchToTrack -> {
                    switchToTrack(event.trackType, event.index, userInitiated = true)
                    if (event.trackType == C.TRACK_TYPE_TEXT) {
                        updateUiState { it.copy(subtitleUserSelected = true) }
                        rememberSubtitlePick(event.index)
                        rememberDeviceSubtitleSelection(event.index)
                    } else if (event.trackType == C.TRACK_TYPE_AUDIO && event.index >= 0) {
                        rememberAudioPick(event.index)
                        autoUpdateSubtitleForAudio(event.index)
                    }
                }
                is PlayerEvent.ToggleControls -> toggleControls()
                is PlayerEvent.ToggleLock -> onLockToggle()
                is PlayerEvent.ToggleFullscreen -> {
                    /* Handled at UI level */
                }

                is PlayerEvent.EnterPictureInPicture -> enterPictureInPicture()
                is PlayerEvent.LoadMedia -> {
                    updateUiState { it.copy(isLoading = true) }
                    loadMedia(
                        event.item,
                        event.mediaSourceId,
                        event.audioStreamIndex,
                        event.subtitleStreamIndex,
                        event.startPositionMs,
                    )
                }

                is PlayerEvent.LoadLiveChannel -> {
                    updateUiState { it.copy(isLoading = true, isLiveChannel = true) }
                    loadLiveChannel(
                        event.channelId,
                        event.channelName,
                        event.streamUrl,
                        event.playbackInfo,
                    )
                }

                is PlayerEvent.SkipSegment -> {
                    skipButtonHideJob?.cancel()
                    clearUndoSkip()

                    updateUiState { it.copy(currentSegment = null, showSkipButton = false) }

                    if (event.segment.type == AfinitySegmentType.OUTRO) {
                        viewModelScope.launch {
                            if (_uiState.value.sleepTimerMode is SleepTimerMode.EndOfItem) {
                                Timber.d("Outro skipped with an end-of-item sleep timer armed")
                                sleepTimerStopPoint = SleepTimerStopPoint.OUTRO
                                onSleepTimerExpired()
                                return@launch
                            }
                            val nextItem =
                                if (playlistManager.canAutoAdvance()) {
                                    playlistManager.getNextItem()
                                } else null
                            if (nextItem != null) {
                                val originalVolume = getInternalVolume()
                                val steps = 10
                                val stepDelay = 150L / steps

                                for (i in steps downTo 0) {
                                    val progress = i.toFloat() / steps
                                    setInternalVolume(originalVolume * progress)
                                    delay(stepDelay.milliseconds)
                                }

                                playlistManager.markCurrentItemAsPlayed()
                                onNextEpisode()
                                setInternalVolume(originalVolume)
                            } else {
                                executeSegmentSeek(event.segment.endTicks)
                                event.undoPositionMs?.let { offerUndoSkip(it) }
                            }
                        }
                    } else {
                        executeSegmentSeek(event.segment.endTicks)
                        event.undoPositionMs?.let { offerUndoSkip(it) }
                    }
                }

                is PlayerEvent.SkipPromptPressed -> {
                    val state = _uiState.value
                    val segment = state.currentSegment
                    if (segment != null && (state.showSkipButton || state.showControls)) {
                        if (state.skipPromptIsAuto) {
                            cancelAutoSkip()
                        } else {
                            handlePlayerEvent(PlayerEvent.SkipSegment(segment))
                        }
                    }
                }

                is PlayerEvent.UndoSkip -> undoSkip()

                is PlayerEvent.Stop -> {
                    Timber.d("Stop requested, reporting and closing player")
                    player.pause()
                    stopPlayback()
                    _closePlayerEvent.tryEmit(Unit)
                }
                is PlayerEvent.OnSeekBarDragStart -> {
                    val position = player.currentPosition
                    updateUiState { it.copy(isSeeking = true, trickplayPreviewPosition = position) }
                    trickplayLoader.onDragStart(position)
                }

                is PlayerEvent.OnSeekBarValueChange -> {
                    updateUiState {
                        it.copy(
                            seekPosition = event.positionMs,
                            trickplayPreviewPosition = event.positionMs,
                        )
                    }
                    trickplayLoader.show(event.positionMs)
                }

                is PlayerEvent.OnSeekBarDragFinished -> {
                    val seekable = _uiState.value.duration > 0
                    val finalPos = if (seekable) event.positionMs else player.currentPosition
                    if (seekable) player.seekTo(finalPos)
                    _playbackProgress.update {
                        it.copy(currentPosition = finalPos.coerceAtLeast(0))
                    }
                    if (seekable) checkSegmentAfterPausedSeek(finalPos)
                    endSeekPreview()
                }

                is PlayerEvent.OnSeekBarDragCancelled -> {
                    val position = player.currentPosition.coerceAtLeast(0)
                    _playbackProgress.update { it.copy(currentPosition = position) }
                    endSeekPreview()
                }

                is PlayerEvent.ToggleRemainingTime -> {
                    updateUiState { it.copy(showRemainingTime = !it.showRemainingTime) }
                }

                is PlayerEvent.SetVideoZoomMode -> {
                    applyZoomMode(event.mode)
                }

                is PlayerEvent.CycleVideoZoomMode -> {
                    cycleZoomMode()
                }

                is PlayerEvent.CycleScreenRotation -> {
                    toggleScreenRotation()
                }

                is PlayerEvent.RequestCastDeviceSelection -> {
                    updateUiState { it.copy(showCastChooser = true) }
                }

                is PlayerEvent.ToggleVersionPicker -> {
                    updateUiState { it.copy(showVersionPicker = !it.showVersionPicker) }
                }

                is PlayerEvent.SwitchVersion -> {
                    val item = currentItem ?: return@launch
                    if (event.mediaSourceId == _uiState.value.currentMediaSourceId) {
                        updateUiState { it.copy(showVersionPicker = false) }
                        return@launch
                    }
                    val resumePosition = player.currentPosition
                    updateUiState { it.copy(isLoading = true, showVersionPicker = false) }
                    loadMedia(
                        item = item,
                        mediaSourceId = event.mediaSourceId,
                        audioStreamIndex = null,
                        subtitleStreamIndex = null,
                        startPositionMs = resumePosition,
                    )
                }

                is PlayerEvent.TogglePlaybackStats -> {
                    val willShow = !_uiState.value.showPlaybackStats
                    updateUiState { it.copy(showPlaybackStats = willShow) }
                    if (willShow) {
                        startStatsPolling()
                    } else {
                        statsPollingJob?.cancel()
                    }
                }

                is PlayerEvent.SelectVideoQuality -> {
                    if (event.quality == _uiState.value.videoQuality) return@launch
                    sessionVideoQuality = event.quality
                    forceTranscodeFallback = false
                    reloadAtCurrentPosition()
                }

                is PlayerEvent.PlayAnywayWithTranscoding -> {
                    val item = currentItem ?: return@launch
                    val sourceId = _uiState.value.currentMediaSourceId ?: return@launch
                    sessionAllowTranscoding = true
                    updateUiState {
                        it.copy(
                            showError = false,
                            errorMessage = null,
                            canPlayAnywayWithTranscoding = false,
                            isLoading = true,
                        )
                    }
                    loadMedia(
                        item = item,
                        mediaSourceId = sourceId,
                        audioStreamIndex = _uiState.value.audioStreamIndex,
                        subtitleStreamIndex = _uiState.value.subtitleStreamIndex,
                        startPositionMs = 0L,
                    )
                }

                is PlayerEvent.RetryLoad -> retryLoad()

                is PlayerEvent.RenegotiateTracks -> {
                    event.audioStreamIndex?.let { rememberAudioPick(it) }
                    event.subtitleStreamIndex?.let { rememberSubtitlePick(it) }
                    reloadAtCurrentPosition(
                        audioStreamIndex = event.audioStreamIndex,
                        subtitleStreamIndex = event.subtitleStreamIndex,
                    )
                }

                is PlayerEvent.SubtitleAdded -> applyAddedSubtitle(event.added)

                is PlayerEvent.SetSleepTimer -> setSleepTimer(event.mode)

                is PlayerEvent.CancelSleepTimer -> clearSleepTimerState()

                is PlayerEvent.ExtendSleepTimer -> extendSleepTimer()

                is PlayerEvent.ResumeFromSleepTimer -> resumeFromSleepTimer()
            }
        }
    }

    fun executeScheduledPlay() {
        player.play()
    }

    fun executeScheduledPause() {
        player.pause()
    }

    fun executeScheduledSeek(positionMs: Long) {
        player.seekTo(positionMs)
    }

    private fun startStatsPolling() {
        statsPollingJob?.cancel()
        statsPollingJob = viewModelScope.launch {
            var tick = 0
            while (true) {
                if (_uiState.value.showPlaybackStats) {
                    if (_uiState.value.playMethod == PlayMethod.TRANSCODE) {
                        if (tick % SERVER_STATS_INTERVAL_TICKS == 0) {
                            currentTranscodingInfo = playbackRepository.getTranscodingInfo()
                        }
                    } else {
                        currentTranscodingInfo = null
                    }
                    val mpvStats =
                        (player as? MPVPlayer)?.let { mpvPlayer ->
                            withContext(Dispatchers.IO) { mpvPlayer.readStats() }
                        }
                    updateUiState { it.copy(playbackStats = gatherPlaybackStats(mpvStats)) }
                    tick++
                } else {
                    tick = 0
                    currentTranscodingInfo = null
                }
                delay(1.seconds)
            }
        }
    }

    private fun startHdrWatch() {
        viewModelScope.launch {
            while (true) {
                val isHdr = isPlayingInHdr()
                if (isHdr != _uiState.value.isPlayingInHdr) {
                    updateUiState { it.copy(isPlayingInHdr = isHdr) }
                }
                delay(1.seconds)
            }
        }
    }

    private suspend fun isPlayingInHdr(): Boolean {
        val signal =
            when (val currentPlayer = player) {
                is ExoPlayer ->
                    currentPlayer.videoFormat?.let { format ->
                        exoHdrSignal(
                            colorTransfer = format.colorInfo?.colorTransfer,
                            fallbackRange = directPlayVideoRange(),
                        )
                    }
                is MPVPlayer ->
                    mpvHdrSignal(withContext(Dispatchers.IO) { currentPlayer.outputGamma() })
                else -> null
            } ?: return false
        val displayManager = context.getSystemService(DisplayManager::class.java)
        return displayManager.getDisplay(Display.DEFAULT_DISPLAY)?.isShowingHdr(signal) == true
    }

    private fun directPlayVideoRange(): VideoRangeType? {
        val state = _uiState.value
        if (state.playMethod == PlayMethod.TRANSCODE) return null
        return state.currentItem
            ?.sources
            ?.firstOrNull { it.id == state.currentMediaSourceId }
            ?.mediaStreams
            ?.firstOrNull { it.type == MediaStreamType.VIDEO }
            ?.videoRangeType
    }

    private fun gatherPlaybackStats(mpvStats: MPVPlayer.Stats?): PlaybackStats {
        val state = _uiState.value
        val currentSource =
            state.currentItem?.sources?.firstOrNull { it.id == state.currentMediaSourceId }
        val isLocal = currentSource?.type == AfinitySourceType.LOCAL
        val videoStream =
            currentSource?.mediaStreams?.firstOrNull { it.type == MediaStreamType.VIDEO }
        val videoRange =
            videoStream?.videoDoViTitle
                ?: videoStream?.videoRangeType?.name?.replace('_', ' ')
                ?: ""
        val container =
            currentSource
                ?.takeIf { it.size > 0 }
                ?.let { "${it.container?.uppercase() ?: "?"} • ${formatSize(it.size)}" } ?: ""
        val playMethod = currentPlayMethod()
        val transcode = transcodeStatsFields()
        val connection = connectionLabel()
        val subtitleTrack = subtitleTrackLabel(currentSource)
        val displayRefresh = displayRefreshLabel()

        return when (val currentPlayer = player) {
            is ExoPlayer -> {
                val videoFormat = currentPlayer.videoFormat
                val audioFormat = currentPlayer.audioFormat

                val bufferSeconds =
                    ((currentPlayer.bufferedPosition - currentPlayer.currentPosition) / 1000L)
                        .coerceAtLeast(0)
                val bitrateMbps = (videoFormat?.bitrate ?: 0) / 1_000_000f
                val fps = videoFormat?.frameRate?.takeIf { it > 0f }
                val frameRate =
                    when {
                        fps != null && displayRefresh.isNotBlank() ->
                            String.format(Locale.US, "%.3f fps @ %s", fps, displayRefresh)
                        fps != null -> String.format(Locale.US, "%.3f fps", fps)
                        else -> ""
                    }

                val durationMs = currentPlayer.duration
                val videoBitrate =
                    when {
                        bitrateMbps > 0 -> String.format(Locale.US, "%.1f Mbps", bitrateMbps)
                        currentSource != null && currentSource.size > 0 && durationMs > 0 ->
                            context.getString(
                                R.string.playback_stats_value_bitrate_container_fmt,
                                String.format(
                                    Locale.US,
                                    "%.1f",
                                    currentSource.size * 8f / (durationMs / 1000f) / 1_000_000f,
                                ),
                            )
                        else -> "Unknown"
                    }

                val networkSpeed =
                    if (!isLocal && exoNetworkBitrate > 0)
                        String.format(Locale.US, "%.1f Mbps", exoNetworkBitrate / 1_000_000f)
                    else ""

                val cached =
                    if (!isLocal && currentSource != null && currentSource.size > 0) {
                        val uri = currentPlayer.currentMediaItem?.localConfiguration?.uri
                        val cachedBytes =
                            if (uri != null)
                                exoCache
                                    .getIfOpen()
                                    ?.getCachedBytes(streamCacheKey(uri), 0, currentSource.size)
                                    ?: 0L
                            else 0L
                        if (cachedBytes > 0)
                            "${formatSize(cachedBytes)} / ${formatSize(currentSource.size)}"
                        else ""
                    } else ""

                val colorInfo =
                    videoFormat
                        ?.colorInfo
                        ?.let { ci ->
                            listOfNotNull(
                                    when (ci.colorSpace) {
                                        C.COLOR_SPACE_BT709 -> "BT.709"
                                        C.COLOR_SPACE_BT601 -> "BT.601"
                                        C.COLOR_SPACE_BT2020 -> "BT.2020"
                                        else -> null
                                    },
                                    when (ci.colorTransfer) {
                                        C.COLOR_TRANSFER_SDR -> "SDR"
                                        C.COLOR_TRANSFER_ST2084 -> "PQ"
                                        C.COLOR_TRANSFER_HLG -> "HLG"
                                        else -> null
                                    },
                                )
                                .joinToString(" • ")
                        }
                        ?.takeIf { it.isNotBlank() } ?: ""

                val transfer = videoFormat?.colorInfo?.colorTransfer
                val isSourceHdr =
                    transfer == C.COLOR_TRANSFER_ST2084 || transfer == C.COLOR_TRANSFER_HLG
                val isDolbyVisionStripped =
                    videoFormat?.sampleMimeType == MimeTypes.VIDEO_H265 &&
                        (videoStream?.videoRangeType == VideoRangeType.DOVI_WITH_EL ||
                            videoStream?.videoRangeType == VideoRangeType.DOVI_WITH_ELHDR10_PLUS)
                val exoVideoRange =
                    effectiveVideoRange(
                        if (isDolbyVisionStripped) {
                            context.getString(
                                R.string.playback_stats_value_dv_base_layer_fmt,
                                videoRange,
                            )
                        } else {
                            videoRange
                        },
                        isSourceHdr,
                        if (isSourceHdr) isDisplayHdr() else null,
                    )

                PlaybackStats(
                    playerType = "ExoPlayer",
                    playMethod = playMethod,
                    connection = connection,
                    decoderName = exoDecoderName,
                    networkSpeed = networkSpeed,
                    cached = cached,
                    videoRange = exoVideoRange,
                    colorInfo = colorInfo,
                    frameRate = frameRate,
                    container = container,
                    subtitleTrack = subtitleTrack,
                    audioBitrate =
                        audioFormat?.bitrate?.takeIf { it > 0 }?.let { "${it / 1000} kbps" } ?: "",
                    videoResolution = "${videoFormat?.width ?: 0}x${videoFormat?.height ?: 0}",
                    videoCodec = PlaybackStats.friendlyCodecName(videoFormat?.sampleMimeType),
                    audioCodec = PlaybackStats.friendlyCodecName(audioFormat?.sampleMimeType),
                    audioChannels = audioFormat?.channelCount ?: 0,
                    audioSampleRate = audioFormat?.sampleRate ?: 0,
                    audioOutput = audioOutputLabel(hasAudio = audioFormat != null),
                    droppedFrames = exoDroppedFrames,
                    hwDec = exoVideoDecoder,
                    bufferHealth =
                        context.resources.getQuantityString(
                            R.plurals.playback_stats_value_seconds_fmt,
                            bufferSeconds.toInt(),
                            bufferSeconds,
                        ),
                    videoBitrate = videoBitrate,
                    transcodeOutput = transcode.output,
                    transcodeVideo = transcode.video,
                    transcodeAudio = transcode.audio,
                    transcodeSpeed = transcode.speed,
                    transcodeHardware = transcode.hardware,
                    transcodeReasons = transcode.reasons,
                )
            }
            is MPVPlayer -> {
                val mpv = mpvStats ?: return state.playbackStats

                val bufferSeconds = mpv.demuxerCacheDuration ?: 0
                val bitrateBps = mpv.videoBitrate ?: 0
                val bitrateMbps = bitrateBps / 1_000_000f
                val fps = mpv.fps?.takeIf { it > 0.0 }
                val mpvRefresh =
                    mpv.displayFps?.let { String.format(Locale.US, "%.0f Hz", it) }
                        ?: displayRefresh
                val frameRate =
                    when {
                        fps != null && mpvRefresh.isNotBlank() ->
                            String.format(Locale.US, "%.3f fps @ %s", fps, mpvRefresh)
                        fps != null -> String.format(Locale.US, "%.3f fps", fps)
                        else -> ""
                    }

                val hwdecCurrent = mpv.hwdecCurrent
                val decoderName =
                    if (
                        hwdecCurrent.isNullOrBlank() ||
                            hwdecCurrent == "no" ||
                            hwdecCurrent == "none"
                    )
                        "ffmpeg (software)"
                    else hwdecCurrent

                val networkSpeed =
                    if (!isLocal) {
                        mpv.cacheSpeed
                            ?.takeIf { it > 0 }
                            ?.let { String.format(Locale.US, "%.1f Mbps", it * 8f / 1_000_000f) }
                            ?: ""
                    } else ""

                val colorInfo =
                    listOfNotNull(mpv.pixelFormat, mpv.colorMatrix, mpv.gamma).joinToString(" • ")

                val sourceGamma = mpv.gamma
                val targetGamma = mpv.targetGamma
                val isSourceHdr = sourceGamma == "pq" || sourceGamma == "hlg"
                val directOutput = mpv.videoOutput == MPVPlayer.VIDEO_OUTPUT_PLANE
                val mpvVideoRange =
                    effectiveVideoRange(
                        videoRange,
                        isSourceHdr,
                        if (directOutput) isDisplayHdr()
                        else targetGamma?.let { it == "pq" || it == "hlg" },
                    )
                val videoOutputLabel =
                    when {
                        mpv.videoOutput == null -> mpvVideoOutputValue
                        directOutput || mpv.routeReasons.isEmpty() -> mpv.videoOutput
                        else -> "${mpv.videoOutput} (${mpv.routeReasons.joinToString(", ")})"
                    }

                PlaybackStats(
                    playerType = "MPV",
                    playMethod = playMethod,
                    videoOutput = videoOutputLabel,
                    connection = connection,
                    decoderName = decoderName,
                    avSync = mpv.avSync?.let { String.format(Locale.US, "%+.3f s", it) } ?: "",
                    networkSpeed = networkSpeed,
                    videoRange = mpvVideoRange,
                    colorInfo = colorInfo,
                    frameRate = frameRate,
                    container = container,
                    subtitleTrack = subtitleTrack,
                    audioBitrate =
                        mpv.audioBitrate?.takeIf { it > 0 }?.let { "${it / 1000} kbps" } ?: "",
                    videoResolution = "${mpv.width ?: 0}x${mpv.height ?: 0}",
                    videoCodec = mpv.videoCodec?.uppercase() ?: "UNKNOWN",
                    audioCodec = mpv.audioCodec?.uppercase() ?: "UNKNOWN",
                    audioChannels = mpv.audioChannels ?: 0,
                    audioSampleRate = mpv.audioSampleRate ?: 0,
                    droppedFrames = mpv.droppedFrames ?: 0,
                    hwDec =
                        if ((hwdecCurrent ?: "no").contains("mediacodec")) "H/W Dec" else "S/W Dec",
                    bufferHealth =
                        context.resources.getQuantityString(
                            R.plurals.playback_stats_value_seconds_fmt,
                            bufferSeconds,
                            bufferSeconds,
                        ),
                    videoBitrate =
                        if (bitrateMbps > 0) String.format(Locale.US, "%.1f Mbps", bitrateMbps)
                        else "Unknown",
                    transcodeOutput = transcode.output,
                    transcodeVideo = transcode.video,
                    transcodeAudio = transcode.audio,
                    transcodeSpeed = transcode.speed,
                    transcodeHardware = transcode.hardware,
                    transcodeReasons = transcode.reasons,
                )
            }
            else -> PlaybackStats()
        }
    }

    private data class TranscodeStatsFields(
        val output: String = "",
        val video: String = "",
        val audio: String = "",
        val speed: String = "",
        val hardware: String = "",
        val reasons: List<String> = emptyList(),
    )

    private fun transcodeStatsFields(): TranscodeStatsFields {
        if (_uiState.value.playMethod != PlayMethod.TRANSCODE) return TranscodeStatsFields()
        val info = currentTranscodingInfo ?: return TranscodeStatsFields()
        val width = info.width ?: 0
        val height = info.height ?: 0
        val output = buildString {
            if (width > 0 && height > 0) append("${width}x${height}")
            info.bitrate
                ?.takeIf { it > 0 }
                ?.let {
                    if (isNotEmpty()) append(" • ")
                    append(String.format(Locale.US, "%.1f Mbps", it / 1_000_000.0))
                }
        }
        val contentFps = (player as? ExoPlayer)?.videoFormat?.frameRate?.takeIf { it > 0f }
        val speed =
            info.framerate
                ?.takeIf { it > 0f }
                ?.let { encoderFps ->
                    if (contentFps != null) {
                        String.format(Locale.US, "%.1fx realtime", encoderFps / contentFps)
                    } else {
                        String.format(Locale.US, "%.0f fps", encoderFps)
                    }
                } ?: ""
        val directLabel = context.getString(R.string.playback_stats_value_stream_copy)
        return TranscodeStatsFields(
            output = output,
            video = if (info.isVideoDirect) directLabel else info.videoCodec?.uppercase().orEmpty(),
            audio =
                if (info.isAudioDirect) directLabel
                else
                    listOfNotNull(
                            info.audioCodec?.uppercase(),
                            info.audioChannels?.takeIf { it > 0 }?.let { "${it}ch" },
                        )
                        .joinToString(" "),
            speed = speed,
            hardware = info.hardwareAccelerationType?.serialName.orEmpty(),
            reasons = info.transcodeReasons.mapNotNull { transcodeReasonLabel(it) }.distinct(),
        )
    }

    private fun streamCacheKey(uri: Uri): String {
        if (isTranscodedStream(uri)) return uri.toString()
        val mediaSourceId = uri.getQueryParameter("mediaSourceId")
        return if (mediaSourceId != null) {
            buildString {
                append(uri.path)
                append('|')
                append(mediaSourceId)
                uri.getQueryParameter("tag")?.let {
                    append('|')
                    append(it)
                }
            }
        } else {
            uri.toString()
        }
    }

    private fun streamAuthToken(): String? =
        sessionManager.getCurrentApiClient()?.accessToken?.takeIf { it.isNotBlank() }
            ?: apiClient.accessToken?.takeIf { it.isNotBlank() }

    private fun applyMpvServerAuth() {
        val mpv = player as? MPVPlayer ?: return
        val baseUrl = sessionManager.getCurrentApiClient()?.baseUrl ?: apiClient.baseUrl
        mpv.setServerAuth(baseUrl, streamAuthToken())
    }

    private fun refreshStreamAuthHeader() {
        val token = streamAuthToken()
        if (token == null) {
            Timber.w("No access token available for stream requests")
            return
        }
        streamAuth =
            ServerStreamAuth(
                authorization = "MediaBrowser Token=\"$token\"",
                serverUrls =
                    setOfNotNull(
                        sessionManager.getCurrentApiClient()?.baseUrl,
                        apiClient.baseUrl,
                    ),
            )
    }

    private fun isTranscodedStream(uri: Uri): Boolean {
        val path = uri.path?.lowercase() ?: return false
        return path.endsWith(".m3u8") || path.contains("/hls1/") || path.contains("/hls/")
    }

    private fun connectionLabel(): String =
        when (offlineModeManager.connectionType.value) {
            ConnectionType.LOCAL -> "LAN"
            ConnectionType.TAILSCALE -> "Tailscale"
            ConnectionType.VPN -> "VPN"
            ConnectionType.REMOTE -> "WAN"
            ConnectionType.OFFLINE -> "Offline"
        }

    private fun subtitleTrackLabel(currentSource: AfinitySource?): String {
        val index = _uiState.value.subtitleStreamIndex
        if (index == null || index < 0) return context.getString(R.string.track_none)
        deviceSubtitles[index]?.meta?.let { meta ->
            return buildString {
                append(meta.language.ifEmpty { meta.fileName }.uppercase())
                if (meta.format.isNotBlank()) append(" • ${meta.format.uppercase()}")
                append(" • EXT")
            }
        }
        val stream =
            currentSource?.mediaStreams?.firstOrNull {
                it.type == MediaStreamType.SUBTITLE && it.index == index
            } ?: return ""
        return buildString {
            append(stream.language.ifEmpty { stream.title }.uppercase())
            if (stream.codec.isNotBlank()) append(" • ${stream.codec.uppercase()}")
            if (stream.isExternal) append(" • EXT")
        }
    }

    private fun hdrPlaybackSuffix(isSourceHdr: Boolean, isOutputHdr: Boolean?): String =
        when {
            !isSourceHdr || isOutputHdr == null -> ""
            isOutputHdr -> context.getString(R.string.playback_stats_value_hdr_output)
            else -> context.getString(R.string.playback_stats_value_hdr_tonemapped)
        }

    private fun effectiveVideoRange(
        metadataRange: String,
        isSourceHdr: Boolean,
        isOutputHdr: Boolean?,
    ): String {
        val base = metadataRange.ifBlank { if (isSourceHdr) "HDR" else "" }
        val suffix = hdrPlaybackSuffix(isSourceHdr, isOutputHdr)
        return when {
            base.isBlank() -> suffix
            suffix.isBlank() -> base
            else -> "$base • $suffix"
        }
    }

    private fun isDisplayHdr(): Boolean? =
        try {
            val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
            displayManager.getDisplay(Display.DEFAULT_DISPLAY)?.isHdr
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    private fun audioOutputLabel(hasAudio: Boolean): String =
        when {
            !deviceFeatures.tvPlayback || !hasAudio -> ""
            _uiState.value.isAudioPassthrough ->
                context.getString(R.string.playback_stats_value_audio_passthrough)
            else -> context.getString(R.string.playback_stats_value_audio_decoded)
        }

    private fun displayRefreshLabel(): String =
        try {
            val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
            val rate = displayManager.getDisplay(Display.DEFAULT_DISPLAY)?.mode?.refreshRate ?: 0f
            if (rate > 0f) String.format(Locale.US, "%.0f Hz", rate) else ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ""
        }

    private fun formatSize(bytes: Long): String = formatFileSize(context, bytes)

    private fun currentPlayMethod(): String {
        val state = _uiState.value
        val isLocal =
            state.currentItem?.sources?.firstOrNull { it.id == state.currentMediaSourceId }?.type ==
                AfinitySourceType.LOCAL
        return when {
            state.isLiveChannel -> context.getString(R.string.playback_stats_value_live)
            isLocal -> context.getString(R.string.playback_stats_value_direct_play_local)
            state.playMethod == PlayMethod.TRANSCODE ->
                context.getString(R.string.playback_stats_value_transcoding)
            state.playMethod == PlayMethod.DIRECT_PLAY ->
                context.getString(R.string.playback_stats_value_direct_play)
            else -> context.getString(R.string.playback_stats_value_direct_streaming)
        }
    }

    private suspend fun diagnoseDirectPlayFailure(
        itemId: UUID,
        mediaSourceId: String,
    ): List<TranscodeReason> {
        val probe =
            playbackRepository.getPlaybackInfo(
                itemId = itemId,
                quality = resolveVideoQuality(),
                mediaSourceId = mediaSourceId,
                allowTranscoding = true,
            ) ?: return emptyList()
        val source =
            probe.mediaSources.firstOrNull { it.id == mediaSourceId }
                ?: probe.mediaSources.firstOrNull()
        val url = source?.transcodingUrl ?: return emptyList()
        return TranscodingUrl.transcodeReasons(url)
    }

    private fun directPlayBlockedMessage(reasons: List<TranscodeReason>): String {
        val detail =
            reasons
                .mapNotNull { transcodeReasonLabel(it) }
                .distinct()
                .takeIf { it.isNotEmpty() }
                ?.joinToString(", ")
        return if (detail == null) {
            context.getString(R.string.error_direct_play_blocked)
        } else {
            context.getString(R.string.error_direct_play_blocked_fmt, detail)
        }
    }

    private fun transcodeReasonLabel(reason: TranscodeReason): String? {
        val resId =
            when (reason) {
                TranscodeReason.AUDIO_CODEC_NOT_SUPPORTED ->
                    R.string.player_transcode_reason_audio_codec
                TranscodeReason.VIDEO_CODEC_NOT_SUPPORTED ->
                    R.string.player_transcode_reason_video_codec
                TranscodeReason.CONTAINER_NOT_SUPPORTED ->
                    R.string.player_transcode_reason_container
                TranscodeReason.SUBTITLE_CODEC_NOT_SUPPORTED ->
                    R.string.player_transcode_reason_subtitle_codec
                TranscodeReason.CONTAINER_BITRATE_EXCEEDS_LIMIT ->
                    R.string.player_transcode_reason_bitrate_limit
                TranscodeReason.VIDEO_RESOLUTION_NOT_SUPPORTED ->
                    R.string.player_transcode_reason_resolution
                TranscodeReason.VIDEO_RANGE_TYPE_NOT_SUPPORTED ->
                    R.string.player_transcode_reason_video_range
                TranscodeReason.VIDEO_PROFILE_NOT_SUPPORTED ->
                    R.string.player_transcode_reason_video_profile
                TranscodeReason.VIDEO_LEVEL_NOT_SUPPORTED ->
                    R.string.player_transcode_reason_video_level
                TranscodeReason.AUDIO_CHANNELS_NOT_SUPPORTED ->
                    R.string.player_transcode_reason_audio_channels
                TranscodeReason.VIDEO_BIT_DEPTH_NOT_SUPPORTED ->
                    R.string.player_transcode_reason_bit_depth
                TranscodeReason.VIDEO_FRAMERATE_NOT_SUPPORTED ->
                    R.string.player_transcode_reason_framerate
                else -> null
            }
        return resId?.let { context.getString(it) }
    }

    private suspend fun reloadAtCurrentPosition(
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
    ) {
        val state = _uiState.value
        val item = currentItem ?: return
        val sourceId = state.currentMediaSourceId ?: return
        val resumePosition = localPositionMs()
        updateUiState { it.copy(isLoading = true) }
        reportCurrentItemStopped(isEnded = false)
        loadMedia(
            item = item,
            mediaSourceId = sourceId,
            audioStreamIndex = audioStreamIndex ?: state.audioStreamIndex,
            subtitleStreamIndex = subtitleStreamIndex ?: state.subtitleStreamIndex,
            startPositionMs = resumePosition,
        )
    }

    private suspend fun loadDeviceSubtitles(
        item: AfinityItem,
        scope: SubtitleScope?,
        allowReattach: Boolean = true,
    ): Map<Int, DeviceSubtitle> {
        if (scope == null) return emptyMap()
        return try {
            val direct = deviceSubtitleStore.list(scope, item.id, null)
            val subtitles =
                if (direct.isEmpty() && allowReattach && deviceSubtitleStore.hasAnyFolder(scope)) {
                    val identity =
                        withTimeoutOrNull(DEVICE_SUBTITLE_IDENTITY_TIMEOUT_MS.milliseconds) {
                            subtitleSearchRepository.identity(item)
                        }
                    if (identity == null) direct
                    else deviceSubtitleStore.list(scope, item.id, identity)
                } else {
                    direct
                }
            subtitles
                .sortedBy { it.meta.savedAtMs }
                .mapIndexed { ordinal, subtitle ->
                    TrackMapping.deviceSubtitleIndex(ordinal) to subtitle
                }
                .toMap()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to load device subtitles")
            emptyMap()
        }
    }

    private suspend fun lastSelectedDeviceSubtitle(scope: SubtitleScope, itemId: UUID): String? =
        try {
            deviceSubtitleStore.lastSelected(scope, itemId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to read the last device subtitle")
            null
        }

    private suspend fun serverAddedSubtitleFiles(scope: SubtitleScope, itemId: UUID): Set<String> =
        try {
            deviceSubtitleStore.serverAdded(scope, itemId).map { it.fileName }.toSet()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to read added server subtitles")
            emptySet()
        }

    private fun subtitleSourceLabel(language: String): String =
        context.getString(
            R.string.player_subtitle_source_label_fmt,
            language
                .takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
                ?.let { subtitleLanguageDisplayName(it) }
                ?: context.getString(R.string.track_unknown),
        )

    private fun deviceSubtitleUri(subtitle: DeviceSubtitle): String =
        "file://${subtitle.file.absolutePath}"

    private fun deviceSubtitleTracks(
        runtimeTicks: Long,
        device: Map<Int, DeviceSubtitle>,
    ): Map<Int, LocalSubtitleTrack> = device.mapValues { (_, subtitle) ->
        LocalSubtitleTrack(
            fileName = subtitle.meta.fileName,
            label = subtitleSourceLabel(subtitle.meta.language),
            origin =
                if (deviceSubtitleStore.mayBeOutOfSync(subtitle.meta, runtimeTicks)) {
                    LocalSubtitleOrigin.DEVICE_OUT_OF_SYNC
                } else {
                    LocalSubtitleOrigin.DEVICE
                },
        )
    }

    private fun localSubtitleTracks(
        runtimeTicks: Long,
        device: Map<Int, DeviceSubtitle>,
        serverSubtitles: List<AfinityMediaStream>,
        serverAddedFiles: Set<String>,
    ): Map<Int, LocalSubtitleTrack> {
        val serverTracks =
            serverSubtitles
                .filter { it.isExternal }
                .mapNotNull { stream ->
                    val fileName =
                        stream.fileName?.takeIf { it in serverAddedFiles } ?: return@mapNotNull null
                    stream.index to
                        LocalSubtitleTrack(
                            fileName = fileName,
                            label = subtitleSourceLabel(stream.language),
                            origin = LocalSubtitleOrigin.SERVER_ADDED,
                        )
                }
                .toMap()
        return deviceSubtitleTracks(runtimeTicks, device) + serverTracks
    }

    private fun deviceSubtitleConfigurations(
        device: Map<Int, DeviceSubtitle>,
    ): List<MediaItem.SubtitleConfiguration> = device.map { (index, subtitle) ->
        MediaItem.SubtitleConfiguration.Builder(deviceSubtitleUri(subtitle).toUri())
            .setId(TrackMapping.sideLoadedId(index))
            .setLabel(subtitleSourceLabel(subtitle.meta.language))
            .setMimeType(subtitleMimeType(subtitle.meta.format) ?: MimeTypes.APPLICATION_SUBRIP)
            .setLanguage(SubtitleLanguageCodes.toLanguageTag(subtitle.meta.language))
            .build()
    }

    private fun rememberAudioPick(index: Int) {
        if (_uiState.value.isLiveChannel || _uiState.value.isPlayingIntro) return
        TrackCarryOver.traitsOf(currentMediaStreams(MediaStreamType.AUDIO), index)?.let {
            pickedAudio = it
        }
    }

    private fun rememberSubtitlePick(
        index: Int,
        streams: List<AfinityMediaStream> = currentMediaStreams(MediaStreamType.SUBTITLE),
    ) {
        if (_uiState.value.isLiveChannel || _uiState.value.isPlayingIntro) return
        if (index < 0) {
            pickedSubtitle = SubtitlePick.Off
            return
        }
        val traits =
            deviceSubtitles[index]?.let { deviceSubtitleTraits(it) }
                ?: TrackCarryOver.traitsOf(streams, index)
                ?: return
        pickedSubtitle = SubtitlePick.Track(traits)
    }

    private fun deviceSubtitleTraits(subtitle: DeviceSubtitle): TrackTraits =
        TrackTraits(
            language = subtitle.meta.language,
            codec = subtitle.meta.format,
            isHearingImpaired = subtitle.meta.hearingImpaired,
            isExternal = true,
        )

    private suspend fun carriedSubtitleIndex(
        item: AfinityItem,
        streams: List<AfinityMediaStream>,
    ): Int? =
        when (val pick = pickedSubtitle) {
            null -> null
            SubtitlePick.Off -> TrackSelection.NO_SUBTITLE
            is SubtitlePick.Track ->
                if (hasRememberedDeviceSubtitle(item, pick.traits)) null
                else TrackCarryOver.matchSubtitle(pick.traits, streams)
        }

    private suspend fun hasRememberedDeviceSubtitle(
        item: AfinityItem,
        pick: TrackTraits,
    ): Boolean {
        if (pick.isForced) return false
        val scope = subtitleSearchRepository.currentScope() ?: return false
        val fileName = lastSelectedDeviceSubtitle(scope, item.id) ?: return false
        return loadDeviceSubtitles(item, scope, allowReattach = false).values.any {
            it.meta.fileName == fileName && TrackCarryOver.isSameLanguage(pick, it.meta.language)
        }
    }

    private fun rememberDeviceSubtitleSelection(index: Int) {
        val itemId = currentItem?.id ?: return
        val scope = subtitleSearchRepository.currentScope() ?: return
        if (deviceSubtitles.isEmpty()) return
        val fileName = deviceSubtitles[index]?.meta?.fileName
        viewModelScope.launch {
            try {
                deviceSubtitleStore.setLastSelected(scope, itemId, fileName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to remember the device subtitle")
            }
        }
    }

    private suspend fun applyAddedSubtitle(added: AddedSubtitle) {
        val item = currentItem ?: return
        when (added) {
            is AddedSubtitle.OnDevice -> addDeviceSubtitleToPlayback(item, added.subtitle)
            is AddedSubtitle.OnServer -> reloadWithServerSubtitle(item, added.fileName)
        }
    }

    private suspend fun addDeviceSubtitleToPlayback(item: AfinityItem, subtitle: DeviceSubtitle) {
        val fileName = subtitle.meta.fileName
        pickedSubtitle = SubtitlePick.Track(deviceSubtitleTraits(subtitle))
        val scope = subtitleSearchRepository.currentScope()
        if (scope != null) {
            try {
                deviceSubtitleStore.setLastSelected(scope, item.id, fileName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to remember the device subtitle")
            }
        }
        val mpv = player as? MPVPlayer
        val refreshed =
            if (mpv != null) loadDeviceSubtitles(item, scope, allowReattach = false) else emptyMap()
        val entry = refreshed.entries.firstOrNull { it.value.meta.fileName == fileName }
        if (mpv == null || entry == null) {
            pendingDeviceSubtitleFile = fileName
            reloadAtCurrentPosition()
            return
        }
        val index = entry.key
        val uri = deviceSubtitleUri(entry.value)
        deviceSubtitles = refreshed
        sideLoadedSubtitleUris = sideLoadedSubtitleUris + (index to uri)
        pendingSubtitleStreamIndex = index
        pendingTrackResolveAttempts = 0
        updateUiState { state ->
            state.copy(
                sideLoadedSubtitleUris = sideLoadedSubtitleUris,
                localSubtitleTracks =
                    state.localSubtitleTracks.filterKeys {
                        !TrackMapping.isDeviceSubtitleIndex(it)
                    } +
                        deviceSubtitleTracks(
                            item.runtimeTicksFor(state.currentMediaSourceId),
                            refreshed,
                        ),
                subtitleStreamIndex = index,
                subtitleUserSelected = true,
            )
        }
        mpv.addExternalSubtitle(
            uri = uri,
            label = subtitleSourceLabel(entry.value.meta.language),
            language = SubtitleLanguageCodes.toLanguageTag(entry.value.meta.language),
        )
    }

    private suspend fun reloadWithServerSubtitle(item: AfinityItem, fileName: String?) {
        val state = _uiState.value
        val refreshed =
            withContext(Dispatchers.IO) { mediaRepository.getItemById(item.id) }
                ?: run {
                    Timber.w("Could not refresh the item after adding a subtitle")
                    return
                }
        val sourceId = state.currentMediaSourceId
        val oldStreams = item.sources.firstOrNull { it.id == sourceId }?.mediaStreams.orEmpty()
        val newStreams =
            refreshed.sources.firstOrNull { it.id == sourceId }?.mediaStreams
                ?: run {
                    Timber.w("Refreshed item has no source $sourceId")
                    return
                }
        val audioIndex =
            remapStreamIndex(oldStreams, newStreams, state.audioStreamIndex, MediaStreamType.AUDIO)
        val addedIndex = fileName?.let { name ->
            newStreams
                .firstOrNull {
                    it.type == MediaStreamType.SUBTITLE && it.isExternal && it.fileName == name
                }
                ?.index
        }
        addedIndex?.let { index ->
            rememberSubtitlePick(
                index,
                newStreams.filter { it.type == MediaStreamType.SUBTITLE },
            )
        }
        val subtitleIndex =
            addedIndex
                ?: remapStreamIndex(
                    oldStreams,
                    newStreams,
                    state.subtitleStreamIndex,
                    MediaStreamType.SUBTITLE,
                )
        currentItem = refreshed
        reloadAtCurrentPosition(audioStreamIndex = audioIndex, subtitleStreamIndex = subtitleIndex)
    }

    private fun remapStreamIndex(
        oldStreams: List<AfinityMediaStream>,
        newStreams: List<AfinityMediaStream>,
        index: Int?,
        type: MediaStreamType,
    ): Int? {
        if (index == null || index < 0 || TrackMapping.isDeviceSubtitleIndex(index)) return index
        val oldStream =
            oldStreams.firstOrNull { it.index == index && it.type == type } ?: return index
        val newOfType = newStreams.filter { it.type == type }
        if (oldStream.isExternal) {
            val name = oldStream.fileName ?: return index
            return newOfType.firstOrNull { it.isExternal && it.fileName == name }?.index ?: index
        }
        val ordinal =
            oldStreams
                .filter { it.type == type && !it.isExternal }
                .indexOfFirst { it.index == index }
        return newOfType.filter { !it.isExternal }.getOrNull(ordinal)?.index ?: index
    }

    private fun serverSubtitleStreamIndex(
        selectedIndex: Int?,
        subtitleStreams: List<AfinityMediaStream>,
        clientRendered: Set<Int>,
    ): Int {
        if (selectedIndex == null || selectedIndex == TrackSelection.NO_SUBTITLE) {
            return TrackSelection.NO_SUBTITLE
        }
        if (selectedIndex in clientRendered) return TrackSelection.NO_SUBTITLE
        val stream =
            subtitleStreams.firstOrNull { it.index == selectedIndex }
                ?: return TrackSelection.NO_SUBTITLE
        return if (stream.isExternal) TrackSelection.NO_SUBTITLE else selectedIndex
    }

    private suspend fun isTranscodingAllowed(): Boolean =
        sessionAllowTranscoding ?: !preferencesRepository.getNeverTranscode()

    private suspend fun resolveVideoQuality(): VideoQuality {
        if (!isTranscodingAllowed()) return VideoQuality.ORIGINAL
        sessionVideoQuality?.let {
            return it
        }
        val bitrate =
            if (networkConnectivityMonitor.isOnWifi()) {
                preferencesRepository.getVideoQualityWifi()
            } else {
                preferencesRepository.getVideoQualityCellular()
            }
        return VideoQuality.fromBitrate(bitrate)
    }

    private fun applyZoomMode(mode: VideoZoomMode) {
        if (player is MPVPlayer) {
            applyMPVZoomMode(mode)
        }

        currentZoomMode = mode
        updateUiState { it.copy(videoZoomMode = mode) }
    }

    private fun applyMPVZoomMode(mode: VideoZoomMode) {
        val mpvPlayer = player as? MPVPlayer ?: return

        val subtitleMargins = if (mode == VideoZoomMode.ZOOM) "yes" else "no"
        mpvPlayer.setOption("sub-use-margins", subtitleMargins)
        mpvPlayer.setOption("sub-ass-force-margins", subtitleMargins)
        mpvPlayer.setOption("sub-scale-with-window", subtitleMargins)

        when (mode) {
            VideoZoomMode.FIT -> {
                mpvPlayer.setOption("video-aspect-override", "no")
                mpvPlayer.setOption("panscan", "0.0")
            }

            VideoZoomMode.ZOOM -> {
                mpvPlayer.setOption("video-aspect-override", "no")
                mpvPlayer.setOption("panscan", "1.0")
            }

            VideoZoomMode.STRETCH -> {
                mpvPlayer.setOption("video-unscaled", "1")
                mpvPlayer.setOption("panscan", "0.0")
                mpvPlayer.setOption("video-aspect-override", screenAspectRatio.toString())
            }
        }
    }

    fun cycleZoomMode() {
        applyZoomMode(currentZoomMode.toggle())
    }

    private fun toggleScreenRotation() {
        isOrientationOverridden = !isOrientationOverridden
        val effectivePortrait = if (isOrientationOverridden) !isVideoPortrait else isVideoPortrait
        updateUiState { it.copy(resolvedOrientation = computeOrientation(effectivePortrait)) }
    }

    private fun stopAudiobookshelfIfPlaying() {
        if (audiobookshelfPlayer.isPlaying()) {
            Timber.d("Stopping Audiobookshelf playback before starting Jellyfin playback")
            audiobookshelfPlayer.pause()
            audiobookshelfPlayer.closeSession()
        }
        if (musicPlaybackManager.state.value.currentTrack != null) {
            Timber.d("Stopping Music playback before starting Jellyfin playback")
            context.startService(
                android.content
                    .Intent(context, com.makd.afinity.player.AudioService::class.java)
                    .setAction(com.makd.afinity.player.AudioService.ACTION_STOP),
            )
        }
    }

    private fun subtitleMimeType(codecOrExtension: String): String? =
        when (codecOrExtension.lowercase()) {
            "subrip",
            "srt" -> MimeTypes.APPLICATION_SUBRIP
            "vtt",
            "webvtt" -> MimeTypes.TEXT_VTT
            "ass",
            "ssa" -> MimeTypes.TEXT_SSA
            "ttml" -> MimeTypes.APPLICATION_TTML
            else -> null
        }

    private fun subtitleExtension(codec: String): String =
        when (codec.lowercase()) {
            "vtt",
            "webvtt" -> "vtt"
            "ass" -> "ass"
            "ssa" -> "ssa"
            "ttml" -> "ttml"
            else -> "srt"
        }

    private suspend fun showChaptersFor(item: AfinityItem, sourceId: String) {
        versionChaptersJob?.cancel()
        if (!preferencesRepository.getShowChapters()) {
            updateUiState { it.copy(chapters = emptyList()) }
            return
        }
        val versionId = item.missingChaptersVersionId(sourceId)
        val known =
            if (versionId == null) item.chapters else versionDetailsLoader.cachedChapters(versionId)
        updateUiState { it.copy(chapters = known.orEmpty()) }
        if (versionId == null || known != null) return
        versionChaptersJob = viewModelScope.launch {
            val chapters = versionDetailsLoader.chapters(versionId) ?: return@launch
            if (currentItem?.id == item.id) updateUiState { it.copy(chapters = chapters) }
        }
    }

    private suspend fun loadMedia(
        item: AfinityItem,
        mediaSourceId: String,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
        startPositionMs: Long,
    ) {
        val shouldShowControls = !suppressNextControlShow
        suppressNextControlShow = false
        stopAudiobookshelfIfPlaying()
        lastLoadAttempt =
            LoadAttempt(item, mediaSourceId, audioStreamIndex, subtitleStreamIndex, startPositionMs)
        lastValidPositionMs = startPositionMs.coerceAtLeast(0L)
        lastLiveAttempt = null
        retryResumesCurrentItem = false
        clearPlaybackError()
        try {
            val previousSourceId = _uiState.value.currentMediaSourceId
            val previousSource = currentItem?.sources?.firstOrNull { it.id == previousSourceId }

            val fullItem: AfinityItem = item

            if (currentItem?.id != fullItem.id) {
                forceTranscodeFallback = false
                sessionAllowTranscoding = null
            }
            currentItem = fullItem

            updateUiState {
                it.copy(
                    imageBase = sessionManager.currentSession.value?.imageBase ?: it.imageBase,
                )
            }

            val finalMediaSourceId =
                if (mediaSourceId.isBlank() && fullItem.sources.isNotEmpty()) {
                    findBestMatchingSource(previousSource, fullItem.sources)?.id ?: ""
                } else {
                    mediaSourceId
                }

            val mediaSource =
                fullItem.sources.firstOrNull {
                    if (finalMediaSourceId.isBlank()) true else it.id == finalMediaSourceId
                } ?: fullItem.sources.firstOrNull()

            val actualMediaSourceId = mediaSource?.id

            if (actualMediaSourceId == null) {
                Timber.e("No media source found for item: ${fullItem.name}")
                showPlaybackError(context.getString(R.string.error_no_media_sources))
                return
            }

            showChaptersFor(fullItem, actualMediaSourceId)

            val videoStream =
                mediaSource.mediaStreams.firstOrNull { it.type == MediaStreamType.VIDEO }
            if (videoStream != null) {
                val w = videoStream.width
                val h = videoStream.height
                if (w != null && h != null && w > 0 && h > 0) {
                    isVideoPortrait = h > w
                    isOrientationOverridden = false
                    updateUiState {
                        it.copy(resolvedOrientation = computeOrientation(isVideoPortrait))
                    }
                    Timber.d(
                        "Pre-set orientation from metadata: ${w}x${h}, isPortrait=$isVideoPortrait",
                    )
                }
            }

            refreshStreamAuthHeader()

            val useLocalSource = mediaSource.type == AfinitySourceType.LOCAL
            val allowTranscoding = isTranscodingAllowed()
            val quality = resolveVideoQuality()
            val subtitleScope = subtitleSearchRepository.currentScope()
            val (playbackInfo, loadedDeviceSubtitles) =
                coroutineScope {
                    val deviceSubtitleLookup = async {
                        loadDeviceSubtitles(
                            fullItem,
                            subtitleScope,
                            allowReattach = !useLocalSource,
                        )
                    }
                    val info =
                        if (useLocalSource) null
                        else
                            playbackRepository.getPlaybackInfo(
                                itemId = fullItem.id,
                                quality = quality,
                                mediaSourceId = actualMediaSourceId,
                                enableDirectPlay = !forceTranscodeFallback,
                                allowTranscoding = allowTranscoding,
                            )
                    logStartPhase("PlaybackInfo fetched")
                    info to deviceSubtitleLookup.await()
                }
            val negotiatedSource =
                playbackInfo?.mediaSources?.firstOrNull { it.id == actualMediaSourceId }
                    ?: playbackInfo?.mediaSources?.firstOrNull()

            val negotiatedSubtitleDelivery =
                negotiatedSource
                    ?.mediaStreams
                    .orEmpty()
                    .filter { it.type == MediaStreamType.SUBTITLE }
                    .mapNotNull { stream -> stream.deliveryMethod?.let { stream.index to it } }
                    .toMap()

            val clientRenderedSubtitles =
                negotiatedSubtitleDelivery
                    .filterValues { it == SubtitleDeliveryMethod.EXTERNAL }
                    .keys
                    .toSet()

            val serverBurnedSubtitle =
                negotiatedSubtitleDelivery.entries
                    .firstOrNull { it.value == SubtitleDeliveryMethod.ENCODE }
                    ?.key

            val serverSavedAudioIndex = negotiatedSource?.defaultAudioStreamIndex
            val serverSavedSubtitleIndex = negotiatedSource?.defaultSubtitleStreamIndex
            val audioStreams = mediaSource.mediaStreams.filter { it.type == MediaStreamType.AUDIO }
            val subtitleStreams =
                mediaSource.mediaStreams.filter { it.type == MediaStreamType.SUBTITLE }

            val requestedDeviceFile =
                pendingDeviceSubtitleFile
                    ?: subtitleStreamIndex?.let { deviceSubtitles[it]?.meta?.fileName }
            pendingDeviceSubtitleFile = null
            deviceSubtitles = loadedDeviceSubtitles
            val deviceSubtitleFile =
                requestedDeviceFile
                    ?: if (subtitleStreamIndex == null && subtitleScope != null) {
                        lastSelectedDeviceSubtitle(subtitleScope, fullItem.id)
                    } else {
                        null
                    }
            val deviceSubtitleTarget = deviceSubtitleFile?.let { file ->
                loadedDeviceSubtitles.entries.firstOrNull { it.value.meta.fileName == file }?.key
            }
            val serverAddedFiles =
                subtitleScope?.let { serverAddedSubtitleFiles(it, fullItem.id) }.orEmpty()
            logStartPhase("device subtitles looked up")

            val isResuming = startPositionMs > 0

            val trackSelection =
                TrackSelection.select(
                    audioStreams = audioStreams,
                    subtitleStreams = subtitleStreams,
                    subtitleMode = resolveSubtitlePlaybackMode(),
                    preferredAudioLanguage = resolvePreferredAudioLanguage(),
                    preferredSubtitleLanguage = resolvePreferredSubtitleLanguage(),
                    preferHearingImpaired = preferencesRepository.getPreferSdhSubtitles(),
                    requestedAudioStreamIndex =
                        audioStreamIndex ?: serverSavedAudioIndex.takeIf { isResuming },
                    requestedSubtitleStreamIndex =
                        TrackMapping.serverSubtitleIndex(subtitleStreamIndex)
                            ?: serverSavedSubtitleIndex.takeIf { isResuming },
                    serverDefaultAudioStreamIndex = serverSavedAudioIndex,
                    serverDefaultSubtitleStreamIndex = serverSavedSubtitleIndex,
                    playDefaultAudioTrack = resolvePlayDefaultAudioTrack(),
                )

            val audioPosition = trackSelection.audioPosition
            val subtitlePosition = trackSelection.subtitlePosition

            val targetAudioStreamIndex = audioPosition?.let { audioStreams.getOrNull(it)?.index }
            val targetSubtitleStreamIndex =
                deviceSubtitleTarget
                    ?: if (subtitlePosition == TrackSelection.NO_SUBTITLE) {
                        TrackSelection.NO_SUBTITLE
                    } else {
                        subtitleStreams.getOrNull(subtitlePosition)?.index
                    }

            pendingAudioStreamIndex = targetAudioStreamIndex
            pendingSubtitleStreamIndex = targetSubtitleStreamIndex
            pendingTrackResolveAttempts = 0

            updateUiState {
                it.copy(
                    currentItem = fullItem,
                    isLiveChannel = false,
                    audioStreamIndex = targetAudioStreamIndex,
                    subtitleStreamIndex = targetSubtitleStreamIndex,
                    subtitleUserSelected =
                        pickedSubtitle != null &&
                            (subtitleStreamIndex != null || deviceSubtitleTarget != null),
                    localSubtitleTracks =
                        localSubtitleTracks(
                            fullItem.runtimeTicksFor(actualMediaSourceId),
                            loadedDeviceSubtitles,
                            subtitleStreams,
                            serverAddedFiles,
                        ),
                    availableSources = fullItem.sources,
                    currentMediaSourceId = actualMediaSourceId,
                    videoQuality = quality,
                    availableQualities =
                        if (mediaSource.type == AfinitySourceType.LOCAL) {
                            emptyList()
                        } else {
                            VideoQuality.optionsFor(
                                sourceBitrate = mediaSource.bitrate?.toInt(),
                                sourceWidth = videoStream?.width,
                            )
                        },
                    isQualityLocked = !allowTranscoding,
                    mdbRatings = if (ratingsItemId == fullItem.id) it.mdbRatings else emptyList(),
                    omdbAwards = if (ratingsItemId == fullItem.id) it.omdbAwards else null,
                )
            }
            loadItemRatings(fullItem)
            currentSessionId = playbackInfo?.playSessionId ?: UUID.randomUUID().toString()
            currentLivePlaybackInfo = null
            Timber.d(
                "Playback session ID: $currentSessionId (from server: ${playbackInfo?.playSessionId != null})",
            )
            hasStoppedPlayback = false
            exoDroppedFrames = 0
            playbackStateManager.trackPlaybackSession(
                sessionId = currentSessionId!!,
                itemId = fullItem.id,
                mediaSourceId = actualMediaSourceId,
            )
            playbackStateManager.trackCurrentItem(fullItem.id)
            coroutineScope {
                val streamDecision =
                    when {
                        useLocalSource -> StreamDecision.DirectPlay("file://${mediaSource.path}")
                        negotiatedSource != null ->
                            playbackRepository.resolveStream(
                                itemId = fullItem.id,
                                source = negotiatedSource,
                                audioStreamIndex = targetAudioStreamIndex,
                                subtitleStreamIndex =
                                    serverSubtitleStreamIndex(
                                        targetSubtitleStreamIndex,
                                        subtitleStreams,
                                        clientRenderedSubtitles,
                                    ),
                                playSessionId = currentSessionId,
                            )
                        else ->
                            playbackRepository
                                .getStreamUrl(
                                    itemId = fullItem.id,
                                    mediaSourceId = actualMediaSourceId,
                                    audioStreamIndex = targetAudioStreamIndex,
                                    subtitleStreamIndex =
                                        TrackMapping.serverSubtitleIndex(targetSubtitleStreamIndex),
                                    playSessionId = currentSessionId,
                                )
                                ?.let { StreamDecision.DirectPlay(it) }
                    }
                currentStreamDecision = streamDecision
                currentTranscodingInfo = null
                updateUiState {
                    it.copy(
                        playMethod = streamDecision?.playMethod,
                        transcodeReasons = streamDecision?.transcodeReasons.orEmpty(),
                        burnedInSubtitleIndex =
                            serverBurnedSubtitle ?: streamDecision?.burnedInSubtitleIndex,
                        clientRenderedSubtitles =
                            if (streamDecision is StreamDecision.DirectPlay) emptySet()
                            else clientRenderedSubtitles,
                    )
                }
                val streamUrl = streamDecision?.url

                if (streamUrl.isNullOrBlank()) {
                    val blockedByPreference = !allowTranscoding && !useLocalSource
                    if (blockedByPreference) {
                        val reasons = diagnoseDirectPlayFailure(fullItem.id, actualMediaSourceId)
                        Timber.w("Direct play not possible and transcoding is disabled: $reasons")
                        showPlaybackError(directPlayBlockedMessage(reasons), canPlayAnyway = true)
                    } else {
                        Timber.e("Stream URL is null or empty")
                        showPlaybackError(
                            message = context.getString(R.string.error_load_stream),
                            isConnectionError = !useLocalSource,
                        )
                    }
                    return@coroutineScope
                }

                val isAttachingToCast =
                    attachToCastItemId == fullItem.id &&
                        castManager.isCasting &&
                        castManager.castState.value.currentItemId == fullItem.id
                attachToCastItemId = null

                viewModelScope.launch(Dispatchers.IO) {
                    loadSegments(fullItem.id, actualMediaSourceId, useLocalSource)
                }
                viewModelScope.launch(Dispatchers.Main.immediate) {
                    startTrickplay(fullItem, actualMediaSourceId)
                }
                if (!useLocalSource && !isAttachingToCast)
                    viewModelScope.launch(Dispatchers.IO) { reportPlaybackStart(fullItem) }

                val externalSubtitles =
                    (if (useLocalSource) {
                        val itemDir = downloadRepository.getItemDownloadDirectory(fullItem.id)
                        val subtitlesDir = java.io.File(itemDir, "subtitles")
                        if (subtitlesDir.exists()) {
                            val files = subtitlesDir.listFiles()
                            files?.mapIndexedNotNull { subtitleIndex, subtitleFile ->
                                try {
                                    val mimeType =
                                        subtitleMimeType(subtitleFile.extension)
                                            ?: MimeTypes.TEXT_UNKNOWN

                                    val nameParts = subtitleFile.nameWithoutExtension.split("_")
                                    val streamIndex =
                                        nameParts.getOrNull(1)?.toIntOrNull() ?: subtitleIndex
                                    val rawCode = nameParts.firstOrNull()
                                    val language =
                                        rawCode.toLocalizedLanguageName()
                                            ?: context.getString(R.string.track_unknown)

                                    MediaItem.SubtitleConfiguration.Builder(
                                            "file://${subtitleFile.absolutePath}".toUri(),
                                        )
                                        .setId(TrackMapping.sideLoadedId(streamIndex))
                                        .setLabel(language)
                                        .setMimeType(mimeType)
                                        .setLanguage(language)
                                        .build()
                                } catch (_: Exception) {
                                    null
                                }
                            } ?: emptyList()
                        } else {
                            emptyList()
                        }
                    } else {
                        val containerDropsSubtitles = streamDecision !is StreamDecision.DirectPlay

                        val negotiatedDeliveryUrls =
                            negotiatedSource
                                ?.mediaStreams
                                .orEmpty()
                                .mapNotNull { stream ->
                                    stream.deliveryUrl
                                        ?.takeIf { it.isNotBlank() }
                                        ?.let { stream.index to it }
                                }
                                .toMap()

                        mediaSource.mediaStreams
                            .filter { stream ->
                                stream.type == MediaStreamType.SUBTITLE &&
                                    (stream.isExternal ||
                                        (containerDropsSubtitles &&
                                            stream.index in clientRenderedSubtitles))
                            }
                            .mapNotNull { stream ->
                                try {
                                    val extension = subtitleExtension(stream.codec)
                                    val mimeType =
                                        subtitleMimeType(stream.codec)
                                            ?: MimeTypes.APPLICATION_SUBRIP
                                    val subtitleUrl =
                                        negotiatedDeliveryUrls[stream.index]?.let {
                                            "${apiClient.baseUrl}$it"
                                        }
                                            ?: "${apiClient.baseUrl}/Videos/${fullItem.id}/${actualMediaSourceId}/Subtitles/${stream.index}/Stream.$extension"
                                    val langCode = stream.language
                                    val localizedLang = langCode.toLocalizedLanguageName()
                                    val finalLabel =
                                        if (
                                            !stream.displayTitle.isNullOrBlank() &&
                                                !stream.displayTitle.equals(
                                                    langCode,
                                                    ignoreCase = true,
                                                )
                                        ) {
                                            if (
                                                localizedLang != null &&
                                                    !stream.displayTitle.contains(
                                                        localizedLang,
                                                        ignoreCase = true,
                                                    )
                                            ) {
                                                "$localizedLang - ${stream.displayTitle}"
                                            } else {
                                                stream.displayTitle
                                            }
                                        } else {
                                            localizedLang
                                        }
                                            ?: context.getString(
                                                R.string.track_number_fmt,
                                                stream.index,
                                            )

                                    MediaItem.SubtitleConfiguration.Builder(subtitleUrl.toUri())
                                        .setId(TrackMapping.sideLoadedId(stream.index))
                                        .setLabel(finalLabel)
                                        .setMimeType(mimeType)
                                        .setLanguage(stream.language)
                                        .build()
                                } catch (_: Exception) {
                                    null
                                }
                            }
                    }) + deviceSubtitleConfigurations(loadedDeviceSubtitles)

                sideLoadedSubtitleUris =
                    externalSubtitles
                        .mapNotNull { config ->
                            config.id?.toIntOrNull()?.let { id ->
                                (id - TrackMapping.EXTERNAL_SUBTITLE_ID_BASE) to
                                    config.uri.toString()
                            }
                        }
                        .toMap()
                updateUiState { it.copy(sideLoadedSubtitleUris = sideLoadedSubtitleUris) }

                val mediaItem =
                    MediaItem.Builder()
                        .setMediaId(fullItem.id.toString())
                        .setUri(streamUrl)
                        .apply {
                            if (streamDecision.protocol == MediaStreamProtocol.HLS) {
                                setMimeType(MimeTypes.APPLICATION_M3U8)
                            }
                        }
                        .setMediaMetadata(MediaMetadata.Builder().setTitle(fullItem.name).build())
                        .setSubtitleConfigurations(externalSubtitles)
                        .build()

                withContext(Dispatchers.Main) {
                    startedItemId = fullItem.id
                    logStartPhase("stream URL handed to the player")
                    applyMpvServerAuth()
                    refreshStreamAuthHeader()
                    player.setMediaItems(listOf(mediaItem), 0, startPositionMs)
                    player.prepare()
                    if (isAttachingToCast) {
                        stopProgressReporting()
                    } else if (castManager.isCasting) {
                        startCasting(startPositionOverride = startPositionMs)
                    } else {
                        player.play()
                    }
                    if (shouldShowControls) {
                        showControls()
                    }
                }

                if (
                    (fullItem is AfinityMovie || fullItem is AfinityEpisode) &&
                        additionalPartsChecked.add(fullItem.id)
                ) {
                    viewModelScope.launch(Dispatchers.IO) {
                        try {
                            Timber.d(
                                "[MultiPart] Checking additional parts for '${fullItem.name}' id=${fullItem.id}",
                            )
                            val parts = mediaRepository.getAdditionalParts(fullItem.id)
                            queueInitJob?.join()
                            Timber.d(
                                "[MultiPart] getAdditionalParts returned ${parts.size} item(s): ${parts.map { "'${it.name}' (${it.id})" }}",
                            )
                            val inserted =
                                parts.isNotEmpty() &&
                                    withContext(Dispatchers.Main) {
                                        if (currentItem?.id != fullItem.id) {
                                            additionalPartsChecked.remove(fullItem.id)
                                            return@withContext false
                                        }
                                        playlistManager.insertAfterCurrent(parts)
                                        true
                                    }
                            if (inserted) {
                                Timber.d(
                                    "[MultiPart] Inserted ${parts.size} parts into queue after '${fullItem.name}'",
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.e(
                                e,
                                "[MultiPart] Exception fetching additional parts for: ${fullItem.id}",
                            )
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load media")
            showPlaybackError(
                message = context.getString(R.string.error_unexpected),
                isConnectionError = e.isConnectionFailure(),
            )
        }
        updateCurrentTrackSelections()
    }

    private fun showLiveControls(wasChannelChange: Boolean) {
        if (wasChannelChange) hideControls() else showControls()
    }

    private suspend fun loadLiveChannel(
        channelId: UUID,
        channelName: String,
        streamUrl: String,
        playbackInfo: LiveTvPlaybackInfo,
    ) {
        val wasChannelChange = isChangingLiveChannel
        isChangingLiveChannel = false
        stopAudiobookshelfIfPlaying()
        if (lastLiveAttempt?.channelId != channelId) {
            liveFallbackRequested = false
        }
        lastLiveAttempt =
            PlayerEvent.LoadLiveChannel(channelId, channelName, streamUrl, playbackInfo)
        lastLoadAttempt = null
        lastValidPositionMs = 0L
        retryResumesCurrentItem = false
        clearPlaybackError()
        if (_uiState.value.playbackSpeed != 1f) applyPlaybackSpeed(1f)
        mpvLiveAutoHideTriggered = false
        currentLivePlaybackInfo = playbackInfo
        currentSessionId = playbackInfo.playSessionId

        try {
            Timber.d("Loading live channel: $channelName ($channelId)")
            Timber.d("Stream URL: ${redactUrl(streamUrl)}")
            val userAgent = "AFinity/${BuildConfig.VERSION_NAME} (Android; ExoPlayer)"

            if (player is MPVPlayer) {
                val mpv = player as MPVPlayer
                mpv.setOption("user-agent", userAgent)
                mpv.setOption("http-header-fields", "allow-cross-protocol-redirects: true")
                mpv.setOption("profile", "low-latency")
                mpv.setOption("cache", "yes")
                mpv.setOption("cache-secs", "2")
                mpv.setOption("demuxer-max-bytes", "32M")
                mpv.setOption("demuxer-max-back-bytes", "16M")
                mpv.setOption("demuxer-lavf-analyzeduration", "0.5")
                mpv.setOption("demuxer-lavf-probesize", "32768")

                withContext(Dispatchers.Main) {
                    val mediaItem =
                        MediaItem.Builder()
                            .setMediaId(channelId.toString())
                            .setUri(streamUrl)
                            .setMediaMetadata(MediaMetadata.Builder().setTitle(channelName).build())
                            .build()

                    applyMpvServerAuth()
                    player.setMediaItem(mediaItem)
                    player.prepare()
                    player.play()
                    showLiveControls(wasChannelChange)
                }
            } else if (player is ExoPlayer) {
                val dataSourceFactory =
                    ServerStreamHttp.dataSourceFactory(LIVE_STREAM_TIMEOUT_MS) { streamAuth }

                val mediaItem =
                    MediaItem.Builder()
                        .setMediaId(channelId.toString())
                        .setUri(streamUrl)
                        .apply {
                            if (playbackInfo.isHls) {
                                setMimeType(MimeTypes.APPLICATION_M3U8)
                            }
                        }
                        .setMediaMetadata(MediaMetadata.Builder().setTitle(channelName).build())
                        .setLiveConfiguration(
                            MediaItem.LiveConfiguration.Builder()
                                .setTargetOffsetMs(3000)
                                .setMaxPlaybackSpeed(1.02f)
                                .build(),
                        )
                        .build()

                withContext(Dispatchers.Main) {
                    refreshStreamAuthHeader()
                    if (playbackInfo.isHls) {
                        val hlsMediaSource =
                            HlsMediaSource.Factory(dataSourceFactory)
                                .setAllowChunklessPreparation(true)
                                .createMediaSource(mediaItem)
                        (player as ExoPlayer).setMediaSource(hlsMediaSource)
                    } else {
                        val progressiveSource =
                            ProgressiveMediaSource.Factory(dataSourceFactory)
                                .createMediaSource(mediaItem)
                        (player as ExoPlayer).setMediaSource(progressiveSource)
                    }
                    player.prepare()
                    player.play()
                    showLiveControls(wasChannelChange)
                }
            }

            val channelItem =
                AfinityChannel(
                    id = channelId,
                    name = channelName,
                    images = AfinityImages(),
                    channelType = ChannelType.TV,
                    channelNumber = null,
                    serviceName = null,
                )

            currentItem = channelItem
            viewModelScope.launch(Dispatchers.Main.immediate) { startTrickplay(channelItem, null) }
            startedItemId = channelId
            hasStoppedPlayback = false
            exoDroppedFrames = 0
            playbackStateManager.trackPlaybackSession(
                sessionId = playbackInfo.playSessionId,
                itemId = channelId,
                mediaSourceId = playbackInfo.mediaSourceId,
                liveStreamId = playbackInfo.liveStreamId,
            )
            playbackStateManager.trackCurrentItem(channelId)
            startPositionUpdateLoop()
            viewModelScope.launch(Dispatchers.IO) {
                playbackRepository.reportPlaybackStart(
                    itemId = channelId,
                    sessionId = playbackInfo.playSessionId,
                    mediaSourceId = playbackInfo.mediaSourceId,
                    playMethod = playbackInfo.playMethod,
                    liveStreamId = playbackInfo.liveStreamId,
                    canSeek = false,
                )
            }

            deviceSubtitles = emptyMap()
            updateUiState {
                it.copy(
                    isLoading = false,
                    isLiveChannel = true,
                    currentItem = channelItem,
                    localSubtitleTracks = emptyMap(),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load live channel")
            showPlaybackError(
                message = context.getString(R.string.error_load_live_channel),
                isConnectionError = e.isConnectionFailure(),
            )
        }
    }

    private fun startTrickplay(item: AfinityItem, mediaSourceId: String?) {
        trickplayLoadJob?.cancel()
        if (item !is AfinitySources) {
            trickplayLoader.reset()
            return
        }
        if (!trickplayLoader.isRunningFor(item.id, mediaSourceId)) trickplayLoader.reset()
        trickplayLoadJob = viewModelScope.launch {
            val infoMap = item.trickplayInfo ?: fallbackTrickplayInfo(item)
            val info = infoMap?.forSource(mediaSourceId)?.closestTo(trickplayTargetWidthPx)
            if (info == null) {
                trickplayLoader.reset()
                return@launch
            }
            if (trickplayLoader.isRunningFor(item.id, mediaSourceId, info)) return@launch
            val localDir = mediaRepository.getTrickplayLocalDir(item.id, mediaSourceId)
            if (currentItem?.id != item.id) return@launch
            trickplayLoader.start(item.id, mediaSourceId, info, localDir) { player.currentPosition }
        }
    }

    private suspend fun fallbackTrickplayInfo(
        item: AfinityItem,
    ): Map<String, List<AfinityTrickplayInfo>>? {
        if (item.sources.none { it.type == AfinitySourceType.LOCAL }) return null
        if (fallbackTrickplay.containsKey(item.id)) return fallbackTrickplay[item.id]
        val infoMap =
            mediaRepository
                .getItem(item.id, listOf(ItemFields.TRICKPLAY))
                ?.trickplay
                ?.toAfinityTrickplayInfoMap()
        fallbackTrickplay[item.id] = infoMap
        return infoMap
    }

    private fun loadItemRatings(item: AfinityItem) {
        if (ratingsItemId == item.id) return
        ratingsItemId = item.id
        viewModelScope.launch {
            val ratings = runCatching { itemRatingsLoader.load(item) }.getOrNull() ?: return@launch
            if (currentItem?.id != item.id) return@launch
            updateUiState {
                it.copy(mdbRatings = ratings.mdbRatings, omdbAwards = ratings.omdbAwards)
            }
        }
    }

    override fun onVideoSizeChanged(videoSize: VideoSize) {
        super.onVideoSizeChanged(videoSize)
        if (videoSize.width > 0 && videoSize.height > 0) {
            isVideoPortrait = videoSize.height > videoSize.width
            val aspectRatio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
            Timber.d(
                "Video size changed: ${videoSize.width}x${videoSize.height}, isPortrait=$isVideoPortrait",
            )
            updateUiState {
                it.copy(
                    videoAspectRatio = aspectRatio,
                    outputVideoWidth = videoSize.width,
                    outputVideoHeight = videoSize.height,
                )
            }
            if (!isOrientationOverridden) {
                updateUiState { it.copy(resolvedOrientation = computeOrientation(isVideoPortrait)) }
            }
        }
    }

    private fun computeOrientation(portrait: Boolean): Int {
        return if (portrait) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    override fun onTracksChanged(tracks: Tracks) {
        super.onTracksChanged(tracks)
        if (retryWithoutPlayableVideo(tracks)) return
        matchFrameRate(tracks)
        applyPendingTrackSelections()
        if (pendingAudioStreamIndex == null && pendingSubtitleStreamIndex == null) {
            updateCurrentTrackSelections()
        }
    }

    private fun retryWithoutPlayableVideo(tracks: Tracks): Boolean {
        if (player is MPVPlayer) return false
        if (tracks.groups.isEmpty()) return false
        if (currentMediaStreams(MediaStreamType.VIDEO).isEmpty()) return false
        if (tracks.groups.any { it.type == C.TRACK_TYPE_VIDEO && it.isSupported(true) })
            return false
        return forceTranscodeRetry("No playable video track")
    }

    private fun supportedTrackGroups(trackType: @C.TrackType Int): List<Tracks.Group> =
        player.currentTracks.groups.filter { it.type == trackType && it.isSupported }

    private fun currentMediaStreams(type: MediaStreamType): List<AfinityMediaStream> {
        val state = _uiState.value
        val item = state.currentItem ?: return emptyList()
        val source =
            item.sources.firstOrNull { it.id == state.currentMediaSourceId }
                ?: item.sources.firstOrNull()
        return source?.mediaStreams?.filter { it.type == type }.orEmpty()
    }

    private fun orderedAudioGroups(): List<Tracks.Group> =
        player.currentTracks.groups
            .filter {
                it.type == C.TRACK_TYPE_AUDIO && it.mediaTrackGroup.getFormat(0).customData == null
            }
            .sortedBy { TrackMapping.audioSortKey(it.mediaTrackGroup.getFormat(0).id) }

    private fun textGroups(): List<Tracks.Group> =
        player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }

    private fun embeddedTextGroups(): List<Tracks.Group> =
        textGroups().filter {
            val format = it.mediaTrackGroup.getFormat(0)
            TrackMapping.isEmbeddedTrack(format.id, format.customData)
        }

    private fun externalSubtitleUris(): List<String> =
        textGroups().mapNotNull { it.mediaTrackGroup.getFormat(0).customData as? String }

    private fun audioGroupForStreamIndex(streamIndex: Int): Tracks.Group? {
        val ordinal =
            TrackMapping.embeddedOrdinal(currentMediaStreams(MediaStreamType.AUDIO), streamIndex)
        return ordinal?.let { orderedAudioGroups().getOrNull(it) }?.takeIf { it.isSupported }
    }

    private fun subtitleGroupForStreamIndex(streamIndex: Int): Tracks.Group? {
        val externalUris = externalSubtitleUris()
        textGroups()
            .firstOrNull { group ->
                val format = group.mediaTrackGroup.getFormat(0)
                TrackMapping.streamIndexFromSideLoadedId(format.id) == streamIndex ||
                    TrackMapping.streamIndexFromExternalUri(
                        format.customData as? String,
                        sideLoadedSubtitleUris,
                        externalUris,
                    ) == streamIndex
            }
            ?.let {
                return it.takeIf { group -> group.isSupported }
            }
        val ordinal =
            TrackMapping.embeddedOrdinal(currentMediaStreams(MediaStreamType.SUBTITLE), streamIndex)
        return ordinal?.let { embeddedTextGroups().getOrNull(it) }?.takeIf { it.isSupported }
    }

    private fun streamIndexForAudioGroup(group: Tracks.Group): Int? {
        val ordinal = orderedAudioGroups().indexOf(group).takeIf { it >= 0 } ?: return null
        return TrackMapping.streamIndexAtEmbeddedOrdinal(
            currentMediaStreams(MediaStreamType.AUDIO),
            ordinal,
        )
    }

    private fun streamIndexForSubtitleGroup(group: Tracks.Group): Int? {
        val format = group.mediaTrackGroup.getFormat(0)
        TrackMapping.streamIndexFromSideLoadedId(format.id)?.let {
            return it
        }
        TrackMapping.streamIndexFromExternalUri(
                format.customData as? String,
                sideLoadedSubtitleUris,
                externalSubtitleUris(),
            )
            ?.let {
                return it
            }
        if (format.customData != null) return null
        val ordinal = embeddedTextGroups().indexOf(group).takeIf { it >= 0 } ?: return null
        return TrackMapping.streamIndexAtEmbeddedOrdinal(
            currentMediaStreams(MediaStreamType.SUBTITLE),
            ordinal,
        )
    }

    private fun applyPendingTrackSelections() {
        val audioPending = pendingAudioStreamIndex
        val subtitlePending = pendingSubtitleStreamIndex
        if (audioPending == null && subtitlePending == null) return

        val audioGroup = audioPending?.let { audioGroupForStreamIndex(it) }
        val disableSubtitles = subtitlePending == TrackSelection.NO_SUBTITLE
        val subtitleGroup =
            subtitlePending?.takeIf { it >= 0 }?.let { subtitleGroupForStreamIndex(it) }

        if (audioGroup == null && subtitleGroup == null && !disableSubtitles) {
            Timber.d(
                "Deferring track selection, tracks not ready (audio=$audioPending, subtitle=$subtitlePending)",
            )
            abandonUnresolvedPendingTracks()
            return
        }

        player.trackSelectionParameters =
            player.trackSelectionParameters
                .buildUpon()
                .apply {
                    if (audioGroup != null) {
                        setOverrideForType(TrackSelectionOverride(audioGroup.mediaTrackGroup, 0))
                        setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    }
                    if (subtitleGroup != null) {
                        setOverrideForType(TrackSelectionOverride(subtitleGroup.mediaTrackGroup, 0))
                        setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        setIgnoredTextSelectionFlags(0)
                    } else if (disableSubtitles) {
                        clearOverridesOfType(C.TRACK_TYPE_TEXT)
                        setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        setIgnoredTextSelectionFlags(
                            C.SELECTION_FLAG_FORCED or C.SELECTION_FLAG_DEFAULT,
                        )
                    }
                }
                .build()

        if (audioGroup != null) pendingAudioStreamIndex = null
        if (subtitleGroup != null || disableSubtitles) pendingSubtitleStreamIndex = null

        abandonUnresolvedPendingTracks()
    }

    private fun abandonUnresolvedPendingTracks() {
        if (pendingAudioStreamIndex == null && pendingSubtitleStreamIndex == null) {
            pendingTrackResolveAttempts = 0
            return
        }
        pendingTrackResolveAttempts++
        if (pendingTrackResolveAttempts < MAX_PENDING_TRACK_ATTEMPTS) return

        Timber.w(
            "Giving up on track selection after $pendingTrackResolveAttempts attempts (audio=$pendingAudioStreamIndex, subtitle=$pendingSubtitleStreamIndex)",
        )
        pendingAudioStreamIndex = null
        pendingSubtitleStreamIndex = null
        pendingTrackResolveAttempts = 0
        updateCurrentTrackSelections()
    }

    fun switchToTrack(
        trackType: @C.TrackType Int,
        index: Int,
        userInitiated: Boolean = false,
    ) {
        if (trackType == C.TRACK_TYPE_AUDIO) pendingAudioStreamIndex = null
        if (trackType == C.TRACK_TYPE_TEXT) pendingSubtitleStreamIndex = null

        if (index == -1) {
            player.trackSelectionParameters =
                player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(trackType)
                    .setTrackTypeDisabled(trackType, true)
                    .apply {
                        if (trackType == C.TRACK_TYPE_TEXT) {
                            setIgnoredTextSelectionFlags(
                                C.SELECTION_FLAG_FORCED or C.SELECTION_FLAG_DEFAULT,
                            )
                        }
                    }
                    .build()
        } else {
            val group =
                when (trackType) {
                    C.TRACK_TYPE_AUDIO -> audioGroupForStreamIndex(index)
                    C.TRACK_TYPE_TEXT -> subtitleGroupForStreamIndex(index)
                    else -> supportedTrackGroups(trackType).getOrNull(index)
                }

            if (group == null) {
                Timber.w("Stream index $index not available for track type $trackType")
                updateCurrentTrackSelections()
                return
            }

            val language =
                group.getTrackFormat(0).language?.takeIf { it.isNotBlank() && it != "und" }

            player.trackSelectionParameters =
                player.trackSelectionParameters
                    .buildUpon()
                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
                    .setTrackTypeDisabled(trackType, false)
                    .apply {
                        if (trackType == C.TRACK_TYPE_TEXT) {
                            setIgnoredTextSelectionFlags(0)
                        }
                        if (userInitiated && language != null) {
                            when (trackType) {
                                C.TRACK_TYPE_AUDIO -> setPreferredAudioLanguage(language)
                                C.TRACK_TYPE_TEXT -> setPreferredTextLanguage(language)
                            }
                        }
                    }
                    .build()
        }
        updateCurrentTrackSelections()
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        super.onMediaItemTransition(mediaItem, reason)

        player.trackSelectionParameters =
            player.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .build()

        if (pendingAudioStreamIndex == null) {
            updateUiState { it.copy(audioStreamIndex = null) }
        }
        if (pendingSubtitleStreamIndex == null) {
            updateUiState { it.copy(subtitleStreamIndex = null) }
        }
    }

    private suspend fun resolveSubtitlePlaybackMode(): SubtitlePlaybackMode =
        TrackSelection.resolveSubtitleMode(
            override = preferencesRepository.getSubtitleModeOverride(),
            serverMode = sessionManager.currentSession.value?.userConfiguration?.subtitleMode,
        )

    private fun resolvePlayDefaultAudioTrack(): Boolean =
        sessionManager.currentSession.value?.userConfiguration?.playDefaultAudioTrack == true

    private suspend fun resolvePreferredAudioLanguage(): String {
        val local = preferencesRepository.getPreferredAudioLanguage()
        if (local != TrackSelection.FOLLOW_SERVER_LANGUAGE) return local
        return sessionManager.currentSession.value
            ?.userConfiguration
            ?.audioLanguagePreference
            .orEmpty()
    }

    private suspend fun resolvePreferredSubtitleLanguage(): String {
        val local = preferencesRepository.getPreferredSubtitleLanguage()
        if (local != TrackSelection.FOLLOW_SERVER_LANGUAGE) return local
        return sessionManager.currentSession.value
            ?.userConfiguration
            ?.subtitleLanguagePreference
            .orEmpty()
    }

    private fun autoUpdateSubtitleForAudio(audioStreamIndex: Int) {
        if (_uiState.value.subtitleUserSelected) return
        if (TrackMapping.isDeviceSubtitleIndex(_uiState.value.subtitleStreamIndex)) return

        val sourceId = _uiState.value.currentMediaSourceId ?: return
        val source =
            currentItem?.sources?.find { it.id == sourceId }
                ?: currentItem?.sources?.firstOrNull()
                ?: return
        val audioStreams = source.mediaStreams.filter { it.type == MediaStreamType.AUDIO }
        val subtitleStreams = source.mediaStreams.filter { it.type == MediaStreamType.SUBTITLE }
        if (audioStreams.none { it.index == audioStreamIndex }) return

        viewModelScope.launch {
            val selection =
                TrackSelection.select(
                    audioStreams = audioStreams,
                    subtitleStreams = subtitleStreams,
                    subtitleMode = resolveSubtitlePlaybackMode(),
                    preferredAudioLanguage = resolvePreferredAudioLanguage(),
                    preferredSubtitleLanguage = resolvePreferredSubtitleLanguage(),
                    preferHearingImpaired = preferencesRepository.getPreferSdhSubtitles(),
                    requestedAudioStreamIndex = audioStreamIndex,
                )
            val targetSubtitleStreamIndex =
                if (selection.subtitlePosition == TrackSelection.NO_SUBTITLE) {
                    TrackSelection.NO_SUBTITLE
                } else {
                    subtitleStreams.getOrNull(selection.subtitlePosition)?.index
                        ?: TrackSelection.NO_SUBTITLE
                }
            switchToTrack(C.TRACK_TYPE_TEXT, targetSubtitleStreamIndex)
        }
    }

    private fun updateCurrentTrackSelections() {
        val currentAudioStreamIndex =
            orderedAudioGroups().firstOrNull { it.isSelected }?.let { streamIndexForAudioGroup(it) }

        val selectedTextGroup = textGroups().firstOrNull { it.isSelected }
        val currentSubtitleStreamIndex =
            if (selectedTextGroup == null) TrackSelection.NO_SUBTITLE
            else streamIndexForSubtitleGroup(selectedTextGroup)

        updateUiState {
            it.copy(
                audioStreamIndex = currentAudioStreamIndex,
                subtitleStreamIndex = currentSubtitleStreamIndex,
            )
        }
    }

    private suspend fun reportPlaybackStart(item: AfinityItem) {
        if (_uiState.value.isPlayingIntro) {
            Timber.d("Skipping playback start report for Intro: ${item.name}")
            return
        }
        try {
            currentSessionId?.let { sessionId ->
                val sourceId =
                    _uiState.value.currentMediaSourceId ?: item.sources.firstOrNull()?.id ?: ""
                val source =
                    item.sources.firstOrNull { it.id == sourceId } ?: item.sources.firstOrNull()
                val jfAudioIndex = _uiState.value.audioStreamIndex
                val jfSubIndex =
                    TrackMapping.serverSubtitleIndex(_uiState.value.subtitleStreamIndex)
                        ?: TrackSelection.NO_SUBTITLE

                playbackRepository.reportPlaybackStart(
                    itemId = item.id,
                    sessionId = sessionId,
                    mediaSourceId = sourceId,
                    audioStreamIndex = jfAudioIndex,
                    subtitleStreamIndex = jfSubIndex,
                    playMethod =
                        (currentStreamDecision?.playMethod ?: PlayMethod.DIRECT_PLAY).serialName,
                    canSeek = true,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to report playback start")
        }
    }

    private suspend fun loadSegments(itemId: UUID, mediaSourceId: String, isLocalSource: Boolean) {
        segmentCheckingJob?.cancel()
        segmentMonitorWarm = false
        segmentMonitorColdUntilMs = 0L
        currentMediaSegments = emptyList()
        lastShownSegmentKey = null
        lastSegmentPollPositionMs = -1L
        clearUndoSkip()
        updateUiState { it.copy(currentSegment = null, showSkipButton = false) }

        val segmentsKey = "$itemId:$mediaSourceId"
        currentMediaSegments =
            segmentsCache?.takeIf { it.first == segmentsKey }?.second
                ?: try {
                    segmentsRepository
                        .getSegments(itemId, mediaSourceId, preferCache = isLocalSource)
                        .also { segmentsCache = segmentsKey to it }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to load segments for item $itemId")
                    emptyList()
                }

        if (currentMediaSegments.isNotEmpty()) {
            startSegmentMonitoring()
        } else {
            Timber.d("No segments found for item $itemId")
        }
    }

    private fun startSegmentMonitoring() {
        segmentCheckingJob?.cancel()
        val now = SystemClock.elapsedRealtime()
        if (segmentMonitorColdUntilMs == 0L) {
            segmentMonitorColdUntilMs = now + SEGMENT_MONITOR_SETTLE_MS
        }
        val waitMs =
            if (segmentMonitorWarm) SEGMENT_POLL_INTERVAL_MS
            else (segmentMonitorColdUntilMs - now).coerceAtLeast(SEGMENT_POLL_INTERVAL_MS)
        segmentCheckingJob = viewModelScope.launch {
            delay(waitMs.milliseconds)
            if (!segmentMonitorWarm && !player.isPlaying) return@launch
            segmentMonitorWarm = true
            do {
                updateCurrentSegment()
                delay(SEGMENT_POLL_INTERVAL_MS.milliseconds)
            } while (player.isPlaying)
        }
    }

    private fun endSeekPreview() {
        updateUiState {
            it.copy(
                isSeeking = false,
                showTrickplayPreview = false,
                trickplayPreviewImage = null,
                trickplayPreviewPosition = 0L,
            )
        }
        trickplayLoader.hide()
    }

    private fun checkSegmentAfterPausedSeek(positionMs: Long) {
        if (player.isPlaying || !segmentMonitorWarm || currentMediaSegments.isEmpty()) return
        _playbackProgress.update { it.copy(currentPosition = positionMs.coerceAtLeast(0)) }
        viewModelScope.launch { updateCurrentSegment() }
    }

    private fun resumeSegmentMonitoring() {
        if (currentMediaSegments.isEmpty() || segmentCheckingJob?.isActive == true) return
        startSegmentMonitoring()
    }

    private suspend fun updateCurrentSegment() {
        if (currentMediaSegments.isEmpty()) return

        val currentPositionMs = _playbackProgress.value.currentPosition
        val previousPositionMs = lastSegmentPollPositionMs
        lastSegmentPollPositionMs = currentPositionMs

        val segment = currentMediaSegments.find { segment ->
            currentPositionMs in segment.startTicks..<(segment.endTicks - 100L)
        }

        if (segment == null) {
            if (lastShownSegmentKey != null) {
                lastShownSegmentKey = null
                skipButtonHideJob?.cancel()
                updateUiState { it.copy(currentSegment = null, showSkipButton = false) }
            }
            return
        }

        val segmentKey = "${segment.type}-${segment.startTicks}"
        if (lastShownSegmentKey == segmentKey) return
        val skipMode =
            try {
                preferencesRepository.getSegmentSkipMode(segment.type)
            } catch (e: CancellationException) {
                lastSegmentPollPositionMs = previousPositionMs
                throw e
            }
        if (lastShownSegmentKey == segmentKey) return
        lastShownSegmentKey = segmentKey
        skipButtonHideJob?.cancel()
        updateUiState { it.copy(currentSegment = null, showSkipButton = false) }

        val durationMs = segment.endTicks - segment.startTicks
        val enteredBySeekingBack = previousPositionMs > segment.startTicks

        when {
            skipMode == SkipMode.DISABLED -> Unit
            skipMode == SkipMode.AUTO_SKIP &&
                !enteredBySeekingBack &&
                durationMs >= AUTO_SKIP_MIN_DURATION_MS ->
                autoSkipSegment(segment, currentPositionMs, durationMs)
            durationMs >= SKIP_BUTTON_MIN_DURATION_MS -> showSkipButton(segment)
        }
    }

    private fun showSkipButton(segment: AfinitySegment) {
        clearUndoSkip()
        updateUiState {
            it.copy(
                currentSegment = segment,
                skipButtonText = getSkipButtonText(segment, SkipMode.BUTTON),
                skipCountdownMs = SKIP_BUTTON_TIMEOUT_MS,
                skipPromptIsAuto = false,
                showSkipButton = true,
            )
        }
        skipButtonHideJob = viewModelScope.launch {
            delay(SKIP_BUTTON_TIMEOUT_MS.milliseconds)
            updateUiState { it.copy(showSkipButton = false) }
        }
    }

    private fun autoSkipSegment(segment: AfinitySegment, positionMs: Long, durationMs: Long) {
        val speed = _uiState.value.playbackSpeed.takeIf { it > 0f } ?: 1f
        val remainingMs = segment.endTicks - positionMs - AUTO_SKIP_END_MARGIN_MS
        val countdownMs = minOf(SKIP_BUTTON_TIMEOUT_MS, (remainingMs / speed).toLong())

        if (durationMs < SKIP_BUTTON_MIN_DURATION_MS || countdownMs <= 0L) {
            handlePlayerEvent(PlayerEvent.SkipSegment(segment, undoPositionMs = positionMs))
            return
        }

        clearUndoSkip()
        updateUiState {
            it.copy(
                currentSegment = segment,
                skipButtonText = getSkipButtonText(segment, SkipMode.AUTO_SKIP),
                skipCountdownMs = countdownMs,
                skipPromptIsAuto = true,
                showSkipButton = true,
            )
        }
        skipButtonHideJob = viewModelScope.launch {
            delay(countdownMs.milliseconds)
            handlePlayerEvent(PlayerEvent.SkipSegment(segment))
        }
    }

    private fun cancelAutoSkip() {
        skipButtonHideJob?.cancel()
        updateUiState { state ->
            state.copy(
                showSkipButton = false,
                skipPromptIsAuto = false,
                skipButtonText =
                    state.currentSegment?.let { getSkipButtonText(it, SkipMode.BUTTON) }
                        ?: state.skipButtonText,
            )
        }
    }

    private fun offerUndoSkip(positionMs: Long) {
        undoSkipHideJob?.cancel()
        updateUiState { it.copy(undoSkipPositionMs = positionMs) }
        undoSkipHideJob = viewModelScope.launch {
            delay(UNDO_SKIP_TIMEOUT_MS.milliseconds)
            updateUiState { it.copy(undoSkipPositionMs = null) }
        }
    }

    private fun clearUndoSkip() {
        undoSkipHideJob?.cancel()
        if (_uiState.value.undoSkipPositionMs != null) {
            updateUiState { it.copy(undoSkipPositionMs = null) }
        }
    }

    private fun undoSkip() {
        val positionMs = _uiState.value.undoSkipPositionMs ?: return
        clearUndoSkip()
        executeSegmentSeek(positionMs)
    }

    private fun getSkipButtonText(segment: AfinitySegment, skipMode: SkipMode): String {
        val autoSkip = skipMode == SkipMode.AUTO_SKIP
        val resId =
            when (segment.type) {
                AfinitySegmentType.INTRO ->
                    if (autoSkip) R.string.skipping_intro else R.string.skip_intro
                AfinitySegmentType.OUTRO ->
                    if (autoSkip) R.string.skipping_outro else R.string.skip_outro
                AfinitySegmentType.RECAP ->
                    if (autoSkip) R.string.skipping_recap else R.string.skip_recap
                AfinitySegmentType.PREVIEW ->
                    if (autoSkip) R.string.skipping_preview else R.string.skip_preview
                AfinitySegmentType.COMMERCIAL ->
                    if (autoSkip) R.string.skipping_commercial else R.string.skip_commercial
                AfinitySegmentType.UNKNOWN ->
                    if (autoSkip) R.string.skipping_generic else R.string.skip_generic
            }
        return context.getString(resId)
    }

    fun initializePlaylistAndPlay(
        item: AfinityItem,
        mediaSourceId: String,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
        startPositionMs: Long,
        seasonId: UUID? = null,
        shuffle: Boolean = false,
        playlistId: UUID? = null,
        collectionId: UUID? = null,
        attachToCast: Boolean = false,
        explicitStart: Boolean = false,
    ) {
        logStartPhase("start requested")
        pickedAudio = null
        pickedSubtitle = null
        attachToCastItemId = if (attachToCast) item.id else null
        queueInitJob?.cancel()
        queueInitJob = null
        val startToken = ++playStartGeneration

        val targetSource =
            item.sources.firstOrNull { it.id == mediaSourceId } ?: item.sources.firstOrNull()
        val videoStream =
            targetSource?.mediaStreams?.firstOrNull { it.type == MediaStreamType.VIDEO }

        if (videoStream != null) {
            val w = videoStream.width
            val h = videoStream.height
            if (w != null && h != null && w > 0 && h > 0) {
                isVideoPortrait = h > w
                if (!isOrientationOverridden) {
                    updateUiState {
                        it.copy(resolvedOrientation = computeOrientation(isVideoPortrait))
                    }
                }
            }
        } else {
            if (!isOrientationOverridden) {
                isVideoPortrait = false
                updateUiState {
                    it.copy(resolvedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
                }
            }
        }
        if (targetSource?.type == AfinitySourceType.LOCAL && !shuffle) {
            pendingMainItemOptions = null
            updateUiState { it.copy(isPlayingIntro = false) }
            suppressNextControlShow = false
            queueInitJob = viewModelScope.launch {
                playlistManager.initializePlaylist(
                    item,
                    seasonId,
                    startPositionMs,
                    playlistId,
                    collectionId,
                    includeIntros = false,
                )
                launch { playlistManager.enrichWithCollectionQueue(item) }
            }
            handlePlayerEvent(
                PlayerEvent.LoadMedia(
                    item = item,
                    mediaSourceId = targetSource.id,
                    audioStreamIndex = audioStreamIndex,
                    subtitleStreamIndex = subtitleStreamIndex,
                    startPositionMs = startPositionMs,
                ),
            )
            return
        }

        viewModelScope.launch {
            val startMs =
                if (explicitStart || shuffle || attachToCast) startPositionMs
                else versionStartPositionMs(item, mediaSourceId, startPositionMs)
            val plainStart = playlistId == null && collectionId == null && !shuffle
            if (plainStart) {
                val needsEpisodeQueue = playlistManager.initializeProvisionalPlaylist(item, startMs)
                if (
                    needsEpisodeQueue && item is AfinityEpisode && startToken == playStartGeneration
                ) {
                    queueInitJob = viewModelScope.launch {
                        playlistManager.completeEpisodeQueue(item, seasonId)
                    }
                }
            } else {
                playlistManager.initializePlaylist(
                    item,
                    seasonId,
                    startMs,
                    playlistId,
                    collectionId,
                )
                if (shuffle) {
                    playlistManager.shuffleQueue()
                }
            }
            if (startToken != playStartGeneration) return@launch
            val firstItem = playlistManager.getCurrentItem() ?: item
            val queueState = playlistManager.playlistState.value
            val isOnIntro = queueState.contentStartIndex > queueState.currentIndex

            if (firstItem.id != item.id && !isOnIntro) {
                pendingMainItemOptions = null
                updateUiState { it.copy(isPlayingIntro = false) }
                Timber.d("Queue reordered, playing queue head: ${firstItem.name}")
                suppressNextControlShow = false
                val head =
                    if (firstItem.sources.isEmpty()) {
                        withContext(Dispatchers.IO) { mediaRepository.getItemById(firstItem.id) }
                            ?: firstItem
                    } else {
                        firstItem
                    }
                if (startToken != playStartGeneration) return@launch
                val headSourceId = head.sources.firstOrNull()?.id ?: ""
                handlePlayerEvent(
                    PlayerEvent.LoadMedia(
                        item = head,
                        mediaSourceId = headSourceId,
                        audioStreamIndex = null,
                        subtitleStreamIndex = null,
                        startPositionMs =
                            versionStartPositionMs(
                                head,
                                headSourceId,
                                firstItem.playbackPositionTicks.coerceAtLeast(0L) /
                                    TICKS_PER_MILLISECOND,
                            ),
                    ),
                )
            } else if (firstItem.id != item.id) {
                pendingMainItemOptions =
                    MainItemPlaybackOptions(
                        itemId = item.id,
                        mediaSourceId = mediaSourceId,
                        audioStreamIndex = audioStreamIndex,
                        subtitleStreamIndex = subtitleStreamIndex,
                        startPositionMs = startMs,
                    )

                updateUiState { it.copy(isPlayingIntro = true) }

                Timber.d("Intro found ${firstItem.name}")
                suppressNextControlShow = true
                handlePlayerEvent(
                    PlayerEvent.LoadMedia(
                        item = firstItem,
                        mediaSourceId = firstItem.sources.firstOrNull()?.id ?: "",
                        audioStreamIndex = null,
                        subtitleStreamIndex = null,
                        startPositionMs = 0L,
                    ),
                )
            } else {
                pendingMainItemOptions = null
                updateUiState { it.copy(isPlayingIntro = false) }
                Timber.d("No intros or resuming, playing item: ${item.name}")
                suppressNextControlShow = false
                handlePlayerEvent(
                    PlayerEvent.LoadMedia(
                        item = item,
                        mediaSourceId = mediaSourceId,
                        audioStreamIndex = audioStreamIndex,
                        subtitleStreamIndex = subtitleStreamIndex,
                        startPositionMs = startMs,
                    ),
                )
            }

            launch { playlistManager.enrichWithCollectionQueue(item) }
        }
    }

    private suspend fun versionStartPositionMs(
        item: AfinityItem,
        mediaSourceId: String,
        fallbackMs: Long,
    ): Long {
        val source = item.sources.firstOrNull { it.id == mediaSourceId } ?: return fallbackMs
        if (source.type != AfinitySourceType.REMOTE || offlineModeManager.isOffline.value) {
            return fallbackMs
        }
        val versionId = mediaSourceId.toUUIDOrNull()?.takeIf { it != item.id } ?: return fallbackMs
        val userData =
            withTimeoutOrNull(VERSION_POSITION_TIMEOUT_MS.milliseconds) {
                userDataRepository.getUserData(versionId)
            } ?: return fallbackMs
        return userData.playbackPositionTicks.coerceAtLeast(0L) / TICKS_PER_MILLISECOND
    }

    fun clearPlaylist() {
        playlistManager.clearQueue()
    }

    /**
     * Given a list of [candidates] (sources of the next episode), returns the one that best matches
     * [reference] (the source currently playing). Matching priority:
     * 1. Exact name match (case-insensitive) — most reliable when Merge Versions plugin is used, as
     *    it propagates the folder/file name as the source name (e.g. "1080p BluRay").
     * 2. Resolution (height) match — catches cases where names differ slightly.
     * 3. First candidate — default fallback.
     */
    fun findBestMatchingSource(
        reference: AfinitySource?,
        candidates: List<AfinitySource>,
    ): AfinitySource? {
        if (candidates.isEmpty()) return null
        if (reference == null) return candidates.first()

        // 1. Name match
        val refName = reference.name.trim().lowercase()
        if (refName.isNotBlank() && refName != "default") {
            candidates
                .firstOrNull { it.name.trim().lowercase() == refName }
                ?.let {
                    return it
                }
        }

        // 2. Resolution match (height)
        val refHeight = reference.height
        if (refHeight != null && refHeight > 0) {
            candidates
                .firstOrNull { it.height == refHeight }
                ?.let {
                    return it
                }
        }

        // 3. Fallback
        return candidates.first()
    }

    private fun toggleControls() {
        val shouldShow = !_uiState.value.showControls
        if (shouldShow) {
            showControls()
        } else {
            hideControls()
        }
    }

    fun onSingleTap() {
        handlePlayerEvent(PlayerEvent.ToggleControls)
    }

    fun onLongPress(xFraction: Float) {
        if (mpvPlayerOrNull()?.sendLongPressKeypress() == true) return

        val chapters = _uiState.value.chapters
        if (chapterSkipGestureEnabled && chapters.isNotEmpty()) {
            when {
                xFraction < 0.25f -> {
                    seekToPreviousChapter()
                    return
                }
                xFraction > 0.75f -> {
                    seekToNextChapter()
                    return
                }
            }
        }
        if (holdSpeedGestureEnabled) onLongPressStart()
    }

    fun onLongPressStart() {
        if (_uiState.value.isLiveChannel || _uiState.value.isAudioPassthrough) return
        val currentSpeed = _uiState.value.playbackSpeed
        if (currentSpeed < 2.0f) {
            speedBeforeLongPress = currentSpeed
            handlePlayerEvent(PlayerEvent.SetPlaybackSpeed(2.0f))
            updateUiState { it.copy(isSpeedingUp = true) }
        }
    }

    private fun seekToPreviousChapter() {
        val chapters = _uiState.value.chapters
        if (chapters.isEmpty()) return
        val currentPos = player.currentPosition
        val currentChapterIndex = chapters.indexOfLast { it.startPosition <= currentPos }
        if (currentChapterIndex == -1) return
        val currentChapter = chapters[currentChapterIndex]
        val targetPosition =
            if (currentPos - currentChapter.startPosition > 3000) {
                currentChapter.startPosition
            } else if (currentChapterIndex > 0) {
                chapters[currentChapterIndex - 1].startPosition
            } else {
                0L
            }
        handlePlayerEvent(PlayerEvent.Seek(targetPosition))
    }

    private fun seekToNextChapter() {
        val chapters = _uiState.value.chapters
        if (chapters.isEmpty()) return
        val currentPos = player.currentPosition
        val nextChapter = chapters.find { it.startPosition > currentPos + 1000 }
        if (nextChapter != null) {
            handlePlayerEvent(PlayerEvent.Seek(nextChapter.startPosition))
        } else {
            onNextEpisode()
        }
    }

    fun onLongPressEnd() {
        speedBeforeLongPress?.let { savedSpeed ->
            handlePlayerEvent(PlayerEvent.SetPlaybackSpeed(savedSpeed))
            speedBeforeLongPress = null
            updateUiState { it.copy(isSpeedingUp = false) }
        }
    }

    fun onDoubleTapSeek(isForward: Boolean, xFraction: Float): SeekStep? {
        if (sendMpvGestureKeypress(xFraction)) return null
        val state = _uiState.value
        if (state.isLiveChannel) return null

        val step = if (isForward) state.seekForwardStep else state.seekBackStep
        handlePlayerEvent(PlayerEvent.SeekRelative(if (isForward) step.millis else -step.millis))
        return step
    }

    private fun mpvPlayerOrNull(): MPVPlayer? =
        (if (::player.isInitialized) player else null) as? MPVPlayer

    private fun sendMpvGestureKeypress(xFraction: Float): Boolean {
        val mpvPlayer = mpvPlayerOrNull() ?: return false

        val zone =
            when {
                xFraction < 1f / 3f -> -1
                xFraction > 2f / 3f -> 1
                else -> 0
            }
        return mpvPlayer.sendGestureKeypress(zone)
    }

    private fun onLockToggle() {
        updateUiState { it.copy(isControlsLocked = !it.isControlsLocked) }
    }

    fun onNewPlaybackRequest() {
        reportCurrentItemStopped()
    }

    fun onLiveChannelChange() {
        if (!::player.isInitialized) return
        if (!isChangingLiveChannel) reportCurrentItemStopped()
        isChangingLiveChannel = true
        if (player is ExoPlayer) player.stop() else player.pause()
        hideControls()
    }

    fun onNextEpisode() {
        reportCurrentItemStopped()
        viewModelScope.launch {
            awaitQueue(needed = !playlistManager.hasNext())
            playlistManager.getNextItem()?.let { nextItem ->
                playQueueItem(nextItem)
                playlistManager.next()
            }
        }
    }

    fun onPreviousEpisode() {
        reportCurrentItemStopped()
        viewModelScope.launch {
            awaitQueue(needed = !playlistManager.hasPrevious())
            playlistManager.getPreviousItem()?.let { prevItem ->
                playQueueItem(prevItem)
                playlistManager.previous()
            }
        }
    }

    fun jumpToEpisode(episodeId: UUID) {
        reportCurrentItemStopped()
        viewModelScope.launch {
            awaitQueue(needed = true)
            playlistManager.jumpToItem(episodeId)?.let { targetItem -> playQueueItem(targetItem) }
        }
    }

    private suspend fun playQueueItem(item: AfinityItem) {
        val fullItem =
            if (item.sources.isEmpty()) {
                val fetched = withContext(Dispatchers.IO) { mediaRepository.getItemById(item.id) }
                if (fetched == null) {
                    Timber.w("Could not fetch queue item ${item.id} before playback")
                    lastLoadAttempt = LoadAttempt(item, "", null, null, 0L)
                    lastLiveAttempt = null
                    retryResumesCurrentItem = false
                    showPlaybackError(
                        message = context.getString(R.string.player_error_connection),
                        isConnectionError = true,
                    )
                    return
                }
                playlistManager.replaceItem(fetched)
                fetched
            } else {
                item
            }

        suppressNextControlShow = true
        if (pendingMainItemOptions?.itemId == fullItem.id) {
            val options = pendingMainItemOptions!!
            pendingMainItemOptions = null
            updateUiState { it.copy(isPlayingIntro = false, showControls = false) }
            controlsHideJob?.cancel()

            Timber.d("Intro finished, restoring settings: ${fullItem.name}")
            handlePlayerEvent(
                PlayerEvent.LoadMedia(
                    item = fullItem,
                    mediaSourceId = options.mediaSourceId,
                    audioStreamIndex = options.audioStreamIndex,
                    subtitleStreamIndex = options.subtitleStreamIndex,
                    startPositionMs = options.startPositionMs,
                ),
            )
            viewModelScope.launch { playlistManager.enrichWithCollectionQueue(fullItem) }
            return
        }

        val isStillIntro = pendingMainItemOptions != null
        updateUiState { it.copy(isPlayingIntro = isStillIntro) }

        val currentSourceId = _uiState.value.currentMediaSourceId
        val currentSource =
            _uiState.value.currentItem?.sources?.firstOrNull { it.id == currentSourceId }

        val localSource =
            fullItem.sources.firstOrNull {
                it.type == AfinitySourceType.LOCAL && !it.path.endsWith(".download")
            }
        val bestMatch =
            localSource
                ?: findBestMatchingSource(reference = currentSource, candidates = fullItem.sources)
        val nextSource = bestMatch ?: fullItem.sources.firstOrNull()
        val mediaSourceId = nextSource?.id ?: ""
        val nextStreams = nextSource?.mediaStreams.orEmpty()
        val carriedAudio = pickedAudio?.let { pick ->
            TrackCarryOver.matchAudio(
                pick,
                nextStreams.filter { it.type == MediaStreamType.AUDIO },
            )
        }
        val carriedSubtitle =
            carriedSubtitleIndex(
                fullItem,
                nextStreams.filter { it.type == MediaStreamType.SUBTITLE },
            )

        handlePlayerEvent(
            PlayerEvent.LoadMedia(
                item = fullItem,
                mediaSourceId = mediaSourceId,
                audioStreamIndex = carriedAudio,
                subtitleStreamIndex = carriedSubtitle,
                startPositionMs = 0L,
            ),
        )
    }

    private var brightnessHideJob: Job? = null

    fun onScreenBrightnessGesture(value: Float, isAbsolute: Boolean = false) {
        val newBrightness =
            if (isAbsolute) {
                value.coerceIn(0.0f, 1.0f)
            } else {
                (currentBrightness() + value * gestureConfig.brightnessStepSize).coerceIn(
                    0.0f,
                    1.0f,
                )
            }

        updateUiState { it.copy(showBrightnessIndicator = true, brightnessLevel = newBrightness) }

        brightnessHideJob?.cancel()
        brightnessHideJob = viewModelScope.launch {
            delay(2.seconds)
            updateUiState { it.copy(showBrightnessIndicator = false) }
        }
    }

    private var volumeHideJob: Job? = null

    fun updateTrickplayPreview(targetTime: Long) {
        val duration = uiState.value.duration
        if (duration <= 0) return
        val safeTime = targetTime.coerceIn(0L, duration)
        handlePlayerEvent(PlayerEvent.OnSeekBarValueChange(safeTime))
    }

    private fun getInternalVolume(): Float {
        return when (val currentPlayer = player) {
            is ExoPlayer -> currentPlayer.volume
            is MPVPlayer -> currentPlayer.volume
            else -> 1f
        }
    }

    private fun setInternalVolume(volume: Float) {
        val clampedVolume = volume.coerceIn(0f, 1f)
        when (val currentPlayer = player) {
            is ExoPlayer -> currentPlayer.volume = clampedVolume
            is MPVPlayer -> currentPlayer.volume = clampedVolume
        }
    }

    private fun executeSegmentSeek(targetPositionMs: Long) {
        viewModelScope.launch {
            val originalVolume = getInternalVolume()
            val fadeDurationMs = 150L
            val steps = 10
            val stepDelay = fadeDurationMs / steps

            for (i in steps downTo 0) {
                val progress = i.toFloat() / steps
                setInternalVolume(originalVolume * progress)
                delay(stepDelay.milliseconds)
            }

            player.seekTo(targetPositionMs)

            delay(50.milliseconds)

            for (i in 1..steps) {
                val progress = i.toFloat() / steps
                setInternalVolume(originalVolume * progress)
                delay(stepDelay.milliseconds)
            }

            setInternalVolume(originalVolume)
        }
    }

    private var playStatus = false

    fun onResume() {
        if (_uiState.value.sleepTimerExpired) return
        if (!_uiState.value.isCasting && playStatus) {
            player.play()
        }
    }

    fun onPause() {
        if (isPlayerCreated && !_uiState.value.isCasting) {
            playStatus = player.isPlaying || isPausedForFocusLoss()
            player.pause()
        }
        onLongPressEnd()
    }

    private fun isPausedForFocusLoss(): Boolean =
        when (val current = player) {
            is MPVPlayer -> current.isPausedForFocusLoss
            else ->
                current.playWhenReady &&
                    current.playbackSuppressionReason ==
                        Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS
        }

    fun stopPlayback() {
        if (hasStoppedPlayback) return
        if (!::player.isInitialized) return
        hasStoppedPlayback = true
        stopProgressReporting()

        val finalPosition = castOrLocalPositionMs()
        val item = currentItem

        if (item != null) {
            if (!_uiState.value.isPlayingIntro && item.id == startedItemId) {
                playbackStateManager.notifyPlaybackStopped(
                    itemId = item.id,
                    positionMs = finalPosition,
                    runtimeTicks = currentItemRuntimeTicks(item),
                )
            }
        } else {
            Timber.w("stopPlayback called but currentItem is null")
        }
    }

    private fun updateUiState(update: (PlayerUiState) -> PlayerUiState) {
        _uiState.update(update)
    }

    fun showControls() {
        updateUiState { it.copy(showControls = true) }
        startControlsAutoHide()
    }

    fun hideControls() {
        updateUiState { it.copy(showControls = false) }
        controlsHideJob?.cancel()
    }

    fun keepControlsVisible() {
        if (uiState.value.showControls) startControlsAutoHide()
    }

    private fun startControlsAutoHide() {
        controlsHideJob?.cancel()
        controlsHideJob = viewModelScope.launch {
            delay(3.seconds)
            if (uiState.value.isPlaying && uiState.value.showControls && !uiState.value.isSeeking) {
                hideControls()
            } else if (uiState.value.isSeeking) {
                startControlsAutoHide()
            }
        }
    }

    private fun reportCurrentItemStopped(isEnded: Boolean = false) {
        val item = currentItem ?: return
        if (_uiState.value.isPlayingIntro) return
        if (item.id != startedItemId) return

        val position =
            if (isEnded && player.duration > 0) player.duration else castOrLocalPositionMs()

        playbackStateManager.notifyPlaybackStopped(
            itemId = item.id,
            positionMs = position,
            runtimeTicks = currentItemRuntimeTicks(item),
            isEnded = isEnded && !_uiState.value.isLiveChannel,
        )
    }

    private fun castOrLocalPositionMs(): Long {
        val castState = castManager.castState.value
        return if (_uiState.value.isCasting && castState.currentItemId != null) {
            castState.currentPosition
        } else {
            localPositionMs()
        }
    }

    private fun currentItemRuntimeTicks(item: AfinityItem): Long {
        if (_uiState.value.isLiveChannel) return 0L
        val playerDuration = if (::player.isInitialized) player.duration else 0L
        return if (playerDuration > 0) playerDuration * 10000
        else item.runtimeTicksFor(_uiState.value.currentMediaSourceId)
    }

    private fun sleepTimerEndOfItemRemainingMs(): Long {
        if (!::player.isInitialized) return 0L
        val duration = player.duration
        if (duration <= 0L) return 0L
        val position = player.currentPosition.coerceAtLeast(0L)
        val speed = _uiState.value.playbackSpeed.coerceAtLeast(0.1f)
        return ((duration - position).coerceAtLeast(0L) / speed).toLong()
    }

    private fun setSleepTimer(mode: SleepTimerMode) {
        clearSleepTimerState()

        val remaining =
            when (mode) {
                is SleepTimerMode.Duration -> mode.minutes * 60_000L
                is SleepTimerMode.EndOfItem -> sleepTimerEndOfItemRemainingMs()
            }
        if (remaining <= 0L) return

        sleepTimerDeadlineMs = System.currentTimeMillis() + remaining
        videoSleepTimer.arm(mode, sleepTimerDeadlineMs)
        updateUiState { it.copy(sleepTimerMode = mode, sleepTimerRemainingMs = remaining) }
        startSleepTimerTicker()
    }

    private fun restoreSleepTimer() {
        if (_uiState.value.sleepTimerMode != null) return
        val armed = videoSleepTimer.armed ?: return
        val remaining =
            when (armed.mode) {
                is SleepTimerMode.Duration -> armed.deadlineMs - System.currentTimeMillis()
                is SleepTimerMode.EndOfItem -> 0L
            }
        if (armed.mode is SleepTimerMode.Duration && remaining <= 0L) {
            videoSleepTimer.clear()
            return
        }
        sleepTimerDeadlineMs = armed.deadlineMs
        updateUiState { it.copy(sleepTimerMode = armed.mode, sleepTimerRemainingMs = remaining) }
        startSleepTimerTicker()
    }

    private fun startSleepTimerTicker() {
        sleepTimerJob?.cancel()
        sleepTimerJob = viewModelScope.launch {
            while (true) {
                val mode = _uiState.value.sleepTimerMode ?: break
                val remaining =
                    when (mode) {
                        is SleepTimerMode.EndOfItem -> sleepTimerEndOfItemRemainingMs()
                        is SleepTimerMode.Duration ->
                            (sleepTimerDeadlineMs - System.currentTimeMillis()).coerceAtLeast(0L)
                    }

                updateUiState {
                    it.copy(
                        sleepTimerRemainingMs = remaining,
                        showSleepTimerExtendPrompt =
                            remaining in 1L..SLEEP_TIMER_PROMPT_THRESHOLD_MS,
                    )
                }

                if (remaining <= 0L && mode is SleepTimerMode.Duration) {
                    onSleepTimerExpired()
                    break
                }
                delay(1.seconds)
            }
        }
    }

    private fun extendSleepTimer() {
        val state = _uiState.value
        if (state.sleepTimerMode == null || state.sleepTimerExpired) return

        val remaining =
            state.sleepTimerRemainingMs.coerceAtLeast(0L) + SLEEP_TIMER_EXTEND_MINUTES * 60_000L
        sleepTimerDeadlineMs = System.currentTimeMillis() + remaining
        val extendedMode = SleepTimerMode.Duration((remaining / 60_000L).toInt())
        videoSleepTimer.arm(extendedMode, sleepTimerDeadlineMs)
        updateUiState {
            it.copy(
                sleepTimerMode = extendedMode,
                sleepTimerRemainingMs = remaining,
                showSleepTimerExtendPrompt = false,
            )
        }
        startSleepTimerTicker()
    }

    private fun onSleepTimerExpired() {
        if (_uiState.value.sleepTimerExpired) return

        videoSleepTimer.clear()
        sleepTimerJob?.cancel()
        sleepTimerJob = null

        updateUiState {
            it.copy(
                sleepTimerExpired = true,
                sleepTimerRemainingMs = 0L,
                showSleepTimerExtendPrompt = false,
                sleepTimerCloseInSeconds = SLEEP_TIMER_GRACE_SECONDS,
            )
        }
        hideControls()

        sleepTimerFadeJob?.cancel()
        sleepTimerFadeJob = viewModelScope.launch {
            if (::player.isInitialized && player.isPlaying) {
                val originalVolume = getInternalVolume()
                volumeBeforeSleepFade = originalVolume
                for (step in SLEEP_TIMER_FADE_STEPS downTo 0) {
                    setInternalVolume(originalVolume * (step.toFloat() / SLEEP_TIMER_FADE_STEPS))
                    delay((SLEEP_TIMER_FADE_MS / SLEEP_TIMER_FADE_STEPS).milliseconds)
                }
                player.pause()
                restoreVolumeAfterSleepFade()
            }
            startSleepTimerCloseCountdown()
        }
    }

    private fun startSleepTimerCloseCountdown() {
        sleepTimerCloseJob?.cancel()
        sleepTimerCloseJob = viewModelScope.launch {
            var remaining = SLEEP_TIMER_GRACE_SECONDS
            while (remaining > 0) {
                updateUiState { it.copy(sleepTimerCloseInSeconds = remaining) }
                delay(1.seconds)
                remaining--
            }
            updateUiState { it.copy(sleepTimerCloseInSeconds = 0) }
            Timber.d("Sleep timer grace period elapsed, closing player")
            _closePlayerEvent.tryEmit(Unit)
        }
    }

    private fun resumeFromSleepTimer() {
        val stopPoint =
            sleepTimerStopPoint
                ?: SleepTimerStopPoint.ITEM_END.takeIf {
                    ::player.isInitialized && player.playbackState == Player.STATE_ENDED
                }
        clearSleepTimerState()

        if (!::player.isInitialized) return
        when (stopPoint) {
            SleepTimerStopPoint.ITEM_END ->
                viewModelScope.launch {
                    val nextItem =
                        if (playlistManager.canAutoAdvance()) playlistManager.next() else null
                    if (nextItem != null) {
                        playQueueItem(nextItem)
                    } else {
                        _closePlayerEvent.tryEmit(Unit)
                    }
                }

            SleepTimerStopPoint.OUTRO ->
                if (playlistManager.canAutoAdvance() && playlistManager.getNextItem() != null) {
                    playlistManager.markCurrentItemAsPlayed()
                    onNextEpisode()
                } else {
                    player.play()
                }

            null -> player.play()
        }
        showControls()
    }

    private fun restoreVolumeAfterSleepFade() {
        volumeBeforeSleepFade?.let { setInternalVolume(it) }
        volumeBeforeSleepFade = null
    }

    private fun clearSleepTimerState() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerFadeJob?.cancel()
        sleepTimerFadeJob = null
        sleepTimerCloseJob?.cancel()
        sleepTimerCloseJob = null
        sleepTimerDeadlineMs = 0L
        sleepTimerStopPoint = null
        videoSleepTimer.clear()
        restoreVolumeAfterSleepFade()

        updateUiState {
            it.copy(
                sleepTimerMode = null,
                sleepTimerRemainingMs = 0L,
                sleepTimerExpired = false,
                sleepTimerCloseInSeconds = 0,
                showSleepTimerExtendPrompt = false,
            )
        }
    }

    override fun onCleared() {
        videoPlayerPresence.closed()
        castManager.videoRemoteAttached = false
        val castState = castManager.castState.value
        if (!(castState.isConnected && castState.currentItem != null)) clearPlaylist()
        stopPlayback()

        stopProgressReporting()
        segmentCheckingJob?.cancel()
        skipButtonHideJob?.cancel()
        undoSkipHideJob?.cancel()
        controlsHideJob?.cancel()
        statsPollingJob?.cancel()
        sleepTimerJob?.cancel()
        sleepTimerFadeJob?.cancel()
        sleepTimerCloseJob?.cancel()
        videoMediaSession?.release()
        videoMediaSession = null
        frameRateMatcher?.detach()
        frameRateMatcher = null
        mpvPassthroughRoute?.stop()
        mpvPassthroughRoute = null
        if (::player.isInitialized) {
            player.removeListener(this)
            player.release()
        }
        assHandler?.release()
        assHandler = null
        trickplayLoader.release()
    }

    fun onPipModeChanged(isInPictureInPictureMode: Boolean) {
        _uiState.update { it.copy(isInPictureInPictureMode = isInPictureInPictureMode) }

        if (isInPictureInPictureMode) {
            hideControls()
        } else {
            showControls()
        }
    }

    fun enterPictureInPicture() {
        enterPictureInPicture?.invoke()
    }

    data class PlaybackProgress(val currentPosition: Long = 0L, val bufferedPosition: Long = 0L)

    data class PlayerUiState(
        val isPlayerReady: Boolean = false,
        val isPlaying: Boolean = false,
        val isPaused: Boolean = false,
        val isBuffering: Boolean = false,
        val playWhenReady: Boolean = false,
        val isLoading: Boolean = false,
        val duration: Long = 0L,
        val showControls: Boolean = false,
        val isFullscreen: Boolean = false,
        val isControlsLocked: Boolean = false,
        val currentSegment: AfinitySegment? = null,
        val isSeekPreviewActive: Boolean = false,
        val seekPreviewPosition: Long = 0L,
        val playbackSpeed: Float = 1f,
        val isAudioPassthrough: Boolean = false,
        val sideLoadedSubtitleUris: Map<Int, String> = emptyMap(),
        val localSubtitleTracks: Map<Int, LocalSubtitleTrack> = emptyMap(),
        val audioStreamIndex: Int? = null,
        val subtitleStreamIndex: Int? = null,
        val subtitleUserSelected: Boolean = false,
        val playMethod: PlayMethod? = null,
        val transcodeReasons: List<TranscodeReason> = emptyList(),
        val burnedInSubtitleIndex: Int? = null,
        val clientRenderedSubtitles: Set<Int> = emptySet(),
        val videoQuality: VideoQuality = VideoQuality.ORIGINAL,
        val availableQualities: List<VideoQuality> = emptyList(),
        val isQualityLocked: Boolean = false,
        val outputVideoWidth: Int = 0,
        val outputVideoHeight: Int = 0,
        val isPlayingInHdr: Boolean = false,
        val showBuffering: Boolean = false,
        val showError: Boolean = false,
        val canPlayAnywayWithTranscoding: Boolean = false,
        val errorMessage: String? = null,
        val brightnessLevel: Float = -1.0f,
        val showTrickplayPreview: Boolean = false,
        val trickplayPreviewImage: ImageBitmap? = null,
        val trickplayPreviewPosition: Long = 0L,
        val chapters: List<AfinityChapter> = emptyList(),
        val imageBase: String = "",
        val currentItem: AfinityItem? = null,
        val showSkipButton: Boolean = false,
        val skipButtonText: String = "Skip",
        val skipCountdownMs: Long = 8000L,
        val skipPromptIsAuto: Boolean = false,
        val undoSkipPositionMs: Long? = null,
        val showBrightnessIndicator: Boolean = false,
        val showVolumeIndicator: Boolean = false,
        val volumeLevel: Int = 50,
        val remoteMessage: RemoteMessage? = null,
        val isSeeking: Boolean = false,
        val seekPosition: Long = 0L,
        val dragStartPosition: Long = 0L,
        val showRemainingTime: Boolean = false,
        val isInPictureInPictureMode: Boolean = false,
        val pipBackgroundPlay: Boolean = true,
        val pipGestureEnabled: Boolean = false,
        val isControlsVisible: Boolean = true,
        val videoZoomMode: VideoZoomMode = VideoZoomMode.FIT,
        val mpvHdrOutput: Boolean = true,
        val videoAspectRatio: Float = 0f,
        val mdbRatings: List<MdbListRating> = emptyList(),
        val omdbAwards: String? = null,
        val resolvedOrientation: Int = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
        val logoAutoHide: Boolean = false,
        val swapGestureIndicators: Boolean = false,
        val seekGestureEnabled: Boolean = true,
        val brightnessGestureEnabled: Boolean = true,
        val volumeGestureEnabled: Boolean = true,
        val pauseScreenEnabled: Boolean = false,
        val pauseScreenDelaySeconds: Int = 0,
        val seekBackStep: SeekStep = SeekStep.defaultBack,
        val seekForwardStep: SeekStep = SeekStep.defaultForward,
        val isLiveChannel: Boolean = false,
        val isCasting: Boolean = false,
        val showCastChooser: Boolean = false,
        val isSpeedingUp: Boolean = false,
        // Version picker
        val availableSources: List<AfinitySource> = emptyList(),
        val currentMediaSourceId: String? = null,
        val showVersionPicker: Boolean = false,
        val isPlayingIntro: Boolean = false,
        val showPlaybackStats: Boolean = false,
        val playbackStats: PlaybackStats = PlaybackStats(),
        val sleepTimerMode: SleepTimerMode? = null,
        val sleepTimerRemainingMs: Long = 0L,
        val sleepTimerExpired: Boolean = false,
        val sleepTimerCloseInSeconds: Int = 0,
        val showSleepTimerExtendPrompt: Boolean = false,
    ) {
        val isSleepTimerArmed: Boolean
            get() = sleepTimerMode != null && !sleepTimerExpired
    }

    data class MainItemPlaybackOptions(
        val itemId: UUID,
        val mediaSourceId: String,
        val audioStreamIndex: Int?,
        val subtitleStreamIndex: Int?,
        val startPositionMs: Long,
    )

    private data class LoadAttempt(
        val item: AfinityItem,
        val mediaSourceId: String,
        val audioStreamIndex: Int?,
        val subtitleStreamIndex: Int?,
        val startPositionMs: Long,
    )

    private companion object {
        const val SERVER_STATS_INTERVAL_TICKS = 5
        const val SLEEP_TIMER_GRACE_SECONDS = 60
        const val SLEEP_TIMER_FADE_MS = 5_000L
        const val SLEEP_TIMER_FADE_STEPS = 20
        const val AUTO_RETRY_SETTLE_MS = 2_000L
        const val CONNECTION_RETRY_CHECKS = 5
        const val RECENT_NETWORK_CHANGE_MS = 30_000L
        const val STREAM_TIMEOUT_MS = 8_000L
        const val LIVE_STREAM_TIMEOUT_MS = 15_000L
        const val SERVER_PING_TIMEOUT_MS = 2_000L
        const val FAILURE_REASON_TIMEOUT_MS = 5_000L
        const val FAILURE_LOG_WINDOW_MINUTES = 5L
    }
}

private enum class SleepTimerStopPoint {
    ITEM_END,
    OUTRO,
}

private data class MpvPrefsSnapshot(
    val hwDec: String,
    val videoOutput: String,
    val audioOutput: String,
    val subtitlePrefs: SubtitlePreferences,
    val preferredAudioLanguage: String,
)
