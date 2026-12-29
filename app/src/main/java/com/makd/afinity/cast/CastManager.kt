package com.makd.afinity.cast

import android.content.Context
import androidx.core.net.toUri
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaQueueData
import com.google.android.gms.cast.MediaQueueItem
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.MediaTrack
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.images.WebImage
import com.makd.afinity.data.image.ImageUrlResolver
import com.makd.afinity.data.manager.PlaybackStateManager
import com.makd.afinity.data.models.audiobookshelf.AudioTrack
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinitySourceType
import com.makd.afinity.data.models.media.missingChaptersVersionId
import com.makd.afinity.data.models.media.runtimeTicksFor
import com.makd.afinity.data.models.media.toServerSourceId
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.music.RepeatMode
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.media.VersionDetailsLoader
import com.makd.afinity.data.repository.playback.PlaybackRepository
import com.makd.afinity.ui.components.formatRuntimeTicks
import com.makd.afinity.ui.player.PlaylistManager
import com.makd.afinity.ui.utils.formatEpisodeDesignator
import com.makd.afinity.ui.utils.formatEpisodeDesignatorWithTitle
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.UUID
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.api.MediaStreamType
import org.json.JSONObject
import timber.log.Timber

fun Context.hasGooglePlayServices(): Boolean =
    GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(this) ==
        ConnectionResult.SUCCESS

private const val DEFAULT_MAX_BITRATE = 16_000_000
const val MIN_CAST_SPEED = 0.5f
const val MAX_CAST_SPEED = 2.0f
private const val MUSIC_TRACK_ID_KEY = "afinityTrackId"
private val MUSIC_STREAM_ID_REGEX = Regex("/Audio/([0-9a-fA-F-]{32,36})/stream")

@Singleton
class CastManager
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val playbackRepository: PlaybackRepository,
    private val playbackStateManager: PlaybackStateManager,
    private val castDeviceProfileFactory: CastDeviceProfileFactory,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val preferencesRepository: PreferencesRepository,
    private val mediaRepository: dagger.Lazy<MediaRepository>,
    private val versionDetailsLoader: dagger.Lazy<VersionDetailsLoader>,
    private val imageUrlResolver: ImageUrlResolver,
    private val playlistManager: dagger.Lazy<PlaylistManager>,
) {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val _castState = MutableStateFlow(CastSessionState())
    val castState: StateFlow<CastSessionState> = _castState.asStateFlow()

    private val _castEvents = MutableSharedFlow<CastEvent>(extraBufferCapacity = 8)
    val castEvents = _castEvents.asSharedFlow()

    val isCasting: Boolean
        get() = _castState.value.isConnected

    var videoRemoteAttached: Boolean = false

    private var castContext: CastContext? = null
    private val castReady = CompletableDeferred<Boolean>()
    private val castInitExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "cast-init").apply { isDaemon = true }
    }
    private var castSession: CastSession? = null
    private var remoteMediaClient: RemoteMediaClient? = null

    private var progressReportingJob: Job? = null
    private var positionPollingJob: Job? = null
    private var volumeDebounceJob: Job? = null

    private var currentServerBaseUrl: String? = null
    private var currentEnableHevc: Boolean = false
    private var absAudioTracks: List<AudioTrack> = emptyList()
    private var absTrackStartOffsets: Map<Int, Long> = emptyMap()

    private var castItemStarted = false

    private var musicCastTrackId: UUID? = null
    private var musicCastPlaySessionId: String? = null
    private var musicCastPositionMs: Long = 0L
    private var musicCastProgressJob: Job? = null

    suspend fun awaitCastReady(): Boolean = castReady.await()

    fun initialize(context: Context) {
        scope.launch {
            try {
                val available = withContext(Dispatchers.IO) { context.hasGooglePlayServices() }
                if (!available) {
                    Timber.w("Google Play services unavailable, Chromecast disabled")
                    castReady.complete(false)
                    return@launch
                }
                CastContext.getSharedInstance(context, castInitExecutor)
                    .addOnSuccessListener { sharedContext ->
                        castContext = sharedContext
                        val sessionManager = sharedContext.sessionManager
                        sessionManager.addSessionManagerListener(
                            castSessionManagerListener,
                            CastSession::class.java,
                        )
                        sessionManager.currentCastSession
                            ?.takeIf { it.isConnected && castSession == null }
                            ?.let { castSessionManagerListener.onSessionResumed(it, false) }
                        castReady.complete(true)
                        Timber.d("CastContext ready")
                    }
                    .addOnFailureListener { e ->
                        Timber.e(e, "Failed to initialize CastContext")
                        castReady.complete(false)
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to initialize CastManager")
                castReady.complete(false)
            }
        }
    }

    fun loadMedia(
        item: AfinityItem,
        serverBaseUrl: String,
        mediaSourceId: String,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
        startPositionMs: Long = 0L,
        maxBitrate: Int = DEFAULT_MAX_BITRATE,
        enableHevc: Boolean = false,
    ) {
        scope.launch {
            try {
                val client = remoteMediaClient
                if (client == null) {
                    Timber.e("RemoteMediaClient is null, cannot load media")
                    _castEvents.emit(CastEvent.PlaybackError("Not connected to a cast device"))
                    return@launch
                }

                currentServerBaseUrl = serverBaseUrl
                currentEnableHevc = enableHevc

                val resolvedMaxBitrate =
                    if (maxBitrate <= 0) {
                        withContext(Dispatchers.IO) { playbackRepository.detectMaxBitrate() }
                            ?: DEFAULT_MAX_BITRATE
                    } else {
                        maxBitrate
                    }

                val deviceProfile =
                    castDeviceProfileFactory.createProfile(enableHevc, resolvedMaxBitrate)

                val playbackInfo =
                    withContext(Dispatchers.IO) {
                        playbackRepository.getPlaybackInfoForCast(
                            itemId = item.id,
                            deviceProfile = deviceProfile,
                            maxStreamingBitrate = resolvedMaxBitrate,
                            maxAudioChannels = 6,
                            audioStreamIndex = audioStreamIndex,
                            subtitleStreamIndex = subtitleStreamIndex,
                            mediaSourceId = mediaSourceId.toServerSourceId(),
                            startTimeTicks = startPositionMs * 10_000L,
                        )
                    }

                if (playbackInfo == null) {
                    Timber.e("Failed to get playback info for cast")
                    _castEvents.emit(CastEvent.PlaybackError("Failed to get playback info"))
                    return@launch
                }

                val mediaSource = playbackInfo.mediaSources.firstOrNull()
                if (mediaSource == null) {
                    Timber.e("No media source available for cast")
                    _castEvents.emit(CastEvent.PlaybackError("No media source available"))
                    return@launch
                }

                val streamUrl =
                    if (mediaSource.transcodingUrl != null) {
                        serverBaseUrl.trimEnd('/') + mediaSource.transcodingUrl
                    } else {
                        withContext(Dispatchers.IO) {
                            playbackRepository.getStreamUrl(
                                itemId = item.id,
                                mediaSourceId = mediaSource.id ?: mediaSourceId,
                                audioStreamIndex = audioStreamIndex,
                                subtitleStreamIndex = subtitleStreamIndex,
                            )
                        }
                            ?: run {
                                _castEvents.emit(
                                    CastEvent.PlaybackError("Failed to get stream URL"),
                                )
                                return@launch
                            }
                    }

                val isTranscoding = mediaSource.transcodingUrl != null
                val playMethod = if (isTranscoding) "Transcode" else "DirectPlay"
                val playSessionId = playbackInfo.playSessionId ?: ""

                val contentType =
                    when {
                        isTranscoding && streamUrl.contains(".m3u8") -> "application/x-mpegURL"
                        isTranscoding -> "video/mp2t"
                        else ->
                            when (mediaSource.container?.lowercase()) {
                                "mkv",
                                "matroska" -> "video/x-matroska"
                                "webm" -> "video/webm"
                                "ts" -> "video/mp2t"
                                else -> "video/mp4"
                            }
                    }

                Timber.d(
                    "Cast stream URL: $streamUrl (method: $playMethod, contentType: $contentType)",
                )

                val apiToken =
                    withContext(Dispatchers.IO) { securePreferencesRepository.getAccessToken() }
                        ?: ""
                val textSubtitleCodecs = setOf("srt", "subrip", "vtt", "webvtt")
                val textSubtitleStreams =
                    mediaSource.mediaStreams
                        ?.filter { stream ->
                            stream.type == MediaStreamType.SUBTITLE &&
                                stream.codec?.lowercase() in textSubtitleCodecs
                        }
                        .orEmpty()
                val mediaTracks = textSubtitleStreams.map { stream ->
                    val subUrl =
                        "${serverBaseUrl.trimEnd('/')}/Videos/${item.id}/" +
                            "${mediaSource.id ?: mediaSourceId}/Subtitles/${stream.index}/Stream.vtt" +
                            "?api_key=$apiToken"
                    MediaTrack.Builder(stream.index.toLong(), MediaTrack.TYPE_TEXT)
                        .setName(stream.displayTitle ?: stream.language ?: "Subtitle")
                        .setSubtype(MediaTrack.SUBTYPE_SUBTITLES)
                        .setContentId(subUrl)
                        .setContentType("text/vtt")
                        .setLanguage(stream.language ?: "und")
                        .build()
                }
                val activeTrackIds: LongArray? =
                    if (
                        subtitleStreamIndex != null &&
                            textSubtitleStreams.any { it.index == subtitleStreamIndex }
                    ) {
                        longArrayOf(subtitleStreamIndex.toLong())
                    } else {
                        null
                    }

                val artworkUrl =
                    imageUrlResolver.resolveNow(item.images.primary?.toString())?.takeIf {
                        it.startsWith("http")
                    } ?: "${serverBaseUrl.trimEnd('/')}/Items/${item.id}/Images/Primary"
                val runtimeTicks = item.runtimeTicksFor(mediaSource.id ?: mediaSourceId)
                val metadata =
                    buildVideoMetadata(item, runtimeTicks).apply {
                        addImage(WebImage(artworkUrl.toUri()))
                    }

                val mediaInfo =
                    MediaInfo.Builder(streamUrl)
                        .setContentType(contentType)
                        .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                        .setMetadata(metadata)
                        .setMediaTracks(mediaTracks.ifEmpty { null })
                        .build()

                val loadRequest =
                    MediaLoadRequestData.Builder()
                        .setMediaInfo(mediaInfo)
                        .setAutoplay(true)
                        .setCurrentTime(startPositionMs)
                        .setActiveTrackIds(activeTrackIds)
                        .build()

                Timber.d("Cast loadMedia: startPositionMs=$startPositionMs")
                client.load(loadRequest)

                castItemStarted = false
                val castSourceId = mediaSource.id ?: mediaSourceId
                val versionId = item.missingChaptersVersionId(castSourceId)
                val knownChapters =
                    if (versionId == null) item.chapters
                    else versionDetailsLoader.get().cachedChapters(versionId)
                _castState.value =
                    _castState.value.copy(
                        currentItem = item,
                        currentItemId = item.id,
                        chapters = knownChapters.orEmpty(),
                        mediaSourceId = castSourceId,
                        sessionId = playSessionId,
                        audioStreamIndex = audioStreamIndex,
                        subtitleStreamIndex = subtitleStreamIndex,
                        castBitrate = resolvedMaxBitrate,
                        duration = runtimeTicks / 10000,
                        playMethod = playMethod,
                        serverBaseUrl = serverBaseUrl,
                        enableHevc = enableHevc,
                        loadedTextTrackIndices = textSubtitleStreams.map { it.index }.toSet(),
                    )
                if (versionId != null && knownChapters == null) {
                    loadVersionChapters(item.id, castSourceId, versionId)
                }

                withContext(Dispatchers.IO) {
                    playbackRepository.reportPlaybackStart(
                        itemId = item.id,
                        sessionId = playSessionId,
                        mediaSourceId = mediaSource.id ?: mediaSourceId,
                        audioStreamIndex = audioStreamIndex,
                        subtitleStreamIndex = subtitleStreamIndex,
                        playMethod = playMethod,
                    )
                }

                playbackStateManager.trackPlaybackSession(
                    sessionId = playSessionId,
                    itemId = item.id,
                    mediaSourceId = mediaSource.id ?: mediaSourceId,
                )

                startProgressReporting()
                startPositionPolling()

                _castEvents.emit(CastEvent.PlaybackStarted(item.id))
                Timber.d("Cast media loaded: ${item.name}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load media on cast device")
                _castEvents.emit(CastEvent.PlaybackError("Failed to load media: ${e.message}"))
            }
        }
    }

    private fun loadVersionChapters(itemId: UUID, sourceId: String, versionId: UUID) {
        scope.launch {
            val chapters = versionDetailsLoader.get().chapters(versionId) ?: return@launch
            _castState.update { state ->
                if (state.currentItemId == itemId && state.mediaSourceId == sourceId) {
                    state.copy(chapters = chapters)
                } else {
                    state
                }
            }
        }
    }

    private fun buildVideoMetadata(item: AfinityItem, runtimeTicks: Long): MediaMetadata =
        when (item) {
            is AfinityEpisode ->
                MediaMetadata(MediaMetadata.MEDIA_TYPE_TV_SHOW).apply {
                    putString(MediaMetadata.KEY_TITLE, item.name)
                    putString(MediaMetadata.KEY_SERIES_TITLE, item.seriesName)
                    putInt(MediaMetadata.KEY_SEASON_NUMBER, item.parentIndexNumber)
                    putInt(MediaMetadata.KEY_EPISODE_NUMBER, item.indexNumber)
                    item.premiereDate?.let {
                        putDate(MediaMetadata.KEY_BROADCAST_DATE, it.toCalendar())
                    }
                    putString(MediaMetadata.KEY_SUBTITLE, episodeSubtitle(item))
                }
            is AfinityMovie ->
                MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
                    putString(MediaMetadata.KEY_TITLE, item.name)
                    (item.premiereDate
                            ?: item.productionYear?.let { LocalDateTime.of(it, 1, 1, 0, 0) })
                        ?.let { putDate(MediaMetadata.KEY_RELEASE_DATE, it.toCalendar()) }
                    movieSubtitle(item, runtimeTicks)?.let {
                        putString(MediaMetadata.KEY_SUBTITLE, it)
                    }
                }
            else ->
                MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
                    putString(MediaMetadata.KEY_TITLE, item.name)
                }
        }

    private fun episodeSubtitle(episode: AfinityEpisode): String =
        formatEpisodeDesignatorWithTitle(
            context,
            formatEpisodeDesignator(context, episode),
            episode.seriesName,
        )

    private fun movieSubtitle(movie: AfinityMovie, runtimeTicks: Long): String? {
        movie.tagline
            ?.takeIf { it.isNotBlank() }
            ?.let {
                return it
            }
        val runtime = runtimeTicks.takeIf { it > 0 }?.let { formatRuntimeTicks(context, it) }
        return listOfNotNull(movie.officialRating?.takeIf { it.isNotBlank() }, runtime)
            .joinToString(" • ")
            .ifEmpty { null }
    }

    private fun LocalDateTime.toCalendar(): Calendar =
        GregorianCalendar.from(atZone(ZoneOffset.UTC))

    fun loadMusicQueue(
        tracks: List<AfinityTrack>,
        startIndex: Int,
        startPositionMs: Long,
        serverBaseUrl: String,
        token: String,
        repeatMode: RepeatMode = RepeatMode.OFF,
    ) {
        scope.launch {
            try {
                val client =
                    remoteMediaClient
                        ?: run {
                            _castEvents.emit(
                                CastEvent.PlaybackError("Not connected to a cast device"),
                            )
                            return@launch
                        }

                val base = serverBaseUrl.trimEnd('/')

                val queueItems =
                    withContext(Dispatchers.Default) {
                        tracks.map { track ->
                            val streamUrl =
                                "$base/Audio/${track.id}/stream?static=true&api_key=$token"
                            val durationMs = track.runtimeTicks / 10_000

                            val metadata =
                                MediaMetadata(MediaMetadata.MEDIA_TYPE_MUSIC_TRACK).apply {
                                    putString(MediaMetadata.KEY_TITLE, track.name)
                                    track.artist?.let { putString(MediaMetadata.KEY_ARTIST, it) }
                                    track.album?.let {
                                        putString(MediaMetadata.KEY_ALBUM_TITLE, it)
                                    }
                                    imageUrlResolver
                                        .resolveNow(track.images.primary?.toString())
                                        ?.let {
                                            addImage(WebImage(it.toUri()))
                                        }
                                }

                            val mediaInfo =
                                MediaInfo.Builder(streamUrl)
                                    .setContentType("audio/mpeg")
                                    .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                                    .setStreamDuration(durationMs)
                                    .setMetadata(metadata)
                                    .setCustomData(
                                        JSONObject().put(MUSIC_TRACK_ID_KEY, track.id.toString()),
                                    )
                                    .build()

                            MediaQueueItem.Builder(mediaInfo).build()
                        }
                    }
                if (remoteMediaClient !== client) return@launch

                val queueData =
                    MediaQueueData.Builder()
                        .setItems(queueItems)
                        .setStartIndex(startIndex)
                        .setStartTime(startPositionMs)
                        .setRepeatMode(repeatMode.toCastRepeatMode())
                        .build()

                val loadRequest =
                    MediaLoadRequestData.Builder().setQueueData(queueData).setAutoplay(true).build()

                client.load(loadRequest)
                _castState.update { it.copy(isMusicCasting = true) }
                startPositionPolling()

                Timber.d(
                    "Music queue loaded to Cast: ${tracks.size} tracks, starting at $startIndex",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load music queue on cast device")
                _castEvents.emit(CastEvent.PlaybackError("Failed to load music: ${e.message}"))
            }
        }
    }

    fun setMusicRepeatMode(mode: RepeatMode) {
        try {
            remoteMediaClient?.queueSetRepeatMode(mode.toCastRepeatMode(), null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to set cast repeat mode")
        }
    }

    private fun RepeatMode.toCastRepeatMode(): Int =
        when (this) {
            RepeatMode.OFF -> MediaStatus.REPEAT_MODE_REPEAT_OFF
            RepeatMode.ALL -> MediaStatus.REPEAT_MODE_REPEAT_ALL
            RepeatMode.ONE -> MediaStatus.REPEAT_MODE_REPEAT_SINGLE
        }

    fun skipMusicTrack(forward: Boolean) {
        scope.launch {
            try {
                if (forward) remoteMediaClient?.queueNext(null)
                else remoteMediaClient?.queuePrev(null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to skip music track on cast device")
            }
        }
    }

    fun loadAbsSession(
        tracks: List<AudioTrack>,
        startGlobalTimeSeconds: Double,
        displayTitle: String,
        author: String?,
        coverUrl: String?,
        baseUrl: String,
        token: String,
        playbackSpeed: Float = 1.0f,
        tokenParam: String = "token",
    ) {
        scope.launch {
            try {
                val client =
                    remoteMediaClient
                        ?: run {
                            _castEvents.emit(
                                CastEvent.PlaybackError("Not connected to a cast device"),
                            )
                            return@launch
                        }

                val startTrackIndex =
                    tracks.indexOfLast { it.startOffset <= startGlobalTimeSeconds }.coerceAtLeast(0)
                val startPositionInTrackMs =
                    ((startGlobalTimeSeconds - tracks[startTrackIndex].startOffset) * 1000).toLong()

                absAudioTracks = tracks
                absTrackStartOffsets = emptyMap()

                val queueItems = tracks.map { track ->
                    val streamUrl =
                        buildAbsStreamUrl(track.contentUrl ?: "", baseUrl, token, tokenParam)
                    val durationMs = (track.duration * 1000).toLong()
                    val contentType = track.mimeType ?: "audio/mpeg"

                    val metadata =
                        MediaMetadata(MediaMetadata.MEDIA_TYPE_MUSIC_TRACK).apply {
                            putString(MediaMetadata.KEY_TITLE, displayTitle)
                            author?.let { putString(MediaMetadata.KEY_ARTIST, it) }
                            imageUrlResolver.resolveNow(coverUrl)?.let {
                                addImage(WebImage(it.toUri()))
                            }
                        }

                    val mediaInfo =
                        MediaInfo.Builder(streamUrl)
                            .setContentType(contentType)
                            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                            .setStreamDuration(durationMs)
                            .setMetadata(metadata)
                            .build()

                    MediaQueueItem.Builder(mediaInfo).build()
                }

                val queueData =
                    MediaQueueData.Builder()
                        .setItems(queueItems)
                        .setStartIndex(startTrackIndex)
                        .setStartTime(startPositionInTrackMs)
                        .build()

                val castSpeed = playbackSpeed.coerceIn(MIN_CAST_SPEED, MAX_CAST_SPEED)
                val loadRequest =
                    MediaLoadRequestData.Builder()
                        .setQueueData(queueData)
                        .setAutoplay(true)
                        .setPlaybackRate(castSpeed.toDouble())
                        .build()

                client.load(loadRequest)
                _castState.update { it.copy(isAbsCasting = true, playbackSpeed = castSpeed) }
                startPositionPolling()

                Timber.d(
                    "ABS loaded to Cast: ${tracks.size} tracks, starting at index $startTrackIndex, pos ${startPositionInTrackMs}ms",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load ABS session on cast device")
                _castEvents.emit(CastEvent.PlaybackError("Failed to load audiobook: ${e.message}"))
            }
        }
    }

    fun seekAbsGlobalPosition(globalPositionMs: Long) {
        scope.launch {
            try {
                val client = remoteMediaClient ?: return@launch
                val sorted = absTrackStartOffsets.entries.sortedBy { it.value }
                val targetEntry = sorted.lastOrNull { it.value <= globalPositionMs }
                if (targetEntry != null) {
                    val positionWithinTrackMs = globalPositionMs - targetEntry.value
                    val currentItemId = client.mediaStatus?.currentItemId
                    if (currentItemId == targetEntry.key) {
                        client.seek(
                            MediaSeekOptions.Builder().setPosition(positionWithinTrackMs).build(),
                        )
                    } else {
                        client.queueJumpToItem(targetEntry.key, positionWithinTrackMs, null)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to seek ABS position on cast device")
            }
        }
    }

    private fun buildAbsStreamUrl(
        contentUrl: String,
        baseUrl: String,
        token: String,
        tokenParam: String,
    ): String {
        val url =
            if (contentUrl.startsWith("http") || contentUrl.startsWith("file")) contentUrl
            else "$baseUrl$contentUrl"
        if (token.isEmpty()) return url
        val separator = if ('?' in url) "&" else "?"
        return "$url$separator$tokenParam=$token"
    }

    fun play() {
        remoteMediaClient?.play()
    }

    fun pause() {
        remoteMediaClient?.pause()
    }

    fun seekTo(positionMs: Long) {
        remoteMediaClient?.seek(MediaSeekOptions.Builder().setPosition(positionMs).build())
    }

    fun seekToNextChapter() {
        val chapters = _castState.value.chapters
        if (chapters.isEmpty()) return
        val currentPosition = _castState.value.currentPosition
        val nextChapter = chapters.find { it.startPosition > currentPosition + 1000 } ?: return
        seekTo(nextChapter.startPosition)
    }

    fun seekToPreviousChapter() {
        val chapters = _castState.value.chapters
        if (chapters.isEmpty()) return
        val currentPosition = _castState.value.currentPosition
        val currentChapterIndex = chapters.indexOfLast { it.startPosition <= currentPosition }
        if (currentChapterIndex == -1) return

        val currentChapter = chapters[currentChapterIndex]
        val targetPosition =
            if (currentPosition - currentChapter.startPosition > 3000) {
                currentChapter.startPosition
            } else if (currentChapterIndex > 0) {
                chapters[currentChapterIndex - 1].startPosition
            } else {
                0L
            }
        seekTo(targetPosition)
    }

    fun stop() {
        stopMusicCastReport()
        scope.launch {
            try {
                reportFinalPosition()
                remoteMediaClient?.stop()
                stopProgressReporting()
                stopPositionPolling()
                resetPlaybackState()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error stopping cast playback")
            }
        }
    }

    fun setVolume(volume: Double) {
        volumeDebounceJob?.cancel()
        volumeDebounceJob = scope.launch {
            delay(300.milliseconds)
            try {
                castSession?.volume = volume.coerceIn(0.0, 1.0)
                _castState.update { it.copy(volume = volume.coerceIn(0.0, 1.0)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set cast volume")
            }
        }
    }

    fun setPlaybackSpeed(speed: Float): Float {
        val applied = speed.coerceIn(MIN_CAST_SPEED, MAX_CAST_SPEED)
        remoteMediaClient?.setPlaybackRate(applied.toDouble())
        _castState.update { it.copy(playbackSpeed = applied) }
        return applied
    }

    fun switchAudioTrack(
        audioStreamIndex: Int,
        item: AfinityItem,
        serverBaseUrl: String,
        mediaSourceId: String,
        subtitleStreamIndex: Int?,
        maxBitrate: Int,
        enableHevc: Boolean,
    ) {
        scope.launch {
            val currentPosition = _castState.value.currentPosition
            remoteMediaClient?.stop()
            stopProgressReporting()
            stopPositionPolling()
            loadMedia(
                item = item,
                serverBaseUrl = serverBaseUrl,
                mediaSourceId = mediaSourceId,
                audioStreamIndex = audioStreamIndex,
                subtitleStreamIndex = subtitleStreamIndex,
                startPositionMs = currentPosition,
                maxBitrate = maxBitrate,
                enableHevc = enableHevc,
            )
        }
    }

    fun switchSubtitleTrack(
        subtitleStreamIndex: Int?,
        item: AfinityItem,
        serverBaseUrl: String,
        mediaSourceId: String,
        audioStreamIndex: Int?,
        maxBitrate: Int,
        enableHevc: Boolean,
    ) {
        scope.launch {
            val state = _castState.value
            val loadedIndices = state.loadedTextTrackIndices

            val currentIsClean =
                state.subtitleStreamIndex == null || state.subtitleStreamIndex in loadedIndices
            val targetIsLoaded = subtitleStreamIndex == null || subtitleStreamIndex in loadedIndices

            if (currentIsClean && targetIsLoaded) {
                val trackIds =
                    if (subtitleStreamIndex != null) {
                        longArrayOf(subtitleStreamIndex.toLong())
                    } else {
                        longArrayOf()
                    }
                remoteMediaClient?.setActiveMediaTracks(trackIds)?.setResultCallback { result ->
                    if (result.status.isSuccess) {
                        _castState.value =
                            _castState.value.copy(subtitleStreamIndex = subtitleStreamIndex)
                        Timber.d("Cast subtitle switched natively to index $subtitleStreamIndex")
                    } else {
                        Timber.w("Native subtitle switch failed (${result.status.statusCode})")
                    }
                }
            } else {
                val currentPosition = state.currentPosition
                remoteMediaClient?.stop()
                stopProgressReporting()
                stopPositionPolling()
                loadMedia(
                    item = item,
                    serverBaseUrl = serverBaseUrl,
                    mediaSourceId = mediaSourceId,
                    audioStreamIndex = audioStreamIndex,
                    subtitleStreamIndex = subtitleStreamIndex,
                    startPositionMs = currentPosition,
                    maxBitrate = maxBitrate,
                    enableHevc = enableHevc,
                )
            }
        }
    }

    fun changeBitrate(
        bitrate: Int,
        item: AfinityItem,
        serverBaseUrl: String,
        mediaSourceId: String,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
        enableHevc: Boolean,
    ) {
        scope.launch {
            val currentPosition = _castState.value.currentPosition
            remoteMediaClient?.stop()
            stopProgressReporting()
            stopPositionPolling()
            loadMedia(
                item = item,
                serverBaseUrl = serverBaseUrl,
                mediaSourceId = mediaSourceId,
                audioStreamIndex = audioStreamIndex,
                subtitleStreamIndex = subtitleStreamIndex,
                startPositionMs = currentPosition,
                maxBitrate = bitrate,
                enableHevc = enableHevc,
            )
        }
    }

    fun disconnect() {
        scope.launch {
            try {
                castContext?.sessionManager?.endCurrentSession(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error disconnecting cast session")
            }
        }
    }

    fun release() {
        stopProgressReporting()
        stopPositionPolling()
        volumeDebounceJob?.cancel()
        castContext
            ?.sessionManager
            ?.removeSessionManagerListener(castSessionManagerListener, CastSession::class.java)
        castContext = null
        scope.cancel()
        Timber.d("CastManager released")
    }

    private fun startProgressReporting() {
        stopProgressReporting()
        progressReportingJob = scope.launch {
            while (true) {
                delay(10.seconds)
                reportProgress()
            }
        }
    }

    private fun stopProgressReporting() {
        progressReportingJob?.cancel()
        progressReportingJob = null
    }

    private fun startPositionPolling() {
        stopPositionPolling()
        positionPollingJob = scope.launch {
            while (true) {
                delay(1.seconds)
                updatePositionFromRemote()
            }
        }
    }

    private fun stopPositionPolling() {
        positionPollingJob?.cancel()
        positionPollingJob = null
    }

    private fun updatePositionFromRemote() {
        try {
            val client = remoteMediaClient ?: return
            val position = client.approximateStreamPosition
            if (position >= 0) {
                if (_castState.value.isAbsCasting && absTrackStartOffsets.isNotEmpty()) {
                    val currentItemId = client.mediaStatus?.currentItemId
                    val trackStartOffsetMs = absTrackStartOffsets[currentItemId] ?: 0L
                    val globalPositionMs = trackStartOffsetMs + position
                    _castState.update { it.copy(currentPosition = globalPositionMs) }
                    playbackStateManager.updatePlaybackPosition(globalPositionMs)
                } else {
                    _castState.update { it.copy(currentPosition = position) }
                    playbackStateManager.updatePlaybackPosition(position)
                }
            }

            val mediaStatus = client.mediaStatus
            if (mediaStatus != null) {
                val isPlaying = mediaStatus.playerState == MediaStatus.PLAYER_STATE_PLAYING
                val isPaused = mediaStatus.playerState == MediaStatus.PLAYER_STATE_PAUSED
                val isBuffering = mediaStatus.playerState == MediaStatus.PLAYER_STATE_BUFFERING
                val duration = mediaStatus.mediaInfo?.streamDuration ?: 0L

                _castState.value =
                    _castState.value.copy(
                        isPlaying = isPlaying,
                        isPaused = isPaused,
                        isBuffering = isBuffering,
                        duration = if (duration > 0) duration else _castState.value.duration,
                    )
            }

            val session = castSession
            if (session != null) {
                _castState.value =
                    _castState.value.copy(volume = session.volume, isMuted = session.isMute)
            }

            syncMusicCastReport()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Error polling cast position")
        }
    }

    private fun syncMusicCastReport() {
        if (!_castState.value.isMusicCasting) return
        val client = remoteMediaClient ?: return
        val trackId = currentMusicCastTrackId(client)
        if (trackId == musicCastTrackId) {
            if (trackId != null) {
                musicCastPositionMs = client.approximateStreamPosition.coerceAtLeast(0L)
            }
            return
        }
        stopMusicCastReport()
        if (trackId != null) startMusicCastReport(trackId)
        _castState.update { it.copy(musicTrackId = trackId) }
    }

    private fun currentMusicCastTrackId(client: RemoteMediaClient): UUID? {
        val status = client.mediaStatus ?: return null
        if (status.playerState == MediaStatus.PLAYER_STATE_IDLE) return null
        val info = client.mediaInfo ?: return null
        val rawId =
            info.customData?.optString(MUSIC_TRACK_ID_KEY).orEmpty().ifEmpty {
                MUSIC_STREAM_ID_REGEX.find(info.contentId.orEmpty())?.groupValues?.get(1).orEmpty()
            }
        return runCatching { UUID.fromString(rawId) }.getOrNull()
    }

    private fun startMusicCastReport(trackId: UUID) {
        val playSessionId = UUID.randomUUID().toString()
        musicCastTrackId = trackId
        musicCastPlaySessionId = playSessionId
        musicCastPositionMs = 0L
        scope.launch {
            playbackRepository.reportPlaybackStart(
                itemId = trackId,
                sessionId = playSessionId,
                mediaSourceId = trackId.toString(),
            )
        }
        musicCastProgressJob?.cancel()
        musicCastProgressJob = scope.launch {
            while (true) {
                delay(10.seconds)
                val state = _castState.value
                playbackRepository.reportPlaybackProgress(
                    itemId = trackId,
                    sessionId = playSessionId,
                    positionTicks = musicCastPositionMs * 10_000,
                    isPaused = state.isPaused,
                    isMuted = state.isMuted,
                )
            }
        }
    }

    private fun stopMusicCastReport() {
        val trackId = musicCastTrackId ?: return
        val playSessionId = musicCastPlaySessionId ?: return
        val positionMs = musicCastPositionMs
        musicCastProgressJob?.cancel()
        musicCastProgressJob = null
        musicCastTrackId = null
        musicCastPlaySessionId = null
        musicCastPositionMs = 0L
        scope.launch {
            playbackRepository.reportPlaybackStop(
                itemId = trackId,
                sessionId = playSessionId,
                positionTicks = positionMs * 10_000,
                mediaSourceId = trackId.toString(),
            )
        }
    }

    private suspend fun reportProgress() {
        val state = _castState.value
        val itemId = state.currentItemId ?: return
        val sessionId = state.sessionId ?: return

        withContext(Dispatchers.IO) {
            playbackRepository.reportPlaybackProgress(
                itemId = itemId,
                sessionId = sessionId,
                positionTicks = state.currentPosition * 10000,
                isPaused = state.isPaused,
                isMuted = state.isMuted,
                audioStreamIndex = state.audioStreamIndex,
                subtitleStreamIndex = state.subtitleStreamIndex,
                playMethod = state.playMethod,
                mediaSourceId = state.mediaSourceId,
            )
        }
    }

    private suspend fun reportFinalPosition() {
        val state = _castState.value
        val itemId = state.currentItemId ?: return
        val sessionId = state.sessionId ?: return
        val mediaSourceId = state.mediaSourceId ?: return

        withContext(Dispatchers.IO) {
            playbackRepository.reportPlaybackStop(
                itemId = itemId,
                sessionId = sessionId,
                positionTicks = state.currentPosition * 10000,
                mediaSourceId = mediaSourceId,
            )
        }

        playbackStateManager.notifyPlaybackStopped(itemId, state.currentPosition)
    }

    private fun resetPlaybackState() {
        _castState.value =
            _castState.value.copy(
                isPlaying = false,
                isPaused = false,
                isBuffering = false,
                currentPosition = 0L,
                duration = 0L,
                currentItem = null,
                currentItemId = null,
                chapters = emptyList(),
                mediaSourceId = null,
                sessionId = null,
                audioStreamIndex = null,
                subtitleStreamIndex = null,
                isMusicCasting = false,
                isAbsCasting = false,
                musicTrackId = null,
            )
        absAudioTracks = emptyList()
        absTrackStartOffsets = emptyMap()
        castItemStarted = false
    }

    private fun handleCastItemCompletion() {
        val state = _castState.value
        val itemId = state.currentItemId ?: return
        val status = remoteMediaClient?.mediaStatus ?: return
        when (status.playerState) {
            MediaStatus.PLAYER_STATE_PLAYING,
            MediaStatus.PLAYER_STATE_PAUSED,
            MediaStatus.PLAYER_STATE_BUFFERING -> castItemStarted = true

            MediaStatus.PLAYER_STATE_IDLE -> {
                if (!castItemStarted) return
                if (status.idleReason != MediaStatus.IDLE_REASON_FINISHED) return
                val sessionId = state.sessionId ?: return
                val mediaSourceId = state.mediaSourceId ?: return
                val endPositionMs =
                    if (state.duration > 0) state.duration else state.currentPosition
                stopProgressReporting()
                stopPositionPolling()
                resetPlaybackState()
                scope.launch {
                    playbackRepository.reportPlaybackStop(
                        itemId = itemId,
                        sessionId = sessionId,
                        positionTicks = endPositionMs * 10000,
                        mediaSourceId = mediaSourceId,
                    )
                    playbackStateManager.notifyPlaybackStopped(
                        itemId = itemId,
                        positionMs = endPositionMs,
                        isEnded = true,
                    )
                    _castEvents.emit(CastEvent.PlaybackFinished(itemId))
                    if (!videoRemoteAttached) autoAdvanceVideo(state)
                }
            }
        }
    }

    private suspend fun autoAdvanceVideo(finished: CastSessionState) {
        try {
            val serverBaseUrl = finished.serverBaseUrl ?: return
            if (!preferencesRepository.getAutoPlay()) return
            val queue = playlistManager.get()
            if (!queue.canAutoAdvance()) return
            queue.markCurrentItemAsPlayed()
            val next = queue.next() ?: return
            val fullItem =
                if (next.sources.isEmpty()) {
                    withContext(Dispatchers.IO) { mediaRepository.get().getItemById(next.id) }
                        ?: return
                } else {
                    next
                }
            val mediaSourceId =
                fullItem.sources.firstOrNull { it.type != AfinitySourceType.LOCAL }?.id
                    ?: fullItem.sources.firstOrNull()?.id
                    ?: return
            Timber.d("Cast episode ended with no remote open, advancing to ${fullItem.name}")
            loadMedia(
                item = fullItem,
                serverBaseUrl = serverBaseUrl,
                mediaSourceId = mediaSourceId,
                maxBitrate = finished.castBitrate,
                enableHevc = finished.enableHevc,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to auto-advance cast episode")
        }
    }

    private fun attachSession(session: CastSession) {
        val client = session.remoteMediaClient
        if (client !== remoteMediaClient) {
            remoteMediaClient?.unregisterCallback(remoteMediaClientCallback)
            client?.registerCallback(remoteMediaClientCallback)
        }
        castSession = session
        remoteMediaClient = client
    }

    private val castSessionManagerListener =
        object : SessionManagerListener<CastSession> {
            override fun onSessionStarting(session: CastSession) {
                Timber.d("Cast session starting")
            }

            override fun onSessionStarted(session: CastSession, sessionId: String) {
                val deviceName = session.castDevice?.friendlyName
                val volume = session.volume
                val isMuted = session.isMute
                Timber.d("Cast session started: $deviceName")
                attachSession(session)

                _castState.value =
                    _castState.value.copy(
                        isConnected = true,
                        deviceName = deviceName,
                        volume = volume,
                        isMuted = isMuted,
                    )

                scope.launch {
                    _castEvents.emit(CastEvent.Connected(deviceName ?: "Unknown Device"))
                }
            }

            override fun onSessionStartFailed(session: CastSession, error: Int) {
                Timber.e("Cast session start failed with error: $error")
                scope.launch {
                    _castEvents.emit(CastEvent.PlaybackError("Failed to connect to cast device"))
                }
            }

            override fun onSessionEnding(session: CastSession) {
                Timber.d("Cast session ending")
            }

            override fun onSessionEnded(session: CastSession, error: Int) {
                Timber.d("Cast session ended (error: $error)")
                val finalState = _castState.value
                val wasMusicCasting = finalState.isMusicCasting
                val wasAbsCasting = finalState.isAbsCasting
                stopMusicCastReport()
                remoteMediaClient?.unregisterCallback(remoteMediaClientCallback)
                remoteMediaClient = null
                castSession = null
                _castState.value = CastSessionState()
                stopProgressReporting()
                stopPositionPolling()

                scope.launch {
                    val itemId = finalState.currentItemId
                    val sessionId = finalState.sessionId
                    val mediaSourceId = finalState.mediaSourceId
                    if (itemId != null && sessionId != null && mediaSourceId != null) {
                        withContext(Dispatchers.IO) {
                            try {
                                playbackRepository.reportPlaybackStop(
                                    itemId = itemId,
                                    sessionId = sessionId,
                                    positionTicks = finalState.currentPosition * 10000,
                                    mediaSourceId = mediaSourceId,
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Timber.e(e, "Failed to report cast playback stop")
                            }
                        }
                        playbackStateManager.notifyPlaybackStopped(
                            itemId,
                            finalState.currentPosition,
                        )
                    }
                    playbackStateManager.clearSession()
                    if (wasMusicCasting) {
                        _castEvents.emit(
                            CastEvent.MusicCastDisconnected(
                                lastPositionMs = finalState.currentPosition,
                            ),
                        )
                    } else if (wasAbsCasting) {
                        _castEvents.emit(
                            CastEvent.AbsCastDisconnected(
                                lastPositionSeconds = finalState.currentPosition / 1000.0,
                            ),
                        )
                    } else {
                        _castEvents.emit(
                            CastEvent.Disconnected(lastPositionMs = finalState.currentPosition),
                        )
                    }
                }
            }

            override fun onSessionResuming(session: CastSession, sessionId: String) {
                Timber.d("Cast session resuming")
            }

            override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
                Timber.d("Cast session resumed")
                attachSession(session)

                _castState.value =
                    _castState.value.copy(
                        isConnected = true,
                        deviceName = session.castDevice?.friendlyName,
                    )
            }

            override fun onSessionResumeFailed(session: CastSession, error: Int) {
                Timber.e("Cast session resume failed: $error")
            }

            override fun onSessionSuspended(session: CastSession, reason: Int) {
                Timber.d("Cast session suspended: $reason")
            }
        }

    private val remoteMediaClientCallback =
        object : RemoteMediaClient.Callback() {
            override fun onStatusUpdated() {
                if (_castState.value.isAbsCasting && absTrackStartOffsets.isEmpty()) {
                    val items = remoteMediaClient?.mediaStatus?.queueItems
                    if (!items.isNullOrEmpty()) {
                        absTrackStartOffsets =
                            items
                                .mapIndexed { idx, item ->
                                    item.itemId to
                                        ((absAudioTracks.getOrNull(idx)?.startOffset ?: 0.0) * 1000)
                                            .toLong()
                                }
                                .toMap()
                    }
                }
                updatePositionFromRemote()
                handleCastItemCompletion()
            }

            override fun onMetadataUpdated() {
                Timber.d("Cast metadata updated")
            }
        }
}
