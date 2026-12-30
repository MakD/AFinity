package com.makd.afinity.ui.admin.abs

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitForm
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.richtext.RichTextField

@Composable
fun AbsEditSeriesScreen(onClose: () -> Unit, viewModel: AbsEditSeriesViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnClose by rememberUpdatedState(onClose)
    var showDiscard by rememberSaveable { mutableStateOf(false) }
    val hasChanges = state.isDirty && !state.isSaved
    val error = state.error
    val errorText = error?.text()

    BackHandler(enabled = hasChanges) { showDiscard = true }
    LaunchedEffect(state.isSaved) { if (state.isSaved) currentOnClose() }
    LaunchedEffect(error) {
        if (errorText != null) {
            snackbarHostState.showSnackbar(errorText)
            viewModel.consumeError()
        }
    }

    if (showDiscard) {
        AdminDiscardDialog(
            message = stringResource(R.string.admin_discard_message),
            onDiscard = {
                showDiscard = false
                onClose()
            },
            onDismiss = { showDiscard = false },
        )
    }

    AdminScaffold(
        title = stringResource(R.string.abs_series_edit_title),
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
            if (hasChanges) {
                AdminSaveButton(
                    saving = state.isSaving,
                    onSave = viewModel::save,
                    enabled = state.canSave,
                )
            }
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.series,
            failed = state.loadFailed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) {
            if (isLandscapeWindow()) {
                AdminSplitForm(
                    start = { NameField(state, viewModel) },
                    end = { DescriptionField(state, viewModel) },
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
                    NameField(state, viewModel)
                    DescriptionField(state, viewModel)
                }
            }
        }
    }
}

@Composable
private fun NameField(state: AbsEditSeriesUiState, viewModel: AbsEditSeriesViewModel) {
    AfinityTextField(
        value = state.name,
        onValueChange = viewModel::setName,
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.label_name),
    )
}

@Composable
private fun DescriptionField(state: AbsEditSeriesUiState, viewModel: AbsEditSeriesViewModel) {
    RichTextField(
        value = state.description,
        onValueChange = viewModel::setDescription,
        label = stringResource(R.string.abs_edit_description),
        resetKey = state.series?.id,
        modifier = Modifier.fillMaxWidth(),
    )
}
