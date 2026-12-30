package com.makd.afinity.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.posterBlurHash
import com.makd.afinity.data.models.extensions.posterImageUrl
import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityFolder
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.AfinityVideoPlaylist
import com.makd.afinity.ui.admin.refresh.RefreshMetadataDialog
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityErrorBanner
import com.makd.afinity.ui.components.AfinitySelectionBar
import com.makd.afinity.ui.components.AfinitySelectionTopBar
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.DeleteItemDialog
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.SelectionBarAction
import com.makd.afinity.ui.item.collections.AddToCollectionDialog
import com.makd.afinity.ui.item.collections.CollectionResult
import com.makd.afinity.ui.item.collections.message
import com.makd.afinity.ui.item.refreshIncludesChildren
import com.makd.afinity.ui.music.components.AddToPlaylistDialog
import com.makd.afinity.ui.music.components.AddToPlaylistResult
import com.makd.afinity.ui.music.components.addToPlaylistResultHandler
import org.jellyfin.sdk.model.api.MediaType

private val VersionPosterWidth = 40.dp
private val VersionPosterHeight = 60.dp
private val VersionPosterShape = RoundedCornerShape(6.dp)

private fun AfinityItem.isStarted(): Boolean {
    val unplayed = unplayedItemCount
    val total =
        when (this) {
            is AfinityShow -> episodeCount
            is AfinityBoxSet -> itemCount
            else -> null
        }
    return played ||
        playbackPositionTicks > 0 ||
        (unplayed != null && total != null && unplayed < total)
}

private fun AfinityItem.canBeGrouped(): Boolean =
    this is AfinityMovie ||
        this is AfinityEpisode ||
        this is AfinityMusicVideo ||
        this is AfinityVideo

private fun AfinityItem.versionSubtitle(resolution: String?): String {
    val origin =
        when (this) {
            is AfinityMovie -> productionYear?.toString()
            is AfinityVideo -> productionYear?.toString()
            is AfinityMusicVideo -> productionYear?.toString()
            is AfinityEpisode -> seriesName.ifBlank { null }
            else -> null
        }
    return listOfNotNull(origin, resolution).joinToString(" · ")
}

@Composable
private fun itemCountText(count: Int): String =
    pluralStringResource(R.plurals.gallery_item_count, count, count)

@Composable
internal fun LibrarySelectionTopBar(
    state: LibrarySelectionState,
    items: List<AfinityItem>,
    controller: LibrarySelectionController,
    onSelectAll: () -> Unit,
) {
    val enabled = items.isNotEmpty() && !state.isBusy
    val playlistLabel = stringResource(R.string.cd_music_add_to_playlist)
    val collectionLabel = stringResource(R.string.collection_action_add)
    val unwatchedLabel = stringResource(R.string.cd_watched_unmark)
    val groupLabel = stringResource(R.string.versions_group)
    val groupMinimum = stringResource(R.string.versions_group_minimum)
    val refreshLabel = stringResource(R.string.admin_action_refresh_metadata)
    val canGroup = items.all { it.canBeGrouped() }
    val actions = buildList {
        if (items.isEmpty() || items.any { it !is AfinityBook }) {
            add(
                DetailMenuAction(
                    label = playlistLabel,
                    iconRes = R.drawable.ic_playlist_add,
                    onClick = { controller.open(LibrarySelectionPanel.PLAYLIST) },
                    enabled = enabled,
                ),
            )
        }
        if (state.canManageCollections) {
            add(
                DetailMenuAction(
                    label = collectionLabel,
                    iconRes = R.drawable.ic_collection,
                    onClick = { controller.open(LibrarySelectionPanel.COLLECTION) },
                    enabled = enabled,
                ),
            )
        }
        if (items.any { it.isStarted() } && !items.all { it.played }) {
            add(
                DetailMenuAction(
                    label = unwatchedLabel,
                    iconRes = R.drawable.ic_circle,
                    onClick = { controller.setWatched(false) },
                    enabled = enabled,
                ),
            )
        }
        if (state.isAdmin) {
            val hasUserActions = isNotEmpty()
            if (canGroup) {
                add(
                    DetailMenuAction(
                        label = groupLabel,
                        iconRes = R.drawable.ic_arrow_merge,
                        onClick = { controller.open(LibrarySelectionPanel.GROUP) },
                        enabled = enabled && items.size > 1,
                        dividerBefore = hasUserActions,
                        supportingText = groupMinimum.takeIf { items.size < 2 },
                    ),
                )
            }
            add(
                DetailMenuAction(
                    label = refreshLabel,
                    iconRes = R.drawable.ic_refresh,
                    onClick = { controller.open(LibrarySelectionPanel.REFRESH) },
                    enabled = enabled,
                    dividerBefore = hasUserActions && !canGroup,
                ),
            )
        }
    }

    AfinitySelectionTopBar(
        count = items.size,
        onClose = controller::end,
        onSelectAll = onSelectAll,
        actions = actions,
    )
}

@Composable
internal fun LibrarySelectionBar(
    state: LibrarySelectionState,
    items: List<AfinityItem>,
    controller: LibrarySelectionController,
    modifier: Modifier = Modifier,
) {
    val enabled = items.isNotEmpty() && !state.isBusy
    val areAllWatched = items.isNotEmpty() && items.all { it.played }
    AfinitySelectionBar(
        primary =
            SelectionBarAction(
                label =
                    stringResource(
                        if (areAllWatched) R.string.cd_watched_unmark else R.string.cd_watched_mark,
                    ),
                onClick = { controller.setWatched(!areAllWatched) },
                enabled = enabled,
            ),
        delete =
            if (state.showsDelete) {
                SelectionBarAction(
                    label = stringResource(R.string.abs_podcast_delete_count_fmt, items.size),
                    onClick = { controller.open(LibrarySelectionPanel.DELETE) },
                    enabled = enabled && state.canDelete,
                )
            } else {
                null
            },
        modifier = modifier,
    )
}

@Composable
internal fun LibrarySelectionPanels(
    state: LibrarySelectionState,
    items: List<AfinityItem>,
    controller: LibrarySelectionController,
    onShowMessage: (String) -> Unit,
    onCollectionCreated: (collectionId: String, message: String) -> Unit,
) {
    val context = LocalContext.current
    val currentOnShowMessage by rememberUpdatedState(onShowMessage)
    val message = state.message
    val messageText = message?.let {
        if (it.itemCount != null) stringResource(it.textRes, itemCountText(it.itemCount))
        else stringResource(it.textRes)
    }
    LaunchedEffect(message) {
        if (messageText != null) {
            currentOnShowMessage(messageText)
            controller.consumeMessage()
        }
    }

    if (items.isEmpty()) return
    when (state.panel) {
        null -> Unit
        LibrarySelectionPanel.PLAYLIST -> {
            val announce = addToPlaylistResultHandler(onShowMessage)
            AddToPlaylistDialog(
                trackIds = items.filter { it !is AfinityBook }.map { it.id },
                viewModel = hiltViewModel(),
                onDismiss = controller::dismiss,
                onResult = { result ->
                    announce(result)
                    if (result !is AddToPlaylistResult.Error) controller.end()
                },
                mediaType =
                    if (items.any { it is AfinityAudiobook }) MediaType.AUDIO else MediaType.VIDEO,
            )
        }
        LibrarySelectionPanel.COLLECTION ->
            AddToCollectionDialog(
                itemIds = items.map { it.id.toString() },
                onDismiss = controller::dismiss,
                onResult = { result ->
                    val text = result.message(context)
                    if (result is CollectionResult.Created) {
                        onCollectionCreated(result.collectionId, text)
                    } else {
                        onShowMessage(text)
                    }
                    if (result != CollectionResult.Failed) controller.end()
                },
            )
        LibrarySelectionPanel.GROUP -> GroupVersionsDialog(state, items, controller)
        LibrarySelectionPanel.REFRESH -> {
            val queuedMessage = stringResource(R.string.admin_refresh_queued)
            RefreshMetadataDialog(
                itemIds = items.map { it.id.toString() },
                subject = itemCountText(items.size),
                onDismiss = controller::dismiss,
                includesChildren = items.any { it is AfinityFolder || refreshIncludesChildren(it) },
                showTrickplay = items.any { it !is AfinityBook && it !is AfinityAudiobook },
                onQueued = {
                    onShowMessage(queuedMessage)
                    controller.end()
                },
            )
        }
        LibrarySelectionPanel.DELETE ->
            DeleteItemDialog(
                targetName = itemCountText(items.size),
                message =
                    stringResource(
                        if (items.all { it is AfinityBoxSet || it is AfinityVideoPlaylist }) {
                            R.string.library_delete_message_containers
                        } else {
                            R.string.library_delete_message
                        },
                    ),
                deleting = state.isBusy,
                errorRes = state.errorRes,
                onConfirm = controller::delete,
                onDismiss = controller::dismiss,
                title = stringResource(R.string.abs_batch_delete_title),
            )
    }
}

@Composable
private fun GroupVersionsDialog(
    state: LibrarySelectionState,
    items: List<AfinityItem>,
    controller: LibrarySelectionController,
) {
    AfinityConfirmDialog(
        title = stringResource(R.string.versions_group_title),
        message = stringResource(R.string.versions_group_message),
        confirmLabel = stringResource(R.string.versions_group_confirm),
        onConfirm = controller::group,
        onDismiss = controller::dismiss,
        destructive = false,
        enabled = items.size > 1,
        working = state.isBusy,
        extra = {
            items.forEach { item ->
                VersionRow(
                    item = item,
                    subtitle = item.versionSubtitle(state.resolutions[item.id]),
                )
            }
            Text(
                text = stringResource(R.string.versions_group_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.errorRes?.let { AfinityErrorBanner(message = stringResource(it)) }
        },
    )
}

@Composable
private fun VersionRow(item: AfinityItem, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            imageUrl = item.images.posterImageUrl,
            contentDescription = null,
            modifier =
                Modifier.size(VersionPosterWidth, VersionPosterHeight).clip(VersionPosterShape),
            blurHash = item.images.posterBlurHash,
            targetWidth = VersionPosterWidth,
            targetHeight = VersionPosterHeight,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
