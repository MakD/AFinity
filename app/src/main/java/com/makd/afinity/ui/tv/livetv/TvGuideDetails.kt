package com.makd.afinity.ui.tv.livetv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.landscapeImageUrl
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.livetv.AfinityProgram
import com.makd.afinity.data.models.livetv.GuideIndicator
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.formatRuntimeTicks
import com.makd.afinity.ui.components.formatTimeLeftTicks
import com.makd.afinity.ui.livetv.components.LiveBadge
import com.makd.afinity.ui.livetv.components.ProgramIndicatorBadge
import com.makd.afinity.ui.livetv.components.guideIndicator
import com.makd.afinity.ui.livetv.components.minutesToTicks
import com.makd.afinity.ui.livetv.components.programDuration
import com.makd.afinity.ui.livetv.components.programEpisodeNumber
import com.makd.afinity.ui.livetv.components.programTimeRange
import com.makd.afinity.ui.livetv.components.rememberProgramTimeFormatter
import java.time.Duration
import java.time.LocalDateTime
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

private const val MINUTES_PER_DAY = 24 * 60L
private val SettleDelay = 80.milliseconds
private val LoadDelay = 250.milliseconds
private val ImageHeight = 119.dp
private val ImageWidth = 212.dp

@Composable
internal fun TvGuideDetails(
    state: TvGuideState,
    data: GuideData,
    now: LocalDateTime,
    indicators: Set<GuideIndicator>,
    loadDetails: suspend (UUID) -> AfinityProgram?,
    modifier: Modifier = Modifier,
) {
    val channel = data.channels.getOrNull(state.channelIndex)
    val selection = channel?.let { GuideSelection(it, state.slot(data)?.program) }
    var shown by remember { mutableStateOf(selection) }
    LaunchedEffect(selection) {
        delay(SettleDelay)
        shown = selection
    }

    val current = shown ?: return
    val program = current.program
    val details = rememberProgramDetails(program, loadDetails)

    Row(
        modifier = modifier.padding(top = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TvChannelLogo(
                    channel = current.channel,
                    modifier = Modifier.size(width = 36.dp, height = 20.dp),
                )
                Text(
                    text =
                        listOfNotNull(current.channel.channelNumber, current.channel.name)
                            .joinToString("  "),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Text(
                text = program?.name ?: stringResource(R.string.tv_guide_no_program),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (program != null) {
                TvProgramFacts(program = details ?: program, now = now, indicators = indicators)
            }
            val overview = details?.overview.orEmpty()
            if (overview.isNotBlank()) {
                Text(
                    text = overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp).widthIn(max = 640.dp),
                )
            }
        }
        details?.images?.landscapeImageUrl?.let { image ->
            AsyncImage(
                imageUrl = image,
                contentDescription = null,
                targetWidth = ImageWidth,
                targetHeight = ImageHeight,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier.fillMaxHeight()
                        .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
                        .clip(RoundedCornerShape(12.dp)),
            )
        }
    }
}

private data class GuideSelection(val channel: AfinityChannel, val program: AfinityProgram?)

@Composable
internal fun rememberProgramDetails(
    program: AfinityProgram?,
    loadDetails: suspend (UUID) -> AfinityProgram?,
): AfinityProgram? {
    val details by
        produceState<AfinityProgram?>(initialValue = null, program?.id, program?.timerId) {
            val id = program?.id ?: return@produceState
            delay(LoadDelay)
            value = loadDetails(id)
        }
    return details?.takeIf { it.id == program?.id }
}

@Composable
internal fun TvProgramFacts(
    program: AfinityProgram,
    now: LocalDateTime,
    indicators: Set<GuideIndicator>,
    modifier: Modifier = Modifier,
) {
    val isAiring = program.isCurrentlyAiring(now)
    val episode =
        listOfNotNull(
                programEpisodeNumber(program),
                program.episodeTitle?.takeIf { it.isNotBlank() },
            )
            .joinToString(" ")
            .takeIf { it.isNotEmpty() }
    val facts =
        listOfNotNull(
            programTimeRange(program, rememberProgramTimeFormatter()),
            programRemaining(program, isAiring, now) ?: programDuration(program),
            episode,
            program.productionYear?.toString(),
            program.officialRating,
        )
    Row(
        modifier = modifier.padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isAiring) {
            LiveBadge()
        } else {
            program.guideIndicator(indicators)?.let { ProgramIndicatorBadge(it) }
        }
        Text(
            text = facts.joinToString("  •  "),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun programRemaining(
    program: AfinityProgram,
    isAiring: Boolean,
    now: LocalDateTime,
): String? {
    if (isAiring) {
        val end = program.endDate ?: return null
        return formatTimeLeftTicks(minutesToTicks(Duration.between(now, end).toMinutes()))
    }
    val start = program.startDate ?: return null
    val minutesUntil = Duration.between(now, start).toMinutes()
    if (minutesUntil !in 0 until MINUTES_PER_DAY) return null
    return stringResource(
        R.string.livetv_starts_in_fmt,
        formatRuntimeTicks(minutesToTicks(minutesUntil.coerceAtLeast(1))),
    )
}
