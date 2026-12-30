package com.makd.afinity.ui.admin.abs

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsFileType
import com.makd.afinity.data.models.audiobookshelf.AbsItemFile
import com.makd.afinity.data.models.audiobookshelf.AbsItemFiles
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminNote
import com.makd.afinity.ui.admin.components.AdminPill
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitLayout
import com.makd.afinity.ui.admin.components.AdminTargetCard
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.admin.libraries.LibraryMenu
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.mediainfo.MediaInfoSheet
import com.makd.afinity.ui.components.mediainfo.audioFileSummary
import com.makd.afinity.ui.components.mediainfo.buildAudioFileMediaInfo
import com.makd.afinity.util.formatFileSize

private val PageGutter = 16.dp

@Composable
fun AbsFilesScreen(onBackClick: () -> Unit, viewModel: AbsFilesViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnBackClick by rememberUpdatedState(onBackClick)
    val snackbarHostState = remember { SnackbarHostState() }
    var detailsIno by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteIno by rememberSaveable { mutableStateOf<String?>(null) }

    val message = state.message
    val messageText = message?.let { it.serverText ?: stringResource(it.textRes) }
    LaunchedEffect(message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    LaunchedEffect(state.isRemoved) { if (state.isRemoved) currentOnBackClick() }

    val files = state.files
    if (files != null) {
        detailsIno
            ?.let { files.find(it) }
            ?.let { file ->
                AudioFileDetails(
                    file = file,
                    bookTitle = files.item.details.title,
                    onDismiss = { detailsIno = null },
                )
            }
        deleteIno
            ?.let { files.find(it) }
            ?.let { file ->
                DeleteFileDialog(
                    file = file,
                    files = files,
                    onConfirm = {
                        deleteIno = null
                        viewModel.delete(file)
                    },
                    onDismiss = { deleteIno = null },
                )
            }
    }

    AdminScaffold(
        title = stringResource(R.string.abs_files_title),
        onBackClick = onBackClick,
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        AdminLoadContent(
            data = state.files,
            failed = state.loadFailed,
            onRetry = viewModel::retry,
            contentPadding = contentPadding,
        ) { loaded ->
            FilesPage(
                state = state,
                files = loaded,
                imageBase = viewModel.imageBase,
                contentPadding = contentPadding,
                onDetails = { detailsIno = it.ino },
                onDelete = { deleteIno = it.ino },
                onSetMainEbook = viewModel::setMainEbook,
            )
        }
    }
}

@Composable
private fun FilesPage(
    state: AbsFilesUiState,
    files: AbsItemFiles,
    imageBase: String,
    contentPadding: PaddingValues,
    onDetails: (AbsItemFile) -> Unit,
    onDelete: (AbsItemFile) -> Unit,
    onSetMainEbook: (AbsItemFile, Boolean) -> Unit,
) {
    val header: @Composable () -> Unit = {
        AdminTargetCard(
            artwork = files.item.matchArtwork(imageBase),
            title = files.item.details.title,
            byline = files.item.details.authors.joinToString(", "),
            location = files.fullPath?.takeIf { state.isAdmin } ?: files.item.path,
            label = null,
        )
    }
    val group: @Composable (String, List<AbsItemFile>, Dp) -> Unit = { title, entries, gutter ->
        SettingsGroup(title = title, startPadding = gutter, endPadding = gutter) {
            entries.forEachIndexed { index, file ->
                if (index > 0) SettingsDivider()
                FileRow(
                    file = file,
                    state = state,
                    hasAudio = files.hasAudio,
                    onDetails = { onDetails(file) },
                    onDelete = { onDelete(file) },
                    onSetMainEbook = { isMain -> onSetMainEbook(file, isMain) },
                )
            }
        }
    }
    val audioTitle = stringResource(R.string.media_info_section_audio_files)
    val ebooksTitle = stringResource(R.string.abs_files_ebooks)
    val otherTitle = stringResource(R.string.abs_files_other)
    val isEmpty = files.audioFiles.isEmpty() && files.ebooks.isEmpty() && files.otherFiles.isEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        if (isLandscapeWindow()) {
            val rightSide =
                if (files.audioFiles.isNotEmpty()) {
                    listOf(audioTitle to files.audioFiles)
                } else {
                    listOf(ebooksTitle to files.ebooks, otherTitle to files.otherFiles)
                }
            AdminSplitLayout(
                pane = {
                    header()
                    if (files.audioFiles.isNotEmpty()) {
                        if (files.ebooks.isNotEmpty()) group(ebooksTitle, files.ebooks, 0.dp)
                        if (files.otherFiles.isNotEmpty()) {
                            group(otherTitle, files.otherFiles, 0.dp)
                        }
                    }
                },
            ) {
                if (isEmpty) item(key = "empty") { NoFiles() }
                rightSide.forEach { (title, entries) ->
                    if (entries.isNotEmpty()) item(key = title) { group(title, entries, 0.dp) }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(contentPadding),
                contentPadding =
                    PaddingValues(
                        top = 8.dp,
                        bottom = adminContentBottomPadding(hasFloatingButton = false),
                    ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "header") {
                    Box(modifier = Modifier.padding(horizontal = PageGutter)) { header() }
                }
                if (isEmpty) item(key = "empty") { NoFiles() }
                if (files.audioFiles.isNotEmpty()) {
                    item(key = "audio") { group(audioTitle, files.audioFiles, PageGutter) }
                }
                if (files.ebooks.isNotEmpty()) {
                    item(key = "ebooks") { group(ebooksTitle, files.ebooks, PageGutter) }
                }
                if (files.otherFiles.isNotEmpty()) {
                    item(key = "other") { group(otherTitle, files.otherFiles, PageGutter) }
                }
            }
        }

        if (state.busy) {
            LinearProgressIndicator(
                modifier =
                    Modifier.fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(top = contentPadding.calculateTopPadding()),
            )
        }
    }
}

@Composable
private fun NoFiles() {
    AdminNote(text = stringResource(R.string.abs_files_empty))
}

@Composable
private fun FileRow(
    file: AbsItemFile,
    state: AbsFilesUiState,
    hasAudio: Boolean,
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    onSetMainEbook: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val actions =
        fileActions(
            file = file,
            state = state,
            hasAudio = hasAudio,
            onDetails = onDetails,
            onDelete = onDelete,
            onSetMainEbook = onSetMainEbook,
        )
    SettingsItem(
        icon =
            painterResource(
                when (file.type) {
                    AbsFileType.AUDIO -> R.drawable.ic_file_music
                    AbsFileType.EBOOK -> R.drawable.ic_book
                    AbsFileType.IMAGE -> R.drawable.ic_photo
                    AbsFileType.OTHER -> R.drawable.ic_list_details
                },
            ),
        title = file.name,
        subtitle = fileSubtitle(context, file),
        belowSubtitle =
            if (file.isMainEbook) {
                {
                    AdminPill(
                        text = stringResource(R.string.abs_files_main_ebook),
                        modifier = Modifier.padding(top = 6.dp),
                        emphasised = true,
                    )
                }
            } else {
                null
            },
        trailing =
            if (actions.isNotEmpty()) {
                {
                    LibraryMenu(
                        actions = actions,
                        enabled = !state.busy,
                        contentDescription =
                            stringResource(R.string.cd_abs_file_actions_fmt, file.name),
                    )
                }
            } else {
                null
            },
    )
}

@Composable
private fun fileActions(
    file: AbsItemFile,
    state: AbsFilesUiState,
    hasAudio: Boolean,
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    onSetMainEbook: (Boolean) -> Unit,
): List<DetailMenuAction> = buildList {
    if (file.audio != null && state.isAdmin) {
        add(
            DetailMenuAction(
                label = stringResource(R.string.abs_details),
                iconRes = R.drawable.ic_info_outlined,
                onClick = onDetails,
            ),
        )
    }
    if (file.type == AbsFileType.EBOOK && state.canChangeMainEbook) {
        add(
            DetailMenuAction(
                label =
                    stringResource(
                        if (file.isMainEbook) R.string.abs_files_make_extra
                        else R.string.abs_files_make_main,
                    ),
                iconRes = R.drawable.ic_book,
                onClick = { onSetMainEbook(!file.isMainEbook) },
                supportingText =
                    if (file.isMainEbook && !hasAudio) {
                        stringResource(R.string.abs_files_extra_missing)
                    } else {
                        null
                    },
            ),
        )
    }
    if (state.canDelete) {
        add(
            DetailMenuAction(
                label = stringResource(R.string.admin_action_delete),
                iconRes = R.drawable.ic_delete,
                onClick = onDelete,
                destructive = true,
                dividerBefore = isNotEmpty(),
            ),
        )
    }
}

private fun fileSubtitle(context: Context, file: AbsItemFile): String {
    val details =
        file.audio?.let { audioFileSummary(context, it) }
            ?: file.sizeBytes.takeIf { it > 0 }?.let { formatFileSize(context, it) }
    return listOfNotNull(file.extension.uppercase().ifBlank { null }, details).joinToString(" · ")
}

@Composable
private fun AudioFileDetails(file: AbsItemFile, bookTitle: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val audio = file.audio ?: return
    val info =
        remember(context, audio, bookTitle) {
            buildAudioFileMediaInfo(
                context = context,
                bookTitle = bookTitle,
                file = audio,
                showPath = true,
            )
        }
    MediaInfoSheet(info = info, onDismiss = onDismiss)
}

@Composable
private fun DeleteFileDialog(
    file: AbsItemFile,
    files: AbsItemFiles,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AfinityConfirmDialog(
        title = stringResource(R.string.abs_files_delete_title),
        subject = file.name,
        message = stringResource(R.string.abs_files_delete_message),
        confirmLabel = stringResource(R.string.admin_action_delete),
        warning =
            if (files.isLastMediaFile(file)) {
                stringResource(
                    when {
                        file.type == AbsFileType.EBOOK -> R.string.abs_files_delete_main_ebook
                        files.ebooks.isEmpty() -> R.string.abs_files_delete_last_audio
                        else -> R.string.abs_files_delete_last_audio_extra
                    },
                )
            } else {
                null
            },
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
