package com.makd.afinity.ui.requests

import androidx.compose.runtime.Composable
import com.makd.afinity.data.models.jellyseerr.JellyseerrUser
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.RequestStatus
import com.makd.afinity.ui.components.RequestConfirmationDialog
import com.makd.afinity.ui.tv.requests.TvManageRequestDialog
import com.makd.afinity.ui.utils.LocalIsTelevision

@Composable
internal fun ManageRequestDialog(
    uiState: RequestsUiState,
    currentUser: JellyseerrUser?,
    viewModel: RequestsViewModel,
) {
    val request = uiState.selectedRequest ?: return
    val canToggle4k = currentUser.canRequest4k(request.getMediaType(), uiState.publicSettings)

    if (LocalIsTelevision.current) {
        TvManageRequestDialog(
            request = request,
            uiState = uiState,
            can4k = canToggle4k,
            viewModel = viewModel,
        )
        return
    }

    val details = uiState.selectedRequestDetails
    RequestConfirmationDialog(
        isManagementMode = true,
        requestStatus = RequestStatus.fromValue(request.status),
        mediaTitle = details?.title ?: details?.name ?: request.media.getDisplayTitle(),
        mediaPosterUrl = details?.getPosterUrl() ?: request.media.getPosterUrl(),
        mediaBackdropUrl = details?.getBackdropUrl() ?: request.media.getBackdropUrl(),
        mediaOverview = details?.overview,
        mediaTagline = details?.tagline,
        mediaType = request.getMediaType() ?: MediaType.MOVIE,
        releaseDate = details?.releaseDate ?: details?.firstAirDate ?: request.media.releaseDate,
        runtime = details?.runtime,
        voteAverage = details?.voteAverage,
        certification = details?.getCertification(),
        originalLanguage = details?.originalLanguage,
        director = details?.getDirector(),
        genres = details?.getGenreNames() ?: emptyList(),
        ratingsCombined = details?.ratingsCombined,
        selectedSeasons = request.seasons?.map { it.seasonNumber } ?: emptyList(),
        onSeasonsChange = {},
        is4k = uiState.is4kRequested,
        onIs4kChange = { viewModel.setIs4kRequested(it) },
        can4k = canToggle4k,
        manageRootFolder = request.rootFolder,
        manageServerName = uiState.selectedRequestServerName,
        manageProfileName = uiState.selectedRequestProfileName,
        isLoading = uiState.isManagingRequest,
        onUpdate = { viewModel.updateRequest(request.id) },
        onApprove = { viewModel.approveRequest(request.id) },
        onRetry = { viewModel.retryRequest(request.id) },
        onDecline = { viewModel.declineRequest(request.id) },
        onDelete = { viewModel.deleteRequest(request.id) },
        onDismiss = { viewModel.dismissManagementDialog() },
        onConfirm = {},
        availableServers = uiState.availableServers,
        selectedServer = uiState.selectedServer,
        onServerSelected = { viewModel.selectServer(it) },
        availableProfiles = uiState.availableProfiles,
        selectedProfile = uiState.selectedProfile,
        onProfileSelected = { viewModel.selectProfile(it) },
        selectedRootFolder = uiState.selectedRootFolder,
        isLoadingServers = uiState.isLoadingServers,
        isLoadingProfiles = uiState.isLoadingProfiles,
        availableRootFolders = uiState.availableRootFolders,
        onRootFolderSelected = { viewModel.selectRootFolder(it) },
        errorMessage = uiState.requestDialogError,
    )
}

internal val RequestsUiState.isManagingRequest: Boolean
    get() = isLoadingDetails || isProcessingRequest || isDeletingRequest
