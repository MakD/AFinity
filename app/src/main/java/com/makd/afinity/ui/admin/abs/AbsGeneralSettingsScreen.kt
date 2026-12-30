package com.makd.afinity.ui.admin.abs

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.ui.admin.config.ConfigFormEditorScreen

@Composable
fun AbsGeneralSettingsScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsGeneralSettingsViewModel = hiltViewModel(),
) {
    val isClearing by viewModel.isClearingCache.collectAsStateWithLifecycle()
    val itemFilesTask by viewModel.itemFilesTask.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel, resources) {
        viewModel.cacheMessages.collect { messageRes ->
            snackbarHostState.showSnackbar(resources.getString(messageRes))
        }
    }

    ConfigFormEditorScreen(
        editor = viewModel.editor,
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        footer = {
            AbsCacheSection(
                isClearing = isClearing,
                itemFilesTask = itemFilesTask,
                onClear = viewModel::clearCache,
            )
        },
    )
}
