package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsDetailField
import com.makd.afinity.data.models.audiobookshelf.canBeAddedTo
import com.makd.afinity.data.models.audiobookshelf.hasValue
import com.makd.afinity.data.models.audiobookshelf.names
import com.makd.afinity.data.models.audiobookshelf.text
import com.makd.afinity.data.models.audiobookshelf.withText
import com.makd.afinity.ui.admin.components.AdminChipInput
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitForm
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityToggleChip
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.SelectionIndicator
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.isLandscapeWindow

@Composable
fun AbsEditItemsScreen(
    onClose: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: AbsEditItemsViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnClose by rememberUpdatedState(onClose)
    val currentOnShowMessage by rememberUpdatedState(onShowMessage)
    var showDiscard by rememberSaveable { mutableStateOf(false) }
    val savedCount = state.savedCount
    val hasChanges = state.ticked.isNotEmpty() && savedCount == null
    val savedText = savedCount?.let {
        stringResource(R.string.abs_edit_items_saved_fmt, absItemCountText(it, state.isPodcast))
    }
    val error = state.error
    val errorText = error?.text()

    BackHandler(enabled = hasChanges) { showDiscard = true }
    LaunchedEffect(savedText) {
        if (savedText != null) {
            currentOnShowMessage(savedText)
            currentOnClose()
        }
    }
    LaunchedEffect(error) {
        if (errorText != null) {
            snackbarHostState.showSnackbar(errorText)
            viewModel.consumeError()
        }
    }

    if (showDiscard) {
        AdminDiscardDialog(
            message = stringResource(R.string.admin_metadata_discard_message),
            onDiscard = {
                showDiscard = false
                onClose()
            },
            onDismiss = { showDiscard = false },
        )
    }

    AdminScaffold(
        title =
            stringResource(
                R.string.abs_edit_items_title_fmt,
                absItemCountText(
                    count = state.items?.size ?: viewModel.requestedCount,
                    isPodcast = state.isPodcast,
                ),
            ),
        onBackClick = null,
        navigationIcon = {
            AfinityTopBarButton(
                onClick = { if (hasChanges) showDiscard = true else onClose() },
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.action_close),
            )
        },
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (hasChanges) AdminSaveButton(saving = state.isSaving, onSave = viewModel::save)
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.items,
            failed = state.loadFailed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) {
            val (nameFields, otherFields) = state.fields.partition { it.canBeAddedTo }
            if (isLandscapeWindow()) {
                AdminSplitForm(
                    start = {
                        ModeChoice(state, viewModel)
                        FieldGroup(nameFields, state, viewModel)
                    },
                    end = { FieldGroup(otherFields, state, viewModel) },
                )
            } else {
                Column(
                    modifier =
                        Modifier.fillMaxSize()
                            .padding(contentPadding)
                            .verticalScroll(rememberScrollState())
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = adminContentBottomPadding(hasFloatingButton = true),
                            ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ModeChoice(state, viewModel)
                    FieldGroup(nameFields, state, viewModel)
                    FieldGroup(otherFields, state, viewModel)
                }
            }
        }
    }
}

@Composable
private fun ModeChoice(state: AbsEditItemsUiState, viewModel: AbsEditItemsViewModel) {
    Text(
        text = stringResource(R.string.abs_edit_items_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AfinityToggleChip(
            label = stringResource(R.string.abs_chapters_replace),
            selected = !state.addsToExisting,
            onSelectedChange = { viewModel.setAddsToExisting(false) },
        )
        AfinityToggleChip(
            label = stringResource(R.string.abs_edit_items_add),
            selected = state.addsToExisting,
            onSelectedChange = { viewModel.setAddsToExisting(true) },
        )
    }
}

@Composable
private fun FieldGroup(
    fields: List<AbsDetailField>,
    state: AbsEditItemsUiState,
    viewModel: AbsEditItemsViewModel,
) {
    SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
        fields.forEachIndexed { index, field ->
            if (index > 0) SettingsDivider()
            val isTicked = field in state.ticked
            SettingsItem(
                title = stringResource(field.titleRes),
                leading = {
                    SelectionIndicator(selected = isTicked, unselectedColor = Color.Transparent)
                },
                checked = isTicked,
                role = Role.Checkbox,
                onClick = { viewModel.toggle(field) },
                enabled = !state.isSaving,
            )
            if (isTicked) FieldInput(field, state, viewModel)
        }
    }
}

@Composable
private fun FieldInput(
    field: AbsDetailField,
    state: AbsEditItemsUiState,
    viewModel: AbsEditItemsViewModel,
) {
    val edit = state.edit
    when (field) {
        AbsDetailField.EXPLICIT ->
            SettingsSwitchItem(
                title = stringResource(R.string.abs_filter_explicit),
                checked = edit.isExplicit,
                onCheckedChange = { viewModel.edit { copy(isExplicit = it) } },
                modifier = Modifier.padding(start = 40.dp),
            )
        AbsDetailField.ABRIDGED ->
            SettingsSwitchItem(
                title = stringResource(R.string.abs_filter_abridged),
                checked = edit.isAbridged,
                onCheckedChange = { viewModel.edit { copy(isAbridged = it) } },
                modifier = Modifier.padding(start = 40.dp),
            )
        else ->
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ValueInput(field, state, viewModel)
                val isEmpty = !edit.hasValue(field) && state.pendingNames[field].isNullOrBlank()
                if (state.clears(field, isEmpty)) {
                    Text(
                        text = stringResource(R.string.abs_edit_items_clears),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
    }
}

@Composable
private fun ValueInput(
    field: AbsDetailField,
    state: AbsEditItemsUiState,
    viewModel: AbsEditItemsViewModel,
) {
    val edit = state.edit
    val names = edit.names(field)
    when {
        field == AbsDetailField.SERIES ->
            AbsSeriesInput(
                series = edit.series,
                knownSeries = remember(state.known) { state.known.seriesNames },
                onChange = viewModel::setSeries,
            )
        names != null ->
            AdminChipInput(
                chips = names,
                pendingText = state.pendingNames[field].orEmpty(),
                onPendingChange = { viewModel.setPendingName(field, it) },
                onAdd = { viewModel.addPendingName(field) },
                onRemove = { viewModel.removeName(field, it) },
                suggestions = remember(state.known, field) { state.known.knownNames(field) },
                onPickSuggestion = { viewModel.addName(field, it) },
            )
        else ->
            AfinityTextField(
                value = edit.text(field).orEmpty(),
                onValueChange = { viewModel.edit { withText(field, it) } },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(field.titleRes),
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType =
                            if (field == AbsDetailField.YEAR) KeyboardType.Number
                            else KeyboardType.Unspecified,
                    ),
            )
    }
}
