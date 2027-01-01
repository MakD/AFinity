package com.makd.afinity.data.models.audiobookshelf

import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

const val ABS_PROVIDER_GOOGLE = "google"
const val ABS_PROVIDER_ITUNES = "itunes"
private const val AUDIBLE_PREFIX = "audible"
private const val NAME_SEPARATOR = ','

val String.isAudibleProvider: Boolean
    get() = startsWith(AUDIBLE_PREFIX)

data class AbsMatchQuery(
    val itemId: String,
    val isPodcast: Boolean,
    val provider: String,
    val title: String,
    val author: String,
)

data class AbsMatchResult(
    val details: AbsItemDetails,
    val description: String,
    val covers: List<String>,
    val durationMinutes: Int?,
    val confidence: Double?,
    val episodeCount: Int?,
    val fields: Set<AbsDetailField>,
)

fun JsonElement.toMatchResults(isPodcast: Boolean): List<AbsMatchResult> =
    (this as? JsonArray)
        .orEmpty()
        .filterIsInstance<JsonObject>()
        .map { if (isPodcast) it.toPodcastMatch() else it.toBookMatch() }
        .filter { it.details.title.isNotEmpty() }

private fun JsonObject.toBookMatch(): AbsMatchResult =
    toMatch(
        AbsItemDetails(
            isPodcast = false,
            title = text("title"),
            subtitle = text("subtitle"),
            authors = names("author"),
            narrators = names("narrator"),
            series = series(),
            publishedYear = text("publishedYear"),
            publisher = text("publisher"),
            language = text("language"),
            asin = text("asin"),
            isbn = text("isbn"),
            genres = names("genres"),
            tags = names("tags"),
            isExplicit = flag("explicit") == true,
            isAbridged = flag("abridged") == true,
        ),
    )

private fun JsonObject.toPodcastMatch(): AbsMatchResult =
    toMatch(
        AbsItemDetails(
            isPodcast = true,
            title = text("title"),
            podcastAuthor = text("artistName").ifEmpty { text("author") },
            language = text("language"),
            feedUrl = text("feedUrl"),
            releaseDate = text("releaseDate"),
            itunesId = text("id"),
            itunesPage = text("pageUrl"),
            genres = names("genres"),
            tags = names("tags"),
            isExplicit = flag("explicit") == true,
        ),
    )

private fun JsonObject.toMatch(details: AbsItemDetails): AbsMatchResult {
    val description = text("description")
    val covers =
        (listOf(this["cover"]) + (this["covers"] as? JsonArray).orEmpty())
            .mapNotNull { it.textOrNull() }
            .distinct()
    return AbsMatchResult(
        details = details,
        description = description,
        covers = covers,
        durationMinutes = number("duration")?.takeIf { it > 0 }?.roundToInt(),
        confidence = number("matchConfidence")?.takeIf { it > 0 },
        episodeCount = number("trackCount")?.roundToInt(),
        fields =
            buildSet {
                if (covers.isNotEmpty()) add(AbsDetailField.COVER)
                if (description.isNotEmpty()) add(AbsDetailField.DESCRIPTION)
                if (flag("explicit") != null) add(AbsDetailField.EXPLICIT)
                if (!details.isPodcast && flag("abridged") != null) add(AbsDetailField.ABRIDGED)
                AbsDetailField.entries.filterTo(this) { details.hasValue(it) }
            },
    )
}

private fun JsonElement?.textOrNull(): String? =
    (this as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

private fun JsonObject.text(key: String): String = this[key].textOrNull().orEmpty()

private fun JsonObject.number(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull

private fun JsonObject.flag(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

private fun JsonObject.names(key: String): List<String> {
    val names =
        when (val value = this[key]) {
            is JsonArray -> value.mapNotNull { it.textOrNull() }
            else -> value.textOrNull().orEmpty().split(NAME_SEPARATOR).map { it.trim() }
        }
    return names.filter { it.isNotEmpty() }.distinct()
}

private fun JsonObject.series(): List<AbsSeriesEntry> =
    (this["series"] as? JsonArray)
        .orEmpty()
        .filterIsInstance<JsonObject>()
        .map { AbsSeriesEntry(it.text("series"), it.text("sequence")) }
        .filter { it.name.isNotEmpty() }
        .distinctBy { it.name.lowercase() }
