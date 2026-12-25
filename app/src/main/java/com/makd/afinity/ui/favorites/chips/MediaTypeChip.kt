package com.makd.afinity.ui.favorites.chips

import androidx.annotation.StringRes
import com.makd.afinity.R
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityPersonDetail
import com.makd.afinity.data.models.media.AfinityPhoto
import com.makd.afinity.data.models.media.AfinityPhotoAlbum
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.data.models.music.AfinityAlbum
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.data.models.music.AfinityPlaylist
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.ui.favorites.FavoritesCategory
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.serialization.Serializable

enum class MediaTypeSort(@param:StringRes val labelRes: Int) {
    TITLE(R.string.sort_option_title),
    SERIES(R.string.sort_option_series),
    ARTIST(R.string.music_sort_field_artist),
    CHANNEL_NUMBER(R.string.livetv_sort_channel_number),
    COMMUNITY_RATING(R.string.sort_option_imdb),
    CRITIC_RATING(R.string.sort_option_critic_rating),
    DATE_ADDED(R.string.sort_option_date_added),
    RELEASE_DATE(R.string.sort_option_release_date),
    PARENTAL_RATING(R.string.sort_option_parental),
    PLAY_COUNT(R.string.sort_option_play_count),
    RUNTIME(R.string.sort_option_runtime),
}

enum class MediaTypeChip(
    @param:StringRes val labelRes: Int,
    val sorts: List<MediaTypeSort>,
    val favoritesCategory: FavoritesCategory? = null,
    val hasFilters: Boolean = false,
    val hasGenres: Boolean = false,
) {
    BOXSETS(
        labelRes = R.string.section_boxset,
        sorts =
            listOf(
                MediaTypeSort.TITLE,
                MediaTypeSort.COMMUNITY_RATING,
                MediaTypeSort.RELEASE_DATE,
            ),
        favoritesCategory = FavoritesCategory.BOXSETS,
    ),
    MOVIES(
        labelRes = R.string.section_movies,
        sorts =
            listOf(
                MediaTypeSort.TITLE,
                MediaTypeSort.COMMUNITY_RATING,
                MediaTypeSort.CRITIC_RATING,
                MediaTypeSort.DATE_ADDED,
                MediaTypeSort.RELEASE_DATE,
                MediaTypeSort.PARENTAL_RATING,
                MediaTypeSort.RUNTIME,
            ),
        favoritesCategory = FavoritesCategory.MOVIES,
        hasFilters = true,
        hasGenres = true,
    ),
    SHOWS(
        labelRes = R.string.section_tv_shows,
        sorts =
            listOf(
                MediaTypeSort.TITLE,
                MediaTypeSort.COMMUNITY_RATING,
                MediaTypeSort.DATE_ADDED,
                MediaTypeSort.RELEASE_DATE,
                MediaTypeSort.PARENTAL_RATING,
                MediaTypeSort.RUNTIME,
            ),
        favoritesCategory = FavoritesCategory.SHOWS,
        hasFilters = true,
        hasGenres = true,
    ),
    SEASONS(
        labelRes = R.string.section_seasons,
        sorts = listOf(MediaTypeSort.SERIES, MediaTypeSort.RELEASE_DATE),
        favoritesCategory = FavoritesCategory.SEASONS,
    ),
    EPISODES(
        labelRes = R.string.section_episodes,
        sorts =
            listOf(
                MediaTypeSort.SERIES,
                MediaTypeSort.COMMUNITY_RATING,
                MediaTypeSort.RELEASE_DATE,
                MediaTypeSort.RUNTIME,
            ),
        favoritesCategory = FavoritesCategory.EPISODES,
        hasFilters = true,
    ),
    BOOKS(
        labelRes = R.string.section_books,
        sorts = listOf(MediaTypeSort.TITLE, MediaTypeSort.RELEASE_DATE),
        favoritesCategory = FavoritesCategory.BOOKS,
    ),
    AUDIOBOOKS(
        labelRes = R.string.section_audiobooks,
        sorts =
            listOf(
                MediaTypeSort.TITLE,
                MediaTypeSort.DATE_ADDED,
                MediaTypeSort.RELEASE_DATE,
                MediaTypeSort.RUNTIME,
            ),
        favoritesCategory = FavoritesCategory.AUDIOBOOKS,
    ),
    VIDEOS(
        labelRes = R.string.section_videos,
        sorts = listOf(MediaTypeSort.TITLE, MediaTypeSort.RELEASE_DATE, MediaTypeSort.RUNTIME),
        favoritesCategory = FavoritesCategory.VIDEOS,
    ),
    PHOTOS(
        labelRes = R.string.section_photos,
        sorts = listOf(MediaTypeSort.TITLE, MediaTypeSort.DATE_ADDED),
        favoritesCategory = FavoritesCategory.PHOTOS,
    ),
    CHANNELS(
        labelRes = R.string.section_tv_channels,
        sorts = listOf(MediaTypeSort.CHANNEL_NUMBER, MediaTypeSort.TITLE),
        favoritesCategory = FavoritesCategory.CHANNELS,
    ),
    PEOPLE(
        labelRes = R.string.section_people,
        sorts = listOf(MediaTypeSort.TITLE),
        favoritesCategory = FavoritesCategory.PEOPLE,
    ),
    ALBUMS(
        labelRes = R.string.section_albums,
        sorts =
            listOf(
                MediaTypeSort.TITLE,
                MediaTypeSort.ARTIST,
                MediaTypeSort.RELEASE_DATE,
                MediaTypeSort.PLAY_COUNT,
                MediaTypeSort.RUNTIME,
            ),
        favoritesCategory = FavoritesCategory.ALBUMS,
    ),
    ARTISTS(
        labelRes = R.string.section_artists,
        sorts = listOf(MediaTypeSort.TITLE),
        favoritesCategory = FavoritesCategory.ARTISTS,
    ),
    TRACKS(
        labelRes = R.string.section_songs,
        sorts =
            listOf(
                MediaTypeSort.TITLE,
                MediaTypeSort.ARTIST,
                MediaTypeSort.RELEASE_DATE,
                MediaTypeSort.PLAY_COUNT,
                MediaTypeSort.RUNTIME,
            ),
        favoritesCategory = FavoritesCategory.TRACKS,
    ),
    PLAYLISTS(
        labelRes = R.string.section_playlists,
        sorts = listOf(MediaTypeSort.TITLE),
        favoritesCategory = FavoritesCategory.PLAYLISTS,
    ),
    NOT_IN_LIBRARY(
        labelRes = R.string.section_seerr_watchlist_not_in_library,
        sorts = emptyList(),
    ),
}

@Serializable
data class MediaTypeOptions(
    val sort: MediaTypeSort = MediaTypeSort.TITLE,
    val descending: Boolean = false,
    val filters: LibraryFilters = LibraryFilters(),
)

@Serializable
data class SavedMediaTypeChips(
    val selected: MediaTypeChip? = null,
    val options: Map<MediaTypeChip, MediaTypeOptions> = emptyMap(),
) {
    fun selectedIn(types: List<MediaTypeChip>): MediaTypeChip? =
        selected?.takeIf { it in types } ?: types.firstOrNull()

    fun optionsFor(type: MediaTypeChip, genres: List<String>): MediaTypeOptions {
        val saved = options[type] ?: MediaTypeOptions(sort = type.defaultSort)
        return saved.copy(
            sort = saved.sort.takeIf { it in type.sorts } ?: type.defaultSort,
            filters = saved.filters.copy(genres = saved.filters.genres intersect genres.toSet()),
        )
    }
}

private val MediaTypeChip.defaultSort: MediaTypeSort
    get() = sorts.firstOrNull() ?: MediaTypeSort.TITLE

internal fun List<Any>.genreNames(): List<String> = flatMap {
    genresOf(it)
}
    .distinct()
    .sortedWith(String.CASE_INSENSITIVE_ORDER)

internal fun <T : Any> List<T>.arrangedBy(options: MediaTypeOptions): List<T> {
    val shown = if (options.filters.isEmpty) this else filter { it.matches(options.filters) }
    return shown.sortedWith(options.sort.comparator(options.descending))
}

private fun Any.matches(filters: LibraryFilters): Boolean {
    val item = this as? AfinityItem ?: return true
    return (!filters.played || item.played) &&
        (!filters.unplayed || !item.played) &&
        (!filters.resumable || item.isResumable()) &&
        (filters.genres.isEmpty() || genresOf(item).any { it in filters.genres })
}

private fun AfinityItem.isResumable(): Boolean {
    if (playbackPositionTicks > 0) return true
    if (this !is AfinityShow || played) return false
    val unplayed = unplayedItemCount ?: return false
    val total = episodeCount ?: return false
    return unplayed in 1 until total
}

private fun MediaTypeSort.comparator(descending: Boolean): Comparator<Any> =
    when (this) {
        MediaTypeSort.TITLE -> if (descending) ByTitle.reversed() else ByTitle
        MediaTypeSort.SERIES -> if (descending) BySeries.reversed() else BySeries
        MediaTypeSort.ARTIST ->
            byKey(String.CASE_INSENSITIVE_ORDER, descending) { artistOf(it)?.ifBlank { null } }
        MediaTypeSort.CHANNEL_NUMBER ->
            byKey(naturalOrder<Double>(), descending) {
                (it as? AfinityChannel)?.channelNumber?.toDoubleOrNull()
            }
        MediaTypeSort.COMMUNITY_RATING ->
            byKey(naturalOrder<Float>(), descending) { communityRatingOf(it) }
        MediaTypeSort.CRITIC_RATING ->
            byKey(naturalOrder<Float>(), descending) { (it as? AfinityMovie)?.criticRating }
        MediaTypeSort.DATE_ADDED ->
            byKey(naturalOrder<LocalDateTime>(), descending) { dateAddedOf(it) }
        MediaTypeSort.RELEASE_DATE ->
            byKey(naturalOrder<LocalDate>(), descending) { releaseDateOf(it) }
        MediaTypeSort.PARENTAL_RATING ->
            byKey(naturalOrder<Int>(), descending) { parentalAge(officialRatingOf(it)) }
        MediaTypeSort.PLAY_COUNT -> byKey(naturalOrder<Int>(), descending) { playCountOf(it) }
        MediaTypeSort.RUNTIME ->
            byKey(naturalOrder<Long>(), descending) { runtimeOf(it).takeIf { ticks -> ticks > 0 } }
    }

private fun <K : Any> byKey(
    order: Comparator<K>,
    descending: Boolean,
    key: (Any) -> K?,
): Comparator<Any> {
    val missingLast: Comparator<K?> = nullsLast(if (descending) order.reversed() else order)
    return Comparator<Any> { a, b -> missingLast.compare(key(a), key(b)) }.then(ByTitle)
}

private val ByTitle: Comparator<Any> = Comparator { a, b ->
    titleOf(a).compareTo(titleOf(b), ignoreCase = true)
}

private val BySeries: Comparator<Any> =
    Comparator<Any> { a, b -> seriesOf(a).compareTo(seriesOf(b), ignoreCase = true) }
        .thenBy { seasonNumberOf(it) }
        .thenBy { (it as? AfinityEpisode)?.indexNumber ?: 0 }

private fun titleOf(item: Any): String =
    when (item) {
        is AfinityItem -> item.name
        is AfinityPersonDetail -> item.name
        is AfinityAlbum -> item.name
        is AfinityArtist -> item.name
        is AfinityTrack -> item.name
        is AfinityPlaylist -> item.name
        else -> ""
    }

private fun seriesOf(item: Any): String =
    when (item) {
        is AfinityEpisode -> item.seriesName
        is AfinitySeason -> item.seriesName
        else -> titleOf(item)
    }

private fun seasonNumberOf(item: Any): Int =
    when (item) {
        is AfinityEpisode -> item.parentIndexNumber
        is AfinitySeason -> item.indexNumber
        else -> 0
    }

private fun artistOf(item: Any): String? =
    when (item) {
        is AfinityAlbum -> item.artist ?: item.artists.firstOrNull()
        is AfinityTrack -> item.artist ?: item.artists.firstOrNull()
        else -> null
    }

private fun communityRatingOf(item: Any): Float? =
    when (item) {
        is AfinityMovie -> item.communityRating
        is AfinityShow -> item.communityRating
        is AfinityEpisode -> item.communityRating
        is AfinityBoxSet -> item.communityRating
        else -> null
    }

private fun dateAddedOf(item: Any): LocalDateTime? =
    when (item) {
        is AfinityMovie -> item.dateCreated
        is AfinityShow -> item.dateCreated
        is AfinityAudiobook -> item.dateCreated
        is AfinityPhoto -> item.dateCreated
        is AfinityPhotoAlbum -> item.dateCreated
        else -> null
    }

private fun releaseDateOf(item: Any): LocalDate? =
    when (item) {
        is AfinityMovie -> releaseDate(item.premiereDate, item.productionYear)
        is AfinityShow -> releaseDate(item.premiereDate, item.productionYear)
        is AfinitySeason -> releaseDate(item.premiereDate, item.productionYear)
        is AfinityEpisode -> releaseDate(item.premiereDate, null)
        is AfinityBoxSet -> releaseDate(null, item.productionYear)
        is AfinityBook -> releaseDate(item.premiereDate, item.productionYear)
        is AfinityAudiobook -> releaseDate(item.premiereDate, item.productionYear)
        is AfinityVideo -> releaseDate(item.premiereDate, item.productionYear)
        is AfinityMusicVideo -> releaseDate(item.premiereDate, item.productionYear)
        is AfinityAlbum -> releaseDate(null, item.productionYear)
        is AfinityTrack -> releaseDate(null, item.productionYear)
        else -> null
    }

private fun releaseDate(premiereDate: LocalDateTime?, year: Int?): LocalDate? =
    premiereDate?.toLocalDate() ?: year?.let { LocalDate.of(it, 1, 1) }

private fun officialRatingOf(item: Any): String? =
    when (item) {
        is AfinityMovie -> item.officialRating
        is AfinityShow -> item.officialRating
        else -> null
    }

private fun playCountOf(item: Any): Int =
    when (item) {
        is AfinityAlbum -> item.playCount
        is AfinityTrack -> item.playCount
        else -> null
    } ?: 0

private fun runtimeOf(item: Any): Long =
    when (item) {
        is AfinityItem -> item.runtimeTicks
        is AfinityAlbum -> item.runtimeTicks
        is AfinityTrack -> item.runtimeTicks
        else -> 0L
    }

private fun genresOf(item: Any): List<String> =
    when (item) {
        is AfinityMovie -> item.genres
        is AfinityShow -> item.genres
        else -> emptyList()
    }

internal fun parentalAge(rating: String?): Int? {
    val name = rating?.trim()?.uppercase()?.ifEmpty { null } ?: return null
    return RatingAges[name]
        ?: LastNumber.findAll(name).lastOrNull()?.value?.toIntOrNull()
        ?: RatingAges[name.replace(CountryPrefix, "")]
}

private val LastNumber = Regex("\\d+")
private val CountryPrefix = Regex("^[A-Z]{2}-")

private val RatingAges =
    mapOf(
        "APPROVED" to 0,
        "G" to 0,
        "TV-G" to 0,
        "TV-Y" to 0,
        "U" to 0,
        "PG" to 10,
        "TV-PG" to 10,
        "UA" to 12,
        "U/A" to 12,
        "M" to 15,
        "R" to 17,
        "TV-MA" to 17,
        "A" to 18,
        "X" to 18,
        "XXX" to 18,
    )
