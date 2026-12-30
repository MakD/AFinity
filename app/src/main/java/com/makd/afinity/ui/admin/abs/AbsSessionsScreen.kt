package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.flowWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsSession
import com.makd.afinity.data.models.audiobookshelf.AbsSessionSort
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminTimelineHeader
import com.makd.afinity.ui.admin.components.AdminTimelinePadding
import com.makd.afinity.ui.admin.components.AdminTimelineRow
import com.makd.afinity.ui.admin.components.dayLabel
import com.makd.afinity.ui.admin.components.timeLabel
import com.makd.afinity.ui.admin.components.timelineLoadState
import com.makd.afinity.ui.admin.users.UserPlayingColor
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityOptionRow
import com.makd.afinity.ui.components.AfinityPickerDialog
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.FAB_CONTENT_BOTTOM_PADDING
import com.makd.afinity.ui.components.FilterSortToolbar
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.SelectionIndicator
import com.makd.afinity.ui.components.SortOptionsDialog
import com.makd.afinity.ui.components.loadingFade
import com.makd.afinity.ui.components.rememberFilterSortToolbarScrollBehavior

private const val DISABLED_ALPHA = 0.38f

@Composable
fun AbsSessionsScreen(
    onBackClick: () -> Unit,
    onOpenItem: (String) -> Unit,
    onPlaySession: (AbsSession) -> Unit,
    viewModel: AbsSessionsViewModel,
    modifier: Modifier = Modifier,
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val openSessions by viewModel.openSessions.collectAsStateWithLifecycle()
    val canDelete by viewModel.canDelete.collectAsStateWithLifecycle()

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val history =
        remember(viewModel, lifecycle) { viewModel.items.flowWithLifecycle(lifecycle) }
            .collectAsLazyPagingItems()

    var selectedIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var showSort by rememberSaveable { mutableStateOf(false) }
    var showPeople by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var sheetSession by remember { mutableStateOf<AbsSession?>(null) }
    val toolbarScroll = rememberFilterSortToolbarScrollBehavior()

    val snackbarHostState = remember { SnackbarHostState() }
    val commandFailedMessage = stringResource(R.string.session_command_failed)

    LaunchedEffect(viewModel, snackbarHostState) {
        viewModel.commandError.collect { snackbarHostState.showSnackbar(commandFailedMessage) }
    }
    LaunchedEffect(viewModel, history) {
        viewModel.historyRefreshes.collect { history.refresh() }
    }

    fun exitSelection() {
        selectionMode = false
        selectedIds = emptyList()
    }

    fun toggleSelection(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    BackHandler(enabled = selectionMode) { exitSelection() }

    sheetSession?.let { tapped ->
        val openSession = openSessions.firstOrNull { it.id == tapped.id }
        AbsSessionSheet(
            session = openSession ?: tapped,
            isOpen = openSession != null,
            canDelete = canDelete,
            imageBase = viewModel.imageBase,
            onDismiss = { sheetSession = null },
            onOpenItem = { itemId ->
                sheetSession = null
                onOpenItem(itemId)
            },
            onPlay = { session ->
                sheetSession = null
                onPlaySession(session)
            },
            onClose = {
                sheetSession = null
                viewModel.closeSession(tapped.id)
            },
            onDelete = {
                sheetSession = null
                viewModel.deleteSessions(setOf(tapped.id))
            },
        )
    }

    if (showSort) {
        SortOptionsDialog(
            options = AbsSessionSort.entries,
            current = query.sort,
            currentDescending = query.descending,
            optionLabel = { stringResource(it.labelRes()) },
            onDismiss = { showSort = false },
            onSortSelected = viewModel::setSort,
        )
    }

    if (showPeople) {
        PersonDialog(
            users = users,
            selectedId = query.userId,
            onSelect = {
                showPeople = false
                viewModel.selectPerson(it)
            },
            onDismiss = { showPeople = false },
        )
    }

    if (confirmDelete) {
        AfinityConfirmDialog(
            title = stringResource(R.string.abs_sessions_delete_title),
            message = stringResource(R.string.abs_sessions_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                confirmDelete = false
                viewModel.deleteSessions(selectedIds.toSet())
                exitSelection()
            },
            onDismiss = { confirmDelete = false },
        )
    }

    AdminScaffold(
        title =
            if (selectionMode) stringResource(R.string.downloads_selected_fmt, selectedIds.size)
            else stringResource(R.string.abs_sessions_title),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        navigationIcon =
            if (selectionMode) {
                {
                    AfinityTopBarButton(
                        onClick = { exitSelection() },
                        iconRes = R.drawable.ic_close,
                        contentDescription = stringResource(R.string.cd_downloads_exit_selection),
                    )
                }
            } else {
                null
            },
        actions = {
            if (selectionMode) {
                TextButton(onClick = { selectedIds = history.loadedSessionIds() }) {
                    Text(stringResource(R.string.downloads_select_all))
                }
            }
        },
        bottomBar =
            if (selectionMode) {
                {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                        AbsDangerButton(
                            label =
                                stringResource(R.string.abs_sessions_delete_fmt, selectedIds.size),
                            onClick = { confirmDelete = true },
                            enabled = selectedIds.isNotEmpty(),
                            modifier =
                                Modifier.navigationBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            } else {
                null
            },
    ) { contentPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(contentPadding).nestedScroll(toolbarScroll)) {
            val refresh = history.loadState.refresh
            val isEmpty = history.itemCount == 0 && openSessions.isEmpty()
            Box(modifier = Modifier.fillMaxSize().loadingFade()) {
                when {
                    history.itemCount == 0 && refresh is LoadState.Loading -> FullScreenLoading()
                    isEmpty ->
                        if (refresh is LoadState.Error) {
                            FullScreenError(
                                message = stringResource(R.string.error_load_content_generic),
                                actionText = stringResource(R.string.action_retry),
                                onActionClick = {
                                    history.retry()
                                    viewModel.retryUsers()
                                },
                            )
                        } else {
                            FullScreenEmpty(message = stringResource(R.string.abs_sessions_empty))
                        }
                    else ->
                        SessionTimeline(
                            openSessions = openSessions,
                            history = history,
                            sort = query.sort,
                            listState =
                                rememberSaveable(query, saver = LazyListState.Saver) {
                                    LazyListState()
                                },
                            selectedIds = if (selectionMode) selectedIds else null,
                            onOpenSession = { sheetSession = it },
                            onToggle = { toggleSelection(it) },
                            onStartSelection =
                                if (canDelete) {
                                    { id ->
                                        selectionMode = true
                                        selectedIds = listOf(id)
                                    }
                                } else {
                                    null
                                },
                        )
                }
            }

            val hasNothingToSort =
                isEmpty && refresh is LoadState.NotLoading && query.userId == null
            if (!selectionMode && !hasNothingToSort) {
                FilterSortToolbar(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                    onFilterClick =
                        if (users.size > 1 || query.userId != null) {
                            { showPeople = true }
                        } else {
                            null
                        },
                    filterActive = query.userId != null,
                    filterCount = if (query.userId != null) 1 else 0,
                    onSortClick = { showSort = true },
                    scrollBehavior = toolbarScroll.takeUnless { isEmpty },
                )
            }
        }
    }
}

@Composable
private fun PersonDialog(
    users: List<AbsUser>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AfinityPickerDialog(
        title = stringResource(R.string.abs_sessions_person_title),
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            AfinityOptionRow(
                label = stringResource(R.string.abs_sessions_everyone),
                selected = selectedId == null,
                onClick = { onSelect(null) },
            )
            users.forEach { user ->
                AfinityOptionRow(
                    label = user.username,
                    selected = user.id == selectedId,
                    onClick = { onSelect(user.id) },
                )
            }
        }
    }
}

@Composable
private fun SessionTimeline(
    openSessions: List<AbsSession>,
    history: LazyPagingItems<AbsSessionListItem>,
    sort: AbsSessionSort,
    listState: LazyListState,
    selectedIds: List<String>?,
    onOpenSession: (AbsSession) -> Unit,
    onToggle: (String) -> Unit,
    onStartSelection: ((String) -> Unit)?,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = AdminTimelinePadding + PaddingValues(bottom = FAB_CONTENT_BOTTOM_PADDING),
    ) {
        if (openSessions.isNotEmpty()) {
            item(key = "open") {
                AdminTimelineHeader(title = stringResource(R.string.abs_sessions_open_now))
            }
            itemsIndexed(items = openSessions, key = { _, session -> "open-${session.id}" }) {
                index,
                session ->
                OpenSessionRow(
                    session = session,
                    followsEntry = index > 0,
                    precedesEntry = index < openSessions.lastIndex,
                    onClick = { onOpenSession(session) }.takeIf { selectedIds == null },
                )
            }
            if (sort != AbsSessionSort.LAST_UPDATE && history.itemCount > 0) {
                item(key = "history") {
                    AdminTimelineHeader(title = stringResource(R.string.abs_sessions_history))
                }
            }
        }

        items(
            count = history.itemCount,
            key =
                history.itemKey { item ->
                    when (item) {
                        is AbsSessionListItem.Day -> "day-${item.date}"
                        is AbsSessionListItem.Entry -> item.session.id
                    }
                },
        ) { index ->
            when (val item = history[index]) {
                is AbsSessionListItem.Day -> AdminTimelineHeader(title = dayLabel(item.date))
                is AbsSessionListItem.Entry -> {
                    val id = item.session.id
                    PastSessionRow(
                        session = item.session,
                        sort = item.sort,
                        followsEntry = index > 0 && history.peek(index - 1).isEntry(),
                        precedesEntry =
                            index + 1 < history.itemCount && history.peek(index + 1).isEntry(),
                        isSelected = selectedIds?.let { id in it },
                        onClick = {
                            if (selectedIds != null) onToggle(id) else onOpenSession(item.session)
                        },
                        onLongClick =
                            onStartSelection
                                ?.takeIf { selectedIds == null }
                                ?.let { start -> { start(id) } },
                    )
                }
                null -> Unit
            }
        }

        timelineLoadState(
            state =
                if (history.itemCount == 0) history.loadState.refresh else history.loadState.append,
            onRetry = { history.retry() },
        )
    }
}

private fun AbsSessionListItem?.isEntry(): Boolean = this is AbsSessionListItem.Entry

private fun LazyPagingItems<AbsSessionListItem>.loadedSessionIds(): List<String> =
    itemSnapshotList.items.filterIsInstance<AbsSessionListItem.Entry>().map { it.session.id }

@Composable
private fun OpenSessionRow(
    session: AbsSession,
    followsEntry: Boolean,
    precedesEntry: Boolean,
    onClick: (() -> Unit)?,
) {
    val owner = absSessionOwner(session)
    SessionRow(
        session = session,
        label =
            if (session.isListening || session.isSharedLink) owner
            else "$owner · ${stringResource(R.string.abs_session_idle)}",
        detail = absSessionDetail(session, AbsSessionSort.LAST_UPDATE),
        tint =
            if (session.isListening) UserPlayingColor
            else MaterialTheme.colorScheme.onSurfaceVariant,
        followsEntry = followsEntry,
        precedesEntry = precedesEntry,
        onClick = onClick,
        modifier = Modifier.alpha(if (onClick != null) 1f else DISABLED_ALPHA),
    )
}

@Composable
private fun PastSessionRow(
    session: AbsSession,
    sort: AbsSessionSort,
    followsEntry: Boolean,
    precedesEntry: Boolean,
    isSelected: Boolean?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val owner = absSessionOwner(session)
    val day =
        session.updatedAt
            ?.takeIf { sort != AbsSessionSort.LAST_UPDATE }
            ?.let { dayLabel(it.toLocalDateTime().toLocalDate()) }
    SessionRow(
        session = session,
        label = listOfNotNull(owner, day).joinToString(" · "),
        detail = absSessionDetail(session, sort),
        tint = MaterialTheme.colorScheme.primary,
        followsEntry = followsEntry,
        precedesEntry = precedesEntry,
        onClick = onClick,
        onLongClick = onLongClick,
        trailing =
            if (isSelected != null) {
                {
                    SelectionIndicator(selected = isSelected, unselectedColor = Color.Transparent)
                }
            } else {
                null
            },
    )
}

@Composable
private fun SessionRow(
    session: AbsSession,
    label: String,
    detail: String?,
    tint: Color,
    followsEntry: Boolean,
    precedesEntry: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    AdminTimelineRow(
        modifier = modifier,
        time = session.updatedAt?.let { timeLabel(it.toLocalDateTime()) }.orEmpty(),
        label = label,
        title = listOfNotNull(session.podcastTitle, absSessionTitle(session)).joinToString(": "),
        detail = detail,
        icon =
            when {
                session.isSharedLink -> R.drawable.ic_link
                session.episodeId != null -> R.drawable.ic_apple_podcast
                else -> R.drawable.ic_headphones
            },
        tint = tint,
        followsEntry = followsEntry,
        precedesEntry = precedesEntry,
        onClick = onClick,
        onLongClick = onLongClick,
        trailing = trailing,
    )
}
