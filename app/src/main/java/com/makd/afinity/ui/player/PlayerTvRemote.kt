package com.makd.afinity.ui.player

import android.view.KeyEvent
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.data.models.player.PlayerEvent
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@UnstableApi
class PlayerTvRemote(
    private val viewModel: PlayerViewModel,
    private val scope: CoroutineScope,
    private val isInWatchParty: () -> Boolean,
) {
    private val heldKeys = mutableSetOf<Int>()
    private var scrub: Scrub? = null
    private var scrubJob: Job? = null

    fun onKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        if (event.action == KeyEvent.ACTION_UP) return heldKeys.remove(keyCode)
        if (event.action != KeyEvent.ACTION_DOWN) return false

        val isRepeat = event.repeatCount > 0
        viewModel.keepControlsVisible()
        val action = actionFor(keyCode) ?: return isRepeat && keyCode in heldKeys
        heldKeys += keyCode
        if (!isRepeat || keyCode in SEEK_KEYS) action()
        return true
    }

    private fun actionFor(keyCode: Int): (() -> Unit)? {
        val state = viewModel.uiState.value
        if (
            !state.isPlayerReady ||
                state.currentItem == null ||
                state.isCasting ||
                viewModel.castManager.castState.value.isConnected
        ) {
            return null
        }
        val canSeek = !state.isLiveChannel && !state.isPlayingIntro
        mediaKeyAction(keyCode, state, canSeek)?.let {
            return it
        }
        if (state.sleepTimerExpired) {
            if (keyCode !in CONFIRM_KEYS) return null
            return { viewModel.handlePlayerEvent(PlayerEvent.ResumeFromSleepTimer) }
        }
        if (viewModel.isOverlayPanelOpen || state.showPlaybackStats || state.showError) return null
        val waitsForOk = activeScrub()?.waitsForOk == true
        return when {
            !state.showControls -> hiddenControlsAction(keyCode, state, canSeek)
            (waitsForOk || viewModel.isSeekBarFocused) && canSeek ->
                seekBarAction(keyCode, state, waitsForOk)
            else -> null
        }
    }

    private fun mediaKeyAction(
        keyCode: Int,
        state: PlayerViewModel.PlayerUiState,
        canSeek: Boolean,
    ): (() -> Unit)? {
        val playlist = viewModel.playlistState.value
        return when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK -> ::togglePlayback
            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                { setPlaying(true) }
            }
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                { setPlaying(false) }
            }
            KeyEvent.KEYCODE_MEDIA_REWIND ->
                if (canSeek) {
                    { scrubBy(-state.seekBackStep.millis) }
                } else null
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD ->
                if (canSeek) {
                    { scrubBy(state.seekForwardStep.millis) }
                } else null
            KeyEvent.KEYCODE_MEDIA_NEXT ->
                if (canSeek && playlist.hasNext) {
                    {
                        cancelScrub()
                        viewModel.onNextEpisode()
                    }
                } else null
            KeyEvent.KEYCODE_MEDIA_PREVIOUS ->
                if (canSeek && playlist.hasPrevious) {
                    {
                        cancelScrub()
                        viewModel.onPreviousEpisode()
                    }
                } else null
            else -> null
        }
    }

    private fun hiddenControlsAction(
        keyCode: Int,
        state: PlayerViewModel.PlayerUiState,
        canSeek: Boolean,
    ): (() -> Unit)? =
        when (keyCode) {
            in CONFIRM_KEYS ->
                when {
                    activeScrub() != null -> ::commitScrub
                    state.showSkipButton && state.currentSegment != null -> {
                        { viewModel.handlePlayerEvent(PlayerEvent.SkipPromptPressed) }
                    }
                    state.undoSkipPositionMs != null -> {
                        { viewModel.handlePlayerEvent(PlayerEvent.UndoSkip) }
                    }
                    state.isLiveChannel -> viewModel::showControls
                    else -> ::togglePlayback
                }
            KeyEvent.KEYCODE_DPAD_LEFT ->
                if (canSeek) {
                    { scrubBy(-state.seekBackStep.millis) }
                } else viewModel::showControls
            KeyEvent.KEYCODE_DPAD_RIGHT ->
                if (canSeek) {
                    { scrubBy(state.seekForwardStep.millis) }
                } else viewModel::showControls
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN -> viewModel::showControls
            else -> null
        }

    private fun seekBarAction(
        keyCode: Int,
        state: PlayerViewModel.PlayerUiState,
        waitsForOk: Boolean,
    ): (() -> Unit)? =
        when (keyCode) {
            in CONFIRM_KEYS -> if (activeScrub() != null) ::commitScrub else ::togglePlayback
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                { scrubBy(-state.seekBackStep.millis) }
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                { scrubBy(state.seekForwardStep.millis) }
            }
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN ->
                if (waitsForOk) {
                    {}
                } else null
            else -> null
        }

    private fun togglePlayback() {
        val state = viewModel.uiState.value
        val ended = viewModel.player.playbackState == Player.STATE_ENDED
        setPlaying(!state.isPlaying && (!state.playWhenReady || ended))
    }

    private fun setPlaying(playing: Boolean) {
        val waiting = activeScrub()?.takeIf { it.waitsForOk }
        if (waiting != null) {
            scrub = waiting.copy(resumesPlayback = playing && !isInWatchParty())
        } else {
            commitScrub()
        }
        viewModel.handlePlayerEvent(if (playing) PlayerEvent.Play else PlayerEvent.Pause)
        if (!viewModel.isOverlayPanelOpen) viewModel.showControls()
    }

    private fun scrubBy(deltaMs: Long) {
        val state = viewModel.uiState.value
        val itemId = state.currentItem?.id ?: return
        val duration = state.duration
        if (duration <= 0L) {
            viewModel.handlePlayerEvent(PlayerEvent.SeekRelative(deltaMs))
            return
        }
        val current = activeScrub()?.takeIf { it.itemId == itemId }
        val wasWaiting = current?.waitsForOk == true
        val waitsForOk = wasWaiting || (state.showControls && viewModel.isSeekBarFocused)
        val pausesNow = waitsForOk && !wasWaiting && state.playWhenReady && !isInWatchParty()
        val from = current?.positionMs ?: viewModel.player.currentPosition
        val target = (from + deltaMs).coerceIn(0L, duration)
        if (current == null) viewModel.handlePlayerEvent(PlayerEvent.OnSeekBarDragStart)
        if (pausesNow) viewModel.handlePlayerEvent(PlayerEvent.Pause)
        scrub =
            Scrub(
                itemId = itemId,
                positionMs = target,
                waitsForOk = waitsForOk,
                resumesPlayback = pausesNow || current?.resumesPlayback == true,
            )
        viewModel.handlePlayerEvent(PlayerEvent.OnSeekBarValueChange(target))
        scrubJob?.cancel()
        scrubJob = scope.launch {
            if (waitsForOk) {
                viewModel.uiState.first { !canKeepWaiting(it, itemId) }
                cancelScrub()
            } else {
                delay(ScrubCommitDelay)
                commitScrub()
            }
        }
    }

    private fun activeScrub(): Scrub? = scrub?.takeIf { viewModel.uiState.value.isSeeking }

    private fun canKeepWaiting(state: PlayerViewModel.PlayerUiState, itemId: UUID): Boolean =
        state.isSeeking && state.showControls && state.currentItem?.id == itemId && canResume(state)

    private fun canResume(state: PlayerViewModel.PlayerUiState): Boolean =
        !state.isCasting && !state.sleepTimerExpired && !state.showError

    private fun commitScrub() {
        val finished = activeScrub() ?: return
        scrubJob?.cancel()
        scrub = null
        val isSameItem = viewModel.uiState.value.currentItem?.id == finished.itemId
        val position = if (isSameItem) finished.positionMs else viewModel.player.currentPosition
        viewModel.handlePlayerEvent(PlayerEvent.OnSeekBarDragFinished(position))
        if (finished.resumesPlayback) viewModel.handlePlayerEvent(PlayerEvent.Play)
    }

    private fun cancelScrub() {
        val cancelled = scrub ?: return
        scrubJob?.cancel()
        scrub = null
        val state = viewModel.uiState.value
        if (state.isSeeking) viewModel.handlePlayerEvent(PlayerEvent.OnSeekBarDragCancelled)
        val isSameItem = state.currentItem?.id == cancelled.itemId
        if (cancelled.resumesPlayback && isSameItem && canResume(state)) {
            viewModel.handlePlayerEvent(PlayerEvent.Play)
        }
    }

    private data class Scrub(
        val itemId: UUID,
        val positionMs: Long,
        val waitsForOk: Boolean,
        val resumesPlayback: Boolean,
    )

    private companion object {
        val ScrubCommitDelay = 600.milliseconds

        val CONFIRM_KEYS =
            setOf(
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_BUTTON_A,
            )

        val SEEK_KEYS =
            setOf(
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_MEDIA_REWIND,
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
            )
    }
}
