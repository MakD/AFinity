package com.makd.afinity.ui.favorites.chips

import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityImages
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.LibraryFilters
import java.util.UUID
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaTypeChipTest {

    private fun movie(
        name: String,
        rating: Float? = null,
        officialRating: String? = null,
        year: Int? = null,
        played: Boolean = false,
        position: Long = 0L,
        genres: List<String> = emptyList(),
    ) =
        AfinityMovie(
            id = UUID.randomUUID(),
            name = name,
            originalTitle = null,
            overview = "",
            sources = emptyList(),
            played = played,
            favorite = true,
            liked = false,
            canPlay = true,
            canDownload = false,
            runtimeTicks = 0L,
            playbackPositionTicks = position,
            premiereDate = null,
            dateCreated = null,
            people = emptyList(),
            genres = genres,
            communityRating = rating,
            officialRating = officialRating,
            criticRating = null,
            status = "",
            productionYear = year,
            endDate = null,
            trailer = null,
            tagline = null,
            images = AfinityImages(),
            chapters = emptyList(),
            trickplayInfo = null,
            providerIds = null,
            externalUrls = null,
        )

    private fun episode(series: String, season: Int, number: Int) =
        AfinityEpisode(
            id = UUID.randomUUID(),
            name = "$series $season $number",
            originalTitle = null,
            overview = "",
            indexNumber = number,
            indexNumberEnd = null,
            parentIndexNumber = season,
            sources = emptyList(),
            played = false,
            favorite = true,
            liked = false,
            canPlay = true,
            canDownload = false,
            runtimeTicks = 0L,
            playbackPositionTicks = 0L,
            premiereDate = null,
            seriesName = series,
            seriesId = UUID.randomUUID(),
            seriesLogo = null,
            seriesLogoBlurHash = null,
            seasonId = UUID.randomUUID(),
            communityRating = null,
            people = emptyList(),
            images = AfinityImages(),
            chapters = emptyList(),
            trickplayInfo = null,
            providerIds = null,
            externalUrls = null,
        )

    private fun List<AfinityMovie>.namesBy(options: MediaTypeOptions) =
        arrangedBy(options).map { it.name }

    @Test
    fun sortsTitlesIgnoringCase() {
        val movies = listOf(movie("beta"), movie("Alpha"), movie("Gamma"))

        assertEquals(
            listOf("Alpha", "beta", "Gamma"),
            movies.namesBy(MediaTypeOptions(MediaTypeSort.TITLE)),
        )
        assertEquals(
            listOf("Gamma", "beta", "Alpha"),
            movies.namesBy(MediaTypeOptions(MediaTypeSort.TITLE, descending = true)),
        )
    }

    @Test
    fun keepsMissingValuesLastInBothDirections() {
        val movies = listOf(movie("None"), movie("Low", rating = 5f), movie("High", rating = 9f))

        assertEquals(
            listOf("Low", "High", "None"),
            movies.namesBy(MediaTypeOptions(MediaTypeSort.COMMUNITY_RATING)),
        )
        assertEquals(
            listOf("High", "Low", "None"),
            movies.namesBy(MediaTypeOptions(MediaTypeSort.COMMUNITY_RATING, descending = true)),
        )
    }

    @Test
    fun fallsBackToTheYearForReleaseDates() {
        val movies = listOf(movie("New", year = 2020), movie("Old", year = 1990))

        assertEquals(
            listOf("Old", "New"),
            movies.namesBy(MediaTypeOptions(MediaTypeSort.RELEASE_DATE)),
        )
    }

    @Test
    fun sortsEpisodesBySeriesSeasonAndNumber() {
        val episodes = listOf(episode("B", 1, 1), episode("A", 2, 1), episode("A", 1, 10))

        assertEquals(
            listOf("A 1 10", "A 2 1", "B 1 1"),
            episodes.arrangedBy(MediaTypeOptions(MediaTypeSort.SERIES)).map { it.name },
        )
    }

    @Test
    fun ordersParentalRatingsByAge() {
        assertEquals(0, parentalAge("G"))
        assertEquals(10, parentalAge("TV-PG"))
        assertEquals(13, parentalAge("PG-13"))
        assertEquals(16, parentalAge("IN-U/A 16+"))
        assertEquals(16, parentalAge("UA16+"))
        assertEquals(17, parentalAge("TV-MA"))
        assertEquals(18, parentalAge("IN-A"))
        assertNull(parentalAge("NR"))
        assertNull(parentalAge(null))
    }

    @Test
    fun filtersByStatusAndGenre() {
        val movies =
            listOf(
                movie("Seen", played = true, genres = listOf("Drama")),
                movie("Started", position = 10L, genres = listOf("Comedy")),
                movie("Unseen", genres = listOf("Drama")),
            )
        fun names(filters: LibraryFilters) = movies.namesBy(MediaTypeOptions(filters = filters))

        assertEquals(listOf("Seen"), names(LibraryFilters(played = true)))
        assertEquals(listOf("Started", "Unseen"), names(LibraryFilters(unplayed = true)))
        assertEquals(listOf("Started"), names(LibraryFilters(resumable = true)))
        assertEquals(listOf("Seen", "Unseen"), names(LibraryFilters(genres = setOf("Drama"))))
        assertEquals(listOf("Comedy", "Drama"), movies.genreNames())
    }

    @Test
    fun fallsBackWhenTheRememberedTypeIsGone() {
        val saved = SavedMediaTypeChips(selected = MediaTypeChip.ALBUMS)
        val types = listOf(MediaTypeChip.MOVIES, MediaTypeChip.SHOWS)

        assertEquals(MediaTypeChip.MOVIES, saved.selectedIn(types))
        assertEquals(MediaTypeChip.ALBUMS, saved.selectedIn(types + MediaTypeChip.ALBUMS))
        assertNull(saved.selectedIn(emptyList()))
    }

    @Test
    fun startsWithTheFirstSortOfTheType() {
        val saved = SavedMediaTypeChips()

        assertEquals(
            MediaTypeSort.SERIES,
            saved.optionsFor(MediaTypeChip.EPISODES, emptyList()).sort,
        )
        assertEquals(
            MediaTypeSort.CHANNEL_NUMBER,
            saved.optionsFor(MediaTypeChip.CHANNELS, emptyList()).sort,
        )
    }

    @Test
    fun ignoresGenresThatNoFavoriteHas() {
        val options = MediaTypeOptions(filters = LibraryFilters(genres = setOf("Drama", "War")))
        val saved = SavedMediaTypeChips(options = mapOf(MediaTypeChip.MOVIES to options))

        assertEquals(
            setOf("Drama"),
            saved.optionsFor(MediaTypeChip.MOVIES, listOf("Drama")).filters.genres,
        )
    }

    @Test
    fun survivesSavingAndLoading() {
        val saved =
            SavedMediaTypeChips(
                selected = MediaTypeChip.SHOWS,
                options =
                    mapOf(
                        MediaTypeChip.SHOWS to
                            MediaTypeOptions(
                                sort = MediaTypeSort.RUNTIME,
                                descending = true,
                                filters = LibraryFilters(unplayed = true),
                            ),
                    ),
            )
        val stored = Json.encodeToString(SavedMediaTypeChips.serializer(), saved)

        assertEquals(saved, Json.decodeFromString(SavedMediaTypeChips.serializer(), stored))
    }
}
