package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitLayout
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.FloatingButtonSpace
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinitySegmentedTabs
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.SegmentedTab
import com.makd.afinity.ui.components.isLandscapeWindow
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState

private enum class ToolDialog {
    DISCARD,
    WRITE_TAGS,
}

@Composable
fun AbsAudioToolsScreen(onClose: () -> Unit, viewModel: AbsAudioToolsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var dialog by rememberSaveable { mutableStateOf<ToolDialog?>(null) }
    val message = state.message
    val messageText = message?.text()

    BackHandler(enabled = state.hasNewOrder) { dialog = ToolDialog.DISCARD }
    LaunchedEffect(message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    when (dialog) {
        null -> Unit
        ToolDialog.DISCARD ->
            AdminDiscardDialog(
                message = stringResource(R.string.admin_discard_message),
                onDiscard = {
                    dialog = null
                    onClose()
                },
                onDismiss = { dialog = null },
            )
        ToolDialog.WRITE_TAGS ->
            AfinityConfirmDialog(
                title = stringResource(R.string.abs_batch_tags_title),
                subject = state.audio?.title,
                message =
                    stringResource(
                        if (state.keepsCopy) R.string.abs_tags_confirm_with_copy
                        else R.string.abs_tags_confirm_without_copy,
                    ),
                confirmLabel = stringResource(R.string.abs_tags_write),
                destructive = !state.keepsCopy,
                onConfirm = {
                    dialog = null
                    viewModel.writeTags()
                },
                onDismiss = { dialog = null },
            )
    }

    AdminScaffold(
        title = stringResource(R.string.abs_audio_tools_title),
        onBackClick = null,
        navigationIcon = {
            AfinityTopBarButton(
                onClick = { if (state.hasNewOrder) dialog = ToolDialog.DISCARD else onClose() },
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.action_close),
            )
        },
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (state.tool == AbsAudioTool.TRACKS && state.hasNewOrder) {
                AdminSaveButton(
                    saving = state.isBusy,
                    onSave = viewModel::saveTracks,
                    enabled = state.canSaveTracks,
                )
            }
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.audio,
            failed = state.loadFailed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) { audio ->
            if (audio.files.isEmpty()) {
                Box(modifier = Modifier.padding(contentPadding)) {
                    AdminStateMessage(
                        iconRes = R.drawable.ic_file_music,
                        title = stringResource(R.string.abs_audio_tools_title),
                        message = stringResource(R.string.abs_audio_tools_empty),
                    )
                }
                return@AdminLoadContent
            }
            ToolsContent(
                state = state,
                viewModel = viewModel,
                contentPadding = contentPadding,
                onWriteTags = { dialog = ToolDialog.WRITE_TAGS },
            )
        }
    }
}

@Composable
private fun ToolsContent(
    state: AbsAudioToolsUiState,
    viewModel: AbsAudioToolsViewModel,
    contentPadding: PaddingValues,
    onWriteTags: () -> Unit,
) {
    val listState = rememberLazyListState()
    val reorderState =
        rememberReorderableLazyListState(listState) { from, to ->
            val fromIno = from.key as? String
            val toIno = to.key as? String
            if (fromIno != null && toIno != null) viewModel.move(fromIno, toIno)
        }

    if (isLandscapeWindow()) {
        AdminSplitLayout(
            pane = {
                ToolTabs(state, viewModel::open)
                ToolFields(state, viewModel, onWriteTags)
            },
            listState = listState,
            itemSpacing = 0.dp,
        ) {
            toolItems(state, viewModel, reorderState)
            item(key = "button_space") { FloatingButtonSpace() }
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = adminContentBottomPadding(hasFloatingButton = true),
                ),
        ) {
            item(key = "fields") {
                Column(
                    modifier = Modifier.padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ToolTabs(state, viewModel::open)
                    ToolFields(state, viewModel, onWriteTags)
                }
            }
            toolItems(state, viewModel, reorderState)
        }
    }
}

@Composable
private fun ToolTabs(state: AbsAudioToolsUiState, onOpen: (AbsAudioTool) -> Unit) {
    if (state.tools.size < 2) return
    AfinitySegmentedTabs(
        tabs = state.tools.map { SegmentedTab(stringResource(it.labelRes)) },
        selectedIndex = state.tools.indexOf(state.tool),
        onSelect = { onOpen(state.tools[it]) },
        horizontalPadding = 0.dp,
    )
}

@Composable
private fun ToolFields(
    state: AbsAudioToolsUiState,
    viewModel: AbsAudioToolsViewModel,
    onWriteTags: () -> Unit,
) {
    when (state.tool) {
        AbsAudioTool.TRACKS -> TrackFields(state, viewModel)
        AbsAudioTool.TAGS -> TagFields(state, viewModel, onWriteTags)
        AbsAudioTool.M4B -> M4bFields(state, viewModel)
        null -> Unit
    }
}

private fun LazyListScope.toolItems(
    state: AbsAudioToolsUiState,
    viewModel: AbsAudioToolsViewModel,
    reorderState: ReorderableLazyListState,
) {
    when (state.tool) {
        AbsAudioTool.TRACKS -> trackRows(state, viewModel, reorderState)
        AbsAudioTool.TAGS -> tagRows(state, viewModel)
        AbsAudioTool.M4B -> m4bItems(state, viewModel)
        null -> Unit
    }
}

@get:StringRes
private val AbsAudioTool.labelRes: Int
    get() =
        when (this) {
            AbsAudioTool.TRACKS -> R.string.abs_audio_tools_tracks
            AbsAudioTool.TAGS -> R.string.abs_audio_tools_tags
            AbsAudioTool.M4B -> R.string.abs_audio_tools_m4b
        }
