package com.makd.afinity.player.audiobookshelf

import com.makd.afinity.data.models.audiobookshelf.AudioTrack
import com.makd.afinity.data.models.audiobookshelf.BookChapter
import com.makd.afinity.data.models.audiobookshelf.PlaybackSession
import com.makd.afinity.data.models.audiobookshelf.itemCoverUrl
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import timber.log.Timber

private const val SAME_LENGTH_SECONDS = 1.0

@Singleton
class AudiobookshelfPlaybackManager @Inject constructor() {

    private val _playbackState = MutableStateFlow(AudiobookshelfPlaybackState())
    val playbackState: StateFlow<AudiobookshelfPlaybackState> = _playbackState.asStateFlow()

    private val _currentSession = MutableStateFlow<PlaybackSession?>(null)
    val currentSession: StateFlow<PlaybackSession?> = _currentSession.asStateFlow()

    private val _currentAudioDecoder = MutableStateFlow("Unknown")
    val currentAudioDecoder: StateFlow<String> = _currentAudioDecoder.asStateFlow()

    fun updateAudioDecoder(decoderName: String, isHardwareAccelerated: Boolean) {
        _currentAudioDecoder.value = if (isHardwareAccelerated) "H/W Dec" else "S/W Dec"
    }

    fun setSession(session: PlaybackSession, imageBase: String? = null, token: String? = null) {
        Timber.d(
            "PlaybackManager.setSession: id=${session.id} title=${session.displayTitle} author=${session.displayAuthor}",
        )
        _currentSession.value = session

        val coverUrl =
            if (session.id.startsWith("local_") && session.coverPath != null) {
                session.coverPath
            } else if (imageBase != null) {
                itemCoverUrl(
                    imageBase = imageBase,
                    itemId = session.libraryItemId,
                    updatedAt = session.libraryItem?.updatedAt,
                    width = null,
                )
            } else {
                session.coverPath
            }

        _playbackState.update {
            it.copy(
                source = AudiobookSource.ABS,
                sessionId = session.id,
                itemId = session.libraryItemId,
                episodeId = session.episodeId,
                duration = session.duration,
                chapters = session.chapters ?: emptyList(),
                audioTracks = session.audioTracks ?: emptyList(),
                playMethod = session.playMethod,
                displayTitle = session.displayTitle ?: "Unknown",
                displayAuthor = session.displayAuthor,
                coverUrl = coverUrl,
                isPodcastPlaylist = false,
                playlistEpisodeIds = emptyList(),
            )
        }
    }

    fun setJellyfinSession(session: JellyfinAudiobookSession) {
        _currentSession.value = null
        _playbackState.update {
            it.copy(
                source = AudiobookSource.JELLYFIN,
                sessionId = session.sessionId,
                itemId = session.bookId,
                episodeId = null,
                duration = session.tracks.sumOf { it.duration },
                currentTime = 0.0,
                bufferedPosition = 0.0,
                chapters = session.chapters,
                currentChapter = null,
                audioTracks = session.tracks,
                playMethod = 0,
                displayTitle = session.title,
                displayAuthor = session.author,
                coverUrl = session.coverUrl,
                isPodcastPlaylist = false,
                playlistEpisodeIds = emptyList(),
                playerError = null,
            )
        }
    }

    fun updatePosition(currentTime: Double, bufferedPosition: Double? = null) {
        _playbackState.update {
            it.copy(
                currentTime = currentTime,
                bufferedPosition = bufferedPosition ?: it.bufferedPosition,
                currentChapter = findCurrentChapter(it, currentTime),
            )
        }
    }

    fun updatePlayingState(isPlaying: Boolean) {
        _playbackState.update { it.copy(isPlaying = isPlaying) }
    }

    fun updateBufferingState(isBuffering: Boolean) {
        _playbackState.update { it.copy(isBuffering = isBuffering) }
    }

    fun updatePlayerError(message: String?) {
        _playbackState.update { it.copy(playerError = message) }
    }

    fun updatePlaybackSpeed(speed: Float) {
        _playbackState.update { it.copy(playbackSpeed = speed) }
    }

    fun setSleepTimer(endTimeMillis: Long?) {
        _playbackState.update {
            it.copy(
                sleepTimerEndTime = endTimeMillis,
                sleepTimerTargetSeconds = null,
                sleepTimerChapterTarget = null,
            )
        }
    }

    fun setSleepTimerTarget(targetSeconds: Double?, chapterIndex: Int?) {
        _playbackState.update {
            it.copy(
                sleepTimerEndTime = null,
                sleepTimerTargetSeconds = targetSeconds,
                sleepTimerChapterTarget = chapterIndex,
            )
        }
    }

    fun setPlaylistInfo(episodeIds: List<String>) {
        _playbackState.update { it.copy(isPodcastPlaylist = true, playlistEpisodeIds = episodeIds) }
    }

    fun setActiveEpisode(episodeId: String) {
        _playbackState.update { it.copy(episodeId = episodeId) }
    }

    fun updateSessionInfo(sessionId: String, episodeId: String?) {
        _playbackState.update { it.copy(sessionId = sessionId, episodeId = episodeId) }
    }

    fun updateChapters(itemId: String, duration: Double, chapters: List<BookChapter>) {
        _currentSession.update { session ->
            if (
                session?.libraryItemId == itemId &&
                    session.episodeId == null &&
                    isSameLength(session.duration, duration)
            ) {
                session.copy(chapters = chapters)
            } else {
                session
            }
        }
        _playbackState.update { state ->
            val isThisBook =
                state.source == AudiobookSource.ABS &&
                    state.sessionId != null &&
                    state.itemId == itemId &&
                    state.episodeId == null &&
                    !state.isPodcastPlaylist &&
                    isSameLength(state.duration, duration)
            if (!isThisBook || state.chapters == chapters) return@update state
            val updated = state.copy(chapters = chapters)
            updated.copy(
                currentChapter = findCurrentChapter(updated, updated.currentTime),
                sleepTimerChapterTarget =
                    state.sleepTimerTargetSeconds
                        ?.takeIf { state.sleepTimerChapterTarget != null }
                        ?.let { target -> chapters.indexOfFirst { it.end >= target } }
                        ?.takeIf { it >= 0 },
            )
        }
    }

    private fun isSameLength(one: Double, other: Double): Boolean =
        abs(one - other) < SAME_LENGTH_SECONDS

    fun clearSession() {
        Timber.tag("ABS-MiniPlayer")
            .d(
                "PlaybackManager.clearSession: was sessionId=${_currentSession.value?.id} displayTitle=${_playbackState.value.displayTitle}",
            )
        _currentSession.value = null
        _playbackState.update { current ->
            AudiobookshelfPlaybackState(
                source = current.source,
                itemId = current.itemId,
                displayTitle = current.displayTitle,
                displayAuthor = current.displayAuthor,
                coverUrl = current.coverUrl,
                sleepTimerEndTime = current.sleepTimerEndTime,
            )
        }
    }

    fun preloadDisplayMetadata(itemId: String, title: String, author: String?, coverUrl: String?) {
        _playbackState.update { current ->
            if (current.sessionId != null && current.itemId == itemId) return@update current
            current.copy(
                source = AudiobookSource.ABS,
                itemId = itemId,
                displayTitle = title,
                displayAuthor = author,
                coverUrl = coverUrl,
            )
        }
    }

    private fun findCurrentChapter(
        state: AudiobookshelfPlaybackState,
        currentTime: Double,
    ): BookChapter? {
        return state.chapters.find { chapter ->
            currentTime >= chapter.start && currentTime < chapter.end
        }
    }
}

enum class AudiobookSource {
    ABS,
    JELLYFIN,
}

data class JellyfinAudiobookSession(
    val sessionId: String,
    val bookId: String,
    val title: String,
    val author: String?,
    val coverUrl: String?,
    val tracks: List<AudioTrack>,
    val chapters: List<BookChapter>,
    val partIds: List<java.util.UUID>,
    val partRuntimeTicks: List<Long>,
    val localUris: List<String?> = emptyList(),
)

data class AudiobookshelfPlaybackState(
    val source: AudiobookSource = AudiobookSource.ABS,
    val sessionId: String? = null,
    val itemId: String? = null,
    val episodeId: String? = null,
    val displayTitle: String = "",
    val displayAuthor: String? = null,
    val coverUrl: String? = null,
    val currentTime: Double = 0.0,
    val bufferedPosition: Double = 0.0,
    val duration: Double = 0.0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val chapters: List<BookChapter> = emptyList(),
    val audioTracks: List<AudioTrack> = emptyList(),
    val playMethod: Int? = null,
    val currentChapter: BookChapter? = null,
    val sleepTimerEndTime: Long? = null,
    val sleepTimerTargetSeconds: Double? = null,
    val sleepTimerChapterTarget: Int? = null,
    val isPodcastPlaylist: Boolean = false,
    val playlistEpisodeIds: List<String> = emptyList(),
    val playerError: String? = null,
) {
    val currentChapterIndex: Int
        get() = currentChapter?.let { chapter -> chapters.indexOf(chapter) } ?: -1

    val progress: Float
        get() = if (duration > 0) (currentTime / duration).toFloat() else 0f

    val remainingTime: Double
        get() = (duration - currentTime).coerceAtLeast(0.0)

    val hasSleepTimer: Boolean
        get() =
            (sleepTimerEndTime != null && sleepTimerEndTime > System.currentTimeMillis()) ||
                sleepTimerTargetSeconds != null

    val sleepTimerRemainingSeconds: Double?
        get() = sleepTimerTargetSeconds?.let { (it - currentTime).coerceAtLeast(0.0) }
}
