package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadInfo
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadStatus
import com.makd.afinity.data.models.download.DownloadInfo
import com.makd.afinity.data.models.download.DownloadStatus
import com.makd.afinity.util.formatFileSize

@Composable
fun downloadTimeLeftText(secondsLeft: Double?, isEstimated: Boolean = false): String {
    if (secondsLeft == null) return stringResource(R.string.download_status_downloading)
    val timeLeft = formatTimeLeftSeconds(secondsLeft)
    return if (isEstimated) "~$timeLeft" else timeLeft
}

@Composable
fun downloadSizeText(bytes: Long, totalBytes: Long, isEstimated: Boolean = false): String {
    val context = LocalContext.current
    val downloaded = formatFileSize(context, bytes)
    if (totalBytes <= 0L) return downloaded
    val total = formatFileSize(context, totalBytes)
    return stringResource(
        R.string.notif_download_progress_fmt,
        downloaded,
        if (isEstimated) "~$total" else total,
    )
}

@Composable
fun downloadPercentText(progress: Float): String =
    stringResource(R.string.percent_fmt, (progress * 100).toInt().coerceIn(0, 100))

@Composable
fun DownloadStatusLine(
    downloadInfo: DownloadInfo?,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
) {
    val info = downloadInfo ?: return
    val headline =
        when (info.status) {
            DownloadStatus.QUEUED -> stringResource(R.string.download_status_queued)
            DownloadStatus.DOWNLOADING ->
                downloadTimeLeftText(info.secondsLeft, info.isTotalEstimated)
            DownloadStatus.PAUSED -> stringResource(R.string.download_status_paused)
            else -> return
        }
    StatusLine(
        headline = headline,
        size =
            if (info.status == DownloadStatus.QUEUED) null
            else downloadSizeText(info.bytesDownloaded, info.totalBytes, info.isTotalEstimated),
        horizontalAlignment = horizontalAlignment,
        modifier = modifier,
    )
}

@Composable
fun AbsDownloadStatusLine(downloadInfo: AbsDownloadInfo?, modifier: Modifier = Modifier) {
    val info = downloadInfo ?: return
    when (info.status) {
        AbsDownloadStatus.QUEUED ->
            StatusLine(
                headline = stringResource(R.string.download_status_queued),
                size = null,
                horizontalAlignment = Alignment.Start,
                modifier = modifier,
            )
        AbsDownloadStatus.DOWNLOADING ->
            StatusLine(
                headline = downloadTimeLeftText(info.secondsLeft),
                size = downloadSizeText(info.bytesDownloaded, info.totalBytes),
                horizontalAlignment = Alignment.Start,
                modifier = modifier,
            )
        else -> Unit
    }
}

@Composable
private fun StatusLine(
    headline: String,
    size: String?,
    horizontalAlignment: Alignment.Horizontal,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, horizontalAlignment),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = headline,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
        if (size != null) {
            Text(
                text = "•",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = size,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun DownloadCardStatus(
    headline: String,
    speed: String?,
    size: String,
    detail: String?,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    val numberStyle =
        MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
        )
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = headline,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color =
                    if (isError) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                maxLines = if (isError) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).alignByBaseline(),
            )
            if (speed != null) {
                Text(
                    text = speed,
                    style = numberStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = size,
                style = numberStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
