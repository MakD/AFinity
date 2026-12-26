package com.makd.afinity.ui.favorites.chips

import androidx.annotation.StringRes
import com.makd.afinity.R
import com.makd.afinity.data.models.common.CollectionType
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.livetv.ChannelType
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
import com.makd.afinity.data.models.media.AfinityUserDataOwner
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.BookLibraryComposition
import com.makd.afinity.data.models.media.LibraryFilterOptions
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.data.models.media.LibraryFormatFilter
import com.makd.afinity.data.models.media.SeriesStatusFilter
import com.makd.afinity.data.models.music.AfinityAlbum
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.data.models.music.AfinityPlaylist
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.ui.favorites.FavoritesCategory
import com.makd.afinity.ui.library.LibraryFilterCapabilities
import com.makd.afinity.ui.library.libraryFilterCapabilities
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.api.MediaType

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

private val NoFilterCapabilities =
    LibraryFilterCapabilities(
        genres = false,
        ratings = false,
        tags = false,
        years = false,
        videoType = false,
        seriesStatus = false,
        features = false,
        languages = false,
        played = false,
        resumable = false,
        favorites = false,
        watchlist = false,
    )

enum class MediaTypeChip(
    @param:StringRes val labelRes: Int,
    val sorts: List<MediaTypeSort>,
    val favoritesCategory: FavoritesCategory? = null,
    val filters: LibraryFilterCapabilities? = null,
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
        filters =
            libraryFilterCapabilities(CollectionType.BoxSets)
                .copy(ratings = true, tags = true, years = true),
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
        filters = libraryFilterCapabilities(CollectionType.Movies),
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
        filters = libraryFilterCapabilities(CollectionType.TvShows),
    ),
    SEASONS(
        labelRes = R.string.section_seasons,
        sorts = listOf(MediaTypeSort.SERIES, MediaTypeSort.RELEASE_DATE),
        favoritesCategory = FavoritesCategory.SEASONS,
        filters =
            libraryFilterCapabilities(CollectionType.Movies).copy(genres = false, ratings = false),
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
        filters = libraryFilterCapabilities(CollectionType.Movies),
    ),
    BOOKS(
        labelRes = R.string.section_books,
        sorts = listOf(MediaTypeSort.TITLE, MediaTypeSort.RELEASE_DATE),
        favoritesCategory = FavoritesCategory.BOOKS,
        filters = libraryFilterCapabilities(CollectionType.Books),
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
        filters =
            libraryFilterCapabilities(
                CollectionType.Books,
                BookLibraryComposition.AUDIOBOOKS,
            ),
    ),
    VIDEOS(
        labelRes = R.string.section_videos,
        sorts = listOf(MediaTypeSort.TITLE, MediaTypeSort.RELEASE_DATE, MediaTypeSort.RUNTIME),
        favoritesCategory = FavoritesCategory.VIDEOS,
        filters = libraryFilterCapabilities(CollectionType.Movies).copy(watchlist = false),
    ),
    PHOTOS(
        labelRes = R.string.section_photos,
        sorts = listOf(MediaTypeSort.TITLE, MediaTypeSort.DATE_ADDED),
        favoritesCategory = FavoritesCategory.PHOTOS,
        filters =
            libraryFilterCapabilities(CollectionType.Photos)
                .copy(played = false, resumable = false),
    ),
    CHANNELS(
        labelRes = R.string.section_tv_channels,
        sorts = listOf(MediaTypeSort.CHANNEL_NUMBER, MediaTypeSort.TITLE),
        favoritesCategory = FavoritesCategory.CHANNELS,
        filters = NoFilterCapabilities.copy(tags = true, channelFormats = true),
    ),
    PEOPLE(
        labelRes = R.string.section_people,
        sorts = listOf(MediaTypeSort.TITLE),
        favoritesCategory = FavoritesCategory.PEOPLE,
        filters = NoFilterCapabilities.copy(roles = true),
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
        filters =
            NoFilterCapabilities.copy(
                played = true,
                genres = true,
                tags = true,
                years = true,
            ),
    ),
    ARTISTS(
        labelRes = R.string.section_artists,
        sorts = listOf(MediaTypeSort.TITLE),
        favoritesCategory = FavoritesCategory.ARTISTS,
        filters = NoFilterCapabilities.copy(genres = true, tags = true),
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
        filters = NoFilterCapabilities.copy(played = true, genres = true, years = true),
    ),
    PLAYLISTS(
        labelRes = R.string.section_playlists,
        sorts = listOf(MediaTypeSort.TITLE),
        favoritesCategory = FavoritesCategory.PLAYLISTS,
        filters = NoFilterCapabilities.copy(genres = true, tags = true, playlistFormats = true),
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

    fun optionsFor(
        type: MediaTypeChip,
        available: LibraryFilterOptions,
        loaded: Set<FactTask>,
    ): MediaTypeOptions {
        val saved = options[type] ?: MediaTypeOptions(sort = type.defaultSort)
        return saved.copy(
            sort = saved.sort.takeIf { it in type.sorts } ?: type.defaultSort,
            filters = saved.filters.limitedTo(type, available, loaded),
        )
    }
}

private val MediaTypeChip.defaultSort: MediaTypeSort
    get() = sorts.firstOrNull() ?: MediaTypeSort.TITLE

private fun LibraryFilters.limitedTo(
    type: MediaTypeChip,
    available: LibraryFilterOptions,
    loaded: Set<FactTask>,
): LibraryFilters {
    val hasDetails = FactTask.Details in loaded
    return copy(
        genres =
            if (hasDetails || !type.asksServerForGenres) {
                genres intersect available.genres.toSet()
            } else {
                genres
            },
        officialRatings =
            if (hasDetails || !type.asksServerForRatings) {
                officialRatings intersect available.officialRatings.toSet()
            } else {
                officialRatings
            },
        years =
            if (hasDetails || !type.asksServerForYears) {
                years intersect available.years.toSet()
            } else {
                years
            },
        seriesStatuses = seriesStatuses intersect available.seriesStatuses,
        formats = formats intersect available.formats,
        tags = if (hasDetails) tags intersect available.tags.toSet() else tags,
        studios = if (hasDetails) studios intersect available.studios.toSet() else studios,
        features =
            features.filterTo(LinkedHashSet()) {
                it in available.features || type.taskFor(it) !in loaded
            },
        videoTypes =
            videoTypes.filterTo(LinkedHashSet()) {
                it in available.videoTypes || type.taskFor(it) !in loaded
            },
        roles =
            roles.filterTo(LinkedHashSet()) {
                it in available.roles || FactTask.Role(it) !in loaded
            },
    )
}

internal fun List<Any>.availableFilters(facts: MediaTypeFacts?): LibraryFilterOptions {
    val items = this
    val ids = itemIds()
    return LibraryFilterOptions(
        genres =
            items
                .flatMap { genresOf(it, facts) }
                .distinct()
                .sortedWith(String.CASE_INSENSITIVE_ORDER),
        tags =
            items
                .flatMap { facts?.of(it)?.tags.orEmpty() }
                .distinct()
                .sortedWith(String.CASE_INSENSITIVE_ORDER),
        officialRatings =
            items
                .mapNotNull { officialRatingOf(it, facts) }
                .distinct()
                .sortedWith(compareBy(nullsLast<Int>()) { parentalAge(it) }),
        years = items.mapNotNull { yearOf(it, facts) }.distinct().sortedDescending(),
        studios =
            items
                .flatMap { facts?.of(it)?.studios.orEmpty() }
                .distinct()
                .sortedWith(String.CASE_INSENSITIVE_ORDER),
        audioLanguages = facts?.audioLanguages.orEmpty(),
        subtitleLanguages = facts?.subtitleLanguages.orEmpty(),
        features = facts?.features.orEmpty().keysMatching(ids),
        videoTypes = facts?.videoTypes.orEmpty().keysMatching(ids),
        roles = facts?.roles.orEmpty().keysMatching(ids),
        seriesStatuses =
            SeriesStatusFilter.entries.filterTo(HashSet()) { status ->
                items.any { statusOf(it, facts).equals(status.serialName, ignoreCase = true) }
            },
        formats = items.mapNotNullTo(HashSet()) { formatOf(it) }.takeIf { it.size > 1 }.orEmpty(),
    )
}

private fun <K> Map<K, Set<UUID>>.keysMatching(ids: Set<UUID>): Set<K> = filterValues { matching ->
    matching.any { it in ids }
}
    .keys

internal fun <T : Any> List<T>.arrangedBy(
    options: MediaTypeOptions,
    facts: MediaTypeFacts? = null,
): List<T> {
    val filters = options.filters
    val shown = if (filters.isEmpty) this else filter { it.matches(filters, facts) }
    return shown.sortedWith(options.sort.comparator(options.descending))
}

private fun Any.matches(filters: LibraryFilters, facts: MediaTypeFacts?): Boolean {
    val item = this
    return (item !is AfinityUserDataOwner || item.matchesStatus(filters)) &&
        (filters.formats.isEmpty() || formatOf(item) in filters.formats) &&
        (filters.genres.isEmpty() || genresOf(item, facts).any { it in filters.genres }) &&
        (filters.officialRatings.isEmpty() ||
            officialRatingOf(item, facts) in filters.officialRatings) &&
        (filters.years.isEmpty() || yearOf(item, facts) in filters.years) &&
        (filters.seriesStatuses.isEmpty() ||
            filters.seriesStatuses.any {
                it.serialName.equals(statusOf(item, facts), ignoreCase = true)
            }) &&
        (!filters.needsServerFacts || facts?.matches(item, filters) == true)
}

private fun AfinityUserDataOwner.matchesStatus(filters: LibraryFilters): Boolean =
    (!filters.played || played) &&
        (!filters.unplayed || !played) &&
        (!filters.resumable || isResumable()) &&
        (!filters.favorites || favorite) &&
        (!filters.watchlist || liked)

private fun AfinityUserDataOwner.isResumable(): Boolean {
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
        is AfinityBoxSet -> item.officialRating
        is AfinityVideo -> item.officialRating
        is AfinityMusicVideo -> item.officialRating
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

private fun officialRatingOf(item: Any, facts: MediaTypeFacts?): String? =
    (officialRatingOf(item) ?: facts?.of(item)?.officialRating)?.ifBlank { null }

private fun genresOf(item: Any, facts: MediaTypeFacts?): List<String> =
    when (item) {
        is AfinityMovie -> item.genres
        is AfinityShow -> item.genres
        is AfinityBoxSet -> item.genres
        is AfinityBook -> item.genres
        is AfinityAudiobook -> item.genres
        is AfinityVideo -> item.genres
        is AfinityMusicVideo -> item.genres
        is AfinityPhoto -> item.genres
        is AfinityAlbum -> item.genres
        is AfinityArtist -> item.genres
        else -> emptyList()
    }.ifEmpty { facts?.of(item)?.genres.orEmpty() }

private fun yearOf(item: Any, facts: MediaTypeFacts?): Int? =
    when (item) {
        is AfinityMovie -> item.productionYear
        is AfinityShow -> item.productionYear
        is AfinitySeason -> item.productionYear
        is AfinityBoxSet -> item.productionYear
        is AfinityBook -> item.productionYear
        is AfinityAudiobook -> item.productionYear
        is AfinityVideo -> item.productionYear
        is AfinityMusicVideo -> item.productionYear
        is AfinityPhoto -> item.productionYear ?: item.dateTaken?.year
        is AfinityAlbum -> item.productionYear
        is AfinityTrack -> item.productionYear
        else -> null
    } ?: facts?.of(item)?.year ?: releaseDateOf(item)?.year

private fun formatOf(item: Any): LibraryFormatFilter? =
    when (item) {
        is AfinityPhoto -> LibraryFormatFilter.PHOTOS
        is AfinityPhotoAlbum -> LibraryFormatFilter.PHOTO_ALBUMS
        is AfinityChannel ->
            when (item.channelType) {
                ChannelType.TV -> LibraryFormatFilter.TV
                ChannelType.RADIO -> LibraryFormatFilter.RADIO
            }
        is AfinityPlaylist ->
            when (item.mediaType) {
                MediaType.AUDIO -> LibraryFormatFilter.MUSIC
                MediaType.VIDEO -> LibraryFormatFilter.VIDEOS
                else -> null
            }
        else -> null
    }

private fun statusOf(item: Any, facts: MediaTypeFacts?): String? {
    if (item !is AfinityShow) return null
    val known = facts?.of(item) ?: return item.status
    return known.status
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
