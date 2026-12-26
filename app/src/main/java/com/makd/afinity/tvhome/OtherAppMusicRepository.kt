package com.makd.afinity.tvhome

import android.app.ActivityOptions
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.core.graphics.drawable.toBitmap
import com.makd.afinity.homebutton.HomeButtonManager
import com.makd.afinity.util.tryToStart
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transformLatest
import timber.log.Timber

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class OtherAppMusicRepository
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    homeButtonManager: HomeButtonManager,
) {
    private val accessComponent = ComponentName(context, NowPlayingAccessService::class.java)
    private val sessionManager = context.getSystemService(MediaSessionManager::class.java)
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val apps = ConcurrentHashMap<String, AppLook>()

    private val _isOn = MutableStateFlow(isListedInTvSettings())
    val isOn: StateFlow<Boolean> = _isOn.asStateFlow()

    private val _isAllowed = MutableStateFlow(false)
    val isAllowed: StateFlow<Boolean> = _isAllowed.asStateFlow()

    val allowCommand: String =
        "adb shell cmd notification allow_listener ${accessComponent.flattenToString()}"

    val playback: Flow<OtherAppPlayback?> =
        combine(homeButtonManager.state, isOn, isAllowed) { homeButton, isOn, isAllowed ->
                homeButton.isHomeScreen && isOn && isAllowed
            }
            .onStart { checkAccess() }
            .distinctUntilChanged()
            .flatMapLatest { isWatching -> if (isWatching) heardPlayback() else flowOf(null) }
            .flowOn(Dispatchers.Default)

    fun setOn(isOn: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            accessComponent,
            if (isOn) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        _isOn.value = isOn
        checkAccess()
    }

    fun checkAccess() {
        _isAllowed.value =
            notificationManager?.isNotificationListenerAccessGranted(accessComponent) == true
    }

    fun open(playback: OtherAppPlayback): Boolean =
        playback.controller.sessionActivity?.tryToOpen() == true ||
            openApp(playback.controller.packageName)

    private fun isListedInTvSettings(): Boolean =
        context.packageManager.getComponentEnabledSetting(accessComponent) ==
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    private fun openApp(packageName: String): Boolean {
        val packageManager = context.packageManager
        val launch =
            packageManager.getLeanbackLaunchIntentForPackage(packageName)
                ?: packageManager.getLaunchIntentForPackage(packageName)
                ?: return false
        return context.tryToStart(launch)
    }

    private fun PendingIntent.tryToOpen(): Boolean {
        if (!isActivity) return false
        return try {
            send(context, 0, null, null, null, null, openOptions())
            true
        } catch (e: PendingIntent.CanceledException) {
            Timber.w(e, "The music app no longer opens its player")
            false
        }
    }

    @Suppress("DEPRECATION")
    private fun openOptions(): Bundle? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
                )
                .toBundle()
        } else {
            null
        }

    private fun heardPlayback(): Flow<OtherAppPlayback?> = flow {
        val playingSince = mutableMapOf<MediaSession.Token, Long>()
        val heard = mutableSetOf<MediaSession.Token>()
        emitAll(
            otherSessions().flatMapLatest { controllers ->
                if (controllers.isEmpty()) return@flatMapLatest flowOf(null)
                combine(controllers.map { it.snapshots() }) { it.toList() }
                    .transformLatest { snapshots ->
                        val now = SystemClock.elapsedRealtime()
                        snapshots.forEach { snapshot ->
                            when {
                                !snapshot.isPlaying -> playingSince.remove(snapshot.token)
                                snapshot.saysItIsMusic -> heard += snapshot.token
                                else -> playingSince.putIfAbsent(snapshot.token, now)
                            }
                        }
                        emit(snapshots.shown(heard))
                        val waiting =
                            snapshots
                                .filter { it.isPlaying && !it.isMovie && it.token !in heard }
                                .sortedBy { playingSince[it.token] }
                        waiting.forEach { snapshot ->
                            val since = playingSince[snapshot.token] ?: return@forEach
                            delay(since + KEEPS_PLAYING_MILLIS - SystemClock.elapsedRealtime())
                            heard += snapshot.token
                            emit(snapshots.shown(heard))
                        }
                    }
            },
        )
    }

    private fun List<SessionSnapshot>.shown(
        heard: Set<MediaSession.Token>,
    ): OtherAppPlayback? {
        val candidates = filter {
            it.token in heard && it.isPlayingOrPaused
        }
            .mapNotNull { it.toPlayback() }
        return candidates.firstOrNull { it.music.isPlaying } ?: candidates.firstOrNull()
    }

    private fun otherSessions(): Flow<List<MediaController>> = callbackFlow {
        val manager = sessionManager
        val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            trySend(controllers.orEmpty())
        }
        try {
            manager?.addOnActiveSessionsChangedListener(
                listener,
                accessComponent,
                mainHandler,
            )
            trySend(manager?.getActiveSessions(accessComponent).orEmpty())
        } catch (e: SecurityException) {
            Timber.w(e, "This TV doesn't let AFinity see what is playing")
            checkAccess()
            trySend(emptyList())
        }
        awaitClose { manager?.removeOnActiveSessionsChangedListener(listener) }
    }
        .conflate()
        .distinctUntilChangedBy { controllers -> controllers.map { it.sessionToken }.toSet() }
        .flatMapLatest { controllers ->
            flowOf(controllers.filter { it.packageName != context.packageName })
        }

    private fun MediaController.snapshots(): Flow<SessionSnapshot> = callbackFlow {
        var latest =
            SessionSnapshot(
                controller = this@snapshots,
                metadata = metadata,
                state = playbackState,
                contentType = playbackInfo?.audioAttributes?.contentType,
            )
        val callback =
            object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) =
                    update(latest.copy(metadata = metadata))

                override fun onPlaybackStateChanged(state: PlaybackState?) =
                    update(latest.copy(state = state))

                override fun onAudioInfoChanged(info: MediaController.PlaybackInfo) =
                    update(latest.copy(contentType = info.audioAttributes?.contentType))

                override fun onSessionDestroyed() =
                    update(latest.copy(metadata = null, state = null))

                private fun update(snapshot: SessionSnapshot) {
                    latest = snapshot
                    trySend(snapshot)
                }
            }
        trySend(latest)
        registerCallback(callback, mainHandler)
        awaitClose { unregisterCallback(callback) }
    }
        .conflate()

    private fun SessionSnapshot.toPlayback(): OtherAppPlayback? {
        val metadata = metadata ?: return null
        val title =
            metadata.text(MediaMetadata.METADATA_KEY_TITLE)
                ?: metadata.text(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                ?: return null
        val app = lookOf(controller.packageName)
        val length = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val position = state?.position ?: PlaybackState.PLAYBACK_POSITION_UNKNOWN
        val actions = state?.actions ?: 0L
        return OtherAppPlayback(
            music =
                OtherAppMusic(
                    packageName = controller.packageName,
                    title = title,
                    artist =
                        metadata.text(MediaMetadata.METADATA_KEY_ARTIST)
                            ?: metadata.text(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                            ?: metadata.text(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE),
                    appName = app.name,
                    cover = COVER_KEYS.firstNotNullOfOrNull { metadata.getBitmap(it) },
                    coverUrl = COVER_URL_KEYS.firstNotNullOfOrNull { metadata.text(it) },
                    appIcon = app.icon,
                    isPlaying = isPlaying,
                    hasLength = length > 0L && position >= 0L,
                    canSkipToNext = actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L,
                    canSkipToPrevious = actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L,
                ),
            position =
                OtherAppPosition(
                    positionMillis = position,
                    lengthMillis = length,
                    measuredAtMillis = state?.lastPositionUpdateTime ?: 0L,
                    speed = state?.playbackSpeed ?: 0f,
                    isPlaying = state?.state == PlaybackState.STATE_PLAYING,
                ),
            controller = controller,
        )
    }

    private fun MediaMetadata.text(key: String): String? =
        getText(key)?.toString()?.takeIf { it.isNotBlank() }

    private fun lookOf(packageName: String): AppLook =
        apps.getOrPut(packageName) {
            try {
                val packageManager = context.packageManager
                val info =
                    packageManager.getApplicationInfo(
                        packageName,
                        PackageManager.ApplicationInfoFlags.of(0L),
                    )
                AppLook(
                    name = info.loadLabel(packageManager).toString().takeIf { it.isNotBlank() },
                    icon = info.loadIcon(packageManager).toBitmap(ICON_SIZE, ICON_SIZE),
                )
            } catch (_: PackageManager.NameNotFoundException) {
                AppLook(name = null, icon = null)
            }
        }

    private class AppLook(val name: String?, val icon: Bitmap?)

    private data class SessionSnapshot(
        val controller: MediaController,
        val metadata: MediaMetadata?,
        val state: PlaybackState?,
        val contentType: Int?,
    ) {
        val token: MediaSession.Token
            get() = controller.sessionToken

        val isPlaying: Boolean
            get() = state?.isActive == true

        val isPlayingOrPaused: Boolean
            get() = isPlaying || state?.state == PlaybackState.STATE_PAUSED

        val saysItIsMusic: Boolean
            get() = contentType == AudioAttributes.CONTENT_TYPE_MUSIC

        val isMovie: Boolean
            get() = contentType == AudioAttributes.CONTENT_TYPE_MOVIE
    }

    companion object {
        const val ACCESS_SETTINGS_ACTION = Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
        private const val KEEPS_PLAYING_MILLIS = 3_000L
        private const val ICON_SIZE = 128
        private val COVER_KEYS =
            listOf(
                MediaMetadata.METADATA_KEY_ALBUM_ART,
                MediaMetadata.METADATA_KEY_ART,
                MediaMetadata.METADATA_KEY_DISPLAY_ICON,
            )
        private val COVER_URL_KEYS =
            listOf(
                MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
                MediaMetadata.METADATA_KEY_ART_URI,
                MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
            )
    }
}
