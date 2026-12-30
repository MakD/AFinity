package com.makd.afinity.ui.admin.abs

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsMatchRules
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.admin.libraries.AddLibraryButton
import com.makd.afinity.ui.admin.libraries.AdminLibraryCard
import com.makd.afinity.ui.admin.libraries.LibrariesHeader
import com.makd.afinity.ui.admin.libraries.LibraryMenu
import com.makd.afinity.ui.admin.libraries.RemoveLibraryDialog
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.settings.servers.TaskRowAction
import com.makd.afinity.ui.theme.CardDimensions
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

private val RestingElevation = 6.dp
private val DraggedElevation = 12.dp
private val StopButtonSize = 36.dp

@Composable
fun AbsLibrariesScreen(
    onBackClick: () -> Unit,
    onOpenLibrary: (libraryId: String) -> Unit,
    onAddLibrary: () -> Unit,
    onOpenIssues: (libraryId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsLibrariesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val matchRequest by viewModel.matchRequest.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val commandFailedMessage = stringResource(R.string.session_command_failed)
    val removedMessage = stringResource(R.string.library_removed)
    var removeId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.commandError.collect { message ->
            snackbarHostState.showSnackbar(message ?: commandFailedMessage)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.libraryRemoved.collect { snackbarHostState.showSnackbar(removedMessage) }
    }

    matchRequest?.let { request ->
        MatchLibraryDialog(
            libraryName = request.libraryName,
            rules = request.rules,
            onConfirm = viewModel::confirmMatch,
            onDismiss = viewModel::dismissMatch,
        )
    }

    state.libraries
        ?.firstOrNull { it.id == removeId && it.task == null && !it.isRemoving }
        ?.let { library ->
            RemoveLibraryDialog(
                name = library.name,
                message = stringResource(R.string.abs_library_remove_message, library.name),
                onConfirm = {
                    viewModel.remove(library.id)
                    removeId = null
                },
                onDismiss = { removeId = null },
            )
        }

    AdminScaffold(
        title = stringResource(R.string.libraries_title),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (state.libraries != null) AddLibraryButton(onClick = onAddLibrary)
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.libraries,
            failed = state.failed,
            onRetry = viewModel::retry,
            contentPadding = contentPadding,
        ) { libraries ->
            LibraryGrid(
                libraries = libraries,
                scanningCount = state.scanningCount,
                canReorder = state.canReorder,
                contentPadding = contentPadding,
                onOpen = onOpenLibrary,
                onScan = viewModel::scan,
                onStop = viewModel::stop,
                onMatch = viewModel::openMatch,
                onOpenIssues = onOpenIssues,
                onRemove = { removeId = it },
                onMove = viewModel::move,
                onMoveEnd = viewModel::commitOrder,
            )
        }
    }
}

@Composable
private fun LibraryGrid(
    libraries: List<AbsLibraryRow>,
    scanningCount: Int,
    canReorder: Boolean,
    contentPadding: PaddingValues,
    onOpen: (libraryId: String) -> Unit,
    onScan: (libraryId: String) -> Unit,
    onStop: (AbsTask) -> Unit,
    onMatch: (libraryId: String) -> Unit,
    onOpenIssues: (libraryId: String) -> Unit,
    onRemove: (libraryId: String) -> Unit,
    onMove: (fromId: String, toId: String) -> Unit,
    onMoveEnd: () -> Unit,
) {
    val gridState = rememberLazyGridState()
    val reorderState =
        rememberReorderableLazyGridState(gridState) { from, to ->
            val fromId = from.key as? String
            val toId = to.key as? String
            if (fromId != null && toId != null) onMove(fromId, toId)
        }

    LazyVerticalGrid(
        state = gridState,
        columns = CardDimensions.landscapeGridCells(followCardSize = false),
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                top = 16.dp,
                end = 16.dp,
                bottom = adminContentBottomPadding(hasFloatingButton = true),
            ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            LibrariesHeader(total = libraries.size, scanning = scanningCount)
        }
        if (libraries.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(R.string.libraries_admin_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
        itemsIndexed(items = libraries, key = { _, library -> library.id }) { index, library ->
            ReorderableItem(reorderState, key = library.id) { isDragging ->
                val elevation by
                    animateDpAsState(
                        if (isDragging) DraggedElevation else RestingElevation,
                        label = "drag_elev",
                    )
                val moveUpLabel = stringResource(R.string.cd_provider_move_up, library.name)
                val moveDownLabel = stringResource(R.string.cd_provider_move_down, library.name)
                AbsLibraryCard(
                    library = library,
                    coverElevation = elevation,
                    onOpen = { if (!isDragging) onOpen(library.id) },
                    onScan = { onScan(library.id) },
                    onStop = { library.task?.let(onStop) },
                    onMatch = { onMatch(library.id) },
                    onOpenIssues = { onOpenIssues(library.id) },
                    onRemove = { onRemove(library.id) },
                    modifier =
                        Modifier.longPressDraggableHandle(
                                enabled = canReorder,
                                onDragStopped = onMoveEnd,
                            )
                            .semantics {
                                customActions =
                                    if (canReorder) {
                                        listOfNotNull(
                                            libraries.getOrNull(index - 1)?.let { previous ->
                                                CustomAccessibilityAction(moveUpLabel) {
                                                    onMove(library.id, previous.id)
                                                    onMoveEnd()
                                                    true
                                                }
                                            },
                                            libraries.getOrNull(index + 1)?.let { next ->
                                                CustomAccessibilityAction(moveDownLabel) {
                                                    onMove(library.id, next.id)
                                                    onMoveEnd()
                                                    true
                                                }
                                            },
                                        )
                                    } else {
                                        emptyList()
                                    }
                            },
                )
            }
        }
        if (libraries.size > 1) {
            item(key = "order_hint", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(R.string.abs_library_order_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun AbsLibraryCard(
    library: AbsLibraryRow,
    coverElevation: Dp,
    onOpen: () -> Unit,
    onScan: () -> Unit,
    onStop: () -> Unit,
    onMatch: () -> Unit,
    onOpenIssues: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasIssues = library.issueCount > 0
    val typeLabel =
        stringResource(if (library.isPodcast) R.string.stat_podcasts else R.string.abs_books)
    val status =
        when {
            library.isRemoving -> stringResource(R.string.abs_library_removing)
            library.isStopping -> stringResource(R.string.task_stopping)
            library.isMatching -> stringResource(R.string.abs_library_matching)
            library.task != null -> stringResource(R.string.library_scanning)
            hasIssues ->
                stringResource(R.string.abs_library_issues_fmt, typeLabel, library.issueCount)
            else ->
                stringResource(
                    R.string.library_type_folders_fmt,
                    typeLabel,
                    library.folderCount,
                )
        }

    AdminLibraryCard(
        name = library.name,
        status = status,
        iconRes = absLibraryIconRes(library.icon, library.isPodcast),
        modifier = modifier,
        isWorking = library.task != null || library.isRemoving,
        statusColor =
            if (hasIssues) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
        coverElevation = coverElevation,
        onClick = onOpen.takeIf { !library.isRemoving },
        trailing = {
            if (library.task != null || library.isRemoving) {
                TaskRowAction(
                    isRunning = true,
                    isBusy = library.isStopping || library.isRemoving,
                    onRun = {},
                    onStop = onStop,
                    modifier = Modifier.size(StopButtonSize),
                )
            } else {
                LibraryMenu(
                    actions =
                        buildList {
                            add(
                                DetailMenuAction(
                                    label = stringResource(R.string.library_scan),
                                    iconRes = R.drawable.ic_refresh,
                                    onClick = onScan,
                                ),
                            )
                            if (!library.isPodcast) {
                                add(
                                    DetailMenuAction(
                                        label = stringResource(R.string.abs_library_match_all),
                                        iconRes = R.drawable.ic_search,
                                        onClick = onMatch,
                                    ),
                                )
                            }
                            if (hasIssues) {
                                add(
                                    DetailMenuAction(
                                        label = stringResource(R.string.abs_issues_title),
                                        iconRes = R.drawable.ic_alert_triangle,
                                        onClick = onOpenIssues,
                                    ),
                                )
                            }
                            add(
                                DetailMenuAction(
                                    label = stringResource(R.string.action_remove),
                                    iconRes = R.drawable.ic_delete,
                                    onClick = onRemove,
                                    destructive = true,
                                ),
                            )
                        },
                )
            }
        },
    )
}

@Composable
private fun MatchLibraryDialog(
    libraryName: String,
    rules: AbsMatchRules?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AfinityConfirmDialog(
        title = stringResource(R.string.abs_match_title),
        message =
            rules?.let {
                stringResource(
                    if (it.replacesDetails) R.string.abs_match_replace_fmt
                    else R.string.abs_match_fill_fmt,
                    libraryName,
                    it.providerName,
                )
            },
        confirmLabel = stringResource(R.string.abs_match_action),
        destructive = false,
        enabled = rules != null,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        extra = {
            if (rules == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                rules.skipsText()?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
    )
}

@Composable
private fun AbsMatchRules.skipsText(): String? =
    when {
        skipsAsin && skipsIsbn -> stringResource(R.string.abs_match_skips_both)
        skipsAsin -> stringResource(R.string.abs_match_skips_asin)
        skipsIsbn -> stringResource(R.string.abs_match_skips_isbn)
        else -> null
    }
