package com.makd.afinity.player.audiobookshelf

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C.TRACK_TYPE_AUDIO
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.makd.afinity.R
import com.makd.afinity.cast.CastManager
import com.makd.afinity.data.image.ImageUrlResolver
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.audiobookshelf.AudioTrack
import com.makd.afinity.data.models.audiobookshelf.BookChapter
import com.makd.afinity.data.models.audiobookshelf.EpisodeSort
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.MediaProgress
import com.makd.afinity.data.models.audiobookshelf.PlaybackSession
import com.makd.afinity.data.models.audiobookshelf.PodcastEpisode
import com.makd.afinity.data.models.audiobookshelf.PodcastEpisodeOrder
import com.makd.afinity.data.models.audiobookshelf.itemCoverUrl
import com.makd.afinity.data.models.player.PlaybackStats
import com.makd.afinity.data.models.player.SeekStep
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.audiobookshelf.AbsProgressSyncScheduler
import com.makd.afinity.player.audiobook.JellyfinAudiobookReporter
import com.makd.afinity.player.music.MusicPlaybackManager
import com.makd.afinity.util.NetworkConnectivityMonitor
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

private const val RESUME_SNAP_MS = 1_000L
private const val RESUME_CHECK_AFTER_MS = 2 * 60_000L
private const val REMOTE_SEEK_THRESHOLD_SECONDS = 2.0
private const val FINAL_SAVE_TIMEOUT_MS = 5_000L
private const val SLEEP_FADE_MS = 60_000L
private const val SLEEP_FADE_MIN_VOLUME = 0.1f
private const val SHAKE_AFTER_SLEEP_MS = 2 * 60_000L
private const val MIN_SLEEP_REMAINING_MS = 60_000L
private const val BEDTIME_REWIND_SECONDS = 60
private const val MIN_SMART_REWIND_SECONDS = 1.0
const val ARTWORK_WIDTH_PX = 1024

private fun smartRewindSeconds(pausedMs: Long): Int =
    when {
        pausedMs < 10_000L -> 0
        pausedMs < 60_000L -> 3
        pausedMs < 5 * 60_000L -> 10
        pausedMs < 30 * 60_000L -> 20
        else -> 30
    }

@Singleton
class AudiobookshelfPlayer
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val playbackManager: AudiobookshelfPlaybackManager,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val sessionManager: SessionManager,
    private val absSyncScheduler: AbsProgressSyncScheduler,
    private val musicPlaybackManager: MusicPlaybackManager,
    private val progressSyncer: AudiobookshelfProgressSyncer,
    private val preferencesRepository: PreferencesRepository,
    private val networkConnectivityMonitor: NetworkConnectivityMonitor,
    private val castManager: dagger.Lazy<CastManager>,
    private val jellyfinReporter: JellyfinAudiobookReporter,
    private val settings: AudiobookPlayerSettings,
    private val imageUrlResolver: ImageUrlResolver,
) {
    private var mediaController: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var queueStartPositions: Map<Int, Double> = emptyMap()

    private class PodcastQueue(
        val episodes: List<PodcastEpisode>,
        val tracks: List<AudioTrack>,
        val startPositions: Map<Int, Double>,
    )

    data class PreparedSession(
        val mediaItems: List<MediaItem>,
        val startIndex: Int,
        val startPositionMs: Long,
    )

    private val queueListener =
        object : Player.Listener {
            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                val isAutoAdvance = reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
                if (!isAutoAdvance && reason != Player.DISCONTINUITY_REASON_SEEK) return
                val state = playbackManager.playbackState.value
                if (!state.isPodcastPlaylist) return
                val oldIndex = oldPosition.mediaItemIndex
                val newIndex = newPosition.mediaItemIndex
                if (oldIndex == newIndex) return
                val previousEpisodeId = state.playlistEpisodeIds.getOrNull(oldIndex) ?: return
                val newEpisodeId = state.playlistEpisodeIds.getOrNull(newIndex) ?: return
                if (previousEpisodeId != state.episodeId) return

                val previousDuration =
                    state.chapters.getOrNull(oldIndex)?.let {
                        (it.end - it.start).coerceAtLeast(0.0)
                    } ?: 0.0
                val previousTime =
                    if (isAutoAdvance) previousDuration
                    else (oldPosition.positionMs / 1000.0).coerceIn(0.0, previousDuration)

                playbackManager.setActiveEpisode(newEpisodeId)
                progressSyncer.onPlaylistEpisodeChanged(
                    previousEpisodeId,
                    previousTime,
                    previousDuration,
                    newEpisodeId,
                )

                val landedAtStart = newPosition.positionMs < RESUME_SNAP_MS
                if (isAutoAdvance || landedAtStart) {
                    queueStartPositions[newIndex]?.let { resumeAt ->
                        mediaController?.seekTo(newIndex, (resumeAt * 1000).toLong())
                    }
                }
            }
        }

    private sealed interface SleepTimerKind {
        data class Minutes(val minutes: Int) : SleepTimerKind

        data object Chapter : SleepTimerKind
    }

    private class PauseMark(val sessionId: String, val at: Long)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var sleepTimerJob: Job? = null
    private var activeSleepTimer: SleepTimerKind? = null
    private var activeIsBedtime = false
    private var firedSleepTimer: SleepTimerKind? = null
    private var firedWasBedtime = false
    private var sleepRemainingMs = 0L
    private var shakeWindowJob: Job? = null
    private var bedtimeSuppressedUntil = 0L
    private var fadeBaseVolume: Float? = null
    private var lastPause: PauseMark? = null
    private var rewoundPause: PauseMark? = null
    private val shakeDetector = ShakeDetector(context) { onShake() }
    private val shakeWakeLock =
        context
            .getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AFinity:SleepTimerShake")
            ?.apply { setReferenceCounted(false) }

    val seekBackStep: StateFlow<SeekStep> = settings.seekBack
    val seekForwardStep: StateFlow<SeekStep> = settings.seekForward

    init {
        scope.launch {
            var previousSessionKey: String? = null
            sessionManager.currentSession.collect { session ->
                val newKey = session?.let { "${it.serverId}/${it.userId}" }
                if (previousSessionKey != null && newKey != previousSessionKey) {
                    if (playbackManager.playbackState.value.sessionId != null) {
                        Timber.d("Jellyfin session changed, closing Audiobookshelf playback")
                        closeSession()
                    }
                }
                previousSessionKey = newKey
            }
        }

        scope.launch {
            playbackManager.playbackState
                .map { state -> Triple(state.source, state.sessionId, state.isPlaying) }
                .distinctUntilChanged()
                .collect { (source, sessionId, playing) ->
                    if (source == AudiobookSource.ABS) planPausedSessionClose(sessionId, playing)
                    val now = SystemClock.elapsedRealtime()
                    val previousPause = lastPause
                    lastPause =
                        if (sessionId != null && !playing) PauseMark(sessionId, now) else null
                    if (sessionId == null || !playing) return@collect
                    maybeStartBedtimeTimer()
                    val since = previousPause?.takeIf { it.sessionId == sessionId }?.at
                    if (
                        source == AudiobookSource.ABS &&
                            since != null &&
                            now - since >= RESUME_CHECK_AFTER_MS
                    ) {
                        launch { reconcileAfterPause(sessionId) }
                    }
                }
        }

        scope.launch {
            var wasAuthenticated = false
            audiobookshelfRepository.isAuthenticated.collect { isAuthenticated ->
                if (wasAuthenticated && !isAuthenticated) {
                    if (playbackManager.playbackState.value.sessionId != null) {
                        Timber.w(
                            "Audiobookshelf auth lost while playback active - playback continues",
                        )
                    }
                }
                wasAuthenticated = isAuthenticated
            }
        }
    }

    @UnstableApi
    private suspend fun getConnectedController(): MediaController? {
        if (mediaController != null) {
            Timber.d(
                "ABS getConnectedController: FAST PATH — reusing cached controller, switchToAbs() may not have run yet",
            )
            return mediaController
        }

        Timber.d(
            "ABS getConnectedController: building new connection (coroutine will suspend during await)",
        )
        val sessionToken =
            SessionToken(
                context,
                ComponentName(context, com.makd.afinity.player.AudioService::class.java),
            )

        val future =
            controllerFuture
                ?: MediaController.Builder(context, sessionToken).buildAsync().also {
                    controllerFuture = it
                }

        return try {
            val controller = future.await()
            if (mediaController !== controller) {
                mediaController = controller
                controller.addListener(queueListener)
            }
            Timber.d("ABS getConnectedController: connected to AudioService")
            mediaController
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "ABS getConnectedController: FAILED to connect to AudioService")
            if (controllerFuture === future) controllerFuture = null
            null
        }
    }

    @UnstableApi
    fun loadSession(
        session: PlaybackSession,
        baseUrl: String,
        startPosition: Double? = null,
        episodeSort: String? = null,
        includePlayed: Boolean = false,
    ) {
        scope.launch {
            val trackBefore = musicPlaybackManager.state.value.currentTrack
            Timber.d(
                "ABS loadSession: START itemId=${session.libraryItemId} musicTrack=${trackBefore?.name} controllerCached=${mediaController != null}",
            )
            musicPlaybackManager.updateTrack(null)
            Timber.d("ABS loadSession: music track cleared synchronously")
            context.startService(
                Intent(context, com.makd.afinity.player.AudioService::class.java)
                    .setAction(com.makd.afinity.player.AudioService.ACTION_ENGINE_ABS),
            )
            Timber.d("ABS loadSession: ACTION_ENGINE_ABS intent sent")
            val controller = getConnectedController() ?: return@launch
            Timber.d("ABS loadSession: controller connected")

            val prepared =
                prepareSession(session, baseUrl, startPosition, episodeSort, includePlayed)
                    ?: return@launch

            Timber.d("Sending ${prepared.mediaItems.size} items to player")

            controller.stop()
            controller.clearMediaItems()
            controller.setMediaItems(
                prepared.mediaItems,
                prepared.startIndex,
                prepared.startPositionMs,
            )
            controller.prepare()
            controller.play()
        }
    }

    @UnstableApi
    fun loadJellyfinSession(session: JellyfinAudiobookSession, startPosition: Double) {
        scope.launch {
            if (playbackManager.playbackState.value.sessionId != null) {
                closeSession(stopService = false)
            }
            musicPlaybackManager.updateTrack(null)
            context.startService(
                Intent(context, com.makd.afinity.player.AudioService::class.java)
                    .setAction(com.makd.afinity.player.AudioService.ACTION_ENGINE_ABS),
            )
            val controller = getConnectedController() ?: return@launch
            controller.stop()
            controller.clearMediaItems()
            val prepared = prepareJellyfinSession(session, startPosition)
            controller.setMediaItems(
                prepared.mediaItems,
                prepared.startIndex,
                prepared.startPositionMs,
            )
            controller.prepare()
            controller.play()
        }
    }

    fun prepareJellyfinSession(
        session: JellyfinAudiobookSession,
        startPosition: Double,
    ): PreparedSession {
        playbackManager.setJellyfinSession(session)
        val artUri = imageUrlResolver.resolveNow(session.coverUrl)?.toUri()
        val mediaItems =
            session.tracks.mapIndexed { index, track ->
                MediaItem.Builder()
                    .setUri(session.localUris.getOrNull(index) ?: track.contentUrl)
                    .setMediaId(index.toString())
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(session.title)
                            .setArtist(session.author ?: "")
                            .setArtworkUri(artUri)
                            .build(),
                    )
                    .build()
            }
        val (startIndex, startOffsetMs) =
            if (startPosition > 0) {
                playbackManager.updatePosition(startPosition)
                locate(session.tracks, startPosition)
            } else {
                0 to 0L
            }
        jellyfinReporter.begin(session, startIndex)
        return PreparedSession(mediaItems, startIndex, startOffsetMs)
    }

    @UnstableApi suspend fun connectController(): Boolean = getConnectedController() != null

    suspend fun prepareSession(
        session: PlaybackSession,
        baseUrl: String,
        startPosition: Double? = null,
        episodeSort: String? = null,
        includePlayed: Boolean = false,
    ): PreparedSession? {
        val token = securePreferencesRepository.getCachedAudiobookshelfToken()
        val queue = buildPodcastQueue(session, episodeSort, includePlayed)
        val isPodcastPlaylist = queue != null

        val audioTracks =
            if (queue != null) {
                Timber.d("Loading ${queue.tracks.size} episodes for podcast playlist")
                queue.tracks
            } else if (session.audioTracks.isNullOrEmpty()) {
                Timber.e("No audio tracks found in session. Session data: $session")
                return null
            } else {
                session.audioTracks
            }

        val enhancedSession =
            if (queue != null) {
                var accumulatedTime = 0.0
                val episodeChapters =
                    queue.episodes.mapIndexed { index, episode ->
                        val length = queue.tracks[index].duration
                        BookChapter(
                                id = index,
                                start = accumulatedTime,
                                end = accumulatedTime + length,
                                title = episode.title,
                            )
                            .also { accumulatedTime += length }
                    }

                session.copy(
                    audioTracks = audioTracks,
                    displayTitle =
                        session.mediaMetadata?.title ?: session.displayTitle ?: "Podcast",
                    displayAuthor = session.mediaMetadata?.authorName ?: session.displayAuthor,
                    duration = accumulatedTime,
                    chapters = episodeChapters,
                )
            } else {
                session
            }

        val imageBase =
            audiobookshelfRepository.currentConfig.value?.imageBase?.takeIf {
                baseUrl.isNotEmpty()
            } ?: baseUrl
        playbackManager.setSession(enhancedSession, imageBase, token)
        progressSyncer.onSessionLoaded(session.episodeId)
        queueStartPositions = queue?.startPositions ?: emptyMap()

        if (queue != null) {
            playbackManager.setPlaylistInfo(queue.episodes.map { it.id })
        }

        val artUrl =
            if (enhancedSession.id.startsWith("local_")) {
                enhancedSession.coverPath
            } else if (imageBase.isNotEmpty()) {
                itemCoverUrl(
                    imageBase = imageBase,
                    itemId = enhancedSession.libraryItemId,
                    updatedAt = enhancedSession.libraryItem?.updatedAt,
                    width = ARTWORK_WIDTH_PX,
                )
            } else {
                enhancedSession.coverPath
            }

        val artUri = imageUrlResolver.resolve(artUrl)?.toUri()
        val mediaItems = audioTracks.mapIndexed { index, track ->
            val url =
                if (
                    track.contentUrl?.startsWith("http") == true ||
                        track.contentUrl?.startsWith("file") == true
                )
                    track.contentUrl
                else "$baseUrl${track.contentUrl}"

            val itemTitle =
                if (isPodcastPlaylist && track.title != null) {
                    track.title
                } else {
                    enhancedSession.displayTitle
                        ?: enhancedSession.mediaMetadata?.title
                        ?: "Unknown"
                }

            MediaItem.Builder()
                .setUri(url)
                .setMediaId(index.toString())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(itemTitle)
                        .setArtist(
                            enhancedSession.displayAuthor
                                ?: enhancedSession.mediaMetadata?.authorName
                                ?: "",
                        )
                        .setArtworkUri(artUri)
                        .build(),
                )
                .build()
        }

        val seekPosition = startPosition ?: session.currentTime
        if (queue != null && session.episodeId != null) {
            val episodeIndex = queue.episodes.indexOfFirst { it.id == session.episodeId }
            return PreparedSession(
                mediaItems,
                episodeIndex.coerceAtLeast(0),
                (seekPosition * 1000).toLong().coerceAtLeast(0L),
            )
        }
        if (seekPosition <= 0) return PreparedSession(mediaItems, 0, 0L)
        playbackManager.updatePosition(seekPosition)
        val (startIndex, startOffsetMs) = locate(audioTracks, seekPosition)
        return PreparedSession(mediaItems, startIndex, startOffsetMs)
    }

    private fun locate(tracks: List<AudioTrack>, positionSeconds: Double): Pair<Int, Long> {
        var accumulatedDuration = 0.0
        for ((index, track) in tracks.withIndex()) {
            if (
                positionSeconds < accumulatedDuration + track.duration || index == tracks.lastIndex
            ) {
                val posInTrack = (positionSeconds - accumulatedDuration).coerceAtLeast(0.0)
                return index to (posInTrack * 1000).toLong()
            }
            accumulatedDuration += track.duration
        }
        return 0 to 0L
    }

    private suspend fun buildPodcastQueue(
        session: PlaybackSession,
        episodeSort: String?,
        includePlayed: Boolean,
    ): PodcastQueue? {
        val chosenEpisodeId = session.episodeId ?: return null
        if (session.mediaType != "podcast") return null
        val itemId = session.libraryItemId

        var cachedItemValue: LibraryItem? = null
        var cachedItemLoaded = false
        suspend fun cachedItem(): LibraryItem? {
            if (!cachedItemLoaded) {
                cachedItemValue = audiobookshelfRepository.getCachedItem(itemId)
                cachedItemLoaded = true
            }
            return cachedItemValue
        }

        val allEpisodes =
            session.libraryItem?.media?.episodes?.takeIf { it.isNotEmpty() }
                ?: cachedItem()?.media?.episodes.orEmpty()
        if (allEpisodes.none { it.id == chosenEpisodeId }) return null

        val order =
            EpisodeSort.parse(episodeSort)
                ?: run {
                    val saved =
                        EpisodeSort.parse(
                            preferencesRepository.getStringPreference("abs_episode_sort_$itemId"),
                        ) ?: EpisodeSort.Default
                    val seriesType =
                        session.libraryItem?.media?.metadata?.type
                            ?: cachedItem()?.media?.metadata?.type
                    if (seriesType.equals("serial", ignoreCase = true)) saved.ascendingOrder()
                    else saved
                }

        val progressMap = audiobookshelfRepository.getEpisodeProgressMapFlow(itemId).first()
        val localTracks = audiobookshelfRepository.getDownloadedEpisodeTracks(itemId)
        val isOnline =
            !preferencesRepository.getOfflineMode() &&
                networkConnectivityMonitor.isCurrentlyConnected()

        val entries =
            PodcastEpisodeOrder.sorted(allEpisodes, order).mapNotNull { episode ->
                val isChosen = episode.id == chosenEpisodeId
                if (!isChosen) {
                    if (PodcastEpisodeOrder.isTrailer(episode)) return@mapNotNull null
                    if (!includePlayed && progressMap[episode.id]?.isFinished == true) {
                        return@mapNotNull null
                    }
                }
                val candidateTrack =
                    if (isChosen) {
                        session.audioTracks?.firstOrNull()
                            ?: localTracks[episode.id]
                            ?: episode.audioTrack
                    } else {
                        localTracks[episode.id] ?: episode.audioTrack?.takeIf { isOnline }
                    }
                val track = candidateTrack ?: return@mapNotNull null
                val length = track.duration.takeIf { it > 0 } ?: episode.duration ?: 0.0
                episode to track.copy(title = episode.title, duration = length)
            }
        if (entries.none { it.first.id == chosenEpisodeId }) return null

        val startPositions =
            if (includePlayed) {
                emptyMap()
            } else {
                entries
                    .mapIndexedNotNull { index, (episode, _) ->
                        if (episode.id == chosenEpisodeId) return@mapIndexedNotNull null
                        progressMap[episode.id]
                            ?.takeIf { !it.isFinished && it.currentTime > 0 }
                            ?.let { index to it.currentTime }
                    }
                    .toMap()
            }

        return PodcastQueue(
            episodes = entries.map { it.first },
            tracks = entries.map { it.second },
            startPositions = startPositions,
        )
    }

    fun play() {
        val controller = mediaController ?: return
        if (controller.playbackState == Player.STATE_IDLE || controller.playerError != null) {
            controller.prepare()
        }
        controller.play()
    }

    fun pause() = mediaController?.pause()

    fun isPlaying(): Boolean = mediaController?.isPlaying == true

    @OptIn(UnstableApi::class)
    fun getPlaybackStats(): PlaybackStats {
        val controller =
            mediaController ?: return PlaybackStats(playerType = "ABS Service (Initializing)")

        var audioFormat: Format? = null
        for (group in controller.currentTracks.groups) {
            if (group.type == TRACK_TYPE_AUDIO && group.isSelected) {
                audioFormat = group.mediaTrackGroup.getFormat(0)
                break
            }
        }

        val bufferSeconds = (controller.totalBufferedDuration / 1000L).coerceAtLeast(0)
        val bitrateKbps = (audioFormat?.bitrate ?: 0) / 1000f

        val session = playbackManager.currentSession.value
        val isLocal = session?.id?.startsWith("local_") == true
        val playMethod =
            when {
                isLocal -> context.getString(R.string.playback_stats_value_direct_play_local)
                session?.playMethod == 2 ->
                    context.getString(R.string.playback_stats_value_transcoding)
                session?.playMethod == 0 ->
                    context.getString(R.string.playback_stats_value_direct_play)
                else -> context.getString(R.string.playback_stats_value_direct_streaming)
            }

        return PlaybackStats(
            playerType = "ExoPlayer (ABS Service)",
            playMethod = playMethod,
            videoResolution = "0x0",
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
        )
    }

    fun setPlaybackSpeed(speed: Float) {
        val cast = castManager.get()
        val applied =
            if (cast.castState.value.isAbsCasting) {
                cast.setPlaybackSpeed(speed)
            } else {
                mediaController?.setPlaybackSpeed(speed)
                speed
            }
        playbackManager.updatePlaybackSpeed(applied)
    }

    fun seekToPosition(positionSeconds: Double): Boolean {
        val controller = mediaController ?: return false
        val audioTracks =
            playbackManager.currentSession.value?.audioTracks
                ?: playbackManager.playbackState.value.audioTracks
        if (audioTracks.isEmpty()) return false

        playbackManager.updatePosition(positionSeconds)

        val (index, offsetMs) = locate(audioTracks, positionSeconds)
        controller.seekTo(index, offsetMs)
        return true
    }

    fun seekOn(player: Player, positionSeconds: Double) {
        val tracks = playbackManager.playbackState.value.audioTracks
        if (tracks.isEmpty()) return
        playbackManager.updatePosition(positionSeconds)
        val (index, offsetMs) = locate(tracks, positionSeconds)
        player.seekTo(index, offsetMs)
    }

    suspend fun followRemoteProgress(progress: MediaProgress): Boolean =
        withContext(Dispatchers.Main.immediate) {
            if (playbackManager.playbackState.value.isPlaying) return@withContext false
            seekToRemoteProgress(progress)
        }

    private suspend fun reconcileAfterPause(sessionId: String) {
        val state = playbackManager.playbackState.value
        val itemId = state.itemId ?: return
        val episodeId = state.episodeId
        val remote = audiobookshelfRepository.pullServerProgress(itemId, episodeId) ?: return
        val sent = progressSyncer.lastSentPosition(itemId, episodeId)
        if (sent != null && abs(remote.currentTime - sent) < REMOTE_SEEK_THRESHOLD_SECONDS) return
        if (playbackManager.playbackState.value.sessionId != sessionId) return
        if (seekToRemoteProgress(remote)) {
            Timber.d("Resumed at newer server position ${remote.currentTime}s for $itemId")
        }
    }

    private fun seekToRemoteProgress(progress: MediaProgress): Boolean {
        val state = playbackManager.playbackState.value
        if (state.source != AudiobookSource.ABS || state.sessionId == null) return false
        if (castManager.get().castState.value.isAbsCasting) return false
        if (progress.isFinished) return false
        if (progress.libraryItemId != state.itemId || progress.episodeId != state.episodeId) {
            return false
        }
        val offset =
            if (state.isPodcastPlaylist) {
                val index = state.playlistEpisodeIds.indexOf(progress.episodeId)
                state.chapters.getOrNull(index)?.start ?: return false
            } else {
                0.0
            }
        val target = offset + progress.currentTime
        if (abs(target - state.currentTime) < REMOTE_SEEK_THRESHOLD_SECONDS) return false
        Timber.d("Moving player from ${state.currentTime}s to remote position ${target}s")
        return seekToPosition(target)
    }

    fun seekToChapter(chapterIndex: Int) {
        val state = playbackManager.playbackState.value
        if (chapterIndex !in state.chapters.indices) return
        seekToPosition(state.chapters[chapterIndex].start)
    }

    fun skipForward(seconds: Int = settings.seekForward.value.seconds): Boolean {
        val current = playbackManager.playbackState.value.currentTime
        return seekToPosition(current + seconds)
    }

    fun skipBackward(seconds: Int = settings.seekBack.value.seconds): Boolean {
        val current = playbackManager.playbackState.value.currentTime
        return seekToPosition((current - seconds).coerceAtLeast(0.0))
    }

    fun applySmartRewind(player: Player) {
        if (!settings.smartRewind.value) return
        val pause = lastPause ?: return
        if (pause === rewoundPause) return
        val state = playbackManager.playbackState.value
        if (state.sessionId != pause.sessionId) return
        if (castManager.get().castState.value.isAbsCasting) return
        val rewind = smartRewindSeconds(SystemClock.elapsedRealtime() - pause.at)
        if (rewind <= 0) return
        val tracks = playbackManager.currentSession.value?.audioTracks ?: state.audioTracks
        val index = player.currentMediaItemIndex
        if (tracks.isEmpty() || index !in tracks.indices) return
        val current = tracks.take(index).sumOf { it.duration } + player.currentPosition / 1000.0
        val floor = state.chapters.lastOrNull { it.start <= current }?.start ?: 0.0
        val target = (current - rewind).coerceAtLeast(floor)
        if (current - target < MIN_SMART_REWIND_SECONDS) return
        rewoundPause = pause
        val (trackIndex, offsetMs) = locate(tracks, target)
        playbackManager.updatePosition(target)
        player.seekTo(trackIndex, offsetMs)
        Timber.d("Smart rewind: ${current - target}s after pausing")
    }

    fun onExternalSeek() {
        rewoundPause = lastPause
    }

    fun setSleepTimer(durationMinutes: Int) {
        if (durationMinutes <= 0) {
            stopSleepTimer()
            return
        }
        startDurationTimer(durationMinutes, bedtime = false)
    }

    fun adjustSleepTimer(deltaMinutes: Int) {
        if (activeSleepTimer !is SleepTimerKind.Minutes) return
        sleepRemainingMs =
            (sleepRemainingMs + deltaMinutes * 60_000L).coerceAtLeast(MIN_SLEEP_REMAINING_MS)
        playbackManager.setSleepTimer(System.currentTimeMillis() + sleepRemainingMs)
        if (sleepRemainingMs > SLEEP_FADE_MS) restoreSleepFade()
        updateShakeListening()
    }

    private fun startDurationTimer(minutes: Int, bedtime: Boolean) {
        stopSleepTimer()
        activeSleepTimer = SleepTimerKind.Minutes(minutes)
        activeIsBedtime = bedtime
        sleepRemainingMs = minutes * 60_000L
        playbackManager.setSleepTimer(System.currentTimeMillis() + sleepRemainingMs)

        sleepTimerJob = scope.launch {
            var lastTick = SystemClock.elapsedRealtime()
            while (true) {
                delay(sleepRemainingMs.coerceIn(1L, 1_000L).milliseconds)
                val now = SystemClock.elapsedRealtime()
                val playing = isPlayingForSleepTimer()
                if (playing) sleepRemainingMs -= now - lastTick
                lastTick = now
                if (sleepRemainingMs <= 0L) break
                if (!playing) {
                    playbackManager.setSleepTimer(System.currentTimeMillis() + sleepRemainingMs)
                }
                updateSleepFade(sleepRemainingMs, playing)
                updateShakeListening()
            }
            onSleepTimerFired()
        }
    }

    private fun isPlayingForSleepTimer(): Boolean {
        val cast = castManager.get().castState.value
        return if (cast.isAbsCasting) cast.isPlaying
        else playbackManager.playbackState.value.isPlaying
    }

    fun setChapterSleepTimer(extraChapters: Int = 0) {
        stopSleepTimer()
        val state = playbackManager.playbackState.value
        val chapters = state.chapters

        val targetSeconds: Double
        val chapterIndex: Int?

        if (chapters.isEmpty()) {
            if (state.duration <= 0.0) return
            targetSeconds = state.duration
            chapterIndex = null
        } else {
            val currentIndex = state.currentChapterIndex.takeIf { it >= 0 } ?: 0
            val index = (currentIndex + extraChapters).coerceIn(chapters.indices)
            targetSeconds = chapters[index].end
            chapterIndex = index
        }

        if (targetSeconds <= state.currentTime) return

        startChapterTimer(targetSeconds, chapterIndex)
    }

    fun adjustChapterSleepTimer(delta: Int) {
        if (activeSleepTimer != SleepTimerKind.Chapter) return
        val state = playbackManager.playbackState.value
        val target = state.sleepTimerChapterTarget ?: return
        if (state.chapters.isEmpty()) return
        val current = state.currentChapterIndex.coerceAtLeast(0)
        val index = (target + delta).coerceIn(current, state.chapters.lastIndex)
        if (index == target) return
        startChapterTimer(state.chapters[index].end, index)
    }

    private fun startChapterTimer(targetSeconds: Double, chapterIndex: Int?) {
        stopSleepTimer()
        activeSleepTimer = SleepTimerKind.Chapter
        playbackManager.setSleepTimerTarget(targetSeconds, chapterIndex)

        sleepTimerJob = scope.launch {
            while (true) {
                val current = playbackManager.playbackState.value
                val remainingSeconds = targetSeconds - current.currentTime
                if (remainingSeconds <= 0.0) break

                val speed = current.playbackSpeed.coerceAtLeast(0.1f)
                sleepRemainingMs = (remainingSeconds / speed * 1000).toLong()
                val playing = isPlayingForSleepTimer()
                updateSleepFade(sleepRemainingMs, playing)
                updateShakeListening()
                delay(
                    (if (playing) sleepRemainingMs.coerceIn(1L, 1_000L) else 1_000L).milliseconds,
                )
            }
            Timber.d("Chapter sleep timer triggered at ${targetSeconds}s")
            onSleepTimerFired()
        }
    }

    private fun onSleepTimerFired() {
        val fired = activeSleepTimer
        val wasBedtime = activeIsBedtime
        sleepTimerJob = null
        activeSleepTimer = null
        activeIsBedtime = false
        pauseForSleepTimer()
        restoreSleepFade()
        playbackManager.setSleepTimer(null)
        if (wasBedtime && settings.bedtime.value.rewind) rewindAfterSleep()
        Timber.d("Sleep timer triggered")

        if (fired != null && settings.shakeToExtend.value) {
            firedSleepTimer = fired
            firedWasBedtime = wasBedtime
            shakeWakeLock?.acquire(SHAKE_AFTER_SLEEP_MS)
            shakeWindowJob?.cancel()
            shakeWindowJob = scope.launch {
                delay(SHAKE_AFTER_SLEEP_MS.milliseconds)
                shakeWindowJob = null
                endShakeWindow()
            }
        }
        updateShakeListening()
    }

    private fun onShake() {
        val active = activeSleepTimer
        if (active != null) {
            if (sleepRemainingMs > SLEEP_FADE_MS) return
            Timber.d("Sleep timer reset by shake")
            when (active) {
                is SleepTimerKind.Minutes -> startDurationTimer(active.minutes, activeIsBedtime)
                SleepTimerKind.Chapter -> adjustChapterSleepTimer(1)
            }
            return
        }
        val fired = firedSleepTimer ?: return
        val wasBedtime = firedWasBedtime
        endShakeWindow()
        Timber.d("Playback resumed by shake after the sleep timer")
        resumeAfterSleep()
        when (fired) {
            is SleepTimerKind.Minutes -> startDurationTimer(fired.minutes, wasBedtime)
            SleepTimerKind.Chapter -> setChapterSleepTimer()
        }
    }

    private fun endShakeWindow() {
        shakeWindowJob?.cancel()
        shakeWindowJob = null
        firedSleepTimer = null
        firedWasBedtime = false
        if (shakeWakeLock?.isHeld == true) shakeWakeLock.release()
        updateShakeListening()
    }

    private fun updateShakeListening() {
        val nearEnd =
            activeSleepTimer != null &&
                sleepRemainingMs <= SLEEP_FADE_MS &&
                isPlayingForSleepTimer()
        val listen = settings.shakeToExtend.value && (nearEnd || firedSleepTimer != null)
        shakeDetector.setListening(listen)
    }

    private fun updateSleepFade(remainingMs: Long, playing: Boolean) {
        val controller = mediaController
        if (
            controller == null ||
                castManager.get().castState.value.isAbsCasting ||
                remainingMs > SLEEP_FADE_MS
        ) {
            restoreSleepFade()
            return
        }
        if (!playing) return
        val base = fadeBaseVolume ?: controller.volume.also { fadeBaseVolume = it }
        val fraction = (remainingMs.toFloat() / SLEEP_FADE_MS).coerceIn(0f, 1f)
        controller.volume = base * (SLEEP_FADE_MIN_VOLUME + (1f - SLEEP_FADE_MIN_VOLUME) * fraction)
    }

    private fun restoreSleepFade() {
        val base = fadeBaseVolume ?: return
        fadeBaseVolume = null
        mediaController?.volume = base
    }

    private fun rewindAfterSleep() {
        val cast = castManager.get()
        if (cast.castState.value.isAbsCasting) {
            val position = cast.castState.value.currentPosition - BEDTIME_REWIND_SECONDS * 1000L
            cast.seekAbsGlobalPosition(position.coerceAtLeast(0L))
        } else {
            skipBackward(BEDTIME_REWIND_SECONDS)
        }
    }

    private fun resumeAfterSleep() {
        val cast = castManager.get()
        if (cast.castState.value.isAbsCasting) cast.play() else play()
    }

    private fun maybeStartBedtimeTimer() {
        val bedtime = settings.bedtime.value
        if (activeSleepTimer != null || !isInBedtimeWindow()) return
        if (System.currentTimeMillis() < bedtimeSuppressedUntil) return
        Timber.d("Starting bedtime sleep timer for ${bedtime.lengthMinutes} min")
        startDurationTimer(bedtime.lengthMinutes, bedtime = true)
    }

    private fun isInBedtimeWindow(): Boolean {
        val bedtime = settings.bedtime.value
        val now = LocalTime.now()
        return bedtime.enabled && bedtime.isInWindow(now.hour * 60 + now.minute)
    }

    private fun bedtimeWindowEndMillis(): Long {
        val end = settings.bedtime.value.endMinutes
        val now = ZonedDateTime.now()
        var at = now.with(LocalTime.of(end / 60, end % 60))
        if (!at.isAfter(now)) at = at.plusDays(1)
        return at.toInstant().toEpochMilli()
    }

    private fun pauseForSleepTimer() {
        val cast = castManager.get()
        if (cast.castState.value.isAbsCasting) cast.pause() else pause()
    }

    fun cancelSleepTimer() {
        if (activeSleepTimer != null && isInBedtimeWindow()) {
            bedtimeSuppressedUntil = bedtimeWindowEndMillis()
        }
        stopSleepTimer()
    }

    private fun stopSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        activeSleepTimer = null
        activeIsBedtime = false
        restoreSleepFade()
        endShakeWindow()
        playbackManager.setSleepTimer(null)
    }

    private fun planPausedSessionClose(sessionId: String?, playing: Boolean) {
        if (sessionId == null || sessionId.startsWith("local_")) return
        if (playing) {
            absSyncScheduler.cancelPausedSessionClose()
            return
        }
        val (serverId, userId) = audiobookshelfRepository.currentActiveContext ?: return
        absSyncScheduler.schedulePausedSessionClose(sessionId, serverId, userId)
    }

    fun saveAndEndAbsSession(): Job? {
        val state = playbackManager.playbackState.value
        val sessionId = state.sessionId ?: return null
        if (state.source == AudiobookSource.JELLYFIN) return null
        val listened = progressSyncer.takeListenedSeconds()
        Timber.d(
            "saveAndEndAbsSession: sessionId=$sessionId itemId=${state.itemId} episodeId=${state.episodeId} currentTime=${state.currentTime} listened=$listened",
        )
        return scope.launch {
            withContext(NonCancellable) {
                try {
                    val currentTime: Double
                    val duration: Double

                    val playlistChapter =
                        if (state.isPodcastPlaylist) {
                            state.currentChapter
                                ?: state.chapters.lastOrNull()?.takeIf {
                                    state.currentTime >= it.end
                                }
                        } else {
                            null
                        }

                    if (playlistChapter != null) {
                        currentTime = (state.currentTime - playlistChapter.start).coerceAtLeast(0.0)
                        duration = (playlistChapter.end - playlistChapter.start).coerceAtLeast(0.0)
                    } else {
                        currentTime = state.currentTime
                        duration = state.duration
                    }

                    if (sessionId.startsWith("local_")) {
                        val itemId = state.itemId
                        val episodeId = state.episodeId
                        val activeContext = audiobookshelfRepository.currentActiveContext
                        Timber.d(
                            "closeSession[local]: saving final position itemId=$itemId episodeId=$episodeId currentTime=$currentTime duration=$duration",
                        )
                        if (itemId != null && activeContext != null) {
                            val (serverId, userId) = activeContext
                            audiobookshelfRepository.updateProgress(
                                itemId = itemId,
                                episodeId = episodeId,
                                currentTime = currentTime,
                                duration = duration,
                                isFinished = duration > 0 && currentTime / duration >= 0.99,
                                timeListened = listened,
                            )
                            absSyncScheduler.scheduleSync(serverId, userId)
                            Timber.d("closeSession[local]: final position saved and sync scheduled")
                        } else {
                            Timber.w(
                                "closeSession[local]: itemId or activeContext is null, skipping final position save",
                            )
                        }
                        return@withContext
                    }

                    val itemId = state.itemId
                    if (itemId != null) {
                        progressSyncer.closeServerSession(
                            sessionId = sessionId,
                            itemId = itemId,
                            episodeId = state.episodeId,
                            currentTime = currentTime,
                            duration = duration,
                            listened = listened,
                        )
                    } else {
                        audiobookshelfRepository.closePlaybackSession(
                            sessionId = sessionId,
                            currentTime = currentTime,
                            timeListened = listened,
                            duration = duration,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Error closing session on server")
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun closeSession(stopService: Boolean = true): Job? {
        if (stopService || activeSleepTimer == SleepTimerKind.Chapter) stopSleepTimer()
        val state = playbackManager.playbackState.value
        val sessionId = state.sessionId
        if (sessionId != null && state.source == AudiobookSource.JELLYFIN) {
            jellyfinReporter.end(state.currentTime)
        }
        val finalSaveJob = saveAndEndAbsSession()

        controllerFuture?.let { future ->
            if (mediaController != null) {
                MediaController.releaseFuture(future)
            } else {
                future.cancel(false)
            }
        }
        mediaController = null
        controllerFuture = null

        val musicTrackAtClose = musicPlaybackManager.state.value.currentTrack
        Timber.d(
            "ABS closeSession: calling clearSession — musicTrack at this point=${musicTrackAtClose?.name}",
        )
        playbackManager.clearSession()
        Timber.d(
            "ABS closeSession: DONE — sessionId now=${playbackManager.playbackState.value.sessionId} musicTrack=${musicPlaybackManager.state.value.currentTrack?.name}",
        )
        if (sessionId != null && stopService) {
            context.startService(
                Intent(context, com.makd.afinity.player.AudioService::class.java)
                    .setAction(com.makd.afinity.player.AudioService.ACTION_STOP),
            )
        }
        return finalSaveJob
    }

    fun release() {
        closeSession()
    }

    suspend fun releaseIfAbsAndAwaitFinalSave() {
        if (playbackManager.playbackState.value.source == AudiobookSource.ABS) {
            releaseAndAwaitFinalSave()
        }
    }

    suspend fun releaseAndAwaitFinalSave() {
        val finalSaveJob = withContext(Dispatchers.Main.immediate) { closeSession() } ?: return
        val saved = withTimeoutOrNull(FINAL_SAVE_TIMEOUT_MS) { finalSaveJob.join() } != null
        if (!saved) Timber.w("Final Audiobookshelf save still running after sign-out wait")
    }

    fun releaseForEngineSwitch() {
        closeSession(stopService = false)
    }
}

private suspend fun <T> ListenableFuture<T>.await(): T {
    return suspendCancellableCoroutine { continuation ->
        addListener(
            {
                if (isCancelled) {
                    continuation.cancel()
                    return@addListener
                }
                try {
                    continuation.resume(Futures.getDone(this@await))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    continuation.resumeWithException(e)
                }
            },
            MoreExecutors.directExecutor(),
        )

        continuation.invokeOnCancellation { cancel(false) }
    }
}
