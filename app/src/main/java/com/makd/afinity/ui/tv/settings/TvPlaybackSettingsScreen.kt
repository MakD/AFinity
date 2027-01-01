package com.makd.afinity.ui.tv.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.player.MpvAudioOutput
import com.makd.afinity.data.models.player.SurroundPassthrough
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsPickerItem
import com.makd.afinity.ui.settings.SettingsUiState
import com.makd.afinity.ui.settings.SettingsViewModel
import com.makd.afinity.ui.settings.player.BedtimeTimerItems
import com.makd.afinity.ui.settings.player.EngineSettings
import com.makd.afinity.ui.settings.player.MpvOutputItems
import com.makd.afinity.ui.settings.player.MpvToneMappingItems
import com.makd.afinity.ui.settings.player.MusicNeverTranscodeItem
import com.makd.afinity.ui.settings.player.MusicQualitySelectorItem
import com.makd.afinity.ui.settings.player.PlayHistoryGroup
import com.makd.afinity.ui.settings.player.PlaybackBehaviorItems
import com.makd.afinity.ui.settings.player.PlaybackSection
import com.makd.afinity.ui.settings.player.PlaybackSettingsLayout
import com.makd.afinity.ui.settings.player.SubtitleAppearanceGroup
import com.makd.afinity.ui.settings.player.TracksGroup
import com.makd.afinity.ui.settings.player.VideoQualitySelectorItem
import com.makd.afinity.ui.settings.player.VideoTranscodingItems
import com.makd.afinity.ui.settings.player.VideoZoomModeSelectorItem
import com.makd.afinity.ui.settings.player.collectSubtitleAppearance

@Composable
fun TvPlaybackSettingsScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val subtitleAppearance = collectSubtitleAppearance()

    PlaybackSettingsLayout(
        onBackClick = onBackClick,
        modifier = modifier,
        showBackButton = showBackButton,
    ) { section, onOpenSection ->
        when (section) {
            null -> {
                item { TvPlaybackSectionsGroup(onOpenSection = onOpenSection) }
                item { PlayHistoryGroup(uiState = uiState, viewModel = viewModel) }
            }
            PlaybackSection.VideoQuality ->
                item { TvVideoQualityGroup(uiState = uiState, viewModel = viewModel) }
            PlaybackSection.MusicQuality ->
                item { TvMusicQualityGroup(uiState = uiState, viewModel = viewModel) }
            PlaybackSection.Tracks -> item { TracksGroup(uiState = uiState, viewModel = viewModel) }
            PlaybackSection.SubtitleAppearance ->
                item {
                    SubtitleAppearanceGroup(
                        appearance = subtitleAppearance,
                        uiState = uiState,
                        viewModel = viewModel,
                    )
                }
            PlaybackSection.Controls -> {
                item { TvControlsGroup(uiState = uiState, viewModel = viewModel) }
                item {
                    SettingsGroup(title = stringResource(R.string.pref_group_audio_players)) {
                        BedtimeTimerItems(viewModel = viewModel)
                    }
                }
            }
            PlaybackSection.Advanced -> {
                item {
                    EngineSettings(uiState = uiState, viewModel = viewModel) {
                        MpvOutputItems(uiState = uiState, viewModel = viewModel)
                        SettingsDivider()
                        MpvToneMappingItems(uiState = uiState, viewModel = viewModel)
                    }
                }
                if (uiState.useExoPlayer || uiState.mpvAudioOutput == MpvAudioOutput.AUDIOTRACK) {
                    item { TvSurroundSoundGroup(uiState = uiState, viewModel = viewModel) }
                }
            }
            PlaybackSection.Chromecast -> Unit
        }
    }
}

@Composable
private fun TvSurroundSoundGroup(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    SettingsGroup(title = stringResource(R.string.tv_settings_group_audio)) {
        SettingsPickerItem(
            title = stringResource(R.string.pref_surround_passthrough_title),
            selectedOption = uiState.surroundPassthrough,
            options = SurroundPassthrough.entries.toList(),
            onValueChange = viewModel::setSurroundPassthrough,
            labelProvider = { stringResource(it.labelRes) },
            icon = painterResource(id = R.drawable.ic_speaker),
            hint = stringResource(R.string.pref_surround_passthrough_hint),
        )
    }
}

@Composable
private fun TvPlaybackSectionsGroup(onOpenSection: (PlaybackSection) -> Unit) {
    SettingsGroup {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_video_settings),
            title = stringResource(R.string.playback_section_video_quality),
            subtitle = stringResource(R.string.playback_section_video_quality_summary),
            onClick = { onOpenSection(PlaybackSection.VideoQuality) },
        )
        SettingsDivider()
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_audio),
            title = stringResource(R.string.playback_section_music_quality),
            subtitle = stringResource(R.string.tv_settings_music_quality_summary),
            onClick = { onOpenSection(PlaybackSection.MusicQuality) },
        )
        SettingsDivider()
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_subtitles),
            title = stringResource(R.string.playback_section_tracks),
            subtitle = stringResource(R.string.playback_section_tracks_summary),
            onClick = { onOpenSection(PlaybackSection.Tracks) },
        )
        SettingsDivider()
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_subtitles_settings),
            title = stringResource(R.string.playback_section_subtitle_appearance),
            subtitle = stringResource(R.string.playback_section_subtitle_appearance_summary),
            onClick = { onOpenSection(PlaybackSection.SubtitleAppearance) },
        )
        SettingsDivider()
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_player_play_filled),
            title = stringResource(R.string.playback_section_controls),
            subtitle = stringResource(R.string.tv_settings_controls_summary),
            onClick = { onOpenSection(PlaybackSection.Controls) },
        )
        SettingsDivider()
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_cpu),
            title = stringResource(R.string.playback_section_advanced),
            subtitle = stringResource(R.string.tv_settings_advanced_summary),
            onClick = { onOpenSection(PlaybackSection.Advanced) },
        )
    }
}

@Composable
private fun TvVideoQualityGroup(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    SettingsGroup {
        VideoQualitySelectorItem(
            icon = painterResource(id = R.drawable.ic_video_settings),
            title = stringResource(R.string.pref_group_streaming_quality),
            selectedBitrate = uiState.videoQualityWifi,
            transcodingAllowed = !uiState.neverTranscode,
            onQualitySelected = viewModel::setVideoQualityWifi,
        )
        SettingsDivider()
        VideoTranscodingItems(uiState = uiState, viewModel = viewModel)
    }
}

@Composable
private fun TvMusicQualityGroup(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    SettingsGroup {
        MusicQualitySelectorItem(
            icon = painterResource(id = R.drawable.ic_audio),
            title = stringResource(R.string.pref_group_streaming_quality),
            selectedBitrate = uiState.musicQualityWifi,
            transcodingAllowed = !uiState.musicNeverTranscode,
            onQualitySelected = viewModel::setMusicQualityWifi,
        )
        SettingsDivider()
        MusicNeverTranscodeItem(uiState = uiState, viewModel = viewModel)
    }
}

@Composable
private fun TvControlsGroup(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    SettingsGroup(title = stringResource(R.string.pref_group_interface)) {
        PlaybackBehaviorItems(
            uiState = uiState,
            viewModel = viewModel,
            seekStepHint = stringResource(R.string.tv_settings_seek_step_hint),
        )
        SettingsDivider()
        VideoZoomModeSelectorItem(
            selectedMode = uiState.defaultVideoZoomMode,
            onModeSelected = viewModel::setDefaultVideoZoomMode,
        )
    }
}
