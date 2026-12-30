package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsDetailField
import com.makd.afinity.data.models.audiobookshelf.AbsSeriesEntry
import com.makd.afinity.data.models.audiobookshelf.FilterDataResponse

private const val NAME_SEPARATOR = ';'

@get:StringRes
internal val AbsDetailField.titleRes: Int
    get() =
        when (this) {
            AbsDetailField.COVER -> R.string.cd_abs_cover
            AbsDetailField.TITLE -> R.string.admin_field_title
            AbsDetailField.SUBTITLE -> R.string.abs_edit_subtitle
            AbsDetailField.AUTHORS -> R.string.abs_filter_authors
            AbsDetailField.PODCAST_AUTHOR -> R.string.abs_author_label
            AbsDetailField.NARRATORS -> R.string.abs_filter_narrators
            AbsDetailField.SERIES -> R.string.abs_tab_series
            AbsDetailField.DESCRIPTION -> R.string.abs_edit_description
            AbsDetailField.YEAR -> R.string.admin_field_year
            AbsDetailField.PUBLISHER -> R.string.abs_publisher
            AbsDetailField.GENRES -> R.string.admin_section_genres
            AbsDetailField.TAGS -> R.string.admin_section_tags
            AbsDetailField.LANGUAGE -> R.string.media_info_label_language
            AbsDetailField.ASIN -> R.string.abs_edit_asin
            AbsDetailField.ISBN -> R.string.abs_edit_isbn
            AbsDetailField.ITUNES_ID -> R.string.abs_edit_itunes_id
            AbsDetailField.FEED -> R.string.abs_edit_feed
            AbsDetailField.ITUNES_PAGE -> R.string.abs_match_itunes_page
            AbsDetailField.RELEASE_DATE -> R.string.admin_field_release_date
            AbsDetailField.EXPLICIT -> R.string.abs_filter_explicit
            AbsDetailField.ABRIDGED -> R.string.abs_filter_abridged
        }

internal val FilterDataResponse.seriesNames: List<String>
    get() = series.map { it.name }

internal fun FilterDataResponse.knownNames(field: AbsDetailField): List<String> =
    when (field) {
        AbsDetailField.AUTHORS -> authors.map { it.name }
        AbsDetailField.NARRATORS -> narrators
        AbsDetailField.GENRES -> genres
        AbsDetailField.TAGS -> tags
        else -> emptyList()
    }

internal fun List<String>.withTypedNames(text: String, known: List<String>): List<String> =
    text
        .split(NAME_SEPARATOR)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { known.spellingOf(it) }
        .fold(this) { names, name ->
            if (names.any { it.equals(name, ignoreCase = true) }) names else names + name
        }

internal fun List<AbsSeriesEntry>.hasSeries(name: String): Boolean = any {
    it.name.equals(name.trim(), ignoreCase = true)
}

internal fun List<AbsSeriesEntry>.withSeries(
    name: String,
    number: String,
    known: List<String>,
): List<AbsSeriesEntry> =
    if (hasSeries(name)) this
    else this + AbsSeriesEntry(known.spellingOf(name.trim()), number.trim())

internal fun List<AbsSeriesEntry>.withSeriesNumber(
    index: Int,
    number: String,
): List<AbsSeriesEntry> = mapIndexed { position, entry ->
    if (position == index) entry.copy(sequence = number.trim()) else entry
}

internal fun List<AbsSeriesEntry>.withoutSeries(index: Int): List<AbsSeriesEntry> =
    filterIndexed { position, _ ->
        position != index
    }

private fun List<String>.spellingOf(name: String): String =
    firstOrNull { it == name } ?: firstOrNull { it.equals(name, ignoreCase = true) } ?: name
