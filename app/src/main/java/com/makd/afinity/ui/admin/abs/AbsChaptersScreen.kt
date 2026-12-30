package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsChapterBook
import com.makd.afinity.data.models.audiobookshelf.AbsChapterProblem
import com.makd.afinity.data.models.audiobookshelf.AbsChapterRules
import com.makd.afinity.data.models.audiobookshelf.AbsDraftChapter
import com.makd.afinity.player.audiobookshelf.AbsChapterPreview
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminRowButton
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitLayout
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.AdminTargetCard
import com.makd.afinity.ui.admin.components.FloatingButtonSpace
import com.makd.afinity.ui.admin.components.QuickActionButton
import com.makd.afinity.ui.admin.components.ReportUnsavedChanges
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.admin.components.adminGroupShape
import com.makd.afinity.ui.admin.libraries.LibraryMenu
import com.makd.afinity.ui.components.AfinityErrorBanner
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.SelectionIndicator
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.formatClockSeconds
import com.makd.afinity.ui.components.formatRuntimeSeconds
import com.makd.afinity.ui.components.isLandscapeWindow

private enum class ChapterDialog {
    SHIFT,
    ADD,
    REPLACE,
    DISCARD,
}

private class ChapterActions(
    val onOpen: (AbsDraftChapter) -> Unit,
    val onStartSelection: (AbsDraftChapter) -> Unit,
    val onListen: (AbsDraftChapter) -> Unit,
    val onInsertBelow: (AbsDraftChapter) -> Unit,
    val onRemove: (AbsDraftChapter) -> Unit,
    val onAdd: () -> Unit,
)

@Composable
fun AbsChaptersScreen(onClose: () -> Unit, viewModel: AbsChaptersViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val preview = viewModel.preview.collectAsStateWithLifecycle()
    val currentOnClose by rememberUpdatedState(onClose)
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    var selectionMode by rememberSaveable(state.loadCount) { mutableStateOf(false) }
    var selectedKeys by rememberSaveable(state.loadCount) { mutableStateOf(listOf<Long>()) }
    var openKey by rememberSaveable(state.loadCount) { mutableStateOf<Long?>(null) }
    var dialog by rememberSaveable { mutableStateOf<ChapterDialog?>(null) }

    fun exitSelection() {
        selectionMode = false
        selectedKeys = emptyList()
    }

    fun requestClose() {
        if (state.isDirty) dialog = ChapterDialog.DISCARD else onClose()
    }

    val messageText = state.message?.text()
    LaunchedEffect(state.message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }
    LaunchedEffect(state.isRemoved) { if (state.isRemoved) currentOnClose() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.stopListening() }
    ReportUnsavedChanges(hasUnsavedChanges = state.isDirty)

    BackHandler(enabled = state.find != null || selectionMode || state.isDirty) {
        when {
            state.find != null -> viewModel.closeFind()
            selectionMode -> exitSelection()
            else -> requestClose()
        }
    }

    val book = state.book
    val find = state.find
    if (book != null && find != null) {
        AbsFindChaptersPage(
            state = find,
            book = book,
            hasUnsavedChanges = state.isDirty,
            viewModel = viewModel,
        )
        return
    }

    ChapterDialogs(
        dialog = dialog,
        openKey = openKey,
        selectedKeys = if (selectionMode) selectedKeys else null,
        state = state,
        preview = preview,
        viewModel = viewModel,
        onDismiss = {
            dialog = null
            openKey = null
        },
        onClose = onClose,
        onShifted = { exitSelection() },
    )

    val isShowingSelection = selectionMode && book != null
    AdminScaffold(
        title =
            when {
                isShowingSelection ->
                    stringResource(R.string.downloads_selected_fmt, selectedKeys.size)
                book != null && book.chapters.isEmpty() -> stringResource(R.string.abs_chapters_add)
                else -> stringResource(R.string.abs_chapters_edit)
            },
        onBackClick = null,
        navigationIcon = {
            AfinityTopBarButton(
                onClick = { if (selectionMode) exitSelection() else requestClose() },
                iconRes = R.drawable.ic_close,
                contentDescription =
                    stringResource(
                        if (selectionMode) R.string.cd_downloads_exit_selection
                        else R.string.action_close,
                    ),
            )
        },
        actions = {
            if (isShowingSelection) {
                TextButton(onClick = { selectedKeys = state.chapters.map { it.key } }) {
                    Text(stringResource(R.string.downloads_select_all))
                }
            } else if (state.isDirty && !state.saving) {
                AfinityTopBarButton(
                    onClick = viewModel::discardChanges,
                    iconRes = R.drawable.ic_restore,
                    contentDescription = stringResource(R.string.cd_abs_chapters_discard),
                )
            }
        },
        snackbarHostState = snackbarHostState,
        bottomBar =
            if (isShowingSelection) {
                {
                    SelectionBar(
                        count = selectedKeys.size,
                        canShift = selectedKeys.any { it != state.chapters.firstOrNull()?.key },
                        onShift = { dialog = ChapterDialog.SHIFT },
                        onRemove = {
                            viewModel.remove(selectedKeys.toSet())
                            exitSelection()
                        },
                    )
                }
            } else {
                null
            },
        floatingActionButton = {
            if (state.isDirty && !isShowingSelection) {
                AdminSaveButton(
                    saving = state.saving,
                    onSave = viewModel::save,
                    enabled = state.canSave,
                )
            }
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = book,
            failed = state.loadFailed,
            onRetry = viewModel::retry,
            contentPadding = contentPadding,
        ) { loaded ->
            ChaptersPage(
                state = state,
                book = loaded,
                imageBase = viewModel.imageBase,
                preview = preview,
                listState = listState,
                contentPadding = contentPadding,
                selectedKeys = if (selectionMode) selectedKeys else null,
                onFind = viewModel::openFind,
                onFromFiles = {
                    if (state.isDirty) dialog = ChapterDialog.REPLACE else viewModel.takeFromFiles()
                },
                onShift = { dialog = ChapterDialog.SHIFT },
                actions =
                    ChapterActions(
                        onOpen = { chapter ->
                            val key = chapter.key
                            if (!selectionMode) {
                                openKey = key
                            } else {
                                selectedKeys =
                                    if (key in selectedKeys) selectedKeys - key
                                    else selectedKeys + key
                            }
                        },
                        onStartSelection = {
                            viewModel.stopListening()
                            selectionMode = true
                            selectedKeys = listOf(it.key)
                        },
                        onListen = { viewModel.toggleListening(it.key, it.start) },
                        onInsertBelow = { viewModel.insertBelow(it.key) },
                        onRemove = { viewModel.remove(setOf(it.key)) },
                        onAdd = { dialog = ChapterDialog.ADD },
                    ),
            )
        }
    }
}

@Composable
private fun ChapterDialogs(
    dialog: ChapterDialog?,
    openKey: Long?,
    selectedKeys: List<Long>?,
    state: AbsChaptersUiState,
    preview: State<AbsChapterPreview?>,
    viewModel: AbsChaptersViewModel,
    onDismiss: () -> Unit,
    onClose: () -> Unit,
    onShifted: () -> Unit,
) {
    val book = state.book ?: return
    val question = state.question
    if (question != null) {
        ChapterQuestionDialog(
            question = question,
            onConfirm = viewModel::confirmQuestion,
            onDismiss = viewModel::dismissQuestion,
        )
    }

    val openIndex = state.chapters.indexOfFirst { it.key == openKey }
    if (openKey != null && openIndex >= 0) {
        ChapterEditDialog(
            chapters = state.chapters,
            index = openIndex,
            duration = book.duration,
            preview = preview,
            onListen = { start -> viewModel.toggleListening(openKey, start) },
            onStopListening = viewModel::stopListening,
            onConfirm = { title, start ->
                viewModel.change(openKey, title, start)
                onDismiss()
            },
            onDismiss = {
                viewModel.stopListening()
                onDismiss()
            },
        )
    }

    when (dialog) {
        ChapterDialog.SHIFT ->
            ChapterShiftDialog(
                selectedCount = selectedKeys?.size,
                onConfirm = { seconds ->
                    viewModel.shift(seconds, selectedKeys.orEmpty().toSet())
                    onShifted()
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        ChapterDialog.ADD ->
            ChapterAddDialog(
                suggestedTitle =
                    stringResource(R.string.abs_chapters_number_fmt, state.chapters.size + 1),
                onConfirm = { title, count ->
                    viewModel.add(title, count)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        ChapterDialog.REPLACE ->
            ChapterReplaceDialog(
                message = stringResource(R.string.abs_chapters_replace_message),
                onConfirm = {
                    viewModel.takeFromFiles()
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        ChapterDialog.DISCARD ->
            AdminDiscardDialog(
                message = stringResource(R.string.abs_chapters_discard_message),
                onDiscard = {
                    onDismiss()
                    onClose()
                },
                onDismiss = onDismiss,
            )
        null -> Unit
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    canShift: Boolean,
    onShift: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier =
                Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = onShift,
                enabled = canShift,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.abs_chapters_shift))
            }
            AbsDangerButton(
                label = stringResource(R.string.abs_chapters_remove_fmt, count),
                onClick = onRemove,
                enabled = count > 0,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ChaptersPage(
    state: AbsChaptersUiState,
    book: AbsChapterBook,
    imageBase: String,
    preview: State<AbsChapterPreview?>,
    listState: LazyListState,
    contentPadding: PaddingValues,
    selectedKeys: List<Long>?,
    onFind: () -> Unit,
    onFromFiles: () -> Unit,
    onShift: () -> Unit,
    actions: ChapterActions,
) {
    val canUseTools = selectedKeys == null && !state.saving
    val showsProblems = state.isDirty && state.problems.isNotEmpty()
    val problemsText = stringResource(R.string.abs_chapters_problems)
    val tools: @Composable () -> Unit = {
        ChapterTools(
            enabled = canUseTools,
            canShift = state.chapters.size > 1,
            hasFiles = book.files.isNotEmpty(),
            onFind = onFind,
            onFromFiles = onFromFiles,
            onShift = onShift,
        )
    }

    if (isLandscapeWindow()) {
        AdminSplitLayout(
            pane = {
                if (showsProblems) AfinityErrorBanner(message = problemsText)
                BookCard(book = book, imageBase = imageBase)
                tools()
            },
            modifier =
                if (selectedKeys == null) Modifier
                else Modifier.padding(bottom = contentPadding.calculateBottomPadding()),
            listState = listState,
            itemSpacing = 0.dp,
        ) {
            chapterRows(state, book, preview, selectedKeys, actions)
            item { FloatingButtonSpace() }
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = adminContentBottomPadding(hasFloatingButton = true),
                ),
        ) {
            if (showsProblems) {
                item(key = "problems") {
                    AfinityErrorBanner(
                        message = problemsText,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                }
            }
            item(key = "head") {
                Column(
                    modifier = Modifier.padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    BookCard(book = book, imageBase = imageBase)
                    tools()
                }
            }
            chapterRows(state, book, preview, selectedKeys, actions)
        }
    }
}

@Composable
private fun BookCard(book: AbsChapterBook, imageBase: String) {
    val details = book.item.details
    AdminTargetCard(
        artwork = book.item.matchArtwork(imageBase),
        title = details.title,
        byline = details.authors.joinToString(", "),
        location =
            listOf(
                    formatRuntimeSeconds(book.duration),
                    if (book.chapters.isEmpty()) {
                        stringResource(R.string.abs_chapters_audio_files_fmt, book.tracks.size)
                    } else {
                        stringResource(R.string.abs_chapters_count_fmt, book.chapters.size)
                    },
                )
                .joinToString(" • "),
        label = null,
    )
}

@Composable
private fun ChapterTools(
    enabled: Boolean,
    canShift: Boolean,
    hasFiles: Boolean,
    onFind: () -> Unit,
    onFromFiles: () -> Unit,
    onShift: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuickActionButton(
            label = stringResource(R.string.abs_chapters_find_online),
            icon = painterResource(R.drawable.ic_search),
            onClick = onFind,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
        QuickActionButton(
            label = stringResource(R.string.abs_chapters_from_files),
            icon = painterResource(R.drawable.ic_file_music),
            onClick = onFromFiles,
            enabled = enabled && hasFiles,
            modifier = Modifier.weight(1f),
        )
        QuickActionButton(
            label = stringResource(R.string.abs_chapters_shift),
            icon = painterResource(R.drawable.ic_schedule),
            onClick = onShift,
            enabled = enabled && canShift,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun LazyListScope.chapterRows(
    state: AbsChaptersUiState,
    book: AbsChapterBook,
    preview: State<AbsChapterPreview?>,
    selectedKeys: List<Long>?,
    actions: ChapterActions,
) {
    val chapters = state.chapters
    if (chapters.isEmpty()) {
        item(key = "empty") {
            AdminStateMessage(
                iconRes = R.drawable.ic_list_details,
                title = stringResource(R.string.abs_chapters_empty_title),
                message = stringResource(R.string.abs_chapters_empty_message),
                modifier = Modifier.padding(vertical = 24.dp),
            )
        }
    }
    itemsIndexed(items = chapters, key = { _, chapter -> chapter.key }) { index, chapter ->
        ChapterGroupPart(isFirst = index == 0, isLast = false) {
            ChapterRow(
                chapter = chapter,
                index = index,
                end = AbsChapterRules.endOf(chapters, index, book.duration),
                problem = state.problems[chapter.key].takeIf { state.isDirty },
                enabled = !state.saving,
                isSelected = selectedKeys?.let { chapter.key in it },
                preview = preview,
                actions = actions,
            )
        }
    }
    item(key = "add") {
        ChapterGroupPart(isFirst = chapters.isEmpty(), isLast = true) {
            SettingsItem(
                title = stringResource(R.string.abs_chapters_add),
                icon = painterResource(R.drawable.ic_add),
                iconTint = MaterialTheme.colorScheme.primary,
                enabled = selectedKeys == null && !state.saving,
                onClick = actions.onAdd,
            )
        }
    }
}

@Composable
internal fun ChapterGroupPart(
    isFirst: Boolean,
    isLast: Boolean,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = adminGroupShape(isFirst = isFirst, isLast = isLast),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            if (!isFirst) SettingsDivider(startPadding = 16.dp)
            content()
        }
    }
}

@Composable
private fun ChapterRow(
    chapter: AbsDraftChapter,
    index: Int,
    end: Double,
    problem: AbsChapterProblem?,
    enabled: Boolean,
    isSelected: Boolean?,
    preview: State<AbsChapterPreview?>,
    actions: ChapterActions,
) {
    val playing by
        remember(preview, chapter.key) {
            derivedStateOf { preview.value?.takeIf { it.key == chapter.key } }
        }
    val title = chapter.title.ifBlank { stringResource(R.string.abs_chapters_no_title) }
    val start = formatClockSeconds(chapter.start)
    val activePreview = playing
    val elapsed = activePreview?.elapsedSeconds
    val subtitle =
        when {
            activePreview != null && elapsed != null ->
                stringResource(
                    R.string.abs_chapters_playing_fmt,
                    start,
                    formatClockSeconds(elapsed),
                )
            activePreview != null -> stringResource(R.string.abs_chapters_playing_soon_fmt, start)
            problem != null ->
                stringResource(
                    R.string.abs_chapters_problem_fmt,
                    start,
                    problemText(problem, index),
                )
            else -> chapterLengthText(chapter.start, end)
        }
    val subtitleColor =
        when {
            activePreview != null -> MaterialTheme.colorScheme.primary
            problem != null -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .semantics { if (isSelected != null) selected = isSelected }
                .combinedClickable(
                    enabled = enabled,
                    role = if (isSelected == null) Role.Button else Role.Checkbox,
                    onLongClick =
                        if (isSelected == null) {
                            { actions.onStartSelection(chapter) }
                        } else {
                            null
                        },
                    onClick = { actions.onOpen(chapter) },
                )
                .heightIn(min = 60.dp)
                .padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (isSelected == null) ChapterNumber(index)
        else SelectionIndicator(selected = isSelected, unselectedColor = Color.Transparent)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color =
                    if (problem != null && chapter.title.isBlank()) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (isSelected == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AdminRowButton(
                    iconRes =
                        if (activePreview == null) R.drawable.ic_player_play_filled
                        else R.drawable.ic_player_stop_filled,
                    contentDescription =
                        stringResource(
                            if (activePreview == null) R.string.abs_chapters_listen
                            else R.string.abs_chapters_listen_stop,
                        ),
                    onClick = { actions.onListen(chapter) },
                    enabled = enabled && problem != AbsChapterProblem.PAST_THE_END,
                    active = activePreview != null,
                )
                LibraryMenu(
                    actions =
                        listOf(
                            DetailMenuAction(
                                label = stringResource(R.string.abs_chapters_insert_below),
                                iconRes = R.drawable.ic_add,
                                onClick = { actions.onInsertBelow(chapter) },
                            ),
                            DetailMenuAction(
                                label = stringResource(R.string.action_remove),
                                iconRes = R.drawable.ic_delete,
                                onClick = { actions.onRemove(chapter) },
                                destructive = true,
                                dividerBefore = true,
                            ),
                        ),
                    enabled = enabled,
                    contentDescription = stringResource(R.string.cd_abs_file_actions_fmt, title),
                )
            }
        }
    }
}

@Composable
private fun problemText(problem: AbsChapterProblem, index: Int): String =
    when (problem) {
        AbsChapterProblem.NO_TITLE -> stringResource(R.string.abs_chapters_problem_title)
        AbsChapterProblem.PAST_THE_END -> stringResource(R.string.abs_chapters_problem_end)
        AbsChapterProblem.NOT_AFTER_PREVIOUS ->
            stringResource(R.string.abs_chapters_problem_order_fmt, index)
    }

@Composable
internal fun ChapterNumber(index: Int) {
    Text(
        text = (index + 1).toString(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(min = 20.dp),
    )
}

@Composable
internal fun chapterLengthText(start: Double, end: Double): String =
    stringResource(
        R.string.abs_chapters_length_fmt,
        formatClockSeconds(start),
        formatClockSeconds(end - start),
    )
