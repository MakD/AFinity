package com.makd.afinity.ui.requests

import com.makd.afinity.data.models.jellyseerr.JellyseerrUser
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.Permissions
import com.makd.afinity.data.models.jellyseerr.PublicSettings
import com.makd.afinity.data.models.jellyseerr.QuotaStatus
import com.makd.afinity.data.models.jellyseerr.hasPermission

internal fun JellyseerrUser?.canRequest(mediaType: MediaType): Boolean {
    if (this == null) return true
    return hasPermission(Permissions.REQUEST) ||
        hasPermission(
            if (mediaType == MediaType.MOVIE) Permissions.REQUEST_MOVIE else Permissions.REQUEST_TV,
        )
}

internal fun JellyseerrUser?.canRequest4k(
    mediaType: MediaType?,
    settings: PublicSettings?,
): Boolean {
    if (this == null || settings == null) return false
    val enabledOnServer =
        if (mediaType == MediaType.MOVIE) settings.movie4kEnabled else settings.series4kEnabled
    return enabledOnServer &&
        (hasPermission(Permissions.REQUEST_4K) ||
            (mediaType == MediaType.MOVIE && hasPermission(Permissions.REQUEST_4K_MOVIE)) ||
            (mediaType == MediaType.TV && hasPermission(Permissions.REQUEST_4K_TV)))
}

internal fun isAlreadyRequested(mediaType: MediaType, existingStatus: MediaStatus?): Boolean =
    existingStatus != null &&
        existingStatus != MediaStatus.UNKNOWN &&
        existingStatus != MediaStatus.DELETED &&
        (mediaType == MediaType.MOVIE ||
            existingStatus == MediaStatus.AVAILABLE ||
            existingStatus == MediaStatus.PROCESSING)

internal fun isOverQuota(
    mediaType: MediaType,
    quota: QuotaStatus?,
    selectedSeasonCount: Int,
): Boolean {
    if (quota == null || !quota.hasLimit()) return false
    val remaining = quota.remaining ?: 0
    return when (mediaType) {
        MediaType.MOVIE -> remaining <= 0
        MediaType.TV -> selectedSeasonCount > remaining
    }
}
