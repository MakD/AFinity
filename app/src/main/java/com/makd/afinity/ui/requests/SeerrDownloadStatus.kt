package com.makd.afinity.ui.requests

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.jellyseerr.JellyseerrRequest
import com.makd.afinity.data.models.jellyseerr.LaneDownload
import com.makd.afinity.data.models.jellyseerr.MediaDownloads
import com.makd.afinity.data.models.jellyseerr.RequestDownloadSummary
import com.makd.afinity.data.models.jellyseerr.RequestStatus
import com.makd.afinity.data.models.jellyseerr.SeerrDownloadState
import com.makd.afinity.data.models.jellyseerr.SeerrMediaKey
import com.makd.afinity.data.models.jellyseerr.seerrMediaKey
import com.makd.afinity.data.models.jellyseerr.summarizeDownloads
import com.makd.afinity.ui.components.AfinityBadge
import com.makd.afinity.ui.components.DownloadProgressRing
import com.makd.afinity.ui.components.formatRuntimeMinutes
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private val RingSize = 40.dp
private val RingIconSize = 18.dp
private val QueuedIconSize = 22.dp
private val DownloadButtonMinHeight = 52.dp
private val EdgeAmplitude = 3.dp
private val EdgeWavelength = 14.dp
private const val FILL_GLIDE_MS = 500
private const val EDGE_CYCLE_MS = 1600
private const val EDGE_STEP_PX = 2f

fun JellyseerrRequest.downloadSummary(
    downloads: Map<SeerrMediaKey, MediaDownloads>,
    nowMillis: Long = System.currentTimeMillis(),
): RequestDownloadSummary? {
    if (RequestStatus.fromValue(status) != RequestStatus.APPROVED) return null
    val key = media.seerrMediaKey() ?: return null
    val lane = downloads[key]?.lane(is4k).orEmpty()
    if (lane.isEmpty()) return null
    return summarizeDownloads(lane, seasons?.map { it.seasonNumber }, nowMillis)
}

internal fun seasonsLabel(seasons: List<Int>): String {
    val contiguous = seasons.zipWithNext().all { (a, b) -> b == a + 1 }
    return when {
        seasons.size == 1 -> seasons.first().toString()
        contiguous -> "${seasons.first()}–${seasons.last()}"
        else -> seasons.joinToString(", ")
    }
}

internal fun RequestDownloadSummary.percent(): Int = (progress * 100).roundToInt()

@Composable
fun seerrDownloadLabel(summary: RequestDownloadSummary): String =
    when (summary.state) {
        SeerrDownloadState.DOWNLOADING -> {
            val minutes = summary.minutesLeft
            when {
                minutes == null -> stringResource(R.string.download_status_downloading)
                summary.seasons.isNotEmpty() ->
                    stringResource(
                        R.string.seerr_download_season_time_left_fmt,
                        seasonsLabel(summary.seasons),
                        formatRuntimeMinutes(minutes),
                    )
                else -> stringResource(R.string.player_time_left, formatRuntimeMinutes(minutes))
            }
        }
        SeerrDownloadState.QUEUED -> stringResource(R.string.download_status_queued)
        SeerrDownloadState.PAUSED ->
            stringResource(R.string.seerr_download_paused_fmt, summary.percent())
        SeerrDownloadState.STALLED -> stringResource(R.string.status_stalled)
        SeerrDownloadState.IMPORTING -> stringResource(R.string.status_importing)
    }

@Composable
fun seerrDownloadChipColors(state: SeerrDownloadState): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return when (state) {
        SeerrDownloadState.DOWNLOADING,
        SeerrDownloadState.IMPORTING -> colors.primary to colors.onPrimary
        SeerrDownloadState.QUEUED,
        SeerrDownloadState.PAUSED -> colors.secondaryContainer to colors.onSecondaryContainer
        SeerrDownloadState.STALLED -> colors.error to colors.onError
    }
}

@Composable
fun seerrDownloadStateName(state: SeerrDownloadState): String =
    when (state) {
        SeerrDownloadState.DOWNLOADING -> stringResource(R.string.download_status_downloading)
        SeerrDownloadState.QUEUED -> stringResource(R.string.download_status_queued)
        SeerrDownloadState.PAUSED -> stringResource(R.string.download_status_paused)
        SeerrDownloadState.STALLED -> stringResource(R.string.status_stalled)
        SeerrDownloadState.IMPORTING -> stringResource(R.string.status_importing)
    }

@Composable
internal fun seerrDownloadHeadline(summary: RequestDownloadSummary): String {
    val state =
        summary.minutesLeft?.let {
            stringResource(R.string.seerr_download_ready_in_fmt, formatRuntimeMinutes(it))
        } ?: seerrDownloadStateName(summary.state)
    return "$state · ${stringResource(R.string.percent_fmt, summary.percent())}"
}

@Composable
fun SeerrDownloadChip(summary: RequestDownloadSummary, modifier: Modifier = Modifier) {
    val (container, content) = seerrDownloadChipColors(summary.state)
    AfinityBadge(
        text = seerrDownloadLabel(summary),
        modifier = modifier,
        containerColor = container,
        contentColor = content,
    )
}

@Composable
fun SeerrDownloadRing(summary: RequestDownloadSummary, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val percent = summary.percent()
    val description =
        stringResource(
            R.string.cd_seerr_download_progress_fmt,
            seerrDownloadLabel(summary),
            percent,
        )
    val tint =
        when (summary.state) {
            SeerrDownloadState.STALLED -> colors.error
            SeerrDownloadState.PAUSED -> colors.secondary
            else -> colors.primary
        }

    Box(
        modifier =
            modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).semantics {
                contentDescription = description
            },
        contentAlignment = Alignment.Center,
    ) {
        if (summary.state == SeerrDownloadState.QUEUED) {
            Icon(
                painter = painterResource(R.drawable.ic_hourglass_empty),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(QueuedIconSize),
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                DownloadProgressRing(
                    progress = { summary.progress },
                    size = RingSize,
                    active = summary.state == SeerrDownloadState.DOWNLOADING,
                    color = tint,
                )
                when (summary.state) {
                    SeerrDownloadState.DOWNLOADING ->
                        Text(
                            text = stringResource(R.string.percent_fmt, percent),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    SeerrDownloadState.PAUSED ->
                        Icon(
                            painter = painterResource(R.drawable.ic_cloud_pause),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(RingIconSize),
                        )
                    SeerrDownloadState.STALLED ->
                        Icon(
                            painter = painterResource(R.drawable.ic_alert_triangle),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(RingIconSize),
                        )
                    SeerrDownloadState.IMPORTING ->
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(RingIconSize),
                        )
                    SeerrDownloadState.QUEUED -> Unit
                }
            }
        }
    }
}

@Composable
fun SeerrDownloadButton(
    download: LaneDownload,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = download.summary
    val colors = MaterialTheme.colorScheme
    val percent = summary.percent()
    val minutes = summary.minutesLeft

    val (track, fill, content) =
        when (summary.state) {
            SeerrDownloadState.PAUSED ->
                Triple(
                    colors.surfaceContainerHigh,
                    colors.secondaryContainer,
                    colors.onSecondaryContainer,
                )
            SeerrDownloadState.STALLED ->
                Triple(
                    colors.errorContainer.copy(alpha = 0.45f),
                    colors.errorContainer,
                    colors.onErrorContainer,
                )
            else ->
                Triple(
                    colors.surfaceContainerHigh,
                    colors.primaryContainer,
                    colors.onPrimaryContainer,
                )
        }

    val baseTitle =
        when (summary.state) {
            SeerrDownloadState.DOWNLOADING ->
                if (minutes != null) {
                    stringResource(
                        R.string.seerr_download_ready_in_fmt,
                        formatRuntimeMinutes(minutes),
                    )
                } else {
                    stringResource(R.string.download_status_downloading)
                }
            SeerrDownloadState.QUEUED -> stringResource(R.string.download_status_queued)
            SeerrDownloadState.PAUSED ->
                stringResource(R.string.seerr_download_paused_at_fmt, percent)
            SeerrDownloadState.STALLED ->
                stringResource(R.string.seerr_download_stalled_at_fmt, percent)
            SeerrDownloadState.IMPORTING -> stringResource(R.string.status_importing)
        }
    val title =
        if (download.is4k) stringResource(R.string.seerr_download_4k_fmt, baseTitle) else baseTitle
    val subtitle =
        when (summary.state) {
            SeerrDownloadState.DOWNLOADING ->
                if (minutes != null) stringResource(R.string.download_status_downloading)
                else stringResource(R.string.seerr_download_no_eta)
            SeerrDownloadState.QUEUED -> stringResource(R.string.seerr_download_waiting)
            SeerrDownloadState.PAUSED -> null
            SeerrDownloadState.STALLED -> stringResource(R.string.seerr_download_no_eta)
            SeerrDownloadState.IMPORTING -> stringResource(R.string.seerr_download_importing_sub)
        }
    val description = stringResource(R.string.cd_seerr_download_button_fmt, title, percent)
    val iconRes =
        when (summary.state) {
            SeerrDownloadState.DOWNLOADING -> R.drawable.ic_download
            SeerrDownloadState.QUEUED -> R.drawable.ic_hourglass_empty
            SeerrDownloadState.PAUSED -> R.drawable.ic_cloud_pause
            SeerrDownloadState.STALLED -> R.drawable.ic_alert_triangle
            SeerrDownloadState.IMPORTING -> R.drawable.ic_check
        }

    val targetFraction =
        when (summary.state) {
            SeerrDownloadState.QUEUED -> 0f
            SeerrDownloadState.IMPORTING -> 1f
            else -> summary.progress
        }
    val fraction =
        animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = tween(durationMillis = FILL_GLIDE_MS, easing = LinearEasing),
            label = "seerrDownloadFill",
        )
    val phase =
        if (summary.state == SeerrDownloadState.DOWNLOADING) {
            rememberInfiniteTransition(label = "seerrDownloadEdge")
                .animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec =
                        infiniteRepeatable(
                            tween(durationMillis = EDGE_CYCLE_MS, easing = LinearEasing),
                        ),
                    label = "seerrDownloadEdgePhase",
                )
        } else {
            null
        }
    val density = LocalDensity.current
    val amplitudePx = with(density) { EdgeAmplitude.toPx() }
    val wavelengthPx = with(density) { EdgeWavelength.toPx() }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = DownloadButtonMinHeight)
                .clip(RoundedCornerShape(percent = 50))
                .background(track)
                .drawBehind {
                    val f = fraction.value
                    if (f <= 0f) return@drawBehind
                    val edge = size.width * f
                    val wave = phase
                    if (wave == null || f >= 1f) {
                        drawRect(color = fill, size = Size(edge, size.height))
                        return@drawBehind
                    }
                    val shift = wave.value * wavelengthPx
                    val path =
                        Path().apply {
                            moveTo(0f, 0f)
                            var y = 0f
                            while (y < size.height) {
                                lineTo(edgeX(edge, y, shift, amplitudePx, wavelengthPx), y)
                                y += EDGE_STEP_PX
                            }
                            lineTo(
                                edgeX(edge, size.height, shift, amplitudePx, wavelengthPx),
                                size.height,
                            )
                            lineTo(0f, size.height)
                            close()
                        }
                    drawPath(path = path, color = fill)
                }
                .clickable(role = Role.Button, onClick = onClick)
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    onClick {
                        onClick()
                        true
                    }
                }
                .padding(start = 16.dp, end = 18.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = content.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (summary.state == SeerrDownloadState.DOWNLOADING) {
            Text(
                text = stringResource(R.string.percent_fmt, percent),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = content,
            )
        }
    }
}

private fun edgeX(edge: Float, y: Float, shift: Float, amplitude: Float, wavelength: Float): Float =
    edge + amplitude * sin(2f * PI.toFloat() * (y + shift) / wavelength)
