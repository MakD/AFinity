package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

private const val TYPE_FULL = "full"
private const val TYPE_TRAILER = "trailer"
private const val TYPE_BONUS = "bonus"
private const val KEPT_QUERY_PREFIX = "id="
private const val MAX_DOWNLOAD_REQUEST_BYTES = 9.99 * 1024 * 1024

enum class AbsEpisodeType(val key: String) {
    FULL(TYPE_FULL),
    TRAILER(TYPE_TRAILER),
    BONUS(TYPE_BONUS);

    companion object {
        fun of(key: String?): AbsEpisodeType =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: FULL
    }
}

@Serializable data class AbsPodcastFeedRequest(@SerialName("rssFeed") val rssFeed: String)

@Serializable
data class AbsPodcastFeedResponse(
    @SerialName("podcast") val podcast: AbsPodcastFeedPodcast = AbsPodcastFeedPodcast(),
)

@Serializable
data class AbsPodcastFeedPodcast(
    @SerialName("metadata") val metadata: JsonObject = JsonObject(emptyMap()),
    @SerialName("episodes") val episodes: List<JsonObject> = emptyList(),
)

@Serializable
data class AbsNewEpisodesResponse(
    @SerialName("episodes") val episodes: List<JsonObject> = emptyList(),
)

@Serializable
data class AbsEpisodeSearchResponse(
    @SerialName("episodes") val episodes: List<AbsEpisodeSearchHit> = emptyList(),
)

@Serializable data class AbsEpisodeSearchHit(@SerialName("episode") val episode: JsonObject? = null)

@Serializable
data class AbsMatchEpisodesResponse(
    @SerialName("numEpisodesUpdated") val updated: Int = 0,
)

@Serializable
data class AbsEpisodeReference(
    @SerialName("libraryItemId") val libraryItemId: String,
    @SerialName("episodeId") val episodeId: String,
)

@Serializable
data class AbsDeleteEpisodesRequest(
    @SerialName("episodes") val episodes: List<AbsEpisodeReference>,
)

data class AbsFeedEpisode(
    val source: JsonObject,
    val title: String,
    val subtitle: String,
    val description: String,
    val season: String,
    val episode: String,
    val type: String,
    val pubDate: String,
    val publishedAt: Long?,
    val durationSeconds: Double?,
    val guid: String,
    val enclosure: Enclosure,
) {
    val cleanAddress: String = cleanEpisodeAddress(enclosure.url)

    val numberedTitle: String
        get() {
            val plainTitle = title.trimStart('#')
            val startsWithNumber =
                plainTitle.startsWith(episode) &&
                    plainTitle.getOrNull(episode.length)?.isDigit() != true
            return if (episode.isEmpty() || startsWithNumber) title else "$episode. $title"
        }

    val sizeBytes: Long?
        get() = enclosure.length?.trim()?.toDoubleOrNull()?.toLong()?.takeIf { it > 0 }

    fun matchesSearch(text: String): Boolean =
        text.isEmpty() ||
            title.contains(text, ignoreCase = true) ||
            subtitle.contains(text, ignoreCase = true)
}

enum class AbsFeedEpisodeState {
    MISSING,
    WAITING,
    ON_SERVER,
}

class AbsKnownEpisodes(episodes: List<PodcastEpisode>, downloads: List<AbsEpisodeDownload>) {
    private val storedGuids = episodes.mapNotNullTo(HashSet()) { it.guid?.ifEmpty { null } }
    private val storedAddresses =
        episodes.flatMapTo(HashSet()) { episode ->
            listOfNotNull(episode.enclosure?.url, episode.audioFile?.metadata?.path)
                .filter { it.isNotEmpty() }
                .map(::cleanEpisodeAddress)
        }
    private val waitingGuids = downloads.mapNotNullTo(HashSet()) { it.guid?.ifEmpty { null } }
    private val waitingAddresses =
        downloads.mapNotNullTo(HashSet()) { download ->
            download.url?.ifEmpty { null }?.let(::cleanEpisodeAddress)
        }

    fun stateOf(episode: AbsFeedEpisode): AbsFeedEpisodeState {
        val isStored =
            (episode.guid.isNotEmpty() && episode.guid in storedGuids) ||
                episode.cleanAddress in storedAddresses
        val isWaiting =
            if (episode.guid.isNotEmpty()) episode.guid in waitingGuids
            else episode.cleanAddress in waitingAddresses
        return when {
            isStored -> AbsFeedEpisodeState.ON_SERVER
            isWaiting -> AbsFeedEpisodeState.WAITING
            else -> AbsFeedEpisodeState.MISSING
        }
    }
}

fun cleanEpisodeAddress(address: String): String {
    val withoutFragment = address.replace(" ", "%20").substringBefore('#')
    val base = withoutFragment.substringBefore('?')
    val kept =
        withoutFragment.substringAfter('?', missingDelimiterValue = "").split('&').filter {
            it.startsWith(KEPT_QUERY_PREFIX)
        }
    return if (kept.isEmpty()) base else "$base?${kept.joinToString("&")}"
}

fun JsonObject.toFeedEpisode(): AbsFeedEpisode? {
    val enclosure = this["enclosure"] as? JsonObject ?: return null
    val address =
        enclosure["url"].asText().trim().ifEmpty {
            return null
        }
    return AbsFeedEpisode(
        source = this,
        title = this["title"].asText().trim(),
        subtitle = this["subtitle"].asText().trim(),
        description = this["description"].asText(),
        season = this["season"].asText().trim(),
        episode = this["episode"].asText().trim(),
        type = this["episodeType"].asText().trim(),
        pubDate = this["pubDate"].asText().trim(),
        publishedAt = this["publishedAt"].asNumber()?.toLong()?.takeIf { it != 0L },
        durationSeconds = this["durationSeconds"].asNumber()?.takeIf { it > 0 },
        guid = this["guid"].asText(),
        enclosure =
            Enclosure(
                url = address,
                type = enclosure["type"].asText().ifEmpty { null },
                length = enclosure["length"].asText().ifEmpty { null },
            ),
    )
}

fun List<AbsFeedEpisode>.toDownloadRequest(): JsonArray = JsonArray(map { it.source })

fun JsonArray.isTooLargeToSend(): Boolean =
    toString().encodeToByteArray().size > MAX_DOWNLOAD_REQUEST_BYTES

private fun JsonElement?.asText(): String = (this as? JsonPrimitive)?.contentOrNull.orEmpty()

private fun JsonElement?.asNumber(): Double? = (this as? JsonPrimitive)?.doubleOrNull
