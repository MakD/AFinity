package com.makd.afinity.ui.admin.libraries

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.admin.ServerFolder
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminRemoveButton
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.ReportUnsavedChanges
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.admin.config.ChoiceField
import com.makd.afinity.ui.admin.config.ConfigField
import com.makd.afinity.ui.admin.config.ConfigFormSections
import com.makd.afinity.ui.admin.config.ConfigFormUiState
import com.makd.afinity.ui.admin.config.ImageOptionValue
import com.makd.afinity.ui.admin.config.ImageOptionsField
import com.makd.afinity.ui.admin.config.ProviderEdit
import com.makd.afinity.ui.admin.config.ProviderListField
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsPickerItem

@Composable
fun AddLibraryScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AddLibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editor = viewModel.editor.collectAsStateWithLifecycle().value
    val formState by editor.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val commandFailedMessage = stringResource(R.string.session_command_failed)
    val currentOnBackClick by rememberUpdatedState(onBackClick)
    val suggestedName =
        if (state.type == NewLibraryType.MIXED) "" else stringResource(state.type.label)

    LaunchedEffect(suggestedName) { viewModel.applySuggestedName(suggestedName) }

    LaunchedEffect(Unit) {
        viewModel.commandError.collect { snackbarHostState.showSnackbar(commandFailedMessage) }
    }

    LaunchedEffect(Unit) { viewModel.created.collect { currentOnBackClick() } }

    AddLibraryContent(
        state = state,
        formState = formState,
        snackbarHostState = snackbarHostState,
        onBackClick = onBackClick,
        loadFolders = viewModel::browseFolders,
        onNameChange = viewModel::setName,
        onTypeChange = viewModel::setType,
        onAddPath = viewModel::addPath,
        onRemovePath = viewModel::removePath,
        onSetFlag = editor::setFlag,
        onSetChoice = editor::setChoice,
        onSetSelected = editor::setSelected,
        onSetText = editor::setText,
        onEditProvider = editor::editProvider,
        onSetImageOptions = editor::setImageOptions,
        onRetryOptions = editor::load,
        onCreate = viewModel::create,
        modifier = modifier,
    )
}

@Composable
private fun AddLibraryContent(
    state: AddLibraryUiState,
    formState: ConfigFormUiState,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    loadFolders: suspend (path: String?) -> Result<List<ServerFolder>>,
    onNameChange: (String) -> Unit,
    onTypeChange: (NewLibraryType) -> Unit,
    onAddPath: (String) -> Unit,
    onRemovePath: (String) -> Unit,
    onSetFlag: (key: String, enabled: Boolean) -> Unit,
    onSetChoice: (field: ChoiceField, value: String) -> Unit,
    onSetSelected: (key: String, value: String, selected: Boolean) -> Unit,
    onSetText: (field: ConfigField, text: String) -> Unit,
    onEditProvider: (field: ProviderListField, edit: ProviderEdit) -> Unit,
    onSetImageOptions: (field: ImageOptionsField, values: List<ImageOptionValue>) -> Unit,
    onRetryOptions: () -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDiscard by rememberSaveable { mutableStateOf(false) }
    var showAddFolder by rememberSaveable { mutableStateOf(false) }
    val hasInput = state.hasInput && !state.isCreating
    val requestClose: () -> Unit = { if (hasInput) showDiscard = true else onBackClick() }
    val canCreate =
        state.isComplete &&
            formState.document != null &&
            formState.invalidKeys.isEmpty() &&
            formState.conflictKeys.isEmpty()
    val editable = !state.isCreating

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
            loadFolders = loadFolders,
            conflictRes = { path ->
                R.string.library_folder_duplicate.takeIf { path.trim() in state.paths }
            },
            onConfirm = { path ->
                onAddPath(path)
                showAddFolder = false
            },
            onDismiss = { showAddFolder = false },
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
                onSave = onCreate,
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
            SettingsGroup {
                TypeRow(selected = state.type, enabled = editable, onSelect = onTypeChange)
                AfinityTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    label = stringResource(R.string.library_name_label),
                    enabled = editable,
                    isError = state.isDuplicateName,
                    supportingText =
                        if (state.isDuplicateName) stringResource(R.string.library_add_exists)
                        else null,
                )
            }

            NewLibraryFolders(
                paths = state.paths,
                help = stringResource(R.string.library_add_folders_help),
                enabled = editable,
                onAdd = { showAddFolder = true },
                onRemove = onRemovePath,
            )

            if (formState.failed) {
                SettingsGroup(title = stringResource(R.string.library_options_title)) {
                    SettingsItem(
                        icon = painterResource(id = R.drawable.ic_refresh),
                        title = stringResource(R.string.library_options_load_failed),
                        subtitle = stringResource(R.string.action_retry),
                        onClick = onRetryOptions,
                    )
                }
            } else {
                ConfigFormSections(
                    state = formState,
                    enabled = editable,
                    showAdvanced = true,
                    onSetFlag = onSetFlag,
                    onSetChoice = onSetChoice,
                    onSetSelected = onSetSelected,
                    onSetText = onSetText,
                    onEditProvider = onEditProvider,
                    onSetImageOptions = onSetImageOptions,
                )
            }
        }
    }
}

@Composable
internal fun NewLibraryFolders(
    paths: List<String>,
    help: String,
    enabled: Boolean,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
) {
    SettingsGroup(title = stringResource(R.string.library_folders)) {
        SettingsItem(
            title = stringResource(R.string.library_folder_add),
            subtitle = help,
            icon = painterResource(id = R.drawable.ic_add),
            onClick = onAdd,
            enabled = enabled,
        )
        paths.forEach { path ->
            SettingsDivider()
            SettingsItem(
                icon = painterResource(id = R.drawable.ic_folder),
                title = path,
                enabled = enabled,
                trailing = {
                    AdminRemoveButton(
                        contentDescription = stringResource(R.string.action_remove),
                        onClick = { onRemove(path) },
                        enabled = enabled,
                    )
                },
            )
        }
    }
}

@Composable
private fun TypeRow(
    selected: NewLibraryType,
    enabled: Boolean,
    onSelect: (NewLibraryType) -> Unit,
) {
    SettingsPickerItem(
        title = stringResource(R.string.library_add_type),
        selectedOption = selected,
        options = NewLibraryType.entries,
        onValueChange = onSelect,
        labelProvider = { stringResource(it.label) },
        icon = painterResource(id = R.drawable.ic_folder),
        enabled = enabled,
    )
}
