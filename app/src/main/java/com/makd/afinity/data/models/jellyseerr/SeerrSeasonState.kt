package com.makd.afinity.data.models.jellyseerr

enum class SeerrSeasonStatus {
    AVAILABLE,
    PARTIAL,
    PROCESSING,
    PENDING,
    REQUESTABLE,
    BLOCKED,
}

data class SeerrSeasonEntry(
    val seasonNumber: Int,
    val name: String?,
    val episodeCount: Int?,
    val posterPath: String?,
    val airDate: String?,
    val status: SeerrSeasonStatus,
    val download: LaneDownload?,
)

fun seerrSeasonEntries(
    details: MediaDetails,
    downloads: MediaDownloads?,
    includeSpecials: Boolean,
    nowMillis: Long,
): List<SeerrSeasonEntry> {
    val mediaInfo = details.mediaInfo
    val blocked = mediaInfo?.status == MediaStatus.BLOCKLISTED.value
    val seasonStatus =
        mediaInfo
            ?.seasons
            .orEmpty()
            .mapNotNull { season ->
                season.seasonNumber?.let { it to season.status }
            }
            .toMap()
    val hdRequests = mediaInfo?.requests.orEmpty().filter { !it.is4k }

    fun requestedWith(number: Int, status: RequestStatus): Boolean = hdRequests.any { request ->
        request.status == status.value &&
            request.seasons.orEmpty().any { it.seasonNumber == number }
    }

    return details.requestableSeasonNumbers(includeSpecials).map { number ->
        val season = details.seasons?.firstOrNull { it.seasonNumber == number }
        val status =
            when {
                blocked -> SeerrSeasonStatus.BLOCKED
                seasonStatus[number] == MediaStatus.AVAILABLE.value -> SeerrSeasonStatus.AVAILABLE
                seasonStatus[number] == MediaStatus.PARTIALLY_AVAILABLE.value ->
                    SeerrSeasonStatus.PARTIAL
                seasonStatus[number] == MediaStatus.PROCESSING.value -> SeerrSeasonStatus.PROCESSING
                requestedWith(number, RequestStatus.APPROVED) -> SeerrSeasonStatus.PROCESSING
                requestedWith(number, RequestStatus.PENDING) -> SeerrSeasonStatus.PENDING
                else -> SeerrSeasonStatus.REQUESTABLE
            }
        SeerrSeasonEntry(
            seasonNumber = number,
            name = season?.name,
            episodeCount = season?.episodeCount,
            posterPath = season?.posterPath,
            airDate = season?.airDate,
            status = status,
            download = downloads.preferredLaneDownload(listOf(number), nowMillis),
        )
    }
}

fun seerrMissingSeasons(
    details: MediaDetails,
    ownedSeasons: Set<Int>,
    canRequest: Boolean,
): List<SeerrSeasonEntry> =
    seerrSeasonEntries(
            details = details,
            downloads = null,
            includeSpecials = false,
            nowMillis = System.currentTimeMillis(),
        )
        .filter { season ->
            season.seasonNumber !in ownedSeasons &&
                when (season.status) {
                    SeerrSeasonStatus.PENDING,
                    SeerrSeasonStatus.PROCESSING -> true
                    SeerrSeasonStatus.REQUESTABLE -> canRequest
                    SeerrSeasonStatus.AVAILABLE,
                    SeerrSeasonStatus.PARTIAL,
                    SeerrSeasonStatus.BLOCKED -> false
                }
        }
