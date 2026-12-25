package com.makd.afinity.data.models.curated

import com.makd.afinity.data.models.media.AfinityItem
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlinx.serialization.Serializable

enum class CuratedListFormat {
    MDBLIST,
    CINEMETA,
}

enum class TmdbChart {
    TOP_RATED,
    POPULAR,
    TRENDING,
}

enum class WikidataAwardList {
    BEST_PICTURE,
    OSCARS,
}

data class TmdbListQuery(
    val chart: TmdbChart,
    val isSeries: Boolean = false,
    val genreId: Int? = null,
)

sealed interface CuratedListSource {
    val key: String
    val ttl: Duration

    data class Web(
        override val key: String,
        val url: String,
        val format: CuratedListFormat,
        override val ttl: Duration,
    ) : CuratedListSource

    data class Tmdb(
        override val key: String,
        val query: TmdbListQuery,
        override val ttl: Duration,
    ) : CuratedListSource

    data class Wikidata(
        override val key: String,
        val awards: WikidataAwardList,
        override val ttl: Duration,
    ) : CuratedListSource
}

enum class CuratedList(val source: CuratedListSource, val isRanked: Boolean = false) {
    IMDB_TOP_MOVIES(mdbList("imdb_top_movies", "snoak/imdb-top-250-movies"), isRanked = true),
    IMDB_TOP_SHOWS(mdbList("imdb_top_shows", "snoak/imdb-top-250-shows"), isRanked = true),
    BEST_PICTURE_WINNERS(awardList("oscar_best_picture", WikidataAwardList.BEST_PICTURE)),
    OSCAR_WINNERS(awardList("oscar_winners", WikidataAwardList.OSCARS)),
    TOP_RATED_MOVIES(
        tmdbChart("tmdb_top_rated_movies", TmdbChart.TOP_RATED, isSeries = false),
        isRanked = true,
    ),
    TOP_RATED_SHOWS(
        tmdbChart("tmdb_top_rated_shows", TmdbChart.TOP_RATED, isSeries = true),
        isRanked = true,
    ),
    TOP_RATED_ACTION(topRatedGenre("action", 28), isRanked = true),
    TOP_RATED_ADVENTURE(topRatedGenre("adventure", 12), isRanked = true),
    TOP_RATED_ANIMATION(topRatedGenre("animation", 16), isRanked = true),
    TOP_RATED_COMEDY(topRatedGenre("comedy", 35), isRanked = true),
    TOP_RATED_CRIME(topRatedGenre("crime", 80), isRanked = true),
    TOP_RATED_DOCUMENTARY(topRatedGenre("documentary", 99), isRanked = true),
    TOP_RATED_DRAMA(topRatedGenre("drama", 18), isRanked = true),
    TOP_RATED_FAMILY(topRatedGenre("family", 10751), isRanked = true),
    TOP_RATED_FANTASY(topRatedGenre("fantasy", 14), isRanked = true),
    TOP_RATED_HISTORY(topRatedGenre("history", 36), isRanked = true),
    TOP_RATED_HORROR(topRatedGenre("horror", 27), isRanked = true),
    TOP_RATED_MUSIC(topRatedGenre("music", 10402), isRanked = true),
    TOP_RATED_MYSTERY(topRatedGenre("mystery", 9648), isRanked = true),
    TOP_RATED_ROMANCE(topRatedGenre("romance", 10749), isRanked = true),
    TOP_RATED_SCIENCE_FICTION(topRatedGenre("science_fiction", 878), isRanked = true),
    TOP_RATED_THRILLER(topRatedGenre("thriller", 53), isRanked = true),
    TOP_RATED_WAR(topRatedGenre("war", 10752), isRanked = true),
    TOP_RATED_WESTERN(topRatedGenre("western", 37), isRanked = true),
    CRITERION(mdbList("criterion", "reptauros/the-criterion-collection")),
    A24(mdbList("a24", "inshanemagic/a24-films")),
    IFC(mdbList("ifc", "notamongo5/ifc")),
    GHIBLI(mdbList("ghibli", "jukebox8786/studio-ghibli-anime")),
    BEST_OF_2025(
        mdbList("best_of_2025", "siskourso/rotten-tomatoes-best-of-2025"),
        isRanked = true,
    ),
    BEST_OF_2024(
        mdbList("best_of_2024", "siskourso/rotten-tomatoes-best-of-2024-ed84tni24k"),
        isRanked = true,
    ),
    BEST_OF_2023(
        mdbList("best_of_2023", "siskourso/rotten-tomatoes-best-of-2023"),
        isRanked = true,
    ),
    TOP_HORROR(
        mdbList("top_horror", "hdlists/latest-hd-horror-movies-top-rated-from-1980-to-today"),
    ),
    MINDFUCK(mdbList("mindfuck", "hdlists/mindfuck-movies")),
    NETFLIX(mdbList("netflix", "k0meta/netflix-originals")),
    PRIME_VIDEO(mdbList("prime_video", "k0meta/amazon-originals")),
    DISNEY_PLUS(mdbList("disney_plus", "k0meta/disney-originals")),
    HBO_MAX(mdbList("hbo_max", "k0meta/max-originals")),
    APPLE_TV(mdbList("apple_tv", "k0meta/appletv-originals")),
    HULU(mdbList("hulu", "k0meta/hulu-originals")),
    PEACOCK(mdbList("peacock", "k0meta/peacock-originals")),
    SHUDDER(mdbList("shudder", "snoak/latest-shudder-movies")),
    POPULAR_MOVIES(
        tmdbChart("tmdb_popular_movies", TmdbChart.POPULAR, isSeries = false),
        isRanked = true,
    ),
    POPULAR_SHOWS(
        tmdbChart("tmdb_popular_shows", TmdbChart.POPULAR, isSeries = true),
        isRanked = true,
    ),
    TRENDING_MOVIES(
        tmdbChart("tmdb_trending_movies", TmdbChart.TRENDING, isSeries = false),
        isRanked = true,
    ),
    TRENDING_SHOWS(
        tmdbChart("tmdb_trending_shows", TmdbChart.TRENDING, isSeries = true),
        isRanked = true,
    );

    val id: String
        get() = source.key

    companion object {
        fun fromId(id: String): CuratedList? = entries.firstOrNull { it.id == id }
    }
}

internal fun mdbList(id: String, path: String): CuratedListSource =
    CuratedListSource.Web(
        key = id,
        url = "https://mdblist.com/lists/$path/json",
        format = CuratedListFormat.MDBLIST,
        ttl = 7.days,
    )

private fun awardList(id: String, awards: WikidataAwardList): CuratedListSource =
    CuratedListSource.Wikidata(key = id, awards = awards, ttl = 7.days)

private fun tmdbChart(id: String, chart: TmdbChart, isSeries: Boolean): CuratedListSource =
    CuratedListSource.Tmdb(
        key = id,
        query = TmdbListQuery(chart = chart, isSeries = isSeries),
        ttl = if (chart == TmdbChart.TOP_RATED) 7.days else 1.days,
    )

private fun topRatedGenre(name: String, genreId: Int): CuratedListSource =
    CuratedListSource.Tmdb(
        key = "tmdb_top_rated_$name",
        query = TmdbListQuery(chart = TmdbChart.TOP_RATED, genreId = genreId),
        ttl = 7.days,
    )

@Serializable
data class CuratedListEntry(
    val title: String,
    val year: Int? = null,
    val isSeries: Boolean = false,
    val imdbId: String? = null,
    val tmdbId: Int? = null,
    val posterPath: String? = null,
)

data class CuratedListTitle(
    val position: Int,
    val entry: CuratedListEntry,
    val itemId: UUID?,
)

data class CuratedListPage(
    val titles: List<CuratedListTitle>,
    val items: List<AfinityItem>,
)

data class CuratedPlacement(
    val list: CuratedList,
    val position: Int,
    val total: Int,
)
