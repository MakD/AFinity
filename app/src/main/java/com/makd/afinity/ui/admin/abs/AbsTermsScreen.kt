package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsTermChange
import com.makd.afinity.data.models.audiobookshelf.AbsTermKind
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminRowButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.adminGroupShape
import com.makd.afinity.ui.components.AfinitySearchField
import com.makd.afinity.ui.components.AfinitySegmentedTabs
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.SegmentedTab
import com.makd.afinity.ui.components.SettingsDivider

private enum class TermDialog {
    RENAME,
    REMOVE,
}

@Composable
fun AbsTermsScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsTermsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var kind by rememberSaveable { mutableStateOf(AbsTermKind.TAG) }
    var query by rememberSaveable { mutableStateOf("") }
    var dialog by rememberSaveable { mutableStateOf<TermDialog?>(null) }
    var target by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel, resources) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(
                message.serverText
                    ?: message.itemCount?.let { resources.getString(message.textRes, it) }
                    ?: resources.getString(message.textRes),
            )
        }
    }

    TermDialogs(
        dialog = dialog,
        kind = kind,
        name = target,
        state = state,
        onRename = viewModel::rename,
        onRemove = viewModel::remove,
        onDismiss = { dialog = null },
    )

    AdminScaffold(
        title = stringResource(R.string.abs_terms_title),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        AdminLoadContent(
            data = state.terms,
            failed = state.failed,
            onRetry = viewModel::retry,
            contentPadding = contentPadding,
        ) { terms ->
            Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
                AfinitySegmentedTabs(
                    tabs =
                        AbsTermKind.entries.map {
                            SegmentedTab(
                                label = stringResource(it.titleRes),
                                count = terms.names(it).size,
                            )
                        },
                    selectedIndex = kind.ordinal,
                    onSelect = { kind = AbsTermKind.entries[it] },
                    modifier = Modifier.padding(top = 16.dp),
                )
                AfinitySearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder =
                        stringResource(
                            when (kind) {
                                AbsTermKind.TAG -> R.string.abs_terms_search_tags
                                AbsTermKind.GENRE -> R.string.abs_terms_search_genres
                            },
                        ),
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
                )
                key(kind) {
                    TermList(
                        kind = kind,
                        names = terms.names(kind),
                        query = query.trim(),
                        change = state.change,
                        onRename = {
                            target = it
                            dialog = TermDialog.RENAME
                        },
                        onRemove = {
                            target = it
                            dialog = TermDialog.REMOVE
                        },
                    )
                }
            }
        }
    }
}

private val AbsTermKind.titleRes: Int
    get() =
        when (this) {
            AbsTermKind.TAG -> R.string.abs_tags
            AbsTermKind.GENRE -> R.string.admin_section_genres
        }

@Composable
private fun TermDialogs(
    dialog: TermDialog?,
    kind: AbsTermKind,
    name: String?,
    state: AbsTermsUiState,
    onRename: (kind: AbsTermKind, name: String, newName: String) -> Unit,
    onRemove: (kind: AbsTermKind, name: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val terms = state.terms ?: return
    if (dialog == null || name == null || name !in terms.names(kind)) return

    when (dialog) {
        TermDialog.RENAME ->
            RenameTermDialog(
                kind = kind,
                name = name,
                terms = terms,
                enabled = state.change == null,
                onConfirm = { newName ->
                    onRename(kind, name, newName)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        TermDialog.REMOVE ->
            RemoveTermDialog(
                kind = kind,
                name = name,
                terms = terms,
                enabled = state.change == null,
                onConfirm = {
                    onRemove(kind, name)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
    }
}

@Composable
private fun TermList(
    kind: AbsTermKind,
    names: List<String>,
    query: String,
    change: AbsTermChange?,
    onRename: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val shown =
        remember(names, query) {
            if (query.isEmpty()) names else names.filter { it.contains(query, ignoreCase = true) }
        }

    if (shown.isEmpty()) {
        FullScreenEmpty(
            message =
                when {
                    names.isNotEmpty() -> stringResource(R.string.search_no_results_body_fmt, query)
                    kind == AbsTermKind.TAG -> stringResource(R.string.abs_terms_empty_tags)
                    else -> stringResource(R.string.abs_terms_empty_genres)
                },
        )
        return
    }

    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
    ) {
        itemsIndexed(items = shown, key = { _, name -> name }) { index, name ->
            Surface(
                shape = adminGroupShape(isFirst = index == 0, isLast = index == shown.lastIndex),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    if (index > 0) SettingsDivider(startPadding = 16.dp)
                    val runningChange = change?.takeIf { it.kind == kind && it.name == name }
                    AbsNameRow(
                        name = name,
                        detail =
                            runningChange?.let { nameChangeText(isRemoval = it.newName == null) },
                        isWorking = runningChange != null,
                        enabled = change == null,
                        onRename = { onRename(name) },
                        onRemove = { onRemove(name) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun nameChangeText(isRemoval: Boolean): String =
    stringResource(if (isRemoval) R.string.abs_terms_removing else R.string.abs_terms_renaming)

@Composable
internal fun AbsNameRow(
    name: String,
    detail: String?,
    isWorking: Boolean,
    enabled: Boolean,
    onRename: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (isWorking) {
            Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        } else {
            AdminRowButton(
                iconRes = R.drawable.ic_edit,
                contentDescription = stringResource(R.string.cd_abs_terms_rename_fmt, name),
                onClick = onRename,
                enabled = enabled,
            )
            AdminRowButton(
                iconRes = R.drawable.ic_delete,
                contentDescription = stringResource(R.string.cd_abs_terms_remove_fmt, name),
                onClick = onRemove,
                enabled = enabled,
                destructive = true,
            )
        }
    }
}
