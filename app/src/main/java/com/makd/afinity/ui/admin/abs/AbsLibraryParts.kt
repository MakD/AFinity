package com.makd.afinity.ui.admin.abs

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_MAX_EDITED_ITEMS
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.toServerFileName
import com.makd.afinity.ui.admin.components.AdminDropdownField
import com.makd.afinity.ui.audiobookshelf.item.components.AbsDeleteItemDialog
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityErrorBanner
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AfinityTopBar
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsSwitchItem

private const val PODCAST_LIST_MIME_TYPE = "text/x-opml"
private const val PODCAST_LIST_EXTENSION = ".opml"

@Composable
internal fun absItemCountText(count: Int, isPodcast: Boolean): String =
    pluralStringResource(
        if (isPodcast) R.plurals.gallery_item_count else R.plurals.abs_series_books_fmt,
        count,
        count,
    )

@Composable
private fun AbsLibraryMessage.text(isPodcast: Boolean): String {
    val base =
        when {
            itemCount != null -> stringResource(textRes, absItemCountText(itemCount, isPodcast))
            matchCounts != null -> stringResource(textRes, matchCounts.first, matchCounts.second)
            else -> stringResource(textRes)
        }
    return if (serverText == null) base
    else stringResource(R.string.abs_providers_error_detail_fmt, base, serverText)
}

@Composable
internal fun AbsLibraryMenu(
    state: AbsLibraryState,
    onAddPodcast: () -> Unit,
    onImportPodcasts: (source: String) -> Unit,
    onExportPodcasts: (target: Uri) -> Unit,
    onUpload: () -> Unit,
) {
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) onImportPodcasts(uri.toString())
        }
    val exportLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(PODCAST_LIST_MIME_TYPE),
        ) { uri ->
            if (uri != null) onExportPodcasts(uri)
        }
    val library = state.library ?: return
    val rights = state.rights
    if (state.isTelevision || !rights.isOnline) return

    val addLabel = stringResource(R.string.abs_add_podcast_title)
    val uploadLabel = stringResource(R.string.abs_upload_title)
    val importLabel = stringResource(R.string.abs_podcast_list_import)
    val exportLabel = stringResource(R.string.abs_podcast_list_export)
    val actions = buildList {
        val isPodcastAdmin = state.isPodcast && rights.isAdmin
        if (isPodcastAdmin) add(DetailMenuAction(addLabel, R.drawable.ic_add, onAddPodcast))
        if (rights.canUpload) add(DetailMenuAction(uploadLabel, R.drawable.ic_upload, onUpload))
        if (isPodcastAdmin) {
            add(
                DetailMenuAction(
                    label = importLabel,
                    iconRes = R.drawable.ic_list_numbers,
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    dividerBefore = true,
                ),
            )
        }
        if (isPodcastAdmin && rights.canDownload) {
            add(
                DetailMenuAction(
                    label = exportLabel,
                    iconRes = R.drawable.ic_download_arrow,
                    onClick = {
                        exportLauncher.launch(
                            library.name.toServerFileName() + PODCAST_LIST_EXTENSION,
                        )
                    },
                    enabled = !state.isBusy,
                ),
            )
        }
    }
    if (actions.isNotEmpty()) TopBarMenu(actions)
}

@Composable
private fun TopBarMenu(actions: List<DetailMenuAction>) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        AfinityTopBarButton(
            onClick = { expanded = true },
            iconRes = R.drawable.ic_dots_vertical,
            contentDescription = stringResource(R.string.watch_path_more_options),
        )
        AfinityActionMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            actions = actions,
        )
    }
}

@Composable
internal fun AbsSelectionTopBar(
    state: AbsLibraryState,
    items: List<LibraryItem>,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onEdit: () -> Unit,
    onScan: () -> Unit,
    onOpen: (AbsSelectionPanel) -> Unit,
) {
    val selected = state.selectedIds.orEmpty()
    val rights = state.rights
    val editLabel = stringResource(R.string.abs_access_edit)
    val matchLabel = stringResource(R.string.abs_match_action)
    val scanLabel = stringResource(R.string.abs_scan_action)
    val tagsLabel = stringResource(R.string.abs_tags_write_menu)
    val limitText = stringResource(R.string.abs_edit_items_limit_fmt, ABS_MAX_EDITED_ITEMS)
    val isTooManyToEdit = selected.size > ABS_MAX_EDITED_ITEMS
    val haveAllAudio =
        !state.isPodcast && items.filter { it.id in selected }.all { (it.media.numTracks ?: 0) > 0 }
    val enabled = selected.isNotEmpty() && !state.isBusy
    val actions = buildList {
        if (rights.canUpdate) {
            add(
                DetailMenuAction(
                    label = editLabel,
                    iconRes = R.drawable.ic_edit_circle,
                    onClick = onEdit,
                    enabled = enabled && !isTooManyToEdit,
                    supportingText = limitText.takeIf { isTooManyToEdit },
                ),
            )
        }
        if (rights.isAdmin) {
            add(
                DetailMenuAction(
                    label = matchLabel,
                    iconRes = R.drawable.ic_search,
                    onClick = { onOpen(AbsSelectionPanel.MATCH) },
                    enabled = enabled,
                ),
            )
            add(
                DetailMenuAction(
                    label = scanLabel,
                    iconRes = R.drawable.ic_refresh,
                    onClick = onScan,
                    enabled = enabled,
                ),
            )
            if (haveAllAudio) {
                add(
                    DetailMenuAction(
                        label = tagsLabel,
                        iconRes = R.drawable.ic_bookmark,
                        onClick = { onOpen(AbsSelectionPanel.WRITE_TAGS) },
                        enabled = enabled,
                    ),
                )
            }
        }
    }

    AfinityTopBar(
        title = {
            AfinityTopAppBarTitle(stringResource(R.string.downloads_selected_fmt, selected.size))
        },
        navigationIcon = {
            AfinityTopBarButton(
                onClick = onClose,
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.cd_downloads_exit_selection),
            )
        },
        actions = {
            TextButton(onClick = onSelectAll) {
                Text(stringResource(R.string.downloads_select_all))
            }
            if (actions.isNotEmpty()) TopBarMenu(actions)
        },
        backgroundOpacity = { 1f },
    )
}

@Composable
internal fun AbsLibraryPanels(
    state: AbsLibraryState,
    controller: AbsLibraryController,
    onShowMessage: (String) -> Unit,
) {
    val currentOnShowMessage by rememberUpdatedState(onShowMessage)
    val message = state.message
    val messageText = message?.text(state.isPodcast)

    LaunchedEffect(message) {
        if (messageText != null) {
            currentOnShowMessage(messageText)
            controller.consumeMessage()
        }
    }

    val count = state.selectedIds?.size ?: return
    when (state.panel) {
        null -> Unit
        AbsSelectionPanel.MATCH -> MatchDialog(count, state, controller)
        AbsSelectionPanel.WRITE_TAGS ->
            AfinityConfirmDialog(
                title = stringResource(R.string.abs_batch_tags_title),
                message =
                    stringResource(
                        R.string.abs_batch_tags_message_fmt,
                        absItemCountText(count, state.isPodcast),
                    ),
                confirmLabel = stringResource(R.string.abs_tags_write),
                working = state.isBusy,
                onConfirm = controller::writeTags,
                onDismiss = controller::dismiss,
                extra = { PanelError(state) },
            )
        AbsSelectionPanel.DELETE ->
            AbsDeleteItemDialog(
                title = absItemCountText(count, state.isPodcast),
                isPodcast = state.isPodcast,
                isSingleFile = false,
                deleting = state.isBusy,
                errorRes = state.deleteErrorRes,
                onConfirm = controller::delete,
                onDismiss = controller::dismiss,
                isSeveral = true,
            )
    }
}

@Composable
private fun PanelError(state: AbsLibraryState) {
    state.error?.let { AfinityErrorBanner(message = it.text()) }
}

@Composable
private fun MatchDialog(count: Int, state: AbsLibraryState, controller: AbsLibraryController) {
    val choice = state.match
    AfinityConfirmDialog(
        title =
            stringResource(
                R.string.abs_batch_match_title_fmt,
                absItemCountText(count, state.isPodcast),
            ),
        message = stringResource(R.string.abs_batch_match_message),
        confirmLabel = stringResource(R.string.abs_match_action),
        destructive = false,
        working = state.isBusy,
        onConfirm = controller::match,
        onDismiss = controller::dismiss,
        extra = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PanelError(state)
                if (choice.providers.isNotEmpty()) {
                    AdminDropdownField(
                        label = stringResource(R.string.admin_image_fact_provider),
                        valueLabel =
                            choice.providers.firstOrNull { it.value == choice.provider }?.text
                                ?: choice.provider.orEmpty(),
                        entries = choice.providers.map { it.text to it.value },
                        isSelected = { it == choice.provider },
                        onSelect = { controller.setMatch { copy(provider = it) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Column {
                        SettingsSwitchItem(
                            title = stringResource(R.string.abs_batch_match_covers),
                            subtitle = stringResource(R.string.abs_batch_match_covers_summary),
                            checked = choice.replacesCovers,
                            onCheckedChange = { controller.setMatch { copy(replacesCovers = it) } },
                            enabled = !state.isBusy,
                        )
                        SettingsDivider(startPadding = 16.dp)
                        SettingsSwitchItem(
                            title = stringResource(R.string.abs_batch_match_details),
                            subtitle = stringResource(R.string.abs_batch_match_details_summary),
                            checked = choice.replacesDetails,
                            onCheckedChange = {
                                controller.setMatch { copy(replacesDetails = it) }
                            },
                            enabled = !state.isBusy,
                        )
                    }
                }
            }
        },
    )
}
