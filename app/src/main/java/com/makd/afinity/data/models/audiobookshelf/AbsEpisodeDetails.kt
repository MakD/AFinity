package com.makd.afinity.data.models.audiobookshelf

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

private val PUB_DATE_FORMAT = DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ssxx", Locale.US)

data class AbsEpisodeDetails(
    val title: String = "",
    val subtitle: String = "",
    val season: String = "",
    val episode: String = "",
    val type: AbsEpisodeType = AbsEpisodeType.FULL,
    val publishedAt: LocalDateTime? = null,
)

fun PodcastEpisode.toDetails(zone: ZoneId = ZoneId.systemDefault()): AbsEpisodeDetails =
    AbsEpisodeDetails(
        title = title,
        subtitle = subtitle.orEmpty(),
        season = season.orEmpty(),
        episode = episode.orEmpty(),
        type = AbsEpisodeType.of(episodeType),
        publishedAt =
            publishedAt?.let {
                LocalDateTime.ofInstant(Instant.ofEpochMilli(it), zone)
                    .truncatedTo(ChronoUnit.MINUTES)
            },
    )

fun AbsEpisodeDetails.changesFrom(
    original: AbsEpisodeDetails,
    newDescription: String?,
    zone: ZoneId = ZoneId.systemDefault(),
): JsonObject = buildJsonObject {
    fun putText(key: String, value: (AbsEpisodeDetails) -> String) {
        val before = value(original)
        val after = value(this@changesFrom)
        if (after != before && after.trim() != before) put(key, after.trim())
    }

    putText("title") { it.title }
    putText("subtitle") { it.subtitle }
    putText("season") { it.season }
    putText("episode") { it.episode }
    if (type != original.type) put("episodeType", type.key)
    if (publishedAt != null && publishedAt != original.publishedAt) {
        val moment = publishedAt.atZone(zone)
        put("pubDate", moment.format(PUB_DATE_FORMAT))
        put("publishedAt", moment.toInstant().toEpochMilli())
    }
    if (newDescription != null) put("description", newDescription)
}

enum class AbsEpisodeField {
    TITLE,
    SUBTITLE,
    DESCRIPTION,
    SEASON,
    EPISODE,
    TYPE,
    PUBLISHED,
}

data class AbsEpisodeMatch(
    val episode: AbsFeedEpisode,
    val fields: List<AbsEpisodeField>,
    val linksToFeed: Boolean,
    val changes: JsonObject,
) {
    val hasChanges: Boolean
        get() = changes.isNotEmpty()
}

fun PodcastEpisode.matchWith(found: AbsFeedEpisode): AbsEpisodeMatch {
    val fields = mutableListOf<AbsEpisodeField>()

    fun JsonObjectBuilder.replace(
        field: AbsEpisodeField,
        key: String,
        current: String?,
        new: String,
    ) {
        if (new.isBlank() || new == current.orEmpty()) return
        put(key, new)
        fields += field
    }

    val linksToFeed = found.enclosure != enclosure
    val changes = buildJsonObject {
        replace(AbsEpisodeField.TITLE, "title", title, found.title)
        replace(AbsEpisodeField.SUBTITLE, "subtitle", subtitle, found.subtitle)
        replace(AbsEpisodeField.DESCRIPTION, "description", description, found.description)
        replace(AbsEpisodeField.SEASON, "season", season, found.season)
        replace(AbsEpisodeField.EPISODE, "episode", episode, found.episode)
        if (AbsEpisodeType.of(found.type) != AbsEpisodeType.of(episodeType)) {
            replace(AbsEpisodeField.TYPE, "episodeType", episodeType, found.type)
        }
        if (found.publishedAt != null && found.publishedAt != publishedAt) {
            if (found.pubDate.isNotEmpty()) put("pubDate", found.pubDate)
            put("publishedAt", found.publishedAt)
            fields += AbsEpisodeField.PUBLISHED
        }
        if (linksToFeed) {
            putJsonObject("enclosure") {
                put("url", found.enclosure.url)
                put("type", found.enclosure.type)
                put("length", found.enclosure.length)
            }
        }
    }
    return AbsEpisodeMatch(found, fields, linksToFeed, changes)
}
