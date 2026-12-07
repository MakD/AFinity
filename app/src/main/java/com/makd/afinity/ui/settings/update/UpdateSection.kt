package com.makd.afinity.ui.settings.update

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.BuildConfig
import com.makd.afinity.R
import com.makd.afinity.data.updater.models.ApkVerification
import com.makd.afinity.data.updater.models.GitHubRelease
import com.makd.afinity.data.updater.models.UpdateCheckFrequency
import com.makd.afinity.data.updater.models.UpdateState
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup

@Composable
fun UpdateSection(
    modifier: Modifier = Modifier,
    endPadding: Dp = 16.dp,
    viewModel: UpdateViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()

    var showUpdateDialog by remember { mutableStateOf(false) }
    var pendingRelease by remember { mutableStateOf<GitHubRelease?>(null) }

    LaunchedEffect(updateState, showUpdateDialog, pendingRelease) {
        val state = updateState
        if (state is UpdateState.Available && !showUpdateDialog && pendingRelease == null) {
            pendingRelease = state.release
            showUpdateDialog = true
        }

        if (state is UpdateState.Downloaded && !showUpdateDialog && pendingRelease == null) {
            pendingRelease = state.release
            showUpdateDialog = true
        }
    }

    if (showUpdateDialog && pendingRelease != null) {
        LifecycleResumeEffect(Unit) {
            viewModel.revalidateDownloadedFile()
            onPauseOrDispose {}
        }

        UpdateAvailableDialog(
            currentVersionName = BuildConfig.VERSION_NAME,
            release = pendingRelease!!,
            downloadedFile =
                if (updateState is UpdateState.Downloaded)
                    (updateState as UpdateState.Downloaded).file
                else null,
            isDownloading = updateState is UpdateState.Downloading,
            downloadProgress = (updateState as? UpdateState.Downloading)?.progress ?: 0,
            verification =
                (updateState as? UpdateState.Downloaded)?.verification
                    ?: ApkVerification.UNVERIFIED,
            expectedSha256 = (updateState as? UpdateState.Downloaded)?.expectedSha256,
            computedSha256 = (updateState as? UpdateState.Downloaded)?.computedSha256,
            onDownload = { viewModel.downloadUpdate(pendingRelease!!) },
            onVerify = { viewModel.verifyDownload() },
            onInstall = { file ->
                viewModel.installUpdate(file)
                showUpdateDialog = false
                viewModel.dismissUpdate()
                pendingRelease = null
            },
            onDismiss = {
                showUpdateDialog = false
                viewModel.dismissUpdate()
                pendingRelease = null
            },
        )
    }

    SettingsGroup(
        title = stringResource(R.string.pref_group_updates),
        modifier = modifier,
        endPadding = endPadding,
    ) {
        CheckForUpdatesItem(
            updateState = updateState,
            lastCheckTime = uiState.lastCheckTime,
            onCheckClick = { viewModel.checkForUpdates() },
        )

        SettingsDivider()

        UpdateFrequencySelector(
            currentFrequency = uiState.checkFrequency,
            onFrequencySelected = { viewModel.setCheckFrequency(it) },
        )
    }
}

@Composable
private fun CheckForUpdatesItem(
    updateState: UpdateState,
    lastCheckTime: String,
    onCheckClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isChecking = updateState is UpdateState.Checking
    val isDownloading = updateState is UpdateState.Downloading

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(enabled = !isChecking && !isDownloading) { onCheckClick() }
                .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_system_update),
            contentDescription = null,
            tint =
                if (isChecking) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                text = stringResource(R.string.pref_check_updates_title),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )

            AnimatedVisibility(
                visible = updateState is UpdateState.Downloading,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    val progress = (updateState as? UpdateState.Downloading)?.progress ?: 0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.update_status_downloading),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.update_progress_fmt, progress),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            AnimatedVisibility(
                visible = updateState !is UpdateState.Downloading,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Text(
                    text =
                        when (updateState) {
                            is UpdateState.Checking ->
                                stringResource(R.string.update_status_checking)
                            is UpdateState.UpToDate ->
                                stringResource(R.string.update_status_uptodate_fmt, lastCheckTime)

                            is UpdateState.Error ->
                                stringResource(R.string.update_status_failed_fmt, lastCheckTime)

                            else ->
                                stringResource(R.string.update_status_last_check_fmt, lastCheckTime)
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color =
                        when (updateState) {
                            is UpdateState.Checking -> MaterialTheme.colorScheme.primary
                            is UpdateState.UpToDate -> MaterialTheme.colorScheme.tertiary
                            is UpdateState.Error -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun UpdateFrequencySelector(
    currentFrequency: UpdateCheckFrequency,
    onFrequencySelected: (UpdateCheckFrequency) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .clickable { expanded = true }
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_schedule),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(
                    text = stringResource(R.string.pref_check_frequency_title),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = getUpdateCheckFrequencyDisplayName(currentFrequency),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }

        Box(modifier = Modifier.align(Alignment.BottomStart)) {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                offset = DpOffset(x = 56.dp, y = 0.dp),
                modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                UpdateCheckFrequency.entries.forEach { frequency ->
                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = getUpdateCheckFrequencyDisplayName(frequency),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (frequency == currentFrequency) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_circle_check),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        },
                        onClick = {
                            onFrequencySelected(frequency)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun getUpdateCheckFrequencyDisplayName(frequency: UpdateCheckFrequency): String {
    return when (frequency) {
        UpdateCheckFrequency.NEVER -> stringResource(R.string.update_never_checked)
        UpdateCheckFrequency.ON_APP_OPEN -> stringResource(R.string.freq_on_app_open)
        UpdateCheckFrequency.SIX_HOURS -> stringResource(R.string.freq_6_hours)
        UpdateCheckFrequency.TWELVE_HOURS -> stringResource(R.string.freq_12_hours)
        UpdateCheckFrequency.TWENTY_FOUR_HOURS -> stringResource(R.string.freq_24_hours)
    }
}
