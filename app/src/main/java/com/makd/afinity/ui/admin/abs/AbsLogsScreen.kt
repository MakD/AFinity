package com.makd.afinity.ui.admin.abs

import androidx.compose.material3.SnackbarHostState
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsLogLevels
import com.makd.afinity.ui.admin.logs.ServerLogScaffold
import com.makd.afinity.ui.components.AfinityOptionRow
import com.makd.afinity.ui.components.AfinityPickerDialog
import com.makd.afinity.ui.settings.logs.LogStatusBar
import com.makd.afinity.ui.settings.logs.LogStatusChoice

private val OFFERED_LEVELS = listOf(AbsLogLevels.DEBUG, AbsLogLevels.INFO, AbsLogLevels.WARN)

@Composable
fun AbsLogsScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsLogsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showLevels by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel, resources) {
        viewModel.saveFailures.collect { serverText ->
            snackbarHostState.showSnackbar(
                serverText ?: resources.getString(R.string.session_command_failed),
            )
        }
    }

    ServerLogScaffold(
        title = stringResource(R.string.title_server_logs),
        viewer = viewModel.viewer,
        onBackClick = onBackClick,
        onRetry = viewModel::load,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        bottomBar = {
            LogStatusBar(
                isActive = state.isLive,
                text =
                    stringResource(
                        if (state.isLive) R.string.abs_logs_live else R.string.abs_logs_not_live,
                    ),
            ) {
                state.level?.let { level ->
                    LogStatusChoice(
                        text = stringResource(R.string.abs_logs_level_fmt, levelName(level)),
                        onClick = { showLevels = true },
                        enabled = !state.isSavingLevel,
                    )
                }
            }
        },
    )

    state.level?.let { level ->
        if (showLevels) {
            LogLevelDialog(
                current = level,
                onSelect = { selected ->
                    showLevels = false
                    viewModel.setLevel(selected)
                },
                onDismiss = { showLevels = false },
            )
        }
    }
}

@Composable
private fun LogLevelDialog(current: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    val levels = if (current in OFFERED_LEVELS) OFFERED_LEVELS else OFFERED_LEVELS + current
    AfinityPickerDialog(
        title = stringResource(R.string.abs_logs_level_title),
        onDismiss = onDismiss,
        subtitle = stringResource(R.string.abs_logs_level_subtitle),
    ) {
        levels.forEach { level ->
            AfinityOptionRow(
                label = levelName(level),
                description = levelDescription(level),
                selected = level == current,
                onClick = { onSelect(level) },
            )
        }
    }
}

@Composable
private fun levelName(level: Int): String =
    when (level) {
        AbsLogLevels.TRACE -> stringResource(R.string.abs_logs_level_trace)
        AbsLogLevels.DEBUG -> stringResource(R.string.abs_logs_level_debug)
        AbsLogLevels.INFO -> stringResource(R.string.abs_logs_level_info)
        AbsLogLevels.WARN -> stringResource(R.string.abs_logs_level_warn)
        AbsLogLevels.ERROR -> stringResource(R.string.abs_logs_level_error)
        AbsLogLevels.FATAL -> stringResource(R.string.abs_logs_level_fatal)
        AbsLogLevels.NOTE -> stringResource(R.string.abs_logs_level_note)
        else -> level.toString()
    }

@Composable
private fun levelDescription(level: Int): String? =
    when (level) {
        AbsLogLevels.DEBUG -> stringResource(R.string.abs_logs_level_debug_hint)
        AbsLogLevels.INFO -> stringResource(R.string.abs_logs_level_info_hint)
        AbsLogLevels.WARN -> stringResource(R.string.abs_logs_level_warn_hint)
        else -> null
    }
