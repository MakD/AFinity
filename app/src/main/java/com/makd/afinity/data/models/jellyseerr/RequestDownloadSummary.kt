package com.makd.afinity.data.models.jellyseerr

import java.time.Instant
import kotlin.math.ceil

enum class SeerrDownloadState {
    DOWNLOADING,
    QUEUED,
    PAUSED,
    STALLED,
    IMPORTING,
}

data class RequestDownloadSummary(
    val state: SeerrDownloadState,
    val progress: Float,
    val minutesLeft: Int?,
    val seasons: List<Int>,
)

data class SeerrMediaKey(val mediaType: String, val tmdbId: Int)

data class MediaDownloads(val hd: List<DownloadingItem>, val uhd: List<DownloadingItem>) {
    val isEmpty: Boolean
        get() = hd.isEmpty() && uhd.isEmpty()

    fun lane(is4k: Boolean): List<DownloadingItem> = if (is4k) uhd else hd
}

data class LaneDownload(val summary: RequestDownloadSummary, val is4k: Boolean)

fun MediaDownloads?.laneDownload(
    is4k: Boolean,
    seasons: List<Int>?,
    nowMillis: Long,
): LaneDownload? {
    val items = this?.lane(is4k).orEmpty()
    return summarizeDownloads(items, seasons, nowMillis)?.let { LaneDownload(it, is4k) }
}

fun MediaDownloads?.preferredLaneDownload(seasons: List<Int>?, nowMillis: Long): LaneDownload? =
    laneDownload(is4k = false, seasons, nowMillis) ?: laneDownload(is4k = true, seasons, nowMillis)

fun MediaInfo.seerrMediaKey(): SeerrMediaKey? = tmdbId?.let {
    SeerrMediaKey(mediaType.lowercase(), it)
}

private val STALLED_STATUSES = setOf("warning", "failed", "downloadclientunavailable")
private val QUEUED_STATUSES = setOf("queued", "delay")
private const val MS_PER_MINUTE = 60_000.0

fun summarizeDownloads(
    items: List<DownloadingItem>,
    seasons: List<Int>?,
    nowMillis: Long,
): RequestDownloadSummary? {
    val scoped =
        if (seasons.isNullOrEmpty()) items
        else items.filter { item -> item.episode?.seasonNumber?.let { it in seasons } == true }
    if (scoped.isEmpty()) return null

    val unique =
        scoped
            .withIndex()
            .distinctBy { (index, item) -> item.downloadId?.ifBlank { null } ?: index }
            .map { it.value }

    val total = unique.sumOf { it.size.coerceAtLeast(0.0) }
    val left = unique.sumOf { it.sizeLeft.coerceIn(0.0, it.size.coerceAtLeast(0.0)) }
    val progress = if (total > 0.0) ((total - left) / total).toFloat().coerceIn(0f, 1f) else 0f

    val statuses = unique.map { it.status.orEmpty().lowercase() }
    val state =
        when {
            statuses.any { it in STALLED_STATUSES } -> SeerrDownloadState.STALLED
            statuses.any { it == "downloading" } -> SeerrDownloadState.DOWNLOADING
            statuses.any { it == "paused" } -> SeerrDownloadState.PAUSED
            statuses.any { it in QUEUED_STATUSES } -> SeerrDownloadState.QUEUED
            statuses.all { it == "completed" } -> SeerrDownloadState.IMPORTING
            progress > 0f -> SeerrDownloadState.DOWNLOADING
            else -> SeerrDownloadState.QUEUED
        }

    val etas = unique.map { item ->
        item.estimatedCompletionTime?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        }
    }
    val latestEta = if (etas.any { it == null }) null else etas.filterNotNull().maxOrNull()
    val minutesLeft = latestEta?.let {
        ceil((it - nowMillis) / MS_PER_MINUTE).toInt().coerceAtLeast(1)
    }

    val episodeSeasons = unique.mapNotNull { it.episode?.seasonNumber }.distinct().sorted()

    return RequestDownloadSummary(
        state = state,
        progress = if (state == SeerrDownloadState.IMPORTING) 1f else progress,
        minutesLeft = minutesLeft,
        seasons = episodeSeasons,
    )
}
