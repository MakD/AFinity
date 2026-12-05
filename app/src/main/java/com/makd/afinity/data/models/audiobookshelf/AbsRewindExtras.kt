package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class AbsRewindExtras(
    val coverIds: List<String> = emptyList(),
    val days: Map<String, JsonElement>? = null,
    val items: List<AbsRewindItemFacts> = emptyList(),
)

@Serializable
data class AbsRewindItemFacts(
    val id: String,
    val authors: List<String> = emptyList(),
    val narrators: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
)

fun LibraryItem.toRewindFacts(): AbsRewindItemFacts {
    val metadata = media.metadata
    fun names(values: List<String?>, joined: String?): List<String> =
        (values + joined.orEmpty().split(","))
            .mapNotNull { it?.trim()?.takeIf { name -> name.isNotEmpty() } }
            .distinctBy { it.lowercase() }
    return AbsRewindItemFacts(
        id = id,
        authors = names(metadata.authors.orEmpty().map { it.name }, metadata.authorName),
        narrators = names(metadata.narrators.orEmpty(), metadata.narratorName),
        genres = metadata.genres.orEmpty(),
    )
}
