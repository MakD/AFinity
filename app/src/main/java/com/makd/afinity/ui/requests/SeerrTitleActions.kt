package com.makd.afinity.ui.requests

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.data.models.jellyseerr.LaneDownload
import com.makd.afinity.data.models.jellyseerr.MediaDetails
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.laneDownload

internal enum class SeerrMainAction {
    OPEN_IN_LIBRARY,
    BLOCKED,
    WAITING,
    REQUEST,
}

internal class SeerrTitleActions(
    val main: SeerrMainAction,
    val status: MediaStatus,
    val jellyfinId: String?,
    val jellyfinId4k: String?,
    val jellyfinType: String,
    val canRequest: Boolean,
    val canRequest4k: Boolean,
    val canUseWatchlist: Boolean,
    val mainDownload: LaneDownload?,
    val extraDownload: LaneDownload?,
    val openRequest: (is4k: Boolean) -> Unit,
)

@Composable
internal fun seerrTitleActions(
    details: MediaDetails,
    mediaType: MediaType,
    tmdbId: Int,
    requestDialogViewModel: SeerrRequestDialogViewModel,
    downloadUi: SeerrDownloadUi,
): SeerrTitleActions {
    val publicSettings by requestDialogViewModel.publicSettings.collectAsStateWithLifecycle()
    val currentUser by requestDialogViewModel.currentUser.collectAsStateWithLifecycle()
    val mediaInfo = details.mediaInfo
    val status = MediaStatus.fromValue(mediaInfo?.status ?: MediaStatus.UNKNOWN.value)
    val status4k = MediaStatus.fromValue(mediaInfo?.status4k ?: MediaStatus.UNKNOWN.value)
    val jellyfinId = mediaInfo?.getJellyfinItemId()
    val isMovie = mediaType == MediaType.MOVIE

    val main =
        when {
            status == MediaStatus.AVAILABLE && jellyfinId != null -> SeerrMainAction.OPEN_IN_LIBRARY
            status == MediaStatus.BLOCKLISTED -> SeerrMainAction.BLOCKED
            isMovie &&
                (status == MediaStatus.PENDING ||
                    status == MediaStatus.PROCESSING ||
                    status == MediaStatus.AVAILABLE) -> SeerrMainAction.WAITING
            else -> SeerrMainAction.REQUEST
        }
    val is4kLaneOpen =
        if (isMovie) mediaInfo?.canRequestLane(is4k = true) ?: true
        else status4k != MediaStatus.AVAILABLE && status4k != MediaStatus.BLOCKLISTED

    val now = System.currentTimeMillis()
    val hdDownload = if (isMovie) downloadUi.downloads.laneDownload(false, null, now) else null
    val uhdDownload = if (isMovie) downloadUi.downloads.laneDownload(true, null, now) else null
    val mainDownload = if (main == SeerrMainAction.WAITING) hdDownload ?: uhdDownload else null

    return SeerrTitleActions(
        main = main,
        status = status,
        jellyfinId = jellyfinId,
        jellyfinId4k =
            mediaInfo?.getJellyfinItemId(is4k = true)?.takeIf { id ->
                status4k == MediaStatus.AVAILABLE &&
                    !(status == MediaStatus.AVAILABLE && id == jellyfinId)
            },
        jellyfinType = if (isMovie) "Movie" else "Series",
        canRequest = currentUser.canRequest(mediaType),
        canRequest4k =
            status != MediaStatus.BLOCKLISTED &&
                is4kLaneOpen &&
                currentUser.canRequest4k(mediaType, publicSettings),
        canUseWatchlist = status != MediaStatus.BLOCKLISTED && currentUser?.isPlexUser() != true,
        mainDownload = mainDownload,
        extraDownload = uhdDownload?.takeIf { mainDownload?.is4k != true },
        openRequest = { is4k ->
            requestDialogViewModel.showRequestDialog(
                tmdbId = tmdbId,
                mediaType = mediaType,
                title = details.title ?: details.name ?: "",
                posterUrl = details.getPosterUrl(),
                availableSeasons = 0,
                existingStatus = status,
                existingStatus4k = status4k,
                is4k = is4k,
                knownDetails = details,
            )
        },
    )
}
