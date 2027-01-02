package com.makd.afinity.ui.tv.player

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.player.PlaybackStats
import com.makd.afinity.ui.player.components.formatChannelCount
import com.makd.afinity.ui.utils.tvPanelFocus

private const val PANEL_ALPHA = 0.92f
private const val UNKNOWN = "Unknown"

private class StatValue(@StringRes val label: Int, val value: String)

@Composable
internal fun TvPlaybackStats(stats: PlaybackStats, onClose: () -> Unit) {
    Box(
        modifier =
            Modifier.fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.3f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.6f),
                    ),
                )
                .padding(horizontal = TvPlayerInset, vertical = 24.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().tvPanelFocus(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = PANEL_ALPHA),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier =
                    Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClose,
                        )
                        .padding(horizontal = 26.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatsHeading()
                StatsColumns(stats)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                StatsLine(
                    title = R.string.playback_stats_section_network_buffer,
                    values = networkValues(stats),
                )
                if (stats.isTranscoding) {
                    StatsLine(
                        title = R.string.playback_stats_section_transcoding,
                        values = transcodingValues(stats),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsHeading() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.playback_stats_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = stringResource(R.string.tv_stats_back_closes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatsColumns(stats: PlaybackStats) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(40.dp),
    ) {
        StatsColumn(
            title = R.string.playback_stats_section_playback_info,
            values = playbackValues(stats),
            modifier = Modifier.weight(1f),
        )
        if (stats.hasVideo) {
            StatsColumn(
                title = R.string.playback_stats_section_video_info,
                values = videoValues(stats),
                modifier = Modifier.weight(1f),
            )
        }
        StatsColumn(
            title = R.string.player_tracks_label,
            values = audioValues(stats),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatsColumn(
    @StringRes title: Int,
    values: List<StatValue>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        StatsTitle(title)
        values.forEach { stat ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatLabel(stat)
                Text(
                    text = stat.value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun StatsLine(@StringRes title: Int, values: List<StatValue>) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        StatsTitle(title)
        values.forEach { stat ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatLabel(stat)
                Text(
                    text = stat.value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun StatsTitle(@StringRes title: Int) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun StatLabel(stat: StatValue) {
    Text(
        text = stringResource(stat.label),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

private fun playbackValues(stats: PlaybackStats): List<StatValue> =
    listOf(
            StatValue(R.string.playback_stats_label_player, stats.playerType),
            StatValue(R.string.playback_stats_label_play_method, stats.playMethod),
            StatValue(R.string.playback_stats_label_video_output, stats.videoOutput),
            StatValue(R.string.playback_stats_label_connection, stats.connection),
            StatValue(R.string.playback_stats_label_hardware_dec, stats.hwDec),
            StatValue(R.string.playback_stats_label_decoder, stats.decoderName),
            StatValue(R.string.playback_stats_label_av_sync, stats.avSync),
        )
        .onlyKnown()

private fun videoValues(stats: PlaybackStats): List<StatValue> =
    listOf(
            StatValue(R.string.playback_stats_label_resolution, stats.videoResolution),
            StatValue(R.string.playback_stats_label_video_codec, stats.videoCodec),
            StatValue(R.string.playback_stats_label_video_range, stats.videoRange),
            StatValue(R.string.playback_stats_label_color, stats.colorInfo),
            StatValue(R.string.playback_stats_label_frame_rate, stats.frameRate),
            StatValue(R.string.playback_stats_label_video_bitrate, stats.videoBitrate),
            StatValue(
                R.string.playback_stats_label_dropped_frames,
                stats.droppedFrames.toString(),
            ),
        )
        .onlyKnown()

@Composable
private fun audioValues(stats: PlaybackStats): List<StatValue> =
    listOf(
            StatValue(R.string.playback_stats_label_audio_codec, stats.audioCodec),
            StatValue(
                R.string.playback_stats_label_audio_channels,
                formatChannelCount(stats.audioChannels),
            ),
            StatValue(
                R.string.playback_stats_label_sample_rate,
                stringResource(
                    R.string.playback_stats_value_sample_rate_fmt,
                    stats.audioSampleRate,
                ),
            ),
            StatValue(R.string.playback_stats_label_audio_output, stats.audioOutput),
            StatValue(R.string.playback_stats_label_audio_bitrate, stats.audioBitrate),
            StatValue(R.string.playback_stats_label_subtitle_track, stats.subtitleTrack),
        )
        .onlyKnown()

private fun networkValues(stats: PlaybackStats): List<StatValue> =
    listOf(
            StatValue(R.string.playback_stats_label_forward_buffer, stats.bufferHealth),
            StatValue(R.string.playback_stats_label_network_speed, stats.networkSpeed),
            StatValue(R.string.playback_stats_label_cached, stats.cached),
            StatValue(R.string.playback_stats_label_container, stats.container),
        )
        .onlyKnown()

private fun transcodingValues(stats: PlaybackStats): List<StatValue> =
    listOf(
            StatValue(R.string.playback_stats_label_transcode_output, stats.transcodeOutput),
            StatValue(R.string.playback_stats_label_transcode_video, stats.transcodeVideo),
            StatValue(R.string.playback_stats_label_transcode_audio, stats.transcodeAudio),
            StatValue(R.string.playback_stats_label_transcode_speed, stats.transcodeSpeed),
            StatValue(R.string.playback_stats_label_transcode_hardware, stats.transcodeHardware),
            StatValue(
                R.string.playback_stats_label_transcode_reasons,
                stats.transcodeReasons.joinToString(", "),
            ),
        )
        .onlyKnown()

private fun List<StatValue>.onlyKnown(): List<StatValue> = filter {
    it.value.isNotBlank() && it.value != UNKNOWN
}
