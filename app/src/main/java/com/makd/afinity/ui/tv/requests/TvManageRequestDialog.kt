package com.makd.afinity.ui.tv.requests

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.jellyseerr.JellyseerrRequest
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.RequestStatus
import com.makd.afinity.ui.components.MinimalSelectionTile
import com.makd.afinity.ui.components.MinimalSwitchTile
import com.makd.afinity.ui.components.RootFolderTile
import com.makd.afinity.ui.requests.RequestsUiState
import com.makd.afinity.ui.requests.RequestsViewModel
import com.makd.afinity.ui.requests.isManagingRequest
import com.makd.afinity.ui.tv.components.TvButton
import com.makd.afinity.ui.tv.components.TvButtonStyle
import com.makd.afinity.ui.utils.requestFocusWhenReady

@Composable
internal fun TvManageRequestDialog(
    request: JellyseerrRequest,
    uiState: RequestsUiState,
    can4k: Boolean,
    viewModel: RequestsViewModel,
) {
    val details = uiState.selectedRequestDetails
    val status = request.getRequestStatus()
    val isPending = status == RequestStatus.PENDING
    val startFocus = remember { FocusRequester() }

    LaunchedEffect(status) { startFocus.requestFocusWhenReady() }

    TvRequestWindow(
        heading = stringResource(R.string.request_manage_title),
        title = details?.title ?: details?.name ?: request.media.getDisplayTitle(),
        posterUrl = details?.getPosterUrl() ?: request.media.getPosterUrl(),
        facts =
            requestFacts(
                date = details?.releaseDate ?: details?.firstAirDate ?: request.media.releaseDate,
                runtimeMinutes = details?.runtime,
                certification = details?.getCertification(),
            ),
        isBusy = uiState.isManagingRequest,
        onDismiss = viewModel::dismissManagementDialog,
        overview = details?.overview,
        errorMessage = uiState.requestDialogError,
        buttons = {
            TvManageRequestButtons(
                request = request,
                status = status,
                isBusy = uiState.isManagingRequest,
                viewModel = viewModel,
                startFocus = startFocus,
            )
        },
    ) {
        Text(
            text =
                stringResource(
                    R.string.requested_by_fmt,
                    request.requestedBy.displayName ?: stringResource(R.string.user_unknown),
                ),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (request.getMediaType() == MediaType.TV) {
            val seasons = request.seasons.orEmpty().map { it.seasonNumber }.sorted()
            TvFulfilmentFact(
                text =
                    if (seasons.isEmpty()) {
                        stringResource(R.string.seerr_seasons_all_first_available)
                    } else {
                        stringResource(R.string.request_requested_seasons_label) +
                            seasons.joinToString(", ")
                    },
            )
        }

        if (isPending && can4k) {
            MinimalSwitchTile(
                title = stringResource(R.string.request_4k_title),
                checked = uiState.is4kRequested,
                onCheckedChange = viewModel::setIs4kRequested,
                icon = R.drawable.ic_4k,
                iconSize = 18.dp,
            )
        } else if (uiState.is4kRequested) {
            TvOptionsLabel(text = stringResource(R.string.seerr_quality_4k))
        }

        if (isPending) {
            TvOverrideOptions(uiState = uiState, viewModel = viewModel)
        } else {
            uiState.selectedRequestServerName?.let {
                TvFulfilmentFact(text = stringResource(R.string.request_server_prefix, it))
            }
            uiState.selectedRequestProfileName?.let {
                TvFulfilmentFact(text = stringResource(R.string.request_profile_prefix, it))
            }
            request.rootFolder?.let {
                TvFulfilmentFact(text = stringResource(R.string.request_root_folder_prefix, it))
            }
        }
    }
}

@Composable
private fun TvManageRequestButtons(
    request: JellyseerrRequest,
    status: RequestStatus,
    isBusy: Boolean,
    viewModel: RequestsViewModel,
    startFocus: FocusRequester,
) {
    val onlyWhenIdle: (() -> Unit) -> () -> Unit = { action -> { if (!isBusy) action() } }

    when (status) {
        RequestStatus.PENDING -> {
            TvButton(
                text = stringResource(R.string.request_approve),
                onClick = { viewModel.approveRequest(request.id) },
                modifier = Modifier.focusRequester(startFocus),
                iconRes = R.drawable.ic_check,
                style = TvButtonStyle.Primary,
                loading = isBusy,
            )
            TvButton(
                text = stringResource(R.string.request_decline),
                onClick = onlyWhenIdle { viewModel.declineRequest(request.id) },
                iconRes = R.drawable.ic_cancel,
                style = TvButtonStyle.Danger,
            )
            TvButton(
                text = stringResource(R.string.action_save),
                onClick = onlyWhenIdle { viewModel.updateRequest(request.id) },
            )
            TvButton(
                text = stringResource(R.string.action_cancel),
                onClick = onlyWhenIdle { viewModel.dismissManagementDialog() },
            )
        }
        else -> {
            val isFailed = status == RequestStatus.FAILED
            if (isFailed) {
                TvButton(
                    text = stringResource(R.string.action_retry),
                    onClick = { viewModel.retryRequest(request.id) },
                    modifier = Modifier.focusRequester(startFocus),
                    iconRes = R.drawable.ic_refresh,
                    style = TvButtonStyle.Primary,
                    loading = isBusy,
                )
            }
            TvButton(
                text = stringResource(R.string.action_cancel),
                onClick = onlyWhenIdle { viewModel.dismissManagementDialog() },
                modifier = if (isFailed) Modifier else Modifier.focusRequester(startFocus),
            )
            TvButton(
                text = stringResource(R.string.request_delete_action),
                onClick = onlyWhenIdle { viewModel.deleteRequest(request.id) },
                style = TvButtonStyle.Danger,
            )
        }
    }
}

@Composable
private fun TvOverrideOptions(uiState: RequestsUiState, viewModel: RequestsViewModel) {
    if (uiState.availableServers.isEmpty() && !uiState.isLoadingServers) {
        Text(
            text = stringResource(R.string.request_no_servers_available),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        return
    }
    TvOptionsLabel(text = stringResource(R.string.request_override_options))
    TvTileGrid(tiles = overrideOptionTiles(uiState, viewModel))
}

private fun overrideOptionTiles(
    uiState: RequestsUiState,
    viewModel: RequestsViewModel,
): List<@Composable () -> Unit> = buildList {
    add {
        MinimalSelectionTile(
            label = stringResource(R.string.request_destination_server),
            selectedText =
                uiState.selectedServer?.name
                    ?: uiState.selectedRequestServerName
                    ?: stringResource(R.string.request_default),
            items = uiState.availableServers,
            itemText = { it.name },
            onItemSelected = viewModel::selectServer,
            isLoading = uiState.isLoadingServers,
        )
    }
    if (uiState.selectedServer != null) {
        add {
            MinimalSelectionTile(
                label = stringResource(R.string.request_quality_profile),
                selectedText =
                    uiState.selectedProfile?.name
                        ?: uiState.selectedRequestProfileName
                        ?: stringResource(R.string.request_default),
                items = uiState.availableProfiles,
                itemText = { it.name },
                onItemSelected = viewModel::selectProfile,
                isLoading = uiState.isLoadingProfiles,
            )
        }
        if (uiState.availableRootFolders.size > 1 || uiState.selectedRootFolder != null) {
            add {
                RootFolderTile(
                    selectedRootFolder = uiState.selectedRootFolder,
                    availableRootFolders = uiState.availableRootFolders,
                    onRootFolderSelected = viewModel::selectRootFolder,
                    isLoading = uiState.isLoadingProfiles,
                )
            }
        }
    }
}

@Composable
private fun TvFulfilmentFact(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
