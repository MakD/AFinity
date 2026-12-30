package com.makd.afinity.ui.audiobookshelf.item.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadInfo
import com.makd.afinity.data.models.audiobookshelf.MediaProgress
import com.makd.afinity.data.models.audiobookshelf.PodcastEpisode
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.DownloadConfirm
import com.makd.afinity.ui.components.DownloadConfirmDialog
import com.makd.afinity.ui.components.DownloadFace
import com.makd.afinity.ui.components.DownloadFaceSwap
import com.makd.afinity.ui.components.DownloadProgressRing
import com.makd.afinity.ui.components.MetadataOverflowRow
import com.makd.afinity.ui.components.SelectionIndicator
import com.makd.afinity.ui.components.face
import com.makd.afinity.ui.components.formatRuntimeSeconds
import com.makd.afinity.ui.components.formatTimeLeftSeconds
import com.makd.afinity.ui.components.matches
import com.makd.afinity.ui.components.rememberTogglePop
import com.makd.afinity.ui.components.singleDownloadConfirm
import com.makd.afinity.ui.tv.audio.TvEpisodeDescription
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.htmlToAnnotatedString
import com.makd.afinity.ui.utils.rowClickWithTvMenu
import com.makd.afinity.ui.utils.skipFocusOnTv
import com.makd.afinity.ui.utils.tvFocusIndication
import com.makd.afinity.util.DateSkeleton
import com.makd.afinity.util.localizedDateFormat
import java.util.Date
import java.util.Locale

class EpisodeAdminActions(
    val onEdit: ((PodcastEpisode) -> Unit)?,
    val onMatch: ((PodcastEpisode) -> Unit)?,
    val onDelete: ((PodcastEpisode) -> Unit)?,
)

class EpisodeSelection(
    val selectedIds: Set<String>?,
    val onStart: (episodeId: String) -> Unit,
    val onToggle: (episodeId: String) -> Unit,
)

fun LazyListScope.episodeListItems(
    episodes: List<PodcastEpisode>,
    onEpisodePlay: (PodcastEpisode) -> Unit,
    expandedEpisodeId: String?,
    onExpandEpisode: (String?) -> Unit,
    episodeProgressMap: Map<String, MediaProgress> = emptyMap(),
    episodeDownloadMap: Map<String, AbsDownloadInfo> = emptyMap(),
    onEpisodeDownload: ((String) -> Unit)? = null,
    onEpisodeDownloadLongClick: ((String) -> Unit)? = null,
    onEpisodeCancelDownload: ((String) -> Unit)? = null,
    onEpisodeDeleteDownload: ((String) -> Unit)? = null,
    onEpisodeToggleFinished: ((PodcastEpisode) -> Unit)? = null,
    onEpisodeMediaInfo: ((PodcastEpisode) -> Unit)? = null,
    adminActions: EpisodeAdminActions? = null,
    selection: EpisodeSelection? = null,
    nowPlayingEpisodeId: String? = null,
    fadeLastItem: Boolean = false,
) {
    itemsIndexed(items = episodes, key = { _, episode -> episode.id }) { index, episode ->
        val isExpanded = expandedEpisodeId == episode.id

        Box(
            modifier =
                Modifier.animateItem()
                    .fadeOutBottom(fadeLastItem && index == episodes.lastIndex)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            ExpandableEpisodeItem(
                episode = episode,
                isExpanded = isExpanded,
                onPlay = { onEpisodePlay(episode) },
                onExpandToggle = { onExpandEpisode(if (isExpanded) null else episode.id) },
                progress = episodeProgressMap[episode.id],
                downloadInfo = episodeDownloadMap[episode.id],
                onDownload = onEpisodeDownload?.let { { it(episode.id) } },
                onDownloadLongClick = onEpisodeDownloadLongClick?.let { { it(episode.id) } },
                onCancelDownload = onEpisodeCancelDownload?.let { { it(episode.id) } },
                onDeleteDownload = onEpisodeDeleteDownload?.let { { it(episode.id) } },
                onToggleFinished = onEpisodeToggleFinished?.let { { it(episode) } },
                onMediaInfo = onEpisodeMediaInfo?.let { { it(episode) } },
                adminActions = adminActions,
                isSelected = selection?.selectedIds?.let { episode.id in it },
                onStartSelection = selection?.let { { it.onStart(episode.id) } },
                onToggleSelected = { selection?.onToggle?.invoke(episode.id) },
                toggleFinishedEnabled = nowPlayingEpisodeId != episode.id,
            )
        }
    }
}

@Composable
private fun EpisodeDownloadButton(
    downloadInfo: AbsDownloadInfo?,
    onDownload: () -> Unit,
    onDownloadLongClick: (() -> Unit)?,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    val currentFace = downloadInfo?.status.face
    DownloadButtonFrame(
        onClick =
            when (currentFace) {
                DownloadFace.DONE -> onDelete
                DownloadFace.RUNNING,
                DownloadFace.QUEUED -> onCancel
                else -> onDownload
            },
        onLongClick = onDownloadLongClick?.takeIf { currentFace == DownloadFace.START },
        size = 32.dp,
    ) {
        DownloadFaceSwap(
            face = currentFace,
            iconSize = 18.dp,
            doneColor = MaterialTheme.colorScheme.primary,
        ) { face ->
            when (face) {
                DownloadFace.DONE ->
                    Icon(
                        painter = painterResource(id = R.drawable.ic_check),
                        contentDescription = stringResource(R.string.cd_abs_downloaded_delete),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                DownloadFace.RUNNING,
                DownloadFace.QUEUED ->
                    Box(contentAlignment = Alignment.Center) {
                        DownloadProgressRing(
                            progress = { downloadInfo?.progress ?: 0f },
                            size = 20.dp,
                            active = face == DownloadFace.RUNNING,
                        )
                        Icon(
                            painter = painterResource(id = R.drawable.ic_cancel),
                            contentDescription = stringResource(R.string.cd_cancel_download),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                else ->
                    Icon(
                        painter = painterResource(id = R.drawable.ic_download),
                        contentDescription = stringResource(R.string.cd_abs_download_episode),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
            }
        }
    }
}

@Composable
private fun ExpandableEpisodeItem(
    episode: PodcastEpisode,
    isExpanded: Boolean,
    onPlay: () -> Unit,
    onExpandToggle: () -> Unit,
    progress: MediaProgress? = null,
    downloadInfo: AbsDownloadInfo? = null,
    onDownload: (() -> Unit)? = null,
    onDownloadLongClick: (() -> Unit)? = null,
    onCancelDownload: (() -> Unit)? = null,
    onDeleteDownload: (() -> Unit)? = null,
    onToggleFinished: (() -> Unit)? = null,
    onMediaInfo: (() -> Unit)? = null,
    adminActions: EpisodeAdminActions? = null,
    isSelected: Boolean? = null,
    onStartSelection: (() -> Unit)? = null,
    onToggleSelected: () -> Unit = {},
    toggleFinishedEnabled: Boolean = true,
) {
    val isSelecting = isSelected != null
    val onLongClick = onStartSelection.takeUnless { isSelecting }
    var showMenu by remember { mutableStateOf(false) }
    var showDescription by remember { mutableStateOf(false) }
    var pendingDeleteConfirm by remember { mutableStateOf<DownloadConfirm?>(null) }

    if (showDescription && episode.description != null) {
        TvEpisodeDescription(
            title = episode.title,
            html = episode.description,
            onDismiss = { showDescription = false },
        )
    }

    pendingDeleteConfirm?.let { confirm ->
        DownloadConfirmDialog(
            confirm = confirm,
            onConfirm = {
                pendingDeleteConfirm = null
                if (downloadInfo?.matches(confirm) == true) onDeleteDownload?.invoke()
            },
            onDismiss = { pendingDeleteConfirm = null },
        )
    }

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .semantics { if (isSelected != null) selected = isSelected }
                .rowClickWithTvMenu(
                    onClick = if (isSelecting) onToggleSelected else onPlay,
                    onOpenMenu = { showMenu = true },
                    phoneIndication = LocalIndication.current,
                    onPhoneLongClick = onLongClick,
                    role = if (isSelecting) Role.Checkbox else Role.Button,
                )
                .padding(12.dp)
                .animateContentSize(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (isSelected != null) {
            SelectionIndicator(selected = isSelected, unselectedColor = Color.Transparent)
        }
        EpisodeBody(
            episode = episode,
            isExpanded = isExpanded,
            showsButtons = !isSelecting,
            progress = progress,
            onExpandToggle = onExpandToggle.takeUnless { isSelecting },
            onLongClick = onLongClick,
            modifier = Modifier.weight(1f),
        ) {
            EpisodeButtons(
                episode = episode,
                isFinished = progress?.isFinished == true,
                isMenuOpen = showMenu,
                onMenuOpenChange = { showMenu = it },
                downloadInfo = downloadInfo,
                onShowDescription = { showDescription = true },
                onDownload = onDownload,
                onDownloadLongClick = onDownloadLongClick,
                onCancelDownload = onCancelDownload,
                onAskToDeleteDownload = {
                    pendingDeleteConfirm = downloadInfo?.singleDownloadConfirm(episode.title)
                },
                onToggleFinished = onToggleFinished,
                onMediaInfo = onMediaInfo,
                adminActions = adminActions,
                toggleFinishedEnabled = toggleFinishedEnabled,
            )
        }
    }
}

@Composable
private fun EpisodeButtons(
    episode: PodcastEpisode,
    isFinished: Boolean,
    isMenuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    downloadInfo: AbsDownloadInfo?,
    onShowDescription: () -> Unit,
    onDownload: (() -> Unit)?,
    onDownloadLongClick: (() -> Unit)?,
    onCancelDownload: (() -> Unit)?,
    onAskToDeleteDownload: () -> Unit,
    onToggleFinished: (() -> Unit)?,
    onMediaInfo: (() -> Unit)?,
    adminActions: EpisodeAdminActions?,
    toggleFinishedEnabled: Boolean,
) {
    val isTelevision = LocalIsTelevision.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (isTelevision && isFinished) {
            Icon(
                painter = painterResource(id = R.drawable.ic_circle_check),
                contentDescription = stringResource(R.string.cd_finished),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }

        if (onToggleFinished != null && !isTelevision) {
            val pop = rememberTogglePop(isFinished)
            IconButton(
                onClick = {
                    pop.onTap()
                    onToggleFinished()
                },
                enabled = toggleFinishedEnabled,
                modifier =
                    Modifier.size(32.dp).then(pop.ring(MaterialTheme.colorScheme.primary, 20.dp)),
            ) {
                Icon(
                    painter =
                        if (isFinished) painterResource(id = R.drawable.ic_circle_check)
                        else painterResource(id = R.drawable.ic_circle_check_outline),
                    contentDescription =
                        if (isFinished) stringResource(R.string.cd_watched_unmark)
                        else stringResource(R.string.cd_watched_mark),
                    tint =
                        when {
                            !toggleFinishedEnabled ->
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            isFinished -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    modifier = pop.icon().size(20.dp),
                )
            }
        }

        if (onDownload != null || downloadInfo != null) {
            EpisodeDownloadButton(
                downloadInfo = downloadInfo,
                onDownload = { onDownload?.invoke() },
                onDownloadLongClick = onDownloadLongClick,
                onCancel = { onCancelDownload?.invoke() },
                onDelete = onAskToDeleteDownload,
            )
        }

        if (isTelevision || adminActions != null) {
            Box {
                if (!isTelevision) {
                    IconButton(
                        onClick = { onMenuOpenChange(true) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_dots_vertical),
                            contentDescription =
                                stringResource(R.string.cd_abs_file_actions_fmt, episode.title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                val tvActions =
                    if (isTelevision) {
                        tvEpisodeActions(
                            isFinished = isFinished,
                            onShowDescription =
                                onShowDescription.takeIf { !episode.description.isNullOrBlank() },
                            onToggleFinished = onToggleFinished.takeIf { toggleFinishedEnabled },
                        )
                    } else {
                        emptyList()
                    }
                AfinityActionMenu(
                    expanded = isMenuOpen,
                    onDismissRequest = { onMenuOpenChange(false) },
                    actions = tvActions + episodeActions(episode, onMediaInfo, adminActions),
                )
            }
        } else if (onMediaInfo != null) {
            IconButton(onClick = onMediaInfo, modifier = Modifier.size(32.dp)) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_info),
                    contentDescription = stringResource(R.string.media_info_title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun EpisodeBody(
    episode: PodcastEpisode,
    isExpanded: Boolean,
    showsButtons: Boolean,
    progress: MediaProgress?,
    onExpandToggle: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    buttons: @Composable () -> Unit,
) {
    val isFinished = progress?.isFinished == true
    val isTelevision = LocalIsTelevision.current

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color =
                        if (isFinished) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface,
                    maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(4.dp))

                val metaItems =
                    remember(episode.publishedAt, episode.duration, progress) {
                        val list = mutableListOf<@Composable () -> Unit>()
                        episode.publishedAt?.let { timestamp ->
                            list.add {
                                Text(
                                    text = formatDate(timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                        episode.duration?.let { duration ->
                            list.add {
                                Text(
                                    text = formatRuntimeSeconds(duration),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (progress != null && !progress.isFinished && progress.progress > 0) {
                            list.add {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        progress = { progress.progress.toFloat() },
                                        modifier = Modifier.size(12.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 2.dp,
                                        trackColor =
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text =
                                            formatTimeLeftSeconds(
                                                progress.duration - progress.currentTime,
                                            ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color =
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        list
                    }
                MetadataOverflowRow(items = metaItems)
            }

            if (showsButtons) {
                Spacer(modifier = Modifier.width(4.dp))
                buttons()
            }
        }

        episode.description?.let { description ->
            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                HtmlText(
                    html = description,
                    maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    renderHtml = isExpanded,
                    onClick = onExpandToggle,
                    onLongClick = onLongClick,
                    modifier = Modifier.weight(1f).skipFocusOnTv(),
                )

                if (onExpandToggle != null && description.isNotBlank() && !isTelevision) {
                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(onClick = onExpandToggle, modifier = Modifier.size(32.dp)) {
                        Icon(
                            painter =
                                painterResource(
                                    id =
                                        if (isExpanded) R.drawable.ic_keyboard_arrow_up
                                        else R.drawable.ic_keyboard_arrow_down,
                                ),
                            contentDescription =
                                if (isExpanded) stringResource(R.string.cd_collapse)
                                else stringResource(R.string.cd_expand),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun tvEpisodeActions(
    isFinished: Boolean,
    onShowDescription: (() -> Unit)?,
    onToggleFinished: (() -> Unit)?,
): List<DetailMenuAction> =
    listOfNotNull(
        onShowDescription?.let {
            DetailMenuAction(
                label = stringResource(R.string.tv_podcast_show_description),
                iconRes = R.drawable.ic_article,
                onClick = it,
            )
        },
        onToggleFinished?.let {
            DetailMenuAction(
                label =
                    stringResource(
                        if (isFinished) R.string.tv_podcast_mark_unfinished
                        else R.string.tv_podcast_mark_finished,
                    ),
                iconRes =
                    if (isFinished) R.drawable.ic_circle_check
                    else R.drawable.ic_circle_check_outline,
                onClick = it,
            )
        },
    )

@Composable
private fun episodeActions(
    episode: PodcastEpisode,
    onMediaInfo: (() -> Unit)?,
    adminActions: EpisodeAdminActions?,
): List<DetailMenuAction> =
    listOfNotNull(
        onMediaInfo?.let {
            DetailMenuAction(
                label = stringResource(R.string.media_info_title),
                iconRes = R.drawable.ic_info,
                onClick = it,
            )
        },
        adminActions?.onEdit?.let { onEdit ->
            DetailMenuAction(
                label = stringResource(R.string.abs_edit_episode_title),
                iconRes = R.drawable.ic_edit_circle,
                onClick = { onEdit(episode) },
            )
        },
        adminActions?.onMatch?.let { onMatch ->
            DetailMenuAction(
                label = stringResource(R.string.abs_match_episode_title),
                iconRes = R.drawable.ic_search,
                onClick = { onMatch(episode) },
            )
        },
        adminActions?.onDelete?.let { onDelete ->
            DetailMenuAction(
                label = stringResource(R.string.admin_action_delete),
                iconRes = R.drawable.ic_delete,
                onClick = { onDelete(episode) },
                destructive = true,
                dividerBefore = true,
            )
        },
    )

@Composable
fun HtmlText(
    html: String,
    modifier: Modifier = Modifier,
    maxLines: Int = 2,
    textColor: Color,
    renderHtml: Boolean,
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)? = null,
) {
    val text =
        remember(html, renderHtml, textColor) {
            if (renderHtml) {
                htmlToAnnotatedString(html, textColor)
            } else {
                AnnotatedString(
                    HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT).toString(),
                )
            }
        }

    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = textColor,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier =
            if (onClick == null) {
                modifier
            } else {
                modifier.combinedClickable(
                    indication = tvFocusIndication(horizontalOutset = 6.dp, verticalOutset = 4.dp),
                    interactionSource = remember { MutableInteractionSource() },
                    role = Role.Button,
                    onLongClick = onLongClick,
                    onClick = onClick,
                )
            },
    )
}

private fun formatDate(timestamp: Long): String {
    val locale = Locale.getDefault()
    return localizedDateFormat(locale, DateSkeleton.MONTH_DAY_YEAR).format(Date(timestamp))
}
