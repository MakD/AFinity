package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_TYPE_BOOK
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_TYPE_PODCAST
import com.makd.afinity.data.models.audiobookshelf.AbsCreatedLibrary
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.ReportUnsavedChanges
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.admin.libraries.NewLibraryFolders
import com.makd.afinity.ui.admin.libraries.ServerFolderPickerDialog
import com.makd.afinity.ui.components.SettingsPickerItem

private val MEDIA_TYPES = listOf(ABS_MEDIA_TYPE_BOOK, ABS_MEDIA_TYPE_PODCAST)

@Composable
fun AbsAddLibraryScreen(
    onBackClick: () -> Unit,
    onCreated: (AbsCreatedLibrary) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsAddLibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editor = viewModel.editor.collectAsStateWithLifecycle().value
    val formState by editor.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val commandFailedMessage = stringResource(R.string.session_command_failed)
    val currentOnCreated by rememberUpdatedState(onCreated)
    var showDiscard by rememberSaveable { mutableStateOf(false) }
    var showAddFolder by rememberSaveable { mutableStateOf(false) }

    val editable = !state.isCreating
    val hasInput =
        editable && (state.hasEarlierInput || state.paths.isNotEmpty() || formState.isDirty)
    val canCreate =
        formState.document != null &&
            !formState.hasInvalidFields &&
            formState.choice(LIBRARY_NAME).isNotBlank() &&
            state.paths.isNotEmpty()
    val requestClose: () -> Unit = { if (hasInput) showDiscard = true else onBackClick() }

    LaunchedEffect(viewModel) {
        viewModel.commandError.collect { message ->
            snackbarHostState.showSnackbar(message ?: commandFailedMessage)
        }
    }

    LaunchedEffect(viewModel) { viewModel.created.collect { currentOnCreated(it) } }

    BackHandler(enabled = hasInput) { showDiscard = true }
    ReportUnsavedChanges(hasInput)

    if (showDiscard) {
        AdminDiscardDialog(
            message = stringResource(R.string.library_add_discard_message),
            onDiscard = {
                showDiscard = false
                onBackClick()
            },
            onDismiss = { showDiscard = false },
        )
    }

    if (showAddFolder) {
        ServerFolderPickerDialog(
            loadFolders = viewModel::browseFolders,
            conflictRes = { path -> folderConflictRes(path, state.paths) },
            onConfirm = { path ->
                viewModel.addPath(path)
                showAddFolder = false
            },
            onDismiss = { showAddFolder = false },
            isInUse = { path -> isFolderInUse(path, state.paths) },
        )
    }

    AdminScaffold(
        title = stringResource(R.string.library_add),
        onBackClick = requestClose,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            AdminSaveButton(
                saving = state.isCreating,
                enabled = canCreate,
                onSave = viewModel::create,
                label = stringResource(R.string.library_add_create),
                savingLabel = stringResource(R.string.library_add_creating),
            )
        },
    ) { contentPadding ->
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .padding(contentPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(
                        top = 16.dp,
                        bottom = adminContentBottomPadding(hasFloatingButton = true),
                    ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            AbsLibraryDetails(
                editor = editor,
                state = formState,
                enabled = editable,
                isPodcast = state.mediaType == ABS_MEDIA_TYPE_PODCAST,
                contentType = {
                    SettingsPickerItem(
                        title = stringResource(R.string.library_add_type),
                        selectedOption = state.mediaType,
                        options = MEDIA_TYPES,
                        onValueChange = viewModel::setMediaType,
                        labelProvider = { type ->
                            stringResource(
                                if (type == ABS_MEDIA_TYPE_PODCAST) R.string.stat_podcasts
                                else R.string.abs_books,
                            )
                        },
                        enabled = editable,
                    )
                },
            )
            NewLibraryFolders(
                paths = state.paths,
                help = stringResource(R.string.abs_library_folders_help),
                enabled = editable,
                onAdd = { showAddFolder = true },
                onRemove = viewModel::removePath,
            )
            AbsLibraryOptions(
                editor = editor,
                state = formState,
                enabled = editable,
                timeZone = state.timeZone,
                onValidateSchedule = viewModel::validateSchedule,
            )
        }
    }
}
