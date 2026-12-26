package com.makd.afinity.ui.favorites.chips

import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityImages
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityPersonDetail
import com.makd.afinity.data.models.media.LibraryFeature
import com.makd.afinity.data.models.media.LibraryFilterOptions
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.data.models.media.LibraryFormatFilter.MUSIC
import com.makd.afinity.data.models.media.LibraryFormatFilter.VIDEOS
import com.makd.afinity.data.models.media.PersonRoleFilter
import com.makd.afinity.data.models.media.VideoTypeFilter
import com.makd.afinity.data.models.media.groupedIntoBooks
import com.makd.afinity.data.models.music.AfinityPlaylist
import java.util.UUID
import kotlinx.serialization.json.Json
import org.jellyfin.sdk.model.api.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        assertEquals(listOf("Comedy", "Drama"), movies.availableFilters(null).genres)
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
            saved
                .optionsFor(MediaTypeChip.EPISODES, LibraryFilterOptions(), loaded = emptySet())
                .sort,
        )
        assertEquals(
            MediaTypeSort.CHANNEL_NUMBER,
            saved
                .optionsFor(MediaTypeChip.CHANNELS, LibraryFilterOptions(), loaded = emptySet())
                .sort,
        )
    }

    @Test
    fun ignoresGenresThatNoFavoriteHas() {
        val options = MediaTypeOptions(filters = LibraryFilters(genres = setOf("Drama", "War")))
        val saved = SavedMediaTypeChips(options = mapOf(MediaTypeChip.MOVIES to options))

        assertEquals(
            setOf("Drama"),
            saved
                .optionsFor(
                    MediaTypeChip.MOVIES,
                    LibraryFilterOptions(genres = listOf("Drama")),
                    loaded = emptySet(),
                )
                .filters
                .genres,
        )
    }

    @Test
    fun filtersByYearAndParentalRating() {
        val movies =
            listOf(
                movie("Old", officialRating = "PG", year = 1990),
                movie("New", officialRating = "R", year = 2020),
                movie("Unknown"),
            )
        fun names(filters: LibraryFilters) = movies.namesBy(MediaTypeOptions(filters = filters))

        assertEquals(listOf("Old"), names(LibraryFilters(years = setOf(1990))))
        assertEquals(listOf("New"), names(LibraryFilters(officialRatings = setOf("R"))))
        assertEquals(listOf(2020, 1990), movies.availableFilters(null).years)
        assertEquals(listOf("PG", "R"), movies.availableFilters(null).officialRatings)
    }

    @Test
    fun filtersByWhatTheServerKnows() {
        val first = movie("First")
        val second = movie("Second")
        val gone = UUID.randomUUID()
        val facts =
            MediaTypeFacts(
                items =
                    mapOf(
                        first.id to ItemFacts(tags = listOf("heist")),
                        second.id to ItemFacts(tags = listOf("space")),
                        gone to ItemFacts(tags = listOf("gone")),
                    ),
                features =
                    mapOf(
                        LibraryFeature.SUBTITLES to setOf(first.id, second.id),
                        LibraryFeature.TRAILER to setOf(gone),
                        LibraryFeature.THEME_SONG to setOf(second.id),
                    ),
                videoTypes =
                    mapOf(
                        VideoTypeFilter.HD to setOf(first.id),
                        VideoTypeFilter.UHD_4K to setOf(second.id),
                        VideoTypeFilter.DVD to setOf(first.id),
                    ),
                audio = mapOf("fre" to setOf(second.id)),
            )
        val movies = listOf(first, second)
        fun names(filters: LibraryFilters) =
            movies.arrangedBy(MediaTypeOptions(filters = filters), facts).map { it.name }

        assertEquals(listOf("First"), names(LibraryFilters(tags = setOf("heist"))))
        assertEquals(listOf("Second"), names(LibraryFilters(audioLanguages = setOf("fre"))))
        assertEquals(
            listOf("Second"),
            names(
                LibraryFilters(
                    features = setOf(LibraryFeature.SUBTITLES, LibraryFeature.THEME_SONG),
                ),
            ),
        )
        assertEquals(
            listOf("First", "Second"),
            names(LibraryFilters(videoTypes = setOf(VideoTypeFilter.HD, VideoTypeFilter.UHD_4K))),
        )
        assertEquals(
            listOf("First"),
            names(
                LibraryFilters(
                    videoTypes =
                        setOf(VideoTypeFilter.HD, VideoTypeFilter.UHD_4K, VideoTypeFilter.DVD),
                ),
            ),
        )

        val available = movies.availableFilters(facts)
        assertEquals(listOf("heist", "space"), available.tags)
        assertEquals(
            setOf(LibraryFeature.SUBTITLES, LibraryFeature.THEME_SONG),
            available.features,
        )
    }

    @Test
    fun readsEpisodeGenresFromTheServer() {
        val drama = episode("A", 1, 1)
        val other = episode("B", 1, 1)
        val facts = MediaTypeFacts(items = mapOf(drama.id to ItemFacts(listOf("Drama"))))
        val filters = LibraryFilters(genres = setOf("Drama"))

        assertTrue(filters.factTasks(MediaTypeChip.EPISODES).isNotEmpty())
        assertTrue(filters.factTasks(MediaTypeChip.MOVIES).isEmpty())
        assertEquals(
            listOf(drama),
            listOf(drama, other).arrangedBy(MediaTypeOptions(filters = filters), facts),
        )
    }

    @Test
    fun filtersPlaylistsByWhatTheyHold() {
        fun playlist(name: String, type: MediaType) =
            AfinityPlaylist(
                id = UUID.randomUUID(),
                name = name,
                overview = null,
                songCount = null,
                runtimeTicks = 0L,
                favorite = true,
                images = AfinityImages(),
                mediaType = type,
            )
        val music = playlist("Songs", MediaType.AUDIO)
        val video = playlist("Clips", MediaType.VIDEO)
        val facts = MediaTypeFacts(items = mapOf(music.id to ItemFacts(listOf("Rock"))))
        fun names(filters: LibraryFilters) =
            listOf(music, video).arrangedBy(MediaTypeOptions(filters = filters), facts).map {
                it.name
            }

        assertEquals(listOf("Songs"), names(LibraryFilters(formats = setOf(MUSIC))))
        assertEquals(listOf("Clips"), names(LibraryFilters(formats = setOf(VIDEOS))))
        assertEquals(listOf("Songs"), names(LibraryFilters(genres = setOf("Rock"))))
        assertEquals(setOf(MUSIC, VIDEOS), listOf(music, video).availableFilters(null).formats)
        assertEquals(emptySet<Any>(), listOf(music).availableFilters(null).formats)
        assertEquals(setOf(music.id, video.id), listOf(music, video).itemIds())
    }

    @Test
    fun filtersPeopleByRole() {
        fun person(name: String) =
            AfinityPersonDetail(
                id = UUID.randomUUID(),
                name = name,
                overview = "",
                images = AfinityImages(),
                premiereDate = null,
                endDate = null,
                productionLocations = emptyList(),
                externalUrls = null,
                favorite = true,
            )
        val both = person("Both")
        val actor = person("Actor")
        val people = listOf(both, actor)
        val facts =
            MediaTypeFacts(
                roles =
                    mapOf(
                        PersonRoleFilter.ACTOR to setOf(both.id, actor.id),
                        PersonRoleFilter.DIRECTOR to setOf(both.id),
                        PersonRoleFilter.WRITER to emptySet(),
                    ),
            )
        fun names(vararg roles: PersonRoleFilter) =
            people
                .arrangedBy(
                    MediaTypeOptions(filters = LibraryFilters(roles = roles.toSet())),
                    facts,
                )
                .map { it.name }

        assertEquals(listOf("Both"), names(PersonRoleFilter.DIRECTOR))
        assertEquals(
            listOf("Actor", "Both"),
            names(PersonRoleFilter.DIRECTOR, PersonRoleFilter.ACTOR),
        )
        assertEquals(
            setOf(PersonRoleFilter.ACTOR, PersonRoleFilter.DIRECTOR),
            people.availableFilters(facts).roles,
        )
        assertTrue(
            LibraryFilters(roles = setOf(PersonRoleFilter.ACTOR))
                .factTasks(MediaTypeChip.PEOPLE)
                .isNotEmpty(),
        )
    }

    @Test
    fun readsGroupedAudiobooksThroughTheirParts() {
        fun part(number: Int) =
            AfinityAudiobook(
                id = UUID.randomUUID(),
                name = "Part $number",
                originalTitle = null,
                overview = "",
                played = false,
                favorite = true,
                liked = false,
                canPlay = true,
                canDownload = false,
                runtimeTicks = 10L,
                playbackPositionTicks = 0L,
                unplayedItemCount = null,
                images = AfinityImages(),
                providerIds = null,
                externalUrls = null,
                album = "Book",
                people = emptyList(),
                publisher = null,
                premiereDate = null,
                productionYear = null,
                genres = emptyList(),
                communityRating = null,
                dateCreated = null,
                parentId = null,
                trackNumber = number,
                discNumber = null,
                container = null,
            )
        val parts = listOf(part(1), part(2))
        val books = parts.groupedIntoBooks()
        val facts =
            MediaTypeFacts(items = mapOf(parts[1].id to ItemFacts(studios = listOf("Press"))))
        val options = MediaTypeOptions(filters = LibraryFilters(studios = setOf("Press")))

        assertEquals(1, books.size)
        assertEquals(parts.map { it.id }.toSet(), books.itemIds())
        assertEquals(books, books.arrangedBy(options, facts))
        assertEquals(listOf("Press"), books.availableFilters(facts).studios)
    }

    @Test
    fun keepsServerFiltersUntilTheServerAnswered() {
        val filters = LibraryFilters(tags = setOf("heist"))
        val saved =
            SavedMediaTypeChips(
                options = mapOf(MediaTypeChip.MOVIES to MediaTypeOptions(filters = filters)),
            )
        fun kept(loaded: Set<FactTask>) =
            saved.optionsFor(MediaTypeChip.MOVIES, LibraryFilterOptions(), loaded).filters.tags

        assertEquals(setOf("heist"), kept(emptySet()))
        assertEquals(emptySet<String>(), kept(setOf(FactTask.Details)))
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
