package com.makd.afinity.player

import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlaybackManager
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlayer
import com.makd.afinity.player.audiobookshelf.ChapterWindow
import com.makd.afinity.player.audiobookshelf.windowAt
import java.util.concurrent.CopyOnWriteArraySet

@UnstableApi
internal class AudiobookAwarePlayer(
    private val exo: ExoPlayer,
    private val absPlayer: AudiobookshelfPlayer,
    private val absPlaybackManager: AudiobookshelfPlaybackManager,
    private val isAudiobookActive: () -> Boolean,
    private val onChapterButtonsChanged: () -> Unit,
) : ForwardingPlayer(exo) {

    private val sessionListeners = CopyOnWriteArraySet<Player.Listener>()
    private var shownWindow: ChapterWindow? = null

    init {
        exo.addListener(
            object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    if (
                        events.containsAny(
                            Player.EVENT_AVAILABLE_COMMANDS_CHANGED,
                            Player.EVENT_MEDIA_ITEM_TRANSITION,
                            Player.EVENT_POSITION_DISCONTINUITY,
                            Player.EVENT_TIMELINE_CHANGED,
                        )
                    ) {
                        refreshChapter(
                            commandsChanged =
                                events.contains(Player.EVENT_AVAILABLE_COMMANDS_CHANGED),
                        )
                    }
                }
            },
        )
    }

    fun refreshChapter(commandsChanged: Boolean = false) {
        val previous = shownWindow
        val window = chapterWindow()
        if (window == previous && (window == null || !commandsChanged)) return
        shownWindow = window
        val commands = availableCommands
        val metadata = mediaMetadata
        sessionListeners.forEach {
            it.onMediaMetadataChanged(metadata)
            it.onAvailableCommandsChanged(commands)
        }
        if (window == null) return
        if (previous == null || (previous.nextStart == null) != (window.nextStart == null)) {
            onChapterButtonsChanged()
        }
    }

    override fun addListener(listener: Player.Listener) {
        super.addListener(listener)
        sessionListeners.add(listener)
    }

    override fun removeListener(listener: Player.Listener) {
        super.removeListener(listener)
        sessionListeners.remove(listener)
    }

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
        val window = chapterWindow()
        if (window == null) {
            super.seekTo(positionMs)
        } else {
            absPlayer.seekOn(exo, window.secondsAt(positionMs))
        }
    }

    override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
        afterExternalSeek()
        super.seekTo(mediaItemIndex, positionMs)
    }

    override fun seekToPrevious() {
        if (!seekToPreviousChapter()) super.seekToPrevious()
    }

    override fun seekToPreviousMediaItem() {
        if (!seekToPreviousChapter()) super.seekToPreviousMediaItem()
    }

    override fun seekToNext() {
        if (!seekToNextChapter()) super.seekToNext()
    }

    override fun seekToNextMediaItem() {
        if (!seekToNextChapter()) super.seekToNextMediaItem()
    }

    override fun getCurrentPosition(): Long =
        chapterWindow()?.positionMsAt(bookSeconds(exo.currentPosition))
            ?: super.getCurrentPosition()

    override fun getContentPosition(): Long =
        chapterWindow()?.positionMsAt(bookSeconds(exo.currentPosition))
            ?: super.getContentPosition()

    override fun getDuration(): Long = chapterWindow()?.durationMs ?: super.getDuration()

    override fun getContentDuration(): Long =
        chapterWindow()?.durationMs ?: super.getContentDuration()

    override fun getBufferedPosition(): Long =
        chapterWindow()?.positionMsAt(bookSeconds(exo.bufferedPosition))
            ?: super.getBufferedPosition()

    override fun getContentBufferedPosition(): Long =
        chapterWindow()?.positionMsAt(bookSeconds(exo.bufferedPosition))
            ?: super.getContentBufferedPosition()

    override fun getBufferedPercentage(): Int {
        val window = chapterWindow() ?: return super.getBufferedPercentage()
        if (window.durationMs <= 0L) return 0
        val buffered = window.positionMsAt(bookSeconds(exo.bufferedPosition))
        return (buffered * 100 / window.durationMs).toInt()
    }

    override fun getAvailableCommands(): Player.Commands {
        val commands = super.getAvailableCommands()
        val window = chapterWindow() ?: return commands
        val hasNext = window.nextStart != null
        return commands
            .buildUpon()
            .add(Player.COMMAND_SEEK_TO_PREVIOUS)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            .removeIf(Player.COMMAND_SEEK_TO_NEXT, !hasNext)
            .removeIf(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, !hasNext)
            .addIf(Player.COMMAND_SEEK_TO_NEXT, hasNext)
            .addIf(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, hasNext)
            .build()
    }

    override fun isCommandAvailable(command: Int): Boolean = availableCommands.contains(command)

    private fun chapterWindow(): ChapterWindow? {
        if (!isAudiobookActive()) return null
        val state = absPlaybackManager.playbackState.value
        if (state.isPodcastPlaylist || state.chapters.isEmpty()) return null
        if (exo.mediaItemCount != state.audioTracks.size) return null
        return state.chapters.windowAt(bookSeconds(exo.currentPosition))
    }

    private fun bookSeconds(positionInItemMs: Long): Double {
        val tracks = absPlaybackManager.playbackState.value.audioTracks
        val before = tracks.take(exo.currentMediaItemIndex).sumOf { it.duration }
        return before + positionInItemMs.coerceAtLeast(0L) / 1000.0
    }

    private fun seekToPreviousChapter(): Boolean {
        val window = chapterWindow() ?: return false
        afterExternalSeek()
        absPlayer.seekOn(
            exo,
            window.previousTarget(
                positionSeconds = bookSeconds(exo.currentPosition),
                restartAfterMs = exo.maxSeekToPreviousPosition,
            ),
        )
        return true
    }

    private fun seekToNextChapter(): Boolean {
        val window = chapterWindow() ?: return false
        val nextStart = window.nextStart ?: return true
        afterExternalSeek()
        absPlayer.seekOn(exo, nextStart)
        return true
    }

    private fun beforeResume() {
        if (!isAudiobookActive() || exo.playWhenReady) return
        absPlayer.applySmartRewind(exo)
    }

    private fun afterExternalSeek() {
        if (isAudiobookActive()) absPlayer.onExternalSeek()
    }
}
