package com.makd.afinity.data.models

import androidx.annotation.StringRes
import com.makd.afinity.R
import com.makd.afinity.data.models.curated.CuratedListSource
import com.makd.afinity.data.models.curated.mdbList
import com.makd.afinity.data.models.media.AfinityItem

enum class HomeTheme(
    @param:StringRes val titleRes: Int,
    listPaths: List<String>,
    val tags: List<String> = emptyList(),
) {
    VALENTINES(
        titleRes = R.string.home_theme_valentines,
        listPaths =
            listOf(
                "hdlists/romantic-comedies-rotten-tomatoes-top-rated",
                "linvo/valentines-day-popular-movies",
            ),
        tags = listOf("valentine's day", "valentine"),
    ),
    ST_PATRICKS(
        titleRes = R.string.home_theme_st_patricks,
        listPaths = listOf("irljidel/irish-interest-movies", "irljidel/irish-interest-tv-shows"),
        tags = listOf("st. patrick's day"),
    ),
    EASTER(
        titleRes = R.string.home_theme_easter,
        listPaths = listOf("bsm-venger/easter-movies-e78nzwjk7k", "bluejack92/easter-by-antares"),
        tags = listOf("easter"),
    ),
    SUMMER(
        titleRes = R.string.home_theme_summer,
        listPaths =
            listOf(
                "drovur/box-office-giants",
                "heavymgs/summer-movies",
                "reachingout/summer-movies",
            ),
    ),
    HALLOWEEN(
        titleRes = R.string.home_theme_halloween,
        listPaths =
            listOf(
                "hdlists/halloween-movies-the-best-of-all-time",
                "purple_smurf/halloween-family2",
                "rootednode/halloween-tv",
            ),
        tags = listOf("halloween"),
    ),
    THANKSGIVING(
        titleRes = R.string.home_theme_thanksgiving,
        listPaths = listOf("bluejack92/thanksgiving-by-antares", "netthier/thanksgiving-movies"),
        tags = listOf("thanksgiving"),
    ),
    CHRISTMAS(
        titleRes = R.string.home_theme_christmas,
        listPaths =
            listOf(
                "jbeasley74/christmas-movies",
                "paperarmour/christmas-kids-movies",
                "momanch/oldies-christmas-classics",
                "momanch/christmas-romantic-comedies",
                "momanch/christmas-movie-comedies",
            ),
        tags = listOf("christmas"),
    ),
    NEW_YEAR(
        titleRes = R.string.home_theme_new_year,
        listPaths = listOf("netthier/new-year-movies"),
        tags = listOf("new year's eve", "new year"),
    ),
    SATURDAY_MORNING(
        titleRes = R.string.home_theme_saturday_morning,
        listPaths =
            listOf(
                "arnx1922/saturday-morning-cartoons-b75bnxjjej",
                "smackdaddy17/saturday-morning-cartoons",
                "savini-andrew-gmail-com/saturday-morning-all-time",
            ),
    ),
    FAMILY_MOVIE_NIGHT(
        titleRes = R.string.home_theme_family_movie_night,
        listPaths =
            listOf(
                "josh_bergeron/sunday-night-family-movies",
                "jaredmecham/top-family-movies-1980",
                "paperarmour/family-movies-animation-excluded",
            ),
    );

    val lists: List<CuratedListSource> = listPaths.map { path ->
        mdbList("theme_${path.replace('/', '_')}", path)
    }
}

data class ThemedRow(
    val theme: HomeTheme? = null,
    val items: List<AfinityItem> = emptyList(),
)
