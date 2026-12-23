package com.makd.afinity.data.repository.curated

import com.makd.afinity.data.models.curated.CuratedListEntry
import com.makd.afinity.data.models.curated.CuratedListFormat
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber

object CuratedListParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(format: CuratedListFormat, rawJson: String): List<CuratedListEntry>? =
        try {
            when (format) {
                CuratedListFormat.MDBLIST -> parseMdbList(rawJson)
                CuratedListFormat.CINEMETA -> parseCinemeta(rawJson)
            }
        } catch (e: IllegalArgumentException) {
            Timber.w(e, "Failed to parse $format list")
            null
        }

    fun encode(entries: List<CuratedListEntry>): String = json.encodeToString(entries)

    fun decode(raw: String): List<CuratedListEntry>? =
        try {
            json.decodeFromString<List<CuratedListEntry>>(raw).takeIf { it.isNotEmpty() }
        } catch (e: IllegalArgumentException) {
            Timber.w(e, "Failed to read stored list")
            null
        }

    private fun parseMdbList(rawJson: String): List<CuratedListEntry> =
        json
            .decodeFromString<List<MdbListItem>>(rawJson)
            .sortedBy { it.rank ?: Int.MAX_VALUE }
            .map { item ->
                CuratedListEntry(
                    title = item.title.orEmpty(),
                    year = item.releaseYear?.takeIf { it > 0 },
                    isSeries = item.mediaType == MDBLIST_SHOW,
                    imdbId = item.imdbId.toImdbId(),
                    tmdbId = item.id?.takeIf { it > 0 },
                )
            }
            .cleaned()

    private fun parseCinemeta(rawJson: String): List<CuratedListEntry> =
        json
            .decodeFromString<CinemetaCatalog>(rawJson)
            .metas
            .map { meta ->
                CuratedListEntry(
                    title = meta.name.orEmpty(),
                    isSeries = meta.type == CINEMETA_SERIES,
                    imdbId = meta.id?.takeIf { it.trim().startsWith("tt", true) }.toImdbId(),
                )
            }
            .cleaned()

    private fun List<CuratedListEntry>.cleaned(): List<CuratedListEntry> = filter {
        it.imdbId != null || it.tmdbId != null
    }
        .distinctBy { it.imdbId ?: tmdbKey(it.tmdbId, it.isSeries) }

    private fun String?.toImdbId(): String? =
        this?.takeIf { it.isNotBlank() }?.let(::normalizeImdbId)

    fun normalizeImdbId(raw: String): String {
        val trimmed = raw.trim().lowercase()
        return if (trimmed.startsWith("tt")) trimmed else "tt$trimmed"
    }

    fun tmdbKey(tmdbId: Int?, isSeries: Boolean): String? = tmdbId?.let {
        if (isSeries) "tv:$it" else "movie:$it"
    }

    private const val MDBLIST_SHOW = "show"
    private const val CINEMETA_SERIES = "series"
}

@Serializable
private data class MdbListItem(
    val id: Int? = null,
    val rank: Int? = null,
    val title: String? = null,
    @SerialName("imdb_id") val imdbId: String? = null,
    @SerialName("mediatype") val mediaType: String? = null,
    @SerialName("release_year") val releaseYear: Int? = null,
)

@Serializable private data class CinemetaCatalog(val metas: List<CinemetaMeta> = emptyList())

@Serializable
private data class CinemetaMeta(
    val id: String? = null,
    val name: String? = null,
    val type: String? = null,
)
