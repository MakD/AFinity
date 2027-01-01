package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsNarrator
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.adminGroupShape
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinitySearchField
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.SettingsDivider

private enum class NarratorDialog {
    RENAME,
    REMOVE,
}

@Composable
fun AbsNarratorsScreen(
    onBackClick: () -> Unit,
    viewModel: AbsNarratorsViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var query by rememberSaveable { mutableStateOf("") }
    var dialog by rememberSaveable { mutableStateOf<NarratorDialog?>(null) }
    var targetId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel, resources) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(
                message.serverText
                    ?: message.itemCount?.let { resources.getString(message.textRes, it) }
                    ?: resources.getString(message.textRes),
            )
        }
    }

    state.narrators
        ?.firstOrNull { it.id == targetId }
        ?.let { narrator ->
            when (dialog) {
                null -> Unit
                NarratorDialog.RENAME ->
                    RenameNarratorDialog(
                        narrator = narrator,
                        otherNames =
                            state.narrators.orEmpty().filter { it != narrator }.map { it.name },
                        enabled = state.change == null,
                        onConfirm = { name ->
                            dialog = null
                            viewModel.rename(narrator, name)
                        },
                        onDismiss = { dialog = null },
                    )
                NarratorDialog.REMOVE ->
                    AfinityConfirmDialog(
                        title = stringResource(R.string.abs_narrator_remove_title),
                        subject = narrator.name,
                        message = stringResource(R.string.abs_narrator_remove_message),
                        confirmLabel = stringResource(R.string.action_remove),
                        enabled = state.change == null,
                        onConfirm = {
                            dialog = null
                            viewModel.remove(narrator)
                        },
                        onDismiss = { dialog = null },
                    )
            }
        }

    AdminScaffold(
        title = stringResource(R.string.abs_filter_narrators),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        AdminLoadContent(
            data = state.narrators,
            failed = state.failed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) { narrators ->
            Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
                AfinitySearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = stringResource(R.string.abs_narrators_search),
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
                )
                NarratorList(
                    narrators = narrators,
                    query = query.trim(),
                    change = state.change,
                    onOpen = { opened, narrator ->
                        targetId = narrator.id
                        dialog = opened
                    },
                )
            }
        }
    }
}

@Composable
private fun NarratorList(
    narrators: List<AbsNarrator>,
    query: String,
    change: AbsNarratorChange?,
    onOpen: (NarratorDialog, AbsNarrator) -> Unit,
) {
    val shown =
        remember(narrators, query) {
            if (query.isEmpty()) narrators
            else narrators.filter { it.name.contains(query, ignoreCase = true) }
        }
    if (shown.isEmpty()) {
        FullScreenEmpty(
            message =
                if (narrators.isEmpty()) stringResource(R.string.abs_narrators_empty)
                else stringResource(R.string.search_no_results_body_fmt, query),
        )
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        itemsIndexed(items = shown, key = { _, narrator -> narrator.id }) { index, narrator ->
            val runningChange = change?.takeIf { it.narratorId == narrator.id }
            Surface(
                shape = adminGroupShape(isFirst = index == 0, isLast = index == shown.lastIndex),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    if (index > 0) SettingsDivider(startPadding = 16.dp)
                    AbsNameRow(
                        name = narrator.name,
                        detail =
                            if (runningChange != null) nameChangeText(runningChange.isRemoval)
                            else bookCountText(narrator.numBooks),
                        isWorking = runningChange != null,
                        enabled = change == null,
                        onRename = { onOpen(NarratorDialog.RENAME, narrator) },
                        onRemove = { onOpen(NarratorDialog.REMOVE, narrator) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RenameNarratorDialog(
    narrator: AbsNarrator,
    otherNames: List<String>,
    enabled: Boolean,
    onConfirm: (name: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(narrator.name) }
    val name = text.trim()
    val alreadyExists = name in otherNames

    AfinityConfirmDialog(
        title = stringResource(R.string.abs_narrator_rename_title),
        subject = narrator.name,
        message = null,
        confirmLabel =
            stringResource(if (alreadyExists) R.string.abs_terms_join else R.string.action_rename),
        destructive = alreadyExists,
        enabled = enabled && name.isNotEmpty() && name != narrator.name,
        onConfirm = { onConfirm(name) },
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.label_name),
            )
            Text(
                text =
                    if (alreadyExists) stringResource(R.string.abs_terms_join_note, name)
                    else stringResource(R.string.abs_narrator_rename_note),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
    )
}
