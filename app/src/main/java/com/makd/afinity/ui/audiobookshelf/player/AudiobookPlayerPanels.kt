package com.makd.afinity.ui.audiobookshelf.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlaybackState
import com.makd.afinity.ui.audiobookshelf.player.components.BookmarksSheet
import com.makd.afinity.ui.audiobookshelf.player.components.ChapterSelector
import com.makd.afinity.ui.audiobookshelf.player.components.PlaybackSpeedSelector
import com.makd.afinity.ui.audiobookshelf.player.components.SleepTimerDialog
import com.makd.afinity.ui.player.components.EqualizerBottomSheet
import com.makd.afinity.ui.player.components.PlayerMoreRow
import com.makd.afinity.ui.player.components.PlayerMoreSectionHeader
import com.makd.afinity.ui.player.components.PlayerMoreSheet

internal enum class AudiobookPlayerPanel {
    MORE,
    CHAPTERS,
    SPEED,
    SLEEP_TIMER,
    EQUALIZER,
    BOOKMARKS,
}

@Stable
internal class AudiobookPlayerPanels(private val openPanel: MutableState<AudiobookPlayerPanel?>) {
    val isAnyOpen: Boolean
        get() = openPanel.value != null

    fun isOpen(panel: AudiobookPlayerPanel): Boolean = openPanel.value == panel

    fun open(panel: AudiobookPlayerPanel) {
        openPanel.value = panel
    }

    fun close(panel: AudiobookPlayerPanel) {
        if (openPanel.value == panel) openPanel.value = null
    }
}

@Composable
internal fun rememberAudiobookPlayerPanels(): AudiobookPlayerPanels {
    val openPanel = rememberSaveable { mutableStateOf<AudiobookPlayerPanel?>(null) }
    return remember(openPanel) { AudiobookPlayerPanels(openPanel) }
}

@Composable
internal fun AudiobookPlayerPanelWindows(
    panels: AudiobookPlayerPanels,
    viewModel: AudiobookshelfPlayerViewModel,
    livePlaybackState: State<AudiobookshelfPlaybackState>,
    showsShakeOption: Boolean,
) {
    if (!panels.isAnyOpen) return
    val playbackState = livePlaybackState.value
    val chapters = playbackState.chapters
    val chapterIndex = playbackState.currentChapterIndex

    if (panels.isOpen(AudiobookPlayerPanel.MORE)) {
        AudiobookPlayerMoreWindow(panels, viewModel, showsShakeOption)
    }

    if (panels.isOpen(AudiobookPlayerPanel.BOOKMARKS)) {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
        BookmarksSheet(
            bookmarks = bookmarks,
            isLoading = uiState.bookmarksLoading,
            currentTimeSeconds = playbackState.currentTime,
            onSeekToBookmark = { bookmark ->
                viewModel.seekToBookmark(bookmark)
                panels.close(AudiobookPlayerPanel.BOOKMARKS)
            },
            onDeleteBookmark = viewModel::deleteBookmark,
            onCreateBookmark = viewModel::createBookmarkAtCurrentPosition,
            onDismiss = { panels.close(AudiobookPlayerPanel.BOOKMARKS) },
        )
    }

    if (panels.isOpen(AudiobookPlayerPanel.CHAPTERS)) {
        ChapterSelector(
            chapters = chapters,
            currentChapterIndex = chapterIndex,
            onChapterSelected = { index ->
                viewModel.seekToChapter(index)
                panels.close(AudiobookPlayerPanel.CHAPTERS)
            },
            onDismiss = { panels.close(AudiobookPlayerPanel.CHAPTERS) },
        )
    }

    if (panels.isOpen(AudiobookPlayerPanel.SPEED)) {
        PlaybackSpeedSelector(
            currentSpeed = playbackState.playbackSpeed,
            onSpeedSelected = viewModel::setPlaybackSpeed,
            onDismiss = { panels.close(AudiobookPlayerPanel.SPEED) },
        )
    }

    if (panels.isOpen(AudiobookPlayerPanel.SLEEP_TIMER)) {
        SleepTimerDialog(
            currentTimerEndTime = playbackState.sleepTimerEndTime,
            onTimerSelected = { minutes ->
                viewModel.setSleepTimer(minutes)
                panels.close(AudiobookPlayerPanel.SLEEP_TIMER)
            },
            onCancelTimer = viewModel::cancelSleepTimer,
            onDismiss = { panels.close(AudiobookPlayerPanel.SLEEP_TIMER) },
            chapterCount = chapters.size,
            currentChapterIndex = chapterIndex,
            isPodcast = playbackState.isPodcastPlaylist,
            chapterTargetRemainingSeconds = { extraChapters ->
                val target =
                    if (chapters.isEmpty()) {
                        playbackState.duration.takeIf { it > 0.0 }
                    } else {
                        val index = chapterIndex.coerceAtLeast(0)
                        chapters.getOrNull(index + extraChapters)?.end
                    }
                target?.minus(playbackState.currentTime)?.takeIf { it > 0.0 }
            },
            onChapterTimerSelected = { extraChapters ->
                viewModel.setChapterSleepTimer(extraChapters)
                panels.close(AudiobookPlayerPanel.SLEEP_TIMER)
            },
            activeChapterTarget = playbackState.sleepTimerChapterTarget,
            activeTargetRemainingSeconds = playbackState.sleepTimerRemainingSeconds,
            onAdjustMinutes = viewModel::adjustSleepTimer,
            onAdjustChapters = viewModel::adjustChapterSleepTimer,
        )
    }

    if (panels.isOpen(AudiobookPlayerPanel.EQUALIZER)) {
        val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
        val skipSilenceEnabled by viewModel.skipSilenceEnabled.collectAsStateWithLifecycle()
        EqualizerBottomSheet(
            state = equalizerState,
            onEnabled = viewModel::setEqEnabled,
            onPresetSelected = viewModel::applyEqPreset,
            onBandChanged = viewModel::setEqBandGain,
            onVolumeBoostChanged = viewModel::setVolumeBoost,
            onDismiss = { panels.close(AudiobookPlayerPanel.EQUALIZER) },
            skipSilenceEnabled = skipSilenceEnabled,
            onSkipSilenceToggle = viewModel::setSkipSilence,
        )
    }
}

@Composable
private fun AudiobookPlayerMoreWindow(
    panels: AudiobookPlayerPanels,
    viewModel: AudiobookshelfPlayerViewModel,
    showsShakeOption: Boolean,
) {
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val skipSilenceEnabled by viewModel.skipSilenceEnabled.collectAsStateWithLifecycle()
    val seekBackStep by viewModel.seekBackStep.collectAsStateWithLifecycle()
    val seekForwardStep by viewModel.seekForwardStep.collectAsStateWithLifecycle()
    val smartRewindEnabled by viewModel.smartRewindEnabled.collectAsStateWithLifecycle()
    val shakeToExtendEnabled by viewModel.shakeToExtendEnabled.collectAsStateWithLifecycle()
    val close = { panels.close(AudiobookPlayerPanel.MORE) }

    PlayerMoreSheet(onDismiss = close) {
        PlayerMoreSectionHeader(stringResource(R.string.abs_more_section_controls))
        PlayerMoreRow(
            painter = painterResource(id = seekBackStep.backIcon),
            title = stringResource(R.string.abs_more_skip_back),
            value = stringResource(R.string.seek_step_seconds_fmt, seekBackStep.seconds),
            onClick = viewModel::cycleSeekBackStep,
        )
        PlayerMoreRow(
            painter = painterResource(id = seekForwardStep.forwardIcon),
            title = stringResource(R.string.abs_more_skip_forward),
            value = stringResource(R.string.seek_step_seconds_fmt, seekForwardStep.seconds),
            onClick = viewModel::cycleSeekForwardStep,
        )
        PlayerMoreRow(
            painter = painterResource(id = R.drawable.ic_history),
            title = stringResource(R.string.abs_smart_rewind_title),
            value = onOffLabel(smartRewindEnabled),
            onClick = { viewModel.setSmartRewind(!smartRewindEnabled) },
        )
        if (showsShakeOption) {
            PlayerMoreRow(
                painter = painterResource(id = R.drawable.ic_device_mobile),
                title = stringResource(R.string.abs_shake_sleep_timer_title),
                value = onOffLabel(shakeToExtendEnabled),
                onClick = { viewModel.setShakeToExtend(!shakeToExtendEnabled) },
            )
        }
        PlayerMoreSectionHeader(stringResource(R.string.abs_more_section_audio))
        PlayerMoreRow(
            painter = painterResource(id = R.drawable.ic_equalizer),
            title = stringResource(R.string.cd_equalizer),
            value = onOffLabel(equalizerState.isEnabled),
            onClick = { panels.open(AudiobookPlayerPanel.EQUALIZER) },
        )
        PlayerMoreRow(
            painter = painterResource(id = R.drawable.ic_volume_up),
            title = stringResource(R.string.abs_skip_silence_title),
            value = onOffLabel(skipSilenceEnabled),
            onClick = { viewModel.setSkipSilence(!skipSilenceEnabled) },
        )
        PlayerMoreRow(
            painter = painterResource(id = R.drawable.ic_info),
            title = stringResource(R.string.cd_playback_info),
            onClick = {
                close()
                viewModel.togglePlaybackStats()
            },
        )
    }
}

@Composable
private fun onOffLabel(isOn: Boolean): String =
    stringResource(if (isOn) R.string.state_toggle_on else R.string.state_toggle_off)
