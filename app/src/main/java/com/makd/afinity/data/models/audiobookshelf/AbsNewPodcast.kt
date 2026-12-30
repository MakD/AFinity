package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

private const val TYPE_EPISODIC = "episodic"
private const val TYPE_SERIAL = "serial"
private const val GENRE_SEPARATOR = ','
private val EXPLICIT_VALUES = setOf("yes", "true", "explicit")

data class AbsPodcastResult(
    val itunesId: String,
    val artistId: String,
    val title: String,
    val author: String,
    val description: String,
    val releaseDate: String,
    val genres: List<String>,
    val coverUrl: String,
    val episodeCount: Int?,
    val feedUrl: String,
    val pageUrl: String,
    val language: String,
    val isExplicit: Boolean,
)

data class AbsNewPodcast(
    val title: String = "",
    val author: String = "",
    val description: String = "",
    val releaseDate: String = "",
    val genres: List<String> = emptyList(),
    val feedUrl: String = "",
    val imageUrl: String = "",
    val itunesPage: String = "",
    val itunesId: String = "",
    val itunesArtistId: String = "",
    val language: String = "",
    val isExplicit: Boolean = false,
    val isSerial: Boolean = false,
    val downloadsEpisodes: Boolean = false,
)

fun JsonElement.toPodcastResults(): List<AbsPodcastResult> =
    (this as? JsonArray)
        .orEmpty()
        .filterIsInstance<JsonObject>()
        .map { result ->
            AbsPodcastResult(
                itunesId = result.text("id"),
                artistId = result.text("artistId"),
                title = result.text("title"),
                author = result.text("artistName"),
                description =
                    result.text("descriptionPlain").ifEmpty { result.text("description") },
                releaseDate = result.text("releaseDate"),
                genres = result.names("genres"),
                coverUrl = result.text("cover"),
                episodeCount = result.number("trackCount")?.toInt()?.takeIf { it > 0 },
                feedUrl = result.text("feedUrl"),
                pageUrl = result.text("pageUrl"),
                language = result.text("language"),
                isExplicit = result.text("explicit").isExplicitValue(),
            )
        }
        .filter { it.feedUrl.isNotEmpty() }

fun AbsPodcastFeedPodcast.toNewPodcast(result: AbsPodcastResult?, address: String): AbsNewPodcast =
    AbsNewPodcast(
        title = result?.title.orEmpty().ifEmpty { metadata.text("title") },
        author = result?.author.orEmpty().ifEmpty { metadata.text("author") },
        description = result?.description.orEmpty().ifEmpty { metadata.text("descriptionPlain") },
        releaseDate = result?.releaseDate.orEmpty(),
        genres = result?.genres.orEmpty().ifEmpty { metadata.names("categories") },
        feedUrl =
            result?.feedUrl.orEmpty().ifEmpty { metadata.text("feedUrl") }.ifEmpty { address },
        imageUrl = result?.coverUrl.orEmpty().ifEmpty { metadata.text("image") },
        itunesPage = result?.pageUrl.orEmpty(),
        itunesId = result?.itunesId.orEmpty(),
        itunesArtistId = result?.artistId.orEmpty(),
        language = result?.language.orEmpty().ifEmpty { metadata.text("language") },
        isExplicit = result?.isExplicit == true || metadata.text("explicit").isExplicitValue(),
        isSerial = metadata.text("type").equals(TYPE_SERIAL, ignoreCase = true),
    )

fun AbsNewPodcast.path(folder: Folder): String =
    "${folder.fullPath.trimEnd('/')}/${title.toServerFileName()}"

fun AbsNewPodcast.toRequest(folder: Folder, libraryId: String): JsonObject = buildJsonObject {
    put("path", path(folder))
    put("folderId", folder.id)
    put("libraryId", libraryId)
    putJsonObject("media") {
        putJsonObject("metadata") {
            put("title", title.trim())
            put("author", author.trim())
            put("description", description.trim())
            put("releaseDate", releaseDate)
            putJsonArray("genres") { genres.forEach { add(it) } }
            put("feedUrl", feedUrl)
            put("imageUrl", imageUrl)
            put("itunesPageUrl", itunesPage)
            put("itunesId", itunesId)
            put("itunesArtistId", itunesArtistId)
            put("language", language.trim())
            put("explicit", isExplicit)
            put("type", if (isSerial) TYPE_SERIAL else TYPE_EPISODIC)
        }
        put("autoDownloadEpisodes", downloadsEpisodes)
    }
}

@Serializable
data class AbsPodcastListEntry(
    @SerialName("title") val title: String? = null,
    @SerialName("feedUrl") val feedUrl: String? = null,
)

@Serializable
data class AbsPodcastListResponse(
    @SerialName("feeds") val feeds: List<AbsPodcastListEntry> = emptyList(),
)

@Serializable
data class AbsPodcastTitle(
    @SerialName("title") val title: String? = null,
    @SerialName("itunesId") val itunesId: String? = null,
    @SerialName("libraryItemId") val itemId: String? = null,
)

@Serializable
data class AbsPodcastTitlesResponse(
    @SerialName("podcasts") val podcasts: List<AbsPodcastTitle> = emptyList(),
)

fun List<AbsPodcastTitle>.itemIdOf(result: AbsPodcastResult): String? = firstOrNull { known ->
    (result.itunesId.isNotEmpty() && known.itunesId == result.itunesId) ||
        known.title?.trim()?.lowercase() == result.title.lowercase()
}
    ?.itemId

fun String.isPodcastList(): Boolean =
    contains("<opml", ignoreCase = true) && contains("<outline ", ignoreCase = true)

fun String.isFeedAddress(): Boolean =
    startsWith("http://", ignoreCase = true) || startsWith("https://", ignoreCase = true)

private fun String.isExplicitValue(): Boolean = trim().lowercase() in EXPLICIT_VALUES

private fun JsonObject.text(key: String): String =
    (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

private fun JsonObject.number(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull

private fun JsonObject.names(key: String): List<String> =
    when (val value = this[key]) {
            is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            else -> text(key).split(GENRE_SEPARATOR)
        }
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
