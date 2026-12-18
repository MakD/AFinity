package com.makd.afinity.player.music

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.data.database.dao.MusicQueueDao
import com.makd.afinity.data.database.entities.MusicQueueEntity
import com.makd.afinity.data.database.entities.toOriginalEntity
import com.makd.afinity.data.database.entities.toQueueEntity
import com.makd.afinity.data.image.ImageUrlResolver
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.download.DownloadStatus
import com.makd.afinity.data.models.media.AfinityImages
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.music.RepeatMode
import com.makd.afinity.data.models.player.MusicQuality
import com.makd.afinity.data.models.player.StreamDecision
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.playback.PlaybackRepository
import com.makd.afinity.player.AudioService
import com.makd.afinity.util.NetworkConnectivityMonitor
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

data class LoadQueueEvent(
    val mediaItems: List<MediaItem>,
    val startIndex: Int,
    val startPositionMs: Long,
    val newContext: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
)

data class RearrangeQueueEvent(
    val mediaItems: List<MediaItem>,
    val currentIndex: Int,
)

data class ResumptionQueue(
    val mediaItems: List<MediaItem>,
    val startIndex: Int,
)

private val KEY_CURRENT_INDEX = intPreferencesKey("music_current_index")
private val KEY_REPEAT_MODE = stringPreferencesKey("music_repeat_mode")

private const val MAX_QUEUE_SIZE = 5000
private const val STREAM_KEY_LOCAL = Int.MIN_VALUE
private const val PLAY_METHOD_DIRECT = "DirectPlay"
private const val PLAY_METHOD_TRANSCODE = "Transcode"
private const val AUDIO_ITEM_TYPE = "Audio"
private const val DOWNLOADS_READY_TIMEOUT_MS = 2_000L

private fun toFileUri(rawPath: String): String =
    if (rawPath.startsWith("/")) Uri.fromFile(File(rawPath)).toString() else rawPath

@Singleton
class MusicQueueManager
@UnstableApi
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val musicQueueDao: MusicQueueDao,
    private val sessionManager: SessionManager,
    private val playbackManager: MusicPlaybackManager,
    private val dataStore: DataStore<Preferences>,
    private val preferencesRepository: PreferencesRepository,
    private val networkConnectivityMonitor: NetworkConnectivityMonitor,
    private val playbackRepository: PlaybackRepository,
    private val databaseRepository: DatabaseRepository,
    private val imageUrlResolver: ImageUrlResolver,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val downloadedTrackPaths: StateFlow<Map<UUID, String>?> =
        sessionManager.currentSession
            .flatMapLatest { session ->
                if (session == null) flowOf(emptyMap())
                else
                    databaseRepository
                        .getDownloadsByStatusFlowScoped(
                            listOf(DownloadStatus.COMPLETED),
                            session.serverId,
                            session.userId,
                        )
                        .map { downloads ->
                            downloads
                                .filter { it.itemType == AUDIO_ITEM_TYPE }
                                .mapNotNull { dl ->
                                    dl.filePath?.let { dl.itemId to toFileUri(it) }
                                }
                                .toMap()
                        }
            }
            .catch { e ->
                Timber.w(e, "Failed to observe downloaded tracks")
                emit(emptyMap())
            }
            .stateIn(scope, SharingStarted.Eagerly, null)

    private val _queue = MutableStateFlow<List<AfinityTrack>>(emptyList())
    val queue: StateFlow<List<AfinityTrack>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _loadQueueEvents =
        MutableSharedFlow<LoadQueueEvent>(
            replay = 1,
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    val loadQueueEvents: SharedFlow<LoadQueueEvent> = _loadQueueEvents.asSharedFlow()

    private val _rearrangeQueueEvents =
        MutableSharedFlow<RearrangeQueueEvent>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    val rearrangeQueueEvents: SharedFlow<RearrangeQueueEvent> = _rearrangeQueueEvents.asSharedFlow()

    @Volatile private var originalQueue: List<AfinityTrack> = emptyList()

    private val _shuffled = MutableStateFlow(false)
    val shuffled: StateFlow<Boolean> = _shuffled.asStateFlow()

    private fun setShuffled(value: Boolean) {
        _shuffled.value = value
        playbackManager.updateShuffled(value)
    }

    val currentTrack: AfinityTrack?
        get() = _queue.value.getOrNull(_currentIndex.value)

    @Volatile private var wifiMusicQualityBitrate = MusicQuality.ORIGINAL_BITRATE
    @Volatile private var cellularMusicQualityBitrate = MusicQuality.CELLULAR_DEFAULT_BITRATE
    @Volatile private var sessionMusicQualityBitrate: Int? = null

    private val _neverTranscode = MutableStateFlow(false)
    val neverTranscode: StateFlow<Boolean> = _neverTranscode.asStateFlow()

    private data class StreamSession(val key: Int, val playSessionId: String, val isDirect: Boolean)

    private val streamSessions = ConcurrentHashMap<UUID, StreamSession>()

    private val resolvedStreams = ConcurrentHashMap<UUID, Uri>()

    private val activeMusicQualityBitrate: Int
        get() =
            if (_neverTranscode.value) MusicQuality.ORIGINAL_BITRATE
            else
                sessionMusicQualityBitrate
                    ?: if (networkConnectivityMonitor.isOnWifi()) wifiMusicQualityBitrate
                    else cellularMusicQualityBitrate

    val musicQuality: MusicQuality
        get() = MusicQuality.fromBitrate(activeMusicQualityBitrate)

    fun setSessionMusicQuality(quality: MusicQuality?) {
        if (quality?.maxBitrate == sessionMusicQualityBitrate) return
        sessionMusicQualityBitrate = quality?.maxBitrate
        resolvedStreams.clear()

        val tracks = _queue.value
        if (tracks.isEmpty()) return
        emitLoadEvent(
            tracks = tracks,
            startIndex = _currentIndex.value,
            startPositionMs = playbackManager.state.value.positionMs,
        )
    }

    private val restoreJob: Job

    init {
        restoreJob = scope.launch {
            restoreRepeatMode()
            restoreFromRoom()
        }

        scope.launch {
            preferencesRepository.getMusicQualityWifiFlow().collect { wifiMusicQualityBitrate = it }
        }

        scope.launch {
            preferencesRepository.getMusicQualityCellularFlow().collect {
                cellularMusicQualityBitrate = it
            }
        }

        scope.launch {
            preferencesRepository.getMusicNeverTranscodeFlow().collect { never ->
                val changed = never != _neverTranscode.value
                _neverTranscode.value = never
                if (!changed) return@collect
                resolvedStreams.clear()
                val tracks = _queue.value
                if (tracks.isNotEmpty()) {
                    _rearrangeQueueEvents.emit(
                        RearrangeQueueEvent(buildMediaItems(tracks), _currentIndex.value),
                    )
                }
            }
        }

        scope.launch {
            var previousKey: String? = null
            var previousUrl: String? = null
            sessionManager.currentSession.collect { session ->
                val newKey = session?.let { "${it.serverId}/${it.userId}" }
                val newUrl = session?.serverUrl
                if (previousKey == null && session != null) {
                    restoreJob.join()
                    val restoredFor = restoredServerId
                    if (!restoredFor.isNullOrBlank() && restoredFor != session.serverId) {
                        Timber.d("Stored music queue belongs to another server, discarding it")
                        clearQueue()
                    }
                }
                if (previousKey != null && newKey != previousKey) {
                    Timber.d("Jellyfin session changed, stopping music playback")
                    if (playbackManager.state.value.currentTrack != null) {
                        context.startService(
                            Intent(context, AudioService::class.java)
                                .setAction(AudioService.ACTION_STOP),
                        )
                    }
                    clearQueue()
                } else if (
                    newKey != null &&
                        newKey == previousKey &&
                        previousUrl != null &&
                        newUrl != previousUrl
                ) {
                    val current = _queue.value
                    if (current.isNotEmpty()) {
                        Timber.d("Server URL changed, rebuilding music queue stream URLs")
                        val mediaItems = buildMediaItems(current)
                        _rearrangeQueueEvents.emit(
                            RearrangeQueueEvent(mediaItems, _currentIndex.value),
                        )
                    }
                }
                previousKey = newKey
                previousUrl = newUrl
            }
        }
    }

    fun loadQueue(
        tracks: List<AfinityTrack>,
        startIndex: Int,
        startPositionMs: Long = 0L,
        shuffle: Boolean = false,
    ) {
        val clamped = tracks.take(MAX_QUEUE_SIZE)
        val ordered = if (shuffle) clamped.shuffled() else clamped
        val index = if (shuffle) 0 else startIndex
        _queue.value = ordered
        _currentIndex.value = index.coerceIn(0, (ordered.size - 1).coerceAtLeast(0))
        originalQueue = if (shuffle) clamped else emptyList()
        setShuffled(shuffle)

        scope.launch {
            persistQueue()
            dataStore.edit { prefs -> prefs[KEY_CURRENT_INDEX] = index }
        }

        emitLoadEvent(ordered, index, startPositionMs, newContext = true)
    }

    fun reloadQueue(startPositionMs: Long) {
        val tracks = _queue.value
        if (tracks.isEmpty()) return
        val index = _currentIndex.value
        scope.launch { dataStore.edit { prefs -> prefs[KEY_CURRENT_INDEX] = index } }
        emitLoadEvent(tracks, index, startPositionMs)
    }

    fun addNext(tracks: List<AfinityTrack>) {
        val wasEmpty = _queue.value.isEmpty()
        val current = _queue.value.toMutableList()
        val original = originalQueue
        if (original.isNotEmpty()) {
            val playingId = current.getOrNull(_currentIndex.value)?.id
            val anchor = original.indexOfFirst { it.id == playingId }
            val at = if (anchor >= 0) anchor + 1 else original.size
            originalQueue = (original.take(at) + tracks + original.drop(at)).take(MAX_QUEUE_SIZE)
        }
        val insertAt = (_currentIndex.value + 1).coerceAtMost(current.size)
        current.addAll(insertAt, tracks)
        val clamped = current.take(MAX_QUEUE_SIZE)
        _queue.value = clamped
        scope.launch { persistQueue() }

        val mediaItems = buildMediaItems(clamped)
        scope.launch {
            if (wasEmpty) {
                _loadQueueEvents.emit(
                    LoadQueueEvent(
                        mediaItems = mediaItems,
                        startIndex = _currentIndex.value,
                        startPositionMs = 0L,
                    ),
                )
            } else {
                _rearrangeQueueEvents.emit(RearrangeQueueEvent(mediaItems, _currentIndex.value))
            }
        }
    }

    fun addLast(tracks: List<AfinityTrack>) {
        val current = _queue.value.toMutableList()
        current.addAll(tracks)

        val trimmed: List<AfinityTrack>
        val newIndex: Int
        if (current.size > MAX_QUEUE_SIZE) {
            val excess = current.size - MAX_QUEUE_SIZE
            val trimCount = excess.coerceAtMost(_currentIndex.value)
            trimmed = current.drop(trimCount).take(MAX_QUEUE_SIZE)
            newIndex = (_currentIndex.value - trimCount).coerceAtLeast(0)
        } else {
            trimmed = current
            newIndex = _currentIndex.value
        }

        if (originalQueue.isNotEmpty()) {
            originalQueue = (originalQueue + tracks).takeLast(MAX_QUEUE_SIZE)
        }
        _queue.value = trimmed
        if (newIndex != _currentIndex.value) {
            _currentIndex.value = newIndex
            scope.launch { dataStore.edit { prefs -> prefs[KEY_CURRENT_INDEX] = newIndex } }
        }
        scope.launch { persistQueue() }
        val mediaItems = buildMediaItems(trimmed)
        scope.launch { _rearrangeQueueEvents.emit(RearrangeQueueEvent(mediaItems, newIndex)) }
    }

    fun removeAt(index: Int) {
        val current = _queue.value.toMutableList()
        if (index < 0 || index >= current.size) return
        val removingCurrent = index == _currentIndex.value
        val removed = current.removeAt(index)
        val original = originalQueue
        if (original.isNotEmpty()) {
            val originalIndex = original.indexOfFirst { it.id == removed.id }
            if (originalIndex >= 0) {
                originalQueue = original.toMutableList().also { it.removeAt(originalIndex) }
            }
        }
        _queue.value = current
        if (index < _currentIndex.value) {
            _currentIndex.value = (_currentIndex.value - 1).coerceAtLeast(0)
        } else {
            _currentIndex.value =
                _currentIndex.value.coerceAtMost((current.size - 1).coerceAtLeast(0))
        }
        val mediaItems = buildMediaItems(current)
        scope.launch {
            persistQueue()
            if (removingCurrent) {
                _loadQueueEvents.emit(
                    LoadQueueEvent(
                        mediaItems = mediaItems,
                        startIndex = _currentIndex.value,
                        startPositionMs = 0L,
                    ),
                )
            } else {
                _rearrangeQueueEvents.emit(RearrangeQueueEvent(mediaItems, _currentIndex.value))
            }
        }
    }

    fun moveTrack(from: Int, to: Int) {
        if (from == to) return
        val current = _queue.value.toMutableList()
        if (from !in current.indices || to !in current.indices) return
        val item = current.removeAt(from)
        current.add(to, item)
        _queue.value = current
        val cur = _currentIndex.value
        _currentIndex.value =
            when {
                from == cur -> to
                cur in (from + 1)..to -> cur - 1
                cur in to..<from -> cur + 1
                else -> cur
            }
        val mediaItems = buildMediaItems(current)
        scope.launch {
            persistQueue()
            _rearrangeQueueEvents.emit(RearrangeQueueEvent(mediaItems, _currentIndex.value))
        }
    }

    fun updateTrackInQueue(track: AfinityTrack) {
        _queue.value = _queue.value.map { if (it.id == track.id) track else it }
        if (originalQueue.isNotEmpty()) {
            originalQueue = originalQueue.map { if (it.id == track.id) track else it }
        }
    }

    fun clearQueue() {
        _queue.value = emptyList()
        _currentIndex.value = 0
        originalQueue = emptyList()
        setShuffled(false)
        streamSessions.clear()
        resolvedStreams.clear()
        scope.launch { persistQueue() }
    }

    fun playSessionIdFor(trackId: UUID): String? = streamSessions[trackId]?.playSessionId

    fun playMethodFor(trackId: UUID): String =
        if (streamSessions[trackId]?.isDirect != false) PLAY_METHOD_DIRECT
        else PLAY_METHOD_TRANSCODE

    fun isServerTranscode(trackId: UUID): Boolean = streamSessions[trackId]?.isDirect == false

    fun onTrackChanged(newIndex: Int) {
        _currentIndex.value = newIndex.coerceIn(0, (_queue.value.size - 1).coerceAtLeast(0))
        scope.launch { dataStore.edit { prefs -> prefs[KEY_CURRENT_INDEX] = newIndex } }
    }

    fun toggleShuffle(currentPositionMs: Long = 0L) {
        val current = _queue.value
        if (current.isEmpty()) return

        val currentTrack = current.getOrNull(_currentIndex.value)
        val willShuffle = originalQueue.isEmpty()

        val newQueue: List<AfinityTrack>
        val newCurrentIndex: Int

        if (willShuffle) {
            originalQueue = current
            newQueue =
                current.toMutableList().also {
                    if (currentTrack != null) it.remove(currentTrack)
                    it.shuffle()
                    if (currentTrack != null) it.add(0, currentTrack)
                }
            newCurrentIndex = 0
        } else {
            val restoredIndex = originalQueue.indexOfFirst { it.id == currentTrack?.id }
            if (restoredIndex >= 0 || currentTrack == null) {
                newCurrentIndex = restoredIndex.coerceAtLeast(0)
                newQueue = originalQueue
            } else {
                newCurrentIndex = 0
                newQueue = listOf(currentTrack) + originalQueue
            }
            originalQueue = emptyList()
        }

        _queue.value = newQueue
        _currentIndex.value = newCurrentIndex
        setShuffled(willShuffle)

        val mediaItems = buildMediaItems(newQueue)
        scope.launch {
            _rearrangeQueueEvents.emit(RearrangeQueueEvent(mediaItems, newCurrentIndex))
            persistQueue()
            dataStore.edit { prefs -> prefs[KEY_CURRENT_INDEX] = newCurrentIndex }
        }
    }

    fun setCurrentIndex(index: Int) {
        _currentIndex.value = index.coerceIn(0, (_queue.value.size - 1).coerceAtLeast(0))
    }

    private fun emitLoadEvent(
        tracks: List<AfinityTrack>,
        startIndex: Int,
        startPositionMs: Long,
        newContext: Boolean = false,
    ) {
        scope.launch {
            withTimeoutOrNull(DOWNLOADS_READY_TIMEOUT_MS.milliseconds) {
                downloadedTrackPaths.filterNotNull().first()
            }
            tracks.getOrNull(startIndex)?.let { ensureResolved(it) }
            val mediaItems = buildMediaItems(tracks)
            _loadQueueEvents.emit(
                LoadQueueEvent(
                    mediaItems = mediaItems,
                    startIndex = startIndex,
                    startPositionMs = startPositionMs,
                    newContext = newContext,
                ),
            )
        }
    }

    private fun localPathFor(track: AfinityTrack): String? =
        track.localFilePath?.takeIf { it.isNotBlank() } ?: downloadedTrackPaths.value?.get(track.id)

    suspend fun ensureResolved(track: AfinityTrack): Boolean {
        if (localPathFor(track) != null) return false
        if (_neverTranscode.value) return false
        if (resolvedStreams.containsKey(track.id)) return false

        val quality = musicQuality
        val sessionKey =
            if (quality.isOriginal) MusicQuality.ORIGINAL_BITRATE else quality.maxBitrate
        val playSessionId = registerStreamSession(track.id, sessionKey, isDirect = true)
        val decision =
            playbackRepository.resolveAudioStream(
                itemId = track.id,
                playSessionId = playSessionId,
                maxStreamingBitrate = quality.streamingBitrate.takeIf { !quality.isOriginal },
            ) ?: return false
        val isDirect = decision is StreamDecision.DirectPlay

        streamSessions[track.id] = StreamSession(sessionKey, playSessionId, isDirect)
        resolvedStreams[track.id] = decision.url.toUri()

        if (!isDirect) {
            Timber.d("Track ${track.id} needs a server transcode: ${decision.transcodeReasons}")
        }
        return !isDirect
    }

    suspend fun resumptionQueue(): ResumptionQueue? {
        restoreJob.join()
        val tracks = _queue.value
        if (tracks.isEmpty()) return null
        val startIndex = _currentIndex.value.coerceIn(0, tracks.size - 1)
        withTimeoutOrNull(DOWNLOADS_READY_TIMEOUT_MS.milliseconds) {
            downloadedTrackPaths.filterNotNull().first()
        }
        ensureResolved(tracks[startIndex])
        return ResumptionQueue(buildMediaItems(tracks), startIndex)
    }

    fun mediaItemFor(track: AfinityTrack): MediaItem = buildMediaItem(track)

    private fun buildMediaItems(tracks: List<AfinityTrack>): List<MediaItem> {
        val quality by
            lazy(LazyThreadSafetyMode.NONE) { MusicQuality.fromBitrate(activeMusicQualityBitrate) }
        return tracks.map { buildMediaItem(it) { quality } }
    }

    private fun buildMediaItem(
        track: AfinityTrack,
        quality: () -> MusicQuality = { MusicQuality.fromBitrate(activeMusicQualityBitrate) },
    ): MediaItem {
        val artworkUri = imageUrlResolver.resolveNow(track.images.primary?.toString())?.toUri()
        val metadata =
            MediaMetadata.Builder()
                .setTitle(track.name)
                .setArtist(track.artist ?: track.artists.firstOrNull())
                .setAlbumTitle(track.album)
                .setArtworkUri(artworkUri)
                .build()
        return MediaItem.Builder()
            .setUri(buildStreamUri(track, quality))
            .setMediaId(track.id.toString())
            .setMediaMetadata(metadata)
            .build()
    }

    private fun buildStreamUri(track: AfinityTrack, activeQuality: () -> MusicQuality): Uri {
        val localPath = localPathFor(track)
        if (localPath != null) {
            val localUri = localPath.toUri()
            if (localUri.scheme == "file") {
                registerStreamSession(track.id, STREAM_KEY_LOCAL, isDirect = true)
                return localUri
            }
        }
        val session = sessionManager.currentSession.value
        val baseUrl = session?.serverUrl?.trimEnd('/') ?: ""

        if (_neverTranscode.value) {
            val playSessionId =
                registerStreamSession(track.id, MusicQuality.ORIGINAL_BITRATE, isDirect = true)
            return "$baseUrl/Audio/${track.id}/stream"
                .toUri()
                .buildUpon()
                .appendQueryParameter("static", "true")
                .appendQueryParameter("playSessionId", playSessionId)
                .build()
        }

        resolvedStreams[track.id]?.let {
            return it
        }

        val quality = activeQuality()

        val playSessionId =
            if (quality.isOriginal) {
                registerStreamSession(track.id, MusicQuality.ORIGINAL_BITRATE, isDirect = true)
            } else {
                registerStreamSession(track.id, quality.maxBitrate, isDirect = false)
            }
        val userId = session?.userId?.toString().orEmpty()
        val deviceId = sessionManager.getCurrentApiClient()?.deviceInfo?.id.orEmpty()
        return "$baseUrl/Audio/${track.id}/universal"
            .toUri()
            .buildUpon()
            .appendQueryParameter("userId", userId)
            .appendQueryParameter("deviceId", deviceId)
            .appendQueryParameter("audioCodec", MusicQuality.AUDIO_CODECS)
            .appendQueryParameter("container", MusicQuality.CONTAINERS)
            .appendQueryParameter("transcodingContainer", MusicQuality.TRANSCODING_CONTAINER)
            .appendQueryParameter("transcodingProtocol", MusicQuality.TRANSCODING_PROTOCOL)
            .apply {
                if (!quality.isOriginal) {
                    appendQueryParameter("maxStreamingBitrate", quality.streamingBitrate.toString())
                }
            }
            .appendQueryParameter("playSessionId", playSessionId)
            .build()
    }

    private fun registerStreamSession(trackId: UUID, key: Int, isDirect: Boolean): String {
        val existing = streamSessions[trackId]
        if (existing != null && existing.key == key) return existing.playSessionId
        val fresh = StreamSession(key, UUID.randomUUID().toString(), isDirect)
        streamSessions[trackId] = fresh
        return fresh.playSessionId
    }

    private val persistMutex = Mutex()

    private suspend fun persistQueue() {
        persistMutex.withLock {
            val serverId = sessionManager.currentSession.value?.serverId ?: ""
            val entities =
                _queue.value.mapIndexed { index, track -> track.toEntity(index, serverId) }
            val original = originalQueue.mapIndexed { index, track ->
                track.toEntity(index, serverId).toOriginalEntity()
            }
            runCatching { musicQueueDao.replaceQueueAndOriginal(entities, original) }
                .onFailure { Timber.w(it, "Failed to persist music queue") }
        }
    }

    @Volatile private var restoredServerId: String? = null

    private suspend fun restoreFromRoom() {
        runCatching {
            val entities = musicQueueDao.getQueue()
            if (entities.isEmpty()) return@runCatching
            restoredServerId = entities.first().serverId
            val tracks = entities.map { it.toAfinityTrack() }
            val original =
                musicQueueDao.getOriginalQueue().map { it.toQueueEntity().toAfinityTrack() }
            _queue.value = tracks
            originalQueue = original
            setShuffled(original.isNotEmpty())
            val prefs = dataStore.data.first()
            _currentIndex.value =
                (prefs[KEY_CURRENT_INDEX] ?: 0).coerceIn(0, (tracks.size - 1).coerceAtLeast(0))
        }
            .onFailure { Timber.w(it, "Failed to restore music queue") }
    }

    @Volatile
    var repeatMode: RepeatMode = RepeatMode.OFF
        private set

    fun saveRepeatMode(mode: RepeatMode) {
        if (mode == repeatMode) return
        repeatMode = mode
        scope.launch { dataStore.edit { prefs -> prefs[KEY_REPEAT_MODE] = mode.name } }
    }

    private suspend fun restoreRepeatMode() {
        runCatching {
            val stored = dataStore.data.first()[KEY_REPEAT_MODE] ?: return@runCatching
            repeatMode = RepeatMode.entries.firstOrNull { it.name == stored } ?: RepeatMode.OFF
        }
            .onFailure { Timber.w(it, "Failed to restore music repeat mode") }
    }
}

private fun AfinityTrack.toEntity(position: Int, serverId: String) =
    MusicQueueEntity(
        position = position,
        trackId = id.toString(),
        name = name,
        artist = artist,
        albumId = albumId?.toString(),
        album = album,
        durationMs = runtimeTicks / 10_000L,
        imageUrl = images.primary?.toString(),
        normalizationGain = normalizationGain,
        albumNormalizationGain = albumNormalizationGain,
        indexNumber = indexNumber,
        discNumber = discNumber,
        serverId = serverId,
        artistId = artistId?.toString(),
    )

private fun MusicQueueEntity.toAfinityTrack() =
    AfinityTrack(
        id = UUID.fromString(trackId),
        name = name,
        albumId = albumId?.let { UUID.fromString(it) },
        album = album,
        artistId = artistId?.let { UUID.fromString(it) },
        artist = artist,
        artists = listOfNotNull(artist),
        indexNumber = indexNumber,
        discNumber = discNumber,
        productionYear = null,
        runtimeTicks = durationMs * 10_000L,
        playbackPositionTicks = 0L,
        played = false,
        favorite = false,
        playCount = null,
        normalizationGain = normalizationGain,
        albumNormalizationGain = albumNormalizationGain,
        images = AfinityImages(primary = imageUrl?.toUri()),
    )
