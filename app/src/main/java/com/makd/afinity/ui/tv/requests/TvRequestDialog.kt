package com.makd.afinity.ui.tv.requests

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.jellyseerr.JellyseerrUser
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.Permissions
import com.makd.afinity.data.models.jellyseerr.PublicSettings
import com.makd.afinity.data.models.jellyseerr.SonarrSeries
import com.makd.afinity.data.models.jellyseerr.hasPermission
import com.makd.afinity.ui.components.AdvancedOptionsToggle
import com.makd.afinity.ui.components.MinimalMultiSelectTile
import com.makd.afinity.ui.components.MinimalSelectionTile
import com.makd.afinity.ui.components.MinimalSwitchTile
import com.makd.afinity.ui.components.QuotaIndicator
import com.makd.afinity.ui.components.RootFolderTile
import com.makd.afinity.ui.components.SeasonSelector
import com.makd.afinity.ui.requests.PendingRequest
import com.makd.afinity.ui.requests.SeerrRequestDialogUiState
import com.makd.afinity.ui.requests.SeerrRequestDialogViewModel
import com.makd.afinity.ui.requests.canRequest4k
import com.makd.afinity.ui.requests.isAlreadyRequested
import com.makd.afinity.ui.requests.isOverQuota
import com.makd.afinity.ui.tv.components.TvButton
import com.makd.afinity.ui.tv.components.TvButtonStyle
import com.makd.afinity.ui.utils.requestFocusWhenReady

@Composable
internal fun TvRequestDialog(viewModel: SeerrRequestDialogViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val publicSettings by viewModel.publicSettings.collectAsStateWithLifecycle()

    val pending = uiState.pendingRequest
    if (uiState.showRequestDialog && pending != null) {
        TvRequestDialogContent(
            pending = pending,
            uiState = uiState,
            currentUser = currentUser,
            publicSettings = publicSettings,
            viewModel = viewModel,
        )
    }
}

@Composable
private fun TvRequestDialogContent(
    pending: PendingRequest,
    uiState: SeerrRequestDialogUiState,
    currentUser: JellyseerrUser?,
    publicSettings: PublicSettings?,
    viewModel: SeerrRequestDialogViewModel,
) {
    val isSeries = pending.mediaType == MediaType.TV
    val existingStatus =
        if (uiState.is4kRequested) pending.existingStatus4k else pending.existingStatus
    val alreadyRequested = isAlreadyRequested(pending.mediaType, existingStatus)
    val quota = uiState.userQuota?.let { if (isSeries) it.tv else it.movie }
    val overQuota = isOverQuota(pending.mediaType, quota, uiState.selectedSeasons.size)
    val canSelectSeasons = publicSettings?.partialRequestsEnabled ?: true
    val canConfirm =
        !alreadyRequested &&
            !overQuota &&
            (!isSeries ||
                (!uiState.isFetchingTvDetails &&
                    (uiState.selectedSeasons.isNotEmpty() || pending.seasonNumbers.isEmpty())))

    val confirmFocus = remember { FocusRequester() }
    val seasonFocus = remember { FocusRequester() }
    var isConfirmFocused by remember { mutableStateOf(false) }
    var hasStarted by remember { mutableStateOf(false) }
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }
    val startsOnSeasons =
        isSeries &&
            canSelectSeasons &&
            !alreadyRequested &&
            uiState.preselectedSeasons == null &&
            pending.seasonNumbers.any { it !in uiState.disabledSeasons }

    LaunchedEffect(uiState.isFetchingTvDetails) {
        if (hasStarted && !isConfirmFocused) return@LaunchedEffect
        val start =
            if (startsOnSeasons && !uiState.isFetchingTvDetails) seasonFocus else confirmFocus
        if (start.requestFocusWhenReady()) hasStarted = true
    }

    TvRequestWindow(
        heading = stringResource(R.string.request_on_seerr_title),
        title = pending.title,
        posterUrl = pending.posterUrl,
        facts = requestFacts(pending.releaseDate, pending.runtime, pending.certification),
        isBusy = uiState.isCreatingRequest,
        onDismiss = viewModel::dismissRequestDialog,
        errorMessage = uiState.requestDialogError,
        buttons = {
            TvButton(
                text =
                    stringResource(
                        when {
                            alreadyRequested -> R.string.request_already_requested
                            overQuota -> R.string.request_quota_exceeded
                            uiState.is4kRequested -> R.string.request_4k_title
                            else -> R.string.request_on_seerr_title
                        },
                    ),
                onClick = { if (canConfirm) viewModel.confirmRequest() },
                modifier =
                    Modifier.onFocusChanged { isConfirmFocused = it.hasFocus }
                        .focusRequester(confirmFocus),
                iconRes = R.drawable.ic_download_arrow,
                style = if (canConfirm) TvButtonStyle.Primary else TvButtonStyle.Muted,
                loading = uiState.isCreatingRequest,
            )
            TvButton(
                text = stringResource(R.string.action_cancel),
                onClick = { if (!uiState.isCreatingRequest) viewModel.dismissRequestDialog() },
            )
        },
    ) {
        if (alreadyRequested) return@TvRequestWindow

        if (quota != null && quota.hasLimit()) {
            QuotaIndicator(
                mediaType = pending.mediaType,
                quota = quota,
                selectedSeasonCount = uiState.selectedSeasons.size,
                overQuota = overQuota,
            )
        }

        if (isSeries) {
            TvRequestSeasons(
                pending = pending,
                uiState = uiState,
                canSelectSeasons = canSelectSeasons,
                onSeasonsChange = viewModel::setSelectedSeasons,
                firstSeasonFocus = seasonFocus,
            )
            if (uiState.tvdbCandidates.isNotEmpty()) {
                MinimalSelectionTile(
                    label = stringResource(R.string.request_series_match),
                    selectedText =
                        uiState.tvdbCandidates
                            .firstOrNull { it.tvdbId == uiState.selectedTvdbId }
                            ?.titleWithYear()
                            ?: stringResource(R.string.request_select_placeholder),
                    items = uiState.tvdbCandidates,
                    itemText = { it.titleWithYear() },
                    onItemSelected = viewModel::selectTvdbCandidate,
                )
            }
        }

        if (currentUser.canRequest4k(pending.mediaType, publicSettings)) {
            val isLocked = uiState.is4kLaneBlocked && !uiState.is4kRequested
            MinimalSwitchTile(
                title = stringResource(R.string.request_4k_title),
                checked = uiState.is4kRequested,
                onCheckedChange = viewModel::setIs4kRequested,
                icon = R.drawable.ic_4k,
                iconSize = 18.dp,
                enabled = !isLocked,
                subtitle =
                    if (isLocked) stringResource(R.string.request_4k_already_requested) else null,
            )
        }

        if (
            currentUser != null &&
                (currentUser.hasPermission(Permissions.REQUEST_ADVANCED) ||
                    currentUser.hasPermission(Permissions.MANAGE_REQUESTS))
        ) {
            AdvancedOptionsToggle(
                expanded = advancedExpanded,
                onToggle = { advancedExpanded = !advancedExpanded },
            )
            if (advancedExpanded) {
                TvTileGrid(tiles = advancedOptionTiles(pending, uiState, viewModel))
            }
        }
    }
}

@Composable
private fun TvRequestSeasons(
    pending: PendingRequest,
    uiState: SeerrRequestDialogUiState,
    canSelectSeasons: Boolean,
    onSeasonsChange: (List<Int>) -> Unit,
    firstSeasonFocus: FocusRequester,
) {
    when {
        uiState.isFetchingTvDetails ->
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        canSelectSeasons ->
            SeasonSelector(
                availableSeasons = pending.availableSeasons,
                selectedSeasons = uiState.selectedSeasons,
                onSeasonsChange = onSeasonsChange,
                disabledSeasons = uiState.disabledSeasons,
                seasonNumbers = pending.seasonNumbers,
                firstSeasonFocus = firstSeasonFocus,
            )
        else ->
            Text(
                text = stringResource(R.string.request_all_seasons_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
    }
}

private fun advancedOptionTiles(
    pending: PendingRequest,
    uiState: SeerrRequestDialogUiState,
    viewModel: SeerrRequestDialogViewModel,
): List<@Composable () -> Unit> = buildList {
    val isSeries = pending.mediaType == MediaType.TV
    add {
        MinimalSelectionTile(
            label =
                stringResource(
                    if (isSeries) R.string.request_sonarr_server
                    else R.string.request_radarr_server,
                ),
            selectedText = uiState.selectedServer?.name ?: stringResource(R.string.request_default),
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
                    uiState.selectedProfile?.name ?: stringResource(R.string.request_default),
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
        if (isSeries && uiState.availableLanguageProfiles.isNotEmpty()) {
            add {
                MinimalSelectionTile(
                    label = stringResource(R.string.request_language_profile),
                    selectedText =
                        uiState.selectedLanguageProfile?.name
                            ?: stringResource(R.string.request_default),
                    items = uiState.availableLanguageProfiles,
                    itemText = { it.name },
                    onItemSelected = viewModel::selectLanguageProfile,
                    isLoading = uiState.isLoadingProfiles,
                )
            }
        }
        if (uiState.availableTags.isNotEmpty()) {
            add {
                MinimalMultiSelectTile(
                    label = stringResource(R.string.request_tags),
                    selectedText =
                        uiState.availableTags
                            .filter { it.id in uiState.selectedTagIds }
                            .joinToString(", ") { it.label }
                            .ifEmpty { stringResource(R.string.request_tags_none) },
                    items = uiState.availableTags,
                    itemText = { it.label },
                    isSelected = { it.id in uiState.selectedTagIds },
                    onItemToggle = { viewModel.toggleTag(it.id) },
                )
            }
        }
    }
    if (uiState.availableUsers.isNotEmpty()) {
        add {
            MinimalSelectionTile(
                label = stringResource(R.string.request_as_label),
                selectedText =
                    uiState.selectedRequestUser?.displayLabel()
                        ?: stringResource(R.string.request_select_placeholder),
                items = uiState.availableUsers,
                itemText = { it.displayLabel() },
                onItemSelected = viewModel::selectRequestUser,
            )
        }
    }
}

private fun SonarrSeries.titleWithYear(): String = year?.let { "$title ($it)" } ?: title
