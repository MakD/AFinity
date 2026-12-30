package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsUserProgress
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.adminGroupShape
import com.makd.afinity.ui.admin.users.UserPlayingColor
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.settings.servers.utils.formatRelativeTime

private const val PERCENT = 100
private val CoverSize = 56.dp
private val CoverShape = RoundedCornerShape(8.dp)

@Composable
fun AbsUserProgressScreen(
    onBackClick: () -> Unit,
    viewModel: AbsUserProgressViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(viewModel) {
        viewModel.load()
        onPauseOrDispose {}
    }

    AdminScaffold(
        title = stringResource(R.string.abs_saved_progress),
        onBackClick = onBackClick,
        modifier = modifier,
    ) { contentPadding ->
        AdminLoadContent(
            data = state.progress,
            failed = state.failed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) { entries ->
            if (entries.isEmpty()) {
                FullScreenEmpty(
                    message = stringResource(R.string.abs_saved_progress_empty),
                    modifier = Modifier.padding(contentPadding),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(contentPadding),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    itemsIndexed(items = entries, key = { _, entry -> entry.id }) { index, entry ->
                        Surface(
                            shape =
                                adminGroupShape(
                                    isFirst = index == 0,
                                    isLast = index == entries.lastIndex,
                                ),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                if (index > 0) SettingsDivider(startPadding = 16.dp)
                                ProgressRow(entry = entry, imageBase = viewModel.imageBase)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressRow(entry: AbsUserProgress, imageBase: String) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AbsListCover(
            imageUrl =
                absCoverUrl(imageBase, entry.libraryItemId).takeIf { entry.coverPath != null },
            isPodcast = entry.episodeId != null,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.displayTitle ?: stringResource(R.string.unknown_title),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            entry.displaySubtitle?.let { DetailLine(text = it) }
            MomentLine(textRes = R.string.abs_progress_started_fmt, epochMs = entry.startedAt)
            if (entry.isFinished && entry.finishedAt != null) {
                MomentLine(
                    textRes = R.string.abs_progress_finished_fmt,
                    epochMs = entry.finishedAt,
                )
            } else {
                MomentLine(
                    textRes = R.string.abs_progress_updated_fmt,
                    epochMs = entry.lastUpdate,
                )
            }
            if (!entry.isFinished) {
                LinearProgressIndicator(
                    progress = { entry.progress.toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(4.dp),
                )
            }
        }
        if (entry.isFinished) {
            Icon(
                painter = painterResource(id = R.drawable.ic_circle_check),
                contentDescription = stringResource(R.string.abs_finished),
                tint = UserPlayingColor,
                modifier = Modifier.size(22.dp),
            )
        } else {
            Text(
                text = stringResource(R.string.percent_fmt, (entry.progress * PERCENT).toInt()),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
internal fun AbsListCover(imageUrl: String?, isPodcast: Boolean) {
    Box(
        modifier =
            Modifier.size(CoverSize)
                .clip(CoverShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl != null) {
            AsyncImage(
                imageUrl = imageUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                painter =
                    painterResource(
                        id =
                            if (isPodcast) R.drawable.ic_apple_podcast
                            else R.drawable.ic_book_audio,
                    ),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun MomentLine(@StringRes textRes: Int, epochMs: Long?) {
    if (epochMs == null || epochMs <= 0L) return
    val context = LocalContext.current
    DetailLine(
        text = stringResource(textRes, formatRelativeTime(context, epochMs.toLocalDateTime())),
    )
}

@Composable
private fun DetailLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
