package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsAccountType
import com.makd.afinity.data.models.audiobookshelf.UserPermissions
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.ReportUnsavedChanges
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.admin.users.PermissionHelp
import com.makd.afinity.ui.components.AfinityOptionMenuItem
import com.makd.afinity.ui.components.AfinityToggleChip
import com.makd.afinity.ui.components.AfinityToggleChipFlow
import com.makd.afinity.ui.components.RowDropdownMenu
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsPickerArrow
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.filter.SearchableChipMultiSelect

@Composable
fun AbsUserPermissionsScreen(
    onBackClick: () -> Unit,
    viewModel: AbsUserPermissionsViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val commandFailedMessage = stringResource(R.string.session_command_failed)
    var showDiscard by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.commandError.collect { message ->
            snackbarHostState.showSnackbar(message ?: commandFailedMessage)
        }
    }

    BackHandler(enabled = state.isDirty) { showDiscard = true }
    ReportUnsavedChanges(state.isDirty)

    if (showDiscard) {
        AdminDiscardDialog(
            message = stringResource(R.string.user_permissions_discard_message),
            onDiscard = {
                showDiscard = false
                onBackClick()
            },
            onDismiss = { showDiscard = false },
        )
    }

    AdminScaffold(
        title = stringResource(R.string.title_user_permissions),
        onBackClick = { if (state.isDirty) showDiscard = true else onBackClick() },
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (state.isDirty) {
                AdminSaveButton(
                    saving = state.isSaving,
                    onSave = viewModel::save,
                    enabled = state.canSave,
                )
            }
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.access,
            failed = state.failed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) { access ->
            val editable = !state.isSaving
            Column(
                modifier =
                    Modifier.fillMaxSize()
                        .padding(contentPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 16.dp, bottom = adminContentBottomPadding(state.isDirty)),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                SettingsGroup {
                    AccountTypeRow(
                        selected = access.type,
                        enabled = editable && !state.isSelf,
                        onSelect = viewModel::setType,
                    )
                    PermissionHelp(
                        text =
                            stringResource(
                                if (state.isSelf) R.string.perm_administrator_self
                                else R.string.abs_account_type_help,
                            ),
                    )
                }
                PermissionSwitches(
                    permissions = access.permissions,
                    enabled = editable,
                    onChange = viewModel::setPermissions,
                )
                LibraryAccessGroup(state = state, enabled = editable, viewModel = viewModel)
                TagAccessGroup(state = state, enabled = editable, viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun AccountTypeRow(
    selected: AbsAccountType,
    enabled: Boolean,
    onSelect: (AbsAccountType) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        SettingsItem(
            title = stringResource(R.string.user_account_type),
            subtitle = stringResource(selected.labelRes),
            onClick = { expanded = true },
            enabled = enabled,
            trailing = { SettingsPickerArrow(enabled = enabled) },
        )
        RowDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            AbsAccountType.entries.forEach { type ->
                AfinityOptionMenuItem(
                    text = stringResource(type.labelRes),
                    selected = type == selected,
                    onClick = {
                        expanded = false
                        onSelect(type)
                    },
                )
            }
        }
    }
}

@Composable
private fun PermissionSwitches(
    permissions: UserPermissions,
    enabled: Boolean,
    onChange: ((UserPermissions) -> UserPermissions) -> Unit,
) {
    SettingsGroup(title = stringResource(R.string.abs_section_permissions)) {
        SettingsSwitchItem(
            title = stringResource(R.string.action_download),
            checked = permissions.download == true,
            onCheckedChange = { checked -> onChange { it.copy(download = checked) } },
            enabled = enabled,
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsSwitchItem(
            title = stringResource(R.string.abs_access_edit),
            subtitle = stringResource(R.string.abs_perm_edit_summary),
            checked = permissions.update == true,
            onCheckedChange = { checked -> onChange { it.copy(update = checked) } },
            enabled = enabled,
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsSwitchItem(
            title = stringResource(R.string.abs_perm_upload),
            subtitle = stringResource(R.string.abs_perm_upload_summary),
            checked = permissions.upload == true,
            onCheckedChange = { checked -> onChange { it.copy(upload = checked) } },
            enabled = enabled,
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsSwitchItem(
            title = stringResource(R.string.action_delete),
            subtitle = stringResource(R.string.abs_perm_delete_summary),
            checked = permissions.delete == true,
            onCheckedChange = { checked -> onChange { it.copy(delete = checked) } },
            enabled = enabled,
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsSwitchItem(
            title = stringResource(R.string.abs_perm_ereaders),
            subtitle = stringResource(R.string.abs_perm_ereaders_summary),
            checked = permissions.createEreader == true,
            onCheckedChange = { checked -> onChange { it.copy(createEreader = checked) } },
            enabled = enabled,
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsSwitchItem(
            title = stringResource(R.string.abs_access_explicit),
            checked = permissions.accessExplicitContent == true,
            onCheckedChange = { checked ->
                onChange { it.copy(accessExplicitContent = checked) }
            },
            enabled = enabled,
        )
    }
}

@Composable
private fun LibraryAccessGroup(
    state: AbsUserPermissionsUiState,
    enabled: Boolean,
    viewModel: AbsUserPermissionsViewModel,
) {
    val access = state.access ?: return
    val allLibraries = access.permissions.accessAllLibraries == true

    SettingsGroup(title = stringResource(R.string.section_perm_libraries)) {
        SettingsSwitchItem(
            title = stringResource(R.string.perm_all_libraries),
            checked = allLibraries,
            onCheckedChange = viewModel::setAllLibraries,
            enabled = enabled,
        )
        if (!allLibraries) {
            SettingsDivider(startPadding = 16.dp)
            AfinityToggleChipFlow {
                state.libraries.forEach { library ->
                    AfinityToggleChip(
                        label = library.name,
                        selected = library.id in access.libraryIds,
                        onSelectedChange = { viewModel.setLibraryEnabled(library.id, it) },
                        enabled = enabled,
                    )
                }
            }
            PermissionHelp(
                text = stringResource(R.string.abs_perm_libraries_help),
                isError = state.needsLibrary,
            )
        }
    }
}

@Composable
private fun TagAccessGroup(
    state: AbsUserPermissionsUiState,
    enabled: Boolean,
    viewModel: AbsUserPermissionsViewModel,
) {
    val access = state.access ?: return
    val allTags = access.permissions.accessAllTags == true
    val hidesPicked = access.permissions.selectedTagsNotAccessible == true
    var query by remember { mutableStateOf("") }
    val suggestions =
        remember(state.tags, access.tags, query) {
            state.tags.filter { it !in access.tags && it.contains(query, ignoreCase = true) }
        }

    SettingsGroup(title = stringResource(R.string.abs_tags)) {
        SettingsSwitchItem(
            title = stringResource(R.string.abs_perm_all_tags),
            checked = allTags,
            onCheckedChange = viewModel::setAllTags,
            enabled = enabled,
        )
        if (!allTags) {
            SettingsDivider(startPadding = 16.dp)
            SettingsSwitchItem(
                title = stringResource(R.string.abs_perm_hide_tags),
                checked = hidesPicked,
                onCheckedChange = { checked ->
                    viewModel.setPermissions { it.copy(selectedTagsNotAccessible = checked) }
                },
                enabled = enabled,
            )
            SettingsDivider(startPadding = 16.dp)
            Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                SearchableChipMultiSelect(
                    label = null,
                    placeholder = stringResource(R.string.library_filter_tags_hint),
                    query = query,
                    onQueryChange = { query = it },
                    suggestions = suggestions,
                    suggestionLabel = { it },
                    onSuggestionSelected = { tag ->
                        viewModel.addTag(tag)
                        query = ""
                    },
                    selected = access.tags,
                    selectedLabel = { it },
                    onRemoveSelected = viewModel::removeTag,
                    onClearAll = viewModel::clearTags,
                )
            }
            PermissionHelp(
                text =
                    stringResource(
                        when {
                            state.needsTag -> R.string.abs_perm_tags_empty
                            hidesPicked -> R.string.abs_perm_tags_hide_help
                            else -> R.string.abs_perm_tags_only_help
                        },
                    ),
                isError = state.needsTag,
            )
        }
    }
}
