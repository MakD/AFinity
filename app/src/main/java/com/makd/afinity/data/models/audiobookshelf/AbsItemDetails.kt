package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val TYPE_SERIAL = "serial"
private const val TYPE_EPISODIC = "episodic"

data class AbsSeriesEntry(val name: String, val sequence: String) {
    val label: String
        get() = if (sequence.isBlank()) name else "$name #$sequence"
}

data class AbsItemDetails(
    val isPodcast: Boolean,
    val title: String = "",
    val subtitle: String = "",
    val authors: List<String> = emptyList(),
    val narrators: List<String> = emptyList(),
    val series: List<AbsSeriesEntry> = emptyList(),
    val publishedYear: String = "",
    val publisher: String = "",
    val language: String = "",
    val asin: String = "",
    val isbn: String = "",
    val podcastAuthor: String = "",
    val feedUrl: String = "",
    val releaseDate: String = "",
    val itunesId: String = "",
    val itunesPage: String = "",
    val isSerial: Boolean = false,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val isExplicit: Boolean = false,
    val isAbridged: Boolean = false,
)

data class AbsEditableItem(
    val id: String,
    val libraryId: String,
    val details: AbsItemDetails,
    val description: String,
    val path: String,
    val durationSeconds: Double,
    val coverPath: String?,
    val imageFiles: List<AbsImageFile>,
    val updatedAt: Long?,
) {
    val hasCover: Boolean
        get() = coverPath != null
}

fun AbsEditableItem.coverUrl(imageBase: String, width: Int): String? =
    if (hasCover && imageBase.isNotEmpty()) itemCoverUrl(imageBase, id, updatedAt, width) else null

fun ItemResponse.toEditableItem(): AbsEditableItem? {
    val metadata = media?.metadata ?: return null
    return AbsEditableItem(
        id = id ?: return null,
        libraryId = libraryId ?: return null,
        description = metadata.description.orEmpty(),
        path = relPath.orEmpty(),
        durationSeconds = media.duration ?: 0.0,
        coverPath = media.coverPath?.ifBlank { null },
        imageFiles = libraryFiles.orEmpty().imageFiles(),
        updatedAt = updatedAt,
        details =
            AbsItemDetails(
                isPodcast = mediaType.equals(ABS_MEDIA_TYPE_PODCAST, ignoreCase = true),
                title = metadata.title.orEmpty(),
                subtitle = metadata.subtitle.orEmpty(),
                authors = metadata.authors.orEmpty().map { it.name },
                narrators = metadata.narrators.orEmpty(),
                series =
                    metadata.series.orEmpty().map { series ->
                        AbsSeriesEntry(series.name, series.sequence.orEmpty())
                    },
                publishedYear = metadata.publishedYear.orEmpty(),
                publisher = metadata.publisher.orEmpty(),
                language = metadata.language.orEmpty(),
                asin = metadata.asin.orEmpty(),
                isbn = metadata.isbn.orEmpty(),
                podcastAuthor = metadata.author.orEmpty(),
                feedUrl = metadata.feedUrl.orEmpty(),
                releaseDate = metadata.releaseDate.orEmpty(),
                itunesId = metadata.itunesId.orEmpty(),
                itunesPage = metadata.itunesPageUrl.orEmpty(),
                isSerial = metadata.type.equals(TYPE_SERIAL, ignoreCase = true),
                genres = metadata.genres.orEmpty(),
                tags = media.tags.orEmpty(),
                isExplicit = metadata.explicit == true,
                isAbridged = metadata.abridged == true,
            ),
    )
}

fun AbsItemDetails.changesFrom(original: AbsItemDetails, newDescription: String?): JsonObject {
    val metadata = buildJsonObject {
        fun putText(key: String, value: (AbsItemDetails) -> String) {
            val before = value(original)
            val after = value(this@changesFrom)
            if (after != before && after.trim() != before) put(key, after.trim())
        }

        putText("title") { it.title }
        putText("language") { it.language }
        if (isPodcast) {
            putText("author") { it.podcastAuthor }
            putText("feedUrl") { it.feedUrl }
            putText("releaseDate") { it.releaseDate }
            putText("itunesId") { it.itunesId }
            putText("itunesPageUrl") { it.itunesPage }
            if (isSerial != original.isSerial) {
                put("type", if (isSerial) TYPE_SERIAL else TYPE_EPISODIC)
            }
        } else {
            putText("subtitle") { it.subtitle }
            putText("publishedYear") { it.publishedYear }
            putText("publisher") { it.publisher }
            putText("asin") { it.asin }
            putText("isbn") { it.isbn }
            if (authors != original.authors) put("authors", authors.toAuthorArray())
            if (narrators != original.narrators) put("narrators", narrators.toJsonArray())
            if (series != original.series) put("series", series.toSeriesArray())
            if (isAbridged != original.isAbridged) put("abridged", isAbridged)
        }
        if (genres != original.genres) put("genres", genres.toJsonArray())
        if (isExplicit != original.isExplicit) put("explicit", isExplicit)
        if (newDescription != null) put("description", newDescription)
    }
    return buildJsonObject {
        if (metadata.isNotEmpty()) put("metadata", metadata)
        if (tags != original.tags) put("tags", tags.toJsonArray())
    }
}

private fun List<String>.toJsonArray(): JsonArray = JsonArray(map(::JsonPrimitive))

private fun List<String>.toAuthorArray(): JsonArray =
    JsonArray(map { name -> buildJsonObject { put("name", name) } })

private fun List<AbsSeriesEntry>.toSeriesArray(): JsonArray =
    JsonArray(
        map { entry ->
            buildJsonObject {
                put("name", entry.name)
                put("sequence", entry.sequence.trim().takeIf { it.isNotEmpty() })
            }
        },
    )
