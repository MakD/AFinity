package com.makd.afinity.data.models.audiobookshelf

enum class AbsDetailField {
    COVER,
    TITLE,
    SUBTITLE,
    AUTHORS,
    PODCAST_AUTHOR,
    NARRATORS,
    SERIES,
    DESCRIPTION,
    YEAR,
    PUBLISHER,
    GENRES,
    TAGS,
    LANGUAGE,
    ASIN,
    ISBN,
    ITUNES_ID,
    FEED,
    ITUNES_PAGE,
    RELEASE_DATE,
    EXPLICIT,
    ABRIDGED,
}

fun AbsItemDetails.text(field: AbsDetailField): String? =
    when (field) {
        AbsDetailField.TITLE -> title
        AbsDetailField.SUBTITLE -> subtitle
        AbsDetailField.PODCAST_AUTHOR -> podcastAuthor
        AbsDetailField.YEAR -> publishedYear
        AbsDetailField.PUBLISHER -> publisher
        AbsDetailField.LANGUAGE -> language
        AbsDetailField.ASIN -> asin
        AbsDetailField.ISBN -> isbn
        AbsDetailField.ITUNES_ID -> itunesId
        AbsDetailField.FEED -> feedUrl
        AbsDetailField.ITUNES_PAGE -> itunesPage
        AbsDetailField.RELEASE_DATE -> releaseDate
        else -> null
    }

fun AbsItemDetails.withText(field: AbsDetailField, value: String): AbsItemDetails =
    when (field) {
        AbsDetailField.TITLE -> copy(title = value)
        AbsDetailField.SUBTITLE -> copy(subtitle = value)
        AbsDetailField.PODCAST_AUTHOR -> copy(podcastAuthor = value)
        AbsDetailField.YEAR -> copy(publishedYear = value)
        AbsDetailField.PUBLISHER -> copy(publisher = value)
        AbsDetailField.LANGUAGE -> copy(language = value)
        AbsDetailField.ASIN -> copy(asin = value)
        AbsDetailField.ISBN -> copy(isbn = value)
        AbsDetailField.ITUNES_ID -> copy(itunesId = value)
        AbsDetailField.FEED -> copy(feedUrl = value)
        AbsDetailField.ITUNES_PAGE -> copy(itunesPage = value)
        AbsDetailField.RELEASE_DATE -> copy(releaseDate = value)
        else -> this
    }

fun AbsItemDetails.names(field: AbsDetailField): List<String>? =
    when (field) {
        AbsDetailField.AUTHORS -> authors
        AbsDetailField.NARRATORS -> narrators
        AbsDetailField.GENRES -> genres
        AbsDetailField.TAGS -> tags
        else -> null
    }

fun AbsItemDetails.withNames(field: AbsDetailField, names: List<String>): AbsItemDetails =
    when (field) {
        AbsDetailField.AUTHORS -> copy(authors = names)
        AbsDetailField.NARRATORS -> copy(narrators = names)
        AbsDetailField.GENRES -> copy(genres = names)
        AbsDetailField.TAGS -> copy(tags = names)
        else -> this
    }

fun AbsItemDetails.withFieldsFrom(
    other: AbsItemDetails,
    fields: Collection<AbsDetailField>,
): AbsItemDetails =
    fields.fold(this) { details, field ->
        val text = other.text(field)
        val names = other.names(field)
        when {
            text != null -> details.withText(field, text)
            names != null -> details.withNames(field, names)
            field == AbsDetailField.SERIES -> details.copy(series = other.series)
            field == AbsDetailField.EXPLICIT -> details.copy(isExplicit = other.isExplicit)
            field == AbsDetailField.ABRIDGED -> details.copy(isAbridged = other.isAbridged)
            else -> details
        }
    }

fun AbsItemDetails.hasValue(field: AbsDetailField): Boolean =
    !text(field).isNullOrEmpty() ||
        !names(field).isNullOrEmpty() ||
        (field == AbsDetailField.SERIES && series.isNotEmpty())

fun AbsItemDetails.hasSameValue(field: AbsDetailField, other: AbsItemDetails): Boolean {
    val text = text(field)
    return when {
        text != null -> text.trim() == other.text(field)?.trim()
        field == AbsDetailField.AUTHORS -> authors.comparable() == other.authors.comparable()
        field == AbsDetailField.SERIES ->
            series.map { it.comparable() }.toSet() == other.series.map { it.comparable() }.toSet()
        field == AbsDetailField.EXPLICIT -> isExplicit == other.isExplicit
        field == AbsDetailField.ABRIDGED -> isAbridged == other.isAbridged
        else -> names(field)?.toSet() == other.names(field)?.toSet()
    }
}

private fun List<String>.comparable(): Set<String> = map { it.trim().lowercase() }.toSet()

private fun AbsSeriesEntry.comparable(): AbsSeriesEntry =
    AbsSeriesEntry(name.trim().lowercase(), sequence.trim())
