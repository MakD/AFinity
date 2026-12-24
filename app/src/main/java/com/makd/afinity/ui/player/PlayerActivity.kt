package com.makd.afinity.ui.player

import android.app.AppOpsManager
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.util.Rational
import android.view.InputDevice
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.player.PlayerEvent
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.navigation.LocalShowAwards
import com.makd.afinity.navigation.LocalShowChapters
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.player.theme.ThemeMusicPlayer
import com.makd.afinity.ui.components.LocalOriginalImages
import com.makd.afinity.ui.theme.AFinityTheme
import com.makd.afinity.ui.tv.player.TvChannelBanner
import com.makd.afinity.ui.tv.player.TvChannelSwitchViewModel
import com.makd.afinity.ui.utils.isTelevision
import dagger.hilt.android.AndroidEntryPoint
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.launch
import timber.log.Timber

@UnstableApi
@AndroidEntryPoint
class PlayerActivity : AppCompatActivity() {

    private val viewModel: PlayerViewModel by viewModels()

    // Same activity-scoped instance PlayerScreen gets from hiltViewModel().
    private val syncPlayViewModel: SyncPlayViewModel by viewModels()

    @Inject lateinit var preferencesRepository: PreferencesRepository

    @Inject lateinit var themeMusicPlayer: ThemeMusicPlayer

    private var wasPip: Boolean = false

    private var playbackRequest by mutableStateOf<PlaybackRequest?>(null)

    private val audioManager by lazy { getSystemService(AudioManager::class.java) }

    private var volumeStepBeforeMute = 1

    private var playerUiHasFocus = false

    private val onTelevision by lazy { isTelevision() }

    private val tvRemote by lazy {
        PlayerTvRemote(
            viewModel = viewModel,
            scope = lifecycleScope,
            isInWatchParty = { syncPlayViewModel.syncPlayState.value.isInGroup },
        )
    }

    private val channelSwitch: TvChannelSwitchViewModel by viewModels()

    private val consumedDownKeyCodes = mutableSetOf<Int>()

    // Devices that pressed a letter or Space in this player. Some TV remotes report themselves
    // as full keyboards (and have digit keys), so typingGatedKeys only become shortcuts on a
    // device that has typed.
    private val typingDeviceIds = mutableSetOf<Int>()

    private val arrowKeys =
        setOf(
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
        )

    private val typingGatedKeys =
        arrowKeys +
            (KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9) +
            (KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9) +
            setOf(KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.KEYCODE_MOVE_END)

    private val repeatableVolumeKeys = setOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN)

    private val repeatableSeekKeys =
        setOf(
            KeyEvent.KEYCODE_J,
            KeyEvent.KEYCODE_L,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
        )

    companion object {
        private const val ACTION_PLAY_PAUSE = "com.makd.afinity.action.PLAY_PAUSE"
        private const val ACTION_SEEK_BACK = "com.makd.afinity.action.SEEK_BACK"
        private const val ACTION_SEEK_FORWARD = "com.makd.afinity.action.SEEK_FORWARD"
        private const val REQUEST_PLAY_PAUSE = 1001
        private const val REQUEST_SEEK_BACK = 1002
        private const val REQUEST_SEEK_FORWARD = 1003
        private const val KEY_CALLER_ORIENTATION = "callerOrientation"
        private const val CHANNEL_KEY_REPEATS_PER_STEP = 4
    }

    private var callerOrientation = Configuration.ORIENTATION_UNDEFINED

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_CALLER_ORIENTATION, callerOrientation)
    }

    override fun finish() {
        restoreCallerOrientation()
        super.finish()
    }

    private fun restoreCallerOrientation() {
        if (isInPictureInPictureMode) return
        if (callerOrientation == resources.configuration.orientation) return
        requestedOrientation =
            when (callerOrientation) {
                Configuration.ORIENTATION_PORTRAIT ->
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                Configuration.ORIENTATION_LANDSCAPE ->
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                else -> return
            }
    }

    private val pipReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                Timber.d("PIP Receiver - Action received: ${intent?.action}")
                if (!viewModel.isPlayerCreated) return

                when (intent?.action) {
                    ACTION_PLAY_PAUSE -> {
                        Timber.d("PIP Control: Play/Pause clicked")
                        if (viewModel.player.isPlaying) {
                            viewModel.handlePlayerEvent(PlayerEvent.Pause)
                        } else {
                            viewModel.handlePlayerEvent(PlayerEvent.Play)
                        }
                        if (isInPictureInPictureMode) {
                            setPictureInPictureParams(buildPipParams())
                        }
                    }

                    ACTION_SEEK_BACK ->
                        if (canPipSeek()) {
                            viewModel.handlePlayerEvent(
                                PlayerEvent.SeekRelative(
                                    -viewModel.uiState.value.seekBackStep.millis,
                                ),
                            )
                        }

                    ACTION_SEEK_FORWARD ->
                        if (canPipSeek()) {
                            viewModel.handlePlayerEvent(
                                PlayerEvent.SeekRelative(
                                    viewModel.uiState.value.seekForwardStep.millis,
                                ),
                            )
                        }

                    else -> {
                        Timber.w("PIP Receiver - Unknown action: ${intent?.action}")
                    }
                }
            }
        }

    private val isPipSupported by lazy {
        if (
            onTelevision ||
                !packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            return@lazy false
        }

        val appOps = getSystemService(APP_OPS_SERVICE) as AppOpsManager?
        appOps?.checkOpNoThrow(
            AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
            Process.myUid(),
            packageName,
        ) == AppOpsManager.MODE_ALLOWED
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        callerOrientation =
            savedInstanceState?.getInt(KEY_CALLER_ORIENTATION)
                ?: resources.configuration.orientation
        themeMusicPlayer.stop()

        val filter =
            IntentFilter().apply {
                addAction(ACTION_PLAY_PAUSE)
                addAction(ACTION_SEEK_BACK)
                addAction(ACTION_SEEK_FORWARD)
            }

        try {
            ContextCompat.registerReceiver(
                this,
                pipReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            Timber.d("PIP receiver registered successfully")
        } catch (e: Exception) {
            Timber.e(e, "Failed to register PIP receiver")
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemUI()

        window.colorMode = ActivityInfo.COLOR_MODE_HDR

        val request =
            intent.toPlaybackRequest()
                ?: run {
                    Timber.e("PlayerActivity: No itemId provided")
                    finish()
                    return
                }
        playbackRequest = request

        if (
            savedInstanceState == null &&
                !request.attachToCast &&
                !viewModel.castManager.castState.value.isConnected
        ) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }

        setContent {
            val themeModeFlow = remember { preferencesRepository.getThemeModeFlow() }
            val dynamicColorsFlow = remember { preferencesRepository.getDynamicColorsFlow() }
            val appFontFlow = remember { preferencesRepository.getAppFontFlow() }
            val showRatingsFlow = remember { preferencesRepository.getShowRatingsFlow() }
            val showChaptersFlow = remember { preferencesRepository.getShowChaptersFlow() }
            val showAwardsFlow = remember { preferencesRepository.getShowAwardsFlow() }
            val originalImagesFlow = remember { preferencesRepository.getOriginalImagesFlow() }
            val themeMode by themeModeFlow.collectAsStateWithLifecycle(initialValue = "SYSTEM")
            val dynamicColors by dynamicColorsFlow.collectAsStateWithLifecycle(initialValue = true)
            val appFont by appFontFlow.collectAsStateWithLifecycle(initialValue = "DEFAULT")
            val showRatings by showRatingsFlow.collectAsStateWithLifecycle(initialValue = true)
            val showChapters by showChaptersFlow.collectAsStateWithLifecycle(initialValue = true)
            val showAwards by showAwardsFlow.collectAsStateWithLifecycle(initialValue = true)
            val originalImages by
                originalImagesFlow.collectAsStateWithLifecycle(initialValue = false)

            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                viewModel.enterPictureInPicture = { enterPictureInPicture() }
                viewModel.updatePipParams = {
                    if (isPipSupported && viewModel.isPlayerCreated) {
                        setPictureInPictureParams(buildPipParams())
                    }
                }
            }

            LaunchedEffect(uiState.isPlayerReady, uiState.isPlayingIntro, uiState.isLiveChannel) {
                if (uiState.isPlayerReady && isPipSupported) {
                    setPictureInPictureParams(buildPipParams())
                }
            }

            LaunchedEffect(uiState.resolvedOrientation, uiState.isCasting) {
                when {
                    uiState.isCasting ->
                        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    uiState.resolvedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED ->
                        requestedOrientation = uiState.resolvedOrientation
                }
            }

            AFinityTheme(themeMode = themeMode, dynamicColor = dynamicColors, appFont = appFont) {
                CompositionLocalProvider(
                    LocalShowRatings provides showRatings,
                    LocalShowChapters provides showChapters,
                    LocalShowAwards provides showAwards,
                    LocalOriginalImages provides originalImages,
                ) {
                    playbackRequest?.let { request ->
                        PlayerScreenWrapper(
                            itemId = request.itemId,
                            mediaSourceId = request.mediaSourceId,
                            audioStreamIndex = request.audioStreamIndex,
                            subtitleStreamIndex = request.subtitleStreamIndex,
                            startPositionMs = request.startPositionMs,
                            seasonId = request.seasonId,
                            shuffle = request.shuffle,
                            playlistId = request.playlistId,
                            collectionId = request.collectionId,
                            isLiveChannel = request.isLiveChannel,
                            channelName = request.channelName,
                            liveStreamUrl = request.liveStreamUrl,
                            attachToCast = request.attachToCast,
                            explicitStart = request.explicitStart,
                            onBackPressed = { finish() },
                            modifier =
                                Modifier.fillMaxSize()
                                    .onFocusChanged { playerUiHasFocus = it.hasFocus }
                                    .focusGroup(),
                        )
                        if (onTelevision && request.isLiveChannel) {
                            LiveChannelBanner(controlsVisible = uiState.showControls)
                        }
                    }
                }
            }
        }

        if (onTelevision) {
            if (request.isLiveChannel) channelSwitch.prepare()
            lifecycleScope.launch { channelSwitch.switches.collect { switchLiveChannel(it) } }
        }
    }

    @Composable
    private fun LiveChannelBanner(controlsVisible: Boolean) {
        val banner by channelSwitch.banner.collectAsStateWithLifecycle()
        LaunchedEffect(controlsVisible) { if (controlsVisible) channelSwitch.hideBanner() }
        Box(modifier = Modifier.fillMaxSize()) { TvChannelBanner(state = banner) }
    }

    private fun switchLiveChannel(channel: AfinityChannel) {
        val current = playbackRequest?.takeIf { it.isLiveChannel } ?: return
        if (current.itemId == channel.id) return
        val channelId = channel.id.toString()
        setIntent(
            Intent(intent)
                .putExtra("itemId", channelId)
                .putExtra("mediaSourceId", channelId)
                .putExtra("channelName", channel.name),
        )
        viewModel.onLiveChannelChange()
        playbackRequest =
            current.copy(
                itemId = channel.id,
                mediaSourceId = channelId,
                channelName = channel.name,
            )
    }

    private fun onChannelKey(event: KeyEvent): Boolean {
        val offset =
            when (event.keyCode) {
                KeyEvent.KEYCODE_CHANNEL_UP -> 1
                KeyEvent.KEYCODE_CHANNEL_DOWN -> -1
                else -> return false
            }
        val request = playbackRequest?.takeIf { it.isLiveChannel } ?: return false
        if (
            event.action == KeyEvent.ACTION_DOWN &&
                !viewModel.isOverlayPanelOpen &&
                event.repeatCount % CHANNEL_KEY_REPEATS_PER_STEP == 0
        ) {
            viewModel.hideControls()
            channelSwitch.step(request.itemId, offset)
        }
        return true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val request = intent.toPlaybackRequest() ?: return
        val current = playbackRequest
        if (
            current != null &&
                current.itemId == request.itemId &&
                current.mediaSourceId == request.mediaSourceId
        ) {
            return
        }
        setIntent(intent)
        viewModel.onNewPlaybackRequest()
        playbackRequest = request
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // State can change between a key's DOWN and UP (e.g. Enter hides the skip button), so the
        // UP of a consumed DOWN is consumed too rather than reaching Compose unpaired.
        if (event.action == KeyEvent.ACTION_UP && consumedDownKeyCodes.remove(event.keyCode)) {
            return true
        }
        if (onTelevision && onChannelKey(event)) return true
        if (onTelevision && event.deviceId !in typingDeviceIds && tvRemote.onKeyEvent(event)) {
            return true
        }
        val state = viewModel.uiState.value
        // Only physical full keyboards get shortcuts: remotes, gamepads and D-pads keep plain
        // focus navigation (HDMI-CEC remote keys arrive via the virtual alphabetic keyboard).
        // viewModel.player is unset until isPlayerReady; while casting, the cast controller owns
        // playback, the controls lock must block keyboard input like it blocks gestures, and an
        // open in-window panel needs the keys for its own focus navigation.
        if (
            event.device?.keyboardType != InputDevice.KEYBOARD_TYPE_ALPHABETIC ||
                event.device?.isVirtual != false ||
                event.isFromSource(InputDevice.SOURCE_HDMI) ||
                !state.isPlayerReady ||
                state.currentItem == null ||
                viewModel.isOverlayPanelOpen ||
                state.isCasting ||
                viewModel.castManager.castState.value.isConnected ||
                state.isControlsLocked ||
                event.isCtrlPressed ||
                // Right Alt is AltGr, which some layouts need to type < and >.
                (event.metaState and KeyEvent.META_ALT_LEFT_ON) != 0 ||
                event.isMetaPressed
        ) {
            return super.dispatchKeyEvent(event)
        }
        if (
            event.keyCode in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z ||
                event.keyCode == KeyEvent.KEYCODE_SPACE
        ) {
            typingDeviceIds += event.deviceId
        } else if (event.keyCode in typingGatedKeys && event.deviceId !in typingDeviceIds) {
            return super.dispatchKeyEvent(event)
        }
        val shortcut = keyboardShortcut(event, state) ?: return super.dispatchKeyEvent(event)
        // A focused control (e.g. Enter on a Tab-focused button) keeps its own key handling.
        // Space and the arrows stay shortcuts: a lone focused control such as the skip button
        // would otherwise swallow them.
        if (
            playerUiHasFocus &&
                event.keyCode != KeyEvent.KEYCODE_SPACE &&
                event.keyCode !in arrowKeys &&
                super.dispatchKeyEvent(event)
        ) {
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            consumedDownKeyCodes += event.keyCode
            if (isShortcutRepeatAllowed(event)) shortcut()
        }
        return true
    }

    // Mirrors the YouTube web player's keyboard shortcuts.
    private fun keyboardShortcut(
        event: KeyEvent,
        state: PlayerViewModel.PlayerUiState,
    ): (() -> Unit)? {
        val player = viewModel.player
        val shift = event.isShiftPressed
        val canSeek = !state.isLiveChannel && !state.isPlayingIntro
        // Seek keys are swallowed rather than passed on when seeking is off, so they don't
        // silently turn into focus navigation on live TV or intros.
        val noOp: () -> Unit = {}
        val playlist = viewModel.playlistState.value
        return when (event.keyCode) {
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_K -> {
                {
                    viewModel.handlePlayerEvent(
                        if (
                            state.isPlaying ||
                                (state.playWhenReady && player.playbackState != Player.STATE_ENDED)
                        ) {
                            PlayerEvent.Pause
                        } else {
                            PlayerEvent.Play
                        },
                    )
                    viewModel.showControls()
                }
            }
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                when {
                    state.sleepTimerExpired -> null
                    state.showSkipButton && state.currentSegment != null -> {
                        { viewModel.handlePlayerEvent(PlayerEvent.SkipPromptPressed) }
                    }
                    state.undoSkipPositionMs != null -> {
                        { viewModel.handlePlayerEvent(PlayerEvent.UndoSkip) }
                    }
                    else -> null
                }
            }
            KeyEvent.KEYCODE_J -> if (canSeek) seekBy(-10_000) else noOp
            KeyEvent.KEYCODE_L -> if (canSeek) seekBy(10_000) else noOp
            KeyEvent.KEYCODE_DPAD_LEFT -> if (canSeek) seekBy(-5_000) else noOp
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (canSeek) seekBy(5_000) else noOp
            KeyEvent.KEYCODE_DPAD_UP -> {
                { setVolumeStep(currentVolumeStep() + 1) }
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                { setVolumeStep(currentVolumeStep() - 1) }
            }
            KeyEvent.KEYCODE_M -> {
                {
                    val step = currentVolumeStep()
                    if (step > 0) {
                        volumeStepBeforeMute = step
                        setVolumeStep(0)
                    } else {
                        setVolumeStep(volumeStepBeforeMute)
                    }
                }
            }
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9,
            in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 ->
                if (shift || (event.keyCode >= KeyEvent.KEYCODE_NUMPAD_0 && !event.isNumLockOn)) {
                    null
                } else if (!canSeek) {
                    noOp
                } else {
                    {
                        val digit =
                            if (event.keyCode <= KeyEvent.KEYCODE_9) {
                                event.keyCode - KeyEvent.KEYCODE_0
                            } else {
                                event.keyCode - KeyEvent.KEYCODE_NUMPAD_0
                            }
                        if (player.duration > 0) seekTo(player.duration * digit / 10)
                    }
                }
            KeyEvent.KEYCODE_MOVE_HOME ->
                if (canSeek) {
                    { seekTo(0) }
                } else noOp
            KeyEvent.KEYCODE_MOVE_END ->
                if (canSeek) {
                    { if (player.duration > 0) seekTo(player.duration) }
                } else noOp
            KeyEvent.KEYCODE_N ->
                if (shift && canSeek && playlist.hasNext) {
                    { viewModel.onNextEpisode() }
                } else null
            KeyEvent.KEYCODE_P ->
                if (shift && canSeek && playlist.hasPrevious) {
                    { viewModel.onPreviousEpisode() }
                } else null
            KeyEvent.KEYCODE_I ->
                if (isPipSupported) {
                    { viewModel.handlePlayerEvent(PlayerEvent.EnterPictureInPicture) }
                } else null
            // '<' and '>' sit on different physical keys across layouts (e.g. QWERTZ).
            else ->
                when (
                    if (state.isSpeedingUp || state.isLiveChannel) null
                    else event.unicodeChar.toChar()
                ) {
                    '>' -> {
                        { changePlaybackSpeed(0.25f) }
                    }
                    '<' -> {
                        { changePlaybackSpeed(-0.25f) }
                    }
                    else -> null
                }
        }
    }

    // Every repeated seek in a SyncPlay group is sent to the server and re-syncs all members.
    private fun isShortcutRepeatAllowed(event: KeyEvent): Boolean =
        event.repeatCount == 0 ||
            event.keyCode in repeatableVolumeKeys ||
            (event.keyCode in repeatableSeekKeys &&
                !syncPlayViewModel.syncPlayState.value.isInGroup)

    private fun seekBy(deltaMs: Long): () -> Unit = {
        viewModel.handlePlayerEvent(PlayerEvent.SeekRelative(deltaMs))
    }

    private fun seekTo(positionMs: Long) {
        viewModel.handlePlayerEvent(PlayerEvent.Seek(positionMs))
        viewModel.showControls()
    }

    private fun changePlaybackSpeed(delta: Float) {
        val speed = (viewModel.uiState.value.playbackSpeed + delta).coerceIn(0.25f, 2f)
        viewModel.handlePlayerEvent(PlayerEvent.SetPlaybackSpeed(speed))
        viewModel.showControls()
    }

    private fun currentVolumeStep(): Int = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

    private fun setVolumeStep(step: Int) {
        val maxStep = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = step.coerceIn(0, maxStep)
        // SetVolume takes a percentage that VolumeManager truncates back to a stream step; pick
        // the lowest percentage that lands on the target under that same conversion, so the
        // indicator reads 0 when muted. With more than 100 steps not every step is reachable, so
        // move to the nearest one in that direction.
        val stepAt = { percent: Int -> ((percent.toFloat() / 100f) * maxStep).toInt() }
        val percent =
            (0..100).firstOrNull { stepAt(it) == target }
                ?: if (target < currentVolumeStep()) {
                    (100 downTo 0).firstOrNull { stepAt(it) <= target } ?: 0
                } else {
                    (0..100).firstOrNull { stepAt(it) >= target } ?: 100
                }
        viewModel.handlePlayerEvent(PlayerEvent.SetVolume(percent))
    }

    private fun hideSystemUI() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        window.attributes.layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }

    fun enterPictureInPicture() {
        if (!isPipSupported || !viewModel.isPlayerCreated) {
            return
        }

        try {
            enterPictureInPictureMode(buildPipParams())
        } catch (e: IllegalArgumentException) {
            Timber.e(e, "Failed to enter PiP mode")
        }
    }

    private fun buildPipParams(): PictureInPictureParams {
        val rootView = window.decorView
        val viewWidth = rootView.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val viewHeight = rootView.height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels

        val displayAspectRatio = Rational(viewWidth, viewHeight)

        val videoSize = viewModel.player.videoSize
        val aspectRatio =
            if (videoSize.width > 0 && videoSize.height > 0) {
                Rational(
                    videoSize.width.coerceAtMost((videoSize.height * 2.39f).toInt()),
                    videoSize.height.coerceAtMost((videoSize.width * 2.39f).toInt()),
                )
            } else {
                Rational(16, 9)
            }

        val sourceRectHint =
            if (displayAspectRatio < aspectRatio) {
                val space =
                    ((viewHeight - (viewWidth.toFloat() / aspectRatio.toFloat())) / 2).toInt()
                android.graphics.Rect(
                    0,
                    space,
                    viewWidth,
                    (viewWidth.toFloat() / aspectRatio.toFloat()).toInt() + space,
                )
            } else {
                val space =
                    ((viewWidth - (viewHeight.toFloat() * aspectRatio.toFloat())) / 2).toInt()
                android.graphics.Rect(
                    space,
                    0,
                    (viewHeight.toFloat() * aspectRatio.toFloat()).toInt() + space,
                    viewHeight,
                )
            }

        val actions = buildPipActions()

        val builder =
            PictureInPictureParams.Builder()
                .setAspectRatio(aspectRatio)
                .setSourceRectHint(sourceRectHint)
                .setActions(actions)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(shouldAutoEnterPip())
        }
        return builder.build()
    }

    private fun shouldAutoEnterPip(): Boolean =
        viewModel.uiState.value.pipGestureEnabled && viewModel.player.isPlaying

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)

        viewModel.onPipModeChanged(isInPictureInPictureMode)

        if (!isInPictureInPictureMode && lifecycle.currentState == Lifecycle.State.CREATED) {
            Timber.d("PiP dismissed, stopping playback")
            viewModel.stopPlayback()
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemUI()

        if (wasPip) {
            wasPip = false
        } else {
            viewModel.onResume()
        }
    }

    override fun onPause() {
        super.onPause()

        if (isInPictureInPictureMode) {
            wasPip = true
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()

        if (!isPipSupported || !viewModel.isPlayerCreated) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setPictureInPictureParams(buildPipParams())
        } else if (shouldAutoEnterPip()) {
            enterPictureInPicture()
        }
    }

    override fun onStop() {
        super.onStop()

        val powerManager = getSystemService(POWER_SERVICE) as android.os.PowerManager
        val isScreenOn = powerManager.isInteractive

        val allowBackground = viewModel.uiState.value.pipBackgroundPlay

        if (isInPictureInPictureMode) {
            wasPip = true
            if (!isScreenOn && !allowBackground) {
                viewModel.onPause()
            }
        } else if (wasPip) {
            viewModel.stopPlayback()
            finish()
        } else {
            viewModel.onPause()
        }
    }

    override fun onDestroy() {
        super.onDestroy()

        if (!isInPictureInPictureMode) {
            viewModel.stopPlayback()
        }

        try {
            unregisterReceiver(pipReceiver)
        } catch (e: Exception) {
            Timber.e(e, "Failed to unregister PIP receiver")
        }
    }

    private fun buildPipActions(): List<RemoteAction> {
        val actions = mutableListOf<RemoteAction>()

        val playPausePendingIntent = pipBroadcast(ACTION_PLAY_PAUSE, REQUEST_PLAY_PAUSE)
        val playPauseIcon =
            if (viewModel.player.isPlaying) {
                Icon.createWithResource(this, R.drawable.ic_player_pause_filled)
            } else {
                Icon.createWithResource(this, R.drawable.ic_player_play_filled)
            }
        val title =
            if (viewModel.player.isPlaying) getString(R.string.cd_pause)
            else getString(R.string.cd_play)
        val playPauseAction = RemoteAction(playPauseIcon, title, title, playPausePendingIntent)

        if (!canPipSeek()) {
            actions.add(playPauseAction)
            return actions
        }

        val state = viewModel.uiState.value
        val seekBackTitle = getString(R.string.cd_rewind_seconds_fmt, state.seekBackStep.seconds)
        val seekForwardTitle =
            getString(R.string.cd_forward_seconds_fmt, state.seekForwardStep.seconds)
        actions.add(
            RemoteAction(
                Icon.createWithResource(this, state.seekBackStep.backIcon),
                seekBackTitle,
                seekBackTitle,
                pipBroadcast(ACTION_SEEK_BACK, REQUEST_SEEK_BACK),
            ),
        )
        actions.add(playPauseAction)
        actions.add(
            RemoteAction(
                Icon.createWithResource(this, state.seekForwardStep.forwardIcon),
                seekForwardTitle,
                seekForwardTitle,
                pipBroadcast(ACTION_SEEK_FORWARD, REQUEST_SEEK_FORWARD),
            ),
        )

        return actions
    }

    private fun pipBroadcast(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            this,
            requestCode,
            Intent(action).apply { setPackage(packageName) },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun canPipSeek(): Boolean {
        val state = viewModel.uiState.value
        return !state.isLiveChannel && !state.isPlayingIntro
    }
}

private data class PlaybackRequest(
    val itemId: UUID,
    val mediaSourceId: String,
    val audioStreamIndex: Int?,
    val subtitleStreamIndex: Int?,
    val startPositionMs: Long,
    val seasonId: UUID?,
    val shuffle: Boolean,
    val playlistId: UUID?,
    val collectionId: UUID?,
    val isLiveChannel: Boolean,
    val channelName: String?,
    val liveStreamUrl: String?,
    val attachToCast: Boolean,
    val explicitStart: Boolean,
)

private fun Intent.toPlaybackRequest(): PlaybackRequest? {
    val itemId = getStringExtra("itemId")?.let { UUID.fromString(it) } ?: return null
    val request =
        PlaybackRequest(
            itemId = itemId,
            mediaSourceId = getStringExtra("mediaSourceId") ?: "",
            audioStreamIndex = getIntExtra("audioStreamIndex", -1).takeIf { it != -1 },
            subtitleStreamIndex = getIntExtra("subtitleStreamIndex", -1).takeIf { it != -1 },
            startPositionMs = getLongExtra("startPositionMs", 0L),
            seasonId = getStringExtra("seasonId")?.let { UUID.fromString(it) },
            shuffle = getBooleanExtra("shuffle", false),
            playlistId = getStringExtra("playlistId")?.let { UUID.fromString(it) },
            collectionId = getStringExtra("collectionId")?.let { UUID.fromString(it) },
            isLiveChannel = getBooleanExtra("isLiveChannel", false),
            channelName = getStringExtra("channelName"),
            liveStreamUrl = getStringExtra("liveStreamUrl"),
            attachToCast = getBooleanExtra("attachToCast", false),
            explicitStart = getBooleanExtra("explicitStart", false),
        )
    Timber.d(
        "PlayerActivity: Starting playback for item $itemId, seasonId=${request.seasonId}, shuffle=${request.shuffle}, isLive=${request.isLiveChannel}",
    )
    return request
}
