package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AbsEpisodeDownload(
    @SerialName("id") val id: String,
    @SerialName("episodeDisplayTitle") val title: String? = null,
    @SerialName("url") val url: String? = null,
    @SerialName("libraryItemId") val libraryItemId: String? = null,
    @SerialName("libraryId") val libraryId: String? = null,
    @SerialName("failed") val hasFailed: Boolean = false,
    @SerialName("podcastTitle") val podcastTitle: String? = null,
    @SerialName("season") val season: String? = null,
    @SerialName("episode") val episode: String? = null,
    @SerialName("publishedAt") val publishedAt: Long? = null,
    @SerialName("guid") val guid: String? = null,
)

@Serializable
data class AbsEpisodeDownloadsResponse(
    @SerialName("currentDownload") val currentDownload: AbsEpisodeDownload? = null,
    @SerialName("queue") val queue: List<AbsEpisodeDownload> = emptyList(),
)

sealed interface AbsEpisodeDownloadEvent {
    data class Queued(val download: AbsEpisodeDownload) : AbsEpisodeDownloadEvent

    data class Started(val download: AbsEpisodeDownload) : AbsEpisodeDownloadEvent

    data class Finished(val download: AbsEpisodeDownload) : AbsEpisodeDownloadEvent

    data class Cleared(val libraryItemId: String) : AbsEpisodeDownloadEvent
}

data class AbsEpisodeDownloads(
    val running: AbsEpisodeDownload? = null,
    val waiting: List<AbsEpisodeDownload> = emptyList(),
) {
    val isEmpty: Boolean
        get() = running == null && waiting.isEmpty()

    val all: List<AbsEpisodeDownload>
        get() = listOfNotNull(running) + waiting

    fun ofPodcast(itemId: String): AbsEpisodeDownloads =
        AbsEpisodeDownloads(
            running = running?.takeIf { it.libraryItemId == itemId },
            waiting = waiting.filter { it.libraryItemId == itemId },
        )

    fun after(event: AbsEpisodeDownloadEvent, libraryId: String): AbsEpisodeDownloads =
        when (event) {
            is AbsEpisodeDownloadEvent.Queued ->
                if (
                    event.download.libraryId != libraryId || all.any { it.id == event.download.id }
                ) {
                    this
                } else {
                    copy(waiting = waiting + event.download)
                }
            is AbsEpisodeDownloadEvent.Started ->
                AbsEpisodeDownloads(
                    running = event.download.takeIf { it.libraryId == libraryId },
                    waiting = waiting.without(event.download.id),
                )
            is AbsEpisodeDownloadEvent.Finished ->
                AbsEpisodeDownloads(
                    running = running?.takeIf { it.id != event.download.id },
                    waiting = waiting.without(event.download.id),
                )
            is AbsEpisodeDownloadEvent.Cleared ->
                copy(waiting = waiting.filter { it.libraryItemId != event.libraryItemId })
        }

    private fun List<AbsEpisodeDownload>.without(id: String): List<AbsEpisodeDownload> = filter {
        it.id != id
    }
}

fun AbsEpisodeDownloadsResponse.toDownloads(): AbsEpisodeDownloads =
    AbsEpisodeDownloads(running = currentDownload, waiting = queue)
