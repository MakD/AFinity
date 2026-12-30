package com.makd.afinity.ui.admin.logs

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ServerLogViewerScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ServerLogViewerViewModel,
) {
    ServerLogScaffold(
        title = viewModel.fileName,
        viewer = viewModel.viewer,
        onBackClick = onBackClick,
        onRetry = viewModel::load,
        modifier = modifier,
    )
}
