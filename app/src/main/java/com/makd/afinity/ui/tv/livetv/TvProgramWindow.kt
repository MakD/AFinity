package com.makd.afinity.ui.tv.livetv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.makd.afinity.R
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.livetv.AfinityProgram
import com.makd.afinity.data.models.livetv.GuideIndicator
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.livetv.guide.LiveTvGuideUiState
import com.makd.afinity.ui.tv.components.TvButton
import com.makd.afinity.ui.tv.components.TvButtonStyle
import com.makd.afinity.ui.utils.takeFocusOnTv
import java.time.LocalDateTime
import java.util.UUID
import org.jellyfin.sdk.model.api.RecordingStatus

private const val OVERVIEW_LINES = 7

internal class TvOpenedSlot(
    val channel: AfinityChannel,
    val slot: GuideSlot,
    private val windowStart: LocalDateTime,
) {
    fun isAiring(now: LocalDateTime): Boolean = now.minutesAfter(windowStart) in slot

    fun latestProgram(uiState: LiveTvGuideUiState): AfinityProgram? {
        val opened = slot.program ?: return null
        return uiState.epgPrograms[channel.id]?.firstOrNull { it.id == opened.id } ?: opened
    }
}

@Composable
internal fun TvProgramWindow(
    opened: TvOpenedSlot,
    program: AfinityProgram?,
    now: LocalDateTime,
    indicators: Set<GuideIndicator>,
    canRecord: Boolean,
    loadDetails: suspend (UUID) -> AfinityProgram?,
    onWatch: () -> Unit,
    onToggleRecording: (AfinityProgram) -> Unit,
    onToggleSeries: (AfinityProgram) -> Unit,
    onOpenProgram: (AfinityProgram) -> Unit,
    onOpenChannel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val details = rememberProgramDetails(program, loadDetails)

    Dialog(
        onDismissRequest = onDismiss,
        properties = afinityDialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Row(
                    modifier = Modifier.padding(24.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = program?.name ?: opened.channel.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (program != null) {
                            TvProgramFacts(
                                program = details ?: program,
                                now = now,
                                indicators = indicators,
                            )
                            Text(
                                text =
                                    listOfNotNull(
                                            opened.channel.channelNumber,
                                            opened.channel.name,
                                        )
                                        .joinToString("  "),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text =
                                if (program == null) stringResource(R.string.tv_guide_no_program)
                                else details?.overview.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = OVERVIEW_LINES,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    TvProgramButtons(
                        program = program,
                        isAiring = opened.isAiring(now),
                        canRecord = canRecord,
                        onWatch = onWatch,
                        onToggleRecording = onToggleRecording,
                        onToggleSeries = onToggleSeries,
                        onOpenProgram = onOpenProgram,
                        onOpenChannel = onOpenChannel,
                    )
                }
            }
        }
    }
}

@Composable
private fun TvProgramButtons(
    program: AfinityProgram?,
    isAiring: Boolean,
    canRecord: Boolean,
    onWatch: () -> Unit,
    onToggleRecording: (AfinityProgram) -> Unit,
    onToggleSeries: (AfinityProgram) -> Unit,
    onOpenProgram: (AfinityProgram) -> Unit,
    onOpenChannel: () -> Unit,
) {
    Column(
        modifier = Modifier.width(248.dp).takeFocusOnTv(enabled = true),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (isAiring) {
            TvButton(
                text = stringResource(R.string.livetv_action_watch_live),
                onClick = onWatch,
                modifier = Modifier.fillMaxWidth(),
                iconRes = R.drawable.ic_player_play_filled,
                style = TvButtonStyle.Primary,
            )
        }
        if (program != null && canRecord) {
            TvButton(
                text = recordLabel(program),
                onClick = { onToggleRecording(program) },
                modifier = Modifier.fillMaxWidth(),
                iconRes = R.drawable.ic_record,
                style = if (isAiring) TvButtonStyle.Normal else TvButtonStyle.Primary,
            )
            if (program.isSeries) {
                TvButton(
                    text =
                        stringResource(
                            if (program.seriesTimerId != null) R.string.livetv_cancel_series
                            else R.string.livetv_action_record_series,
                        ),
                    onClick = { onToggleSeries(program) },
                    modifier = Modifier.fillMaxWidth(),
                    iconRes = R.drawable.ic_record_series,
                )
            }
        }
        if (program != null) {
            TvButton(
                text = stringResource(R.string.tv_guide_program_page),
                onClick = { onOpenProgram(program) },
                modifier = Modifier.fillMaxWidth(),
                iconRes = R.drawable.ic_info,
            )
        }
        TvButton(
            text = stringResource(R.string.tv_guide_channel_page),
            onClick = onOpenChannel,
            modifier = Modifier.fillMaxWidth(),
            iconRes = R.drawable.ic_live_tv_nav,
        )
    }
}

@Composable
private fun recordLabel(program: AfinityProgram): String =
    stringResource(
        when {
            !program.hasActiveTimer -> R.string.livetv_action_record
            program.timerStatus == RecordingStatus.IN_PROGRESS -> R.string.livetv_stop_recording
            else -> R.string.livetv_do_not_record
        },
    )
