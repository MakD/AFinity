package com.makd.afinity.ui.curated

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.data.models.curated.CuratedList
import com.makd.afinity.data.models.curated.CuratedListSource
import kotlin.time.Duration.Companion.days

class CuratedListStyle(
    @param:DrawableRes val cover: Int?,
    val accent: Color,
    @param:StringRes private val nameRes: Int,
    @param:StringRes private val smallRes: Int,
    @param:StringRes private val bigRes: Int? = null,
    private val brand: String? = null,
    private val brandBig: String? = brand?.uppercase(),
) {
    val name: String
        @Composable
        get() = if (brand != null) stringResource(nameRes, brand) else stringResource(nameRes)

    val smallText: String
        @Composable get() = stringResource(smallRes)

    val bigText: String
        @Composable get() = if (bigRes != null) stringResource(bigRes) else brandBig.orEmpty()
}

val CuratedList.style: CuratedListStyle
    get() = Styles.getValue(this)

@get:StringRes
internal val CuratedList.sourceRes: Int
    get() =
        when (source) {
            is CuratedListSource.Web -> R.string.curated_source_mdblist
            is CuratedListSource.Wikidata -> R.string.curated_source_wikidata
            is CuratedListSource.Tmdb ->
                if (source.ttl <= 1.days) R.string.curated_source_tmdb_daily
                else R.string.curated_source_tmdb_weekly
        }

private fun topRated(
    @StringRes nameRes: Int,
    @StringRes bigRes: Int,
    @DrawableRes cover: Int,
    accent: Long,
) =
    CuratedListStyle(
        cover = cover,
        accent = Color(accent),
        nameRes = nameRes,
        smallRes = R.string.curated_small_top_rated,
        bigRes = bigRes,
    )

private fun bestOf(year: String) =
    CuratedListStyle(
        cover = R.drawable.cover_best_of_year,
        accent = Color(0xFFEBD3A0),
        nameRes = R.string.curated_name_best_of_fmt,
        smallRes = R.string.curated_small_best_of,
        brand = year,
    )

private fun originals(
    brand: String,
    @DrawableRes cover: Int,
    accent: Long,
    big: String = brand.uppercase(),
) =
    CuratedListStyle(
        cover = cover,
        accent = Color(accent),
        nameRes = R.string.curated_name_originals_fmt,
        smallRes = R.string.curated_small_originals,
        brand = brand,
        brandBig = big,
    )

private fun studio(brand: String, @DrawableRes cover: Int?, accent: Long) =
    CuratedListStyle(
        cover = cover,
        accent = Color(accent),
        nameRes = R.string.curated_name_brand_fmt,
        smallRes = R.string.curated_small_studio,
        brand = brand,
    )

private val Styles: Map<CuratedList, CuratedListStyle> =
    CuratedList.entries.associateWith { list ->
        when (list) {
            CuratedList.IMDB_TOP_MOVIES ->
                CuratedListStyle(
                    cover = R.drawable.cover_chart_imdb_top_movies,
                    accent = Color(0xFFF6C15B),
                    nameRes = R.string.curated_name_imdb_top_movies,
                    smallRes = R.string.curated_small_imdb_movies,
                    bigRes = R.string.curated_big_top_250,
                )
            CuratedList.IMDB_TOP_SHOWS ->
                CuratedListStyle(
                    cover = R.drawable.cover_chart_imdb_top_shows,
                    accent = Color(0xFFF6C15B),
                    nameRes = R.string.curated_name_imdb_top_shows,
                    smallRes = R.string.curated_small_imdb_shows,
                    bigRes = R.string.curated_big_top_250,
                )
            CuratedList.BEST_PICTURE_WINNERS ->
                CuratedListStyle(
                    cover = R.drawable.cover_award_best_picture,
                    accent = Color(0xFFF3CF7A),
                    nameRes = R.string.curated_name_best_picture,
                    smallRes = R.string.curated_small_oscars,
                    bigRes = R.string.curated_big_best_picture,
                )
            CuratedList.OSCAR_WINNERS ->
                CuratedListStyle(
                    cover = R.drawable.cover_award_oscars,
                    accent = Color(0xFFF3CF7A),
                    nameRes = R.string.curated_name_oscar_winners,
                    smallRes = R.string.curated_small_winners,
                    bigRes = R.string.curated_big_oscars,
                )
            CuratedList.TOP_RATED_MOVIES ->
                topRated(
                    R.string.curated_name_top_rated_movies,
                    R.string.curated_big_movies,
                    R.drawable.cover_chart_top_rated_movies,
                    0xFFF6D28B,
                )
            CuratedList.TOP_RATED_SHOWS ->
                topRated(
                    R.string.curated_name_top_rated_shows,
                    R.string.curated_big_shows,
                    R.drawable.cover_chart_top_rated_tv,
                    0xFFF6D28B,
                )
            CuratedList.TOP_RATED_ACTION ->
                topRated(
                    R.string.curated_name_top_rated_action,
                    R.string.curated_big_action,
                    R.drawable.cover_genre_action,
                    0xFFFF9A5C,
                )
            CuratedList.TOP_RATED_ADVENTURE ->
                topRated(
                    R.string.curated_name_top_rated_adventure,
                    R.string.curated_big_adventure,
                    R.drawable.cover_genre_adventure,
                    0xFFF2D27A,
                )
            CuratedList.TOP_RATED_ANIMATION ->
                topRated(
                    R.string.curated_name_top_rated_animation,
                    R.string.curated_big_animation,
                    R.drawable.cover_genre_animation,
                    0xFFFFD591,
                )
            CuratedList.TOP_RATED_COMEDY ->
                topRated(
                    R.string.curated_name_top_rated_comedy,
                    R.string.curated_big_comedy,
                    R.drawable.cover_genre_comedy,
                    0xFFFF9C8F,
                )
            CuratedList.TOP_RATED_CRIME ->
                topRated(
                    R.string.curated_name_top_rated_crime,
                    R.string.curated_big_crime,
                    R.drawable.cover_genre_crime,
                    0xFF8FBCFF,
                )
            CuratedList.TOP_RATED_DOCUMENTARY ->
                topRated(
                    R.string.curated_name_top_rated_documentary,
                    R.string.curated_big_documentary,
                    R.drawable.cover_genre_documentary,
                    0xFFFFB27A,
                )
            CuratedList.TOP_RATED_DRAMA ->
                topRated(
                    R.string.curated_name_top_rated_drama,
                    R.string.curated_big_drama,
                    R.drawable.cover_genre_drama,
                    0xFFE3DCC2,
                )
            CuratedList.TOP_RATED_FAMILY ->
                topRated(
                    R.string.curated_name_top_rated_family,
                    R.string.curated_big_family,
                    R.drawable.cover_genre_family,
                    0xFFFFD27A,
                )
            CuratedList.TOP_RATED_FANTASY ->
                topRated(
                    R.string.curated_name_top_rated_fantasy,
                    R.string.curated_big_fantasy,
                    R.drawable.cover_genre_fantasy,
                    0xFFBFE0E6,
                )
            CuratedList.TOP_RATED_HISTORY ->
                topRated(
                    R.string.curated_name_top_rated_history,
                    R.string.curated_big_history,
                    R.drawable.cover_genre_history,
                    0xFFF0B97A,
                )
            CuratedList.TOP_RATED_HORROR ->
                topRated(
                    R.string.curated_name_top_rated_horror,
                    R.string.curated_big_horror,
                    R.drawable.cover_genre_horror,
                    0xFFFFA552,
                )
            CuratedList.TOP_RATED_MUSIC ->
                topRated(
                    R.string.curated_name_top_rated_music,
                    R.string.curated_big_music,
                    R.drawable.cover_genre_music,
                    0xFFD3A8FF,
                )
            CuratedList.TOP_RATED_MYSTERY ->
                topRated(
                    R.string.curated_name_top_rated_mystery,
                    R.string.curated_big_mystery,
                    R.drawable.cover_genre_mystery,
                    0xFFF0DCAE,
                )
            CuratedList.TOP_RATED_ROMANCE ->
                topRated(
                    R.string.curated_name_top_rated_romance,
                    R.string.curated_big_romance,
                    R.drawable.cover_genre_romance,
                    0xFFFFA3B8,
                )
            CuratedList.TOP_RATED_SCIENCE_FICTION ->
                topRated(
                    R.string.curated_name_top_rated_science_fiction,
                    R.string.curated_big_science_fiction,
                    R.drawable.cover_genre_science_fiction,
                    0xFFA9DDF3,
                )
            CuratedList.TOP_RATED_THRILLER ->
                topRated(
                    R.string.curated_name_top_rated_thriller,
                    R.string.curated_big_thriller,
                    R.drawable.cover_genre_thriller,
                    0xFFC3DDE3,
                )
            CuratedList.TOP_RATED_WAR ->
                topRated(
                    R.string.curated_name_top_rated_war,
                    R.string.curated_big_war,
                    R.drawable.cover_genre_war,
                    0xFFE5DBB5,
                )
            CuratedList.TOP_RATED_WESTERN ->
                topRated(
                    R.string.curated_name_top_rated_western,
                    R.string.curated_big_western,
                    R.drawable.cover_genre_western,
                    0xFFFFA05C,
                )
            CuratedList.POPULAR_MOVIES ->
                CuratedListStyle(
                    cover = R.drawable.cover_chart_popular_movies,
                    accent = Color(0xFFFFE3A8),
                    nameRes = R.string.curated_name_popular_movies,
                    smallRes = R.string.curated_small_popular,
                    bigRes = R.string.curated_big_movies,
                )
            CuratedList.POPULAR_SHOWS ->
                CuratedListStyle(
                    cover = R.drawable.cover_chart_popular_tv,
                    accent = Color(0xFF9FD0F5),
                    nameRes = R.string.curated_name_popular_shows,
                    smallRes = R.string.curated_small_popular,
                    bigRes = R.string.curated_big_shows,
                )
            CuratedList.TRENDING_MOVIES ->
                CuratedListStyle(
                    cover = R.drawable.cover_chart_trending_movies,
                    accent = Color(0xFFFF9BC0),
                    nameRes = R.string.curated_name_trending_movies,
                    smallRes = R.string.curated_small_trending,
                    bigRes = R.string.curated_big_movies,
                )
            CuratedList.TRENDING_SHOWS ->
                CuratedListStyle(
                    cover = R.drawable.cover_chart_trending_tv,
                    accent = Color(0xFFE0A8FF),
                    nameRes = R.string.curated_name_trending_shows,
                    smallRes = R.string.curated_small_trending,
                    bigRes = R.string.curated_big_shows,
                )
            CuratedList.CRITERION ->
                CuratedListStyle(
                    cover = R.drawable.cover_studio_criterion,
                    accent = Color(0xFFD9D2C3),
                    nameRes = R.string.curated_name_criterion,
                    smallRes = R.string.curated_small_collection,
                    brand = "Criterion",
                )
            CuratedList.A24 -> studio("A24", R.drawable.cover_studio_a24, 0xFFFFA9B0)
            CuratedList.IFC -> studio("IFC Films", R.drawable.cover_studio_ifc, 0xFFFFD48A)
            CuratedList.GHIBLI ->
                CuratedListStyle(
                    cover = R.drawable.cover_studio_animation_forest,
                    accent = Color(0xFFC6E39A),
                    nameRes = R.string.curated_name_ghibli,
                    smallRes = R.string.curated_small_studio,
                    brand = "Ghibli",
                )
            CuratedList.BEST_OF_2025 -> bestOf("2025")
            CuratedList.BEST_OF_2024 -> bestOf("2024")
            CuratedList.BEST_OF_2023 -> bestOf("2023")
            CuratedList.TOP_HORROR ->
                CuratedListStyle(
                    cover = R.drawable.cover_genre_horror,
                    accent = Color(0xFFFFA552),
                    nameRes = R.string.curated_name_top_horror,
                    smallRes = R.string.curated_small_top_movies,
                    bigRes = R.string.curated_big_horror,
                )
            CuratedList.MINDFUCK ->
                CuratedListStyle(
                    cover = R.drawable.cover_pick_mindfuck,
                    accent = Color(0xFFB9D3E8),
                    nameRes = R.string.curated_name_mindfuck,
                    smallRes = R.string.curated_small_movies,
                    bigRes = R.string.curated_big_mindfuck,
                )
            CuratedList.NETFLIX -> originals("Netflix", R.drawable.cover_stream_netflix, 0xFFFF7A6B)
            CuratedList.PRIME_VIDEO ->
                originals(
                    "Prime Video",
                    R.drawable.cover_stream_prime,
                    0xFF8CC8FF,
                    big = "PRIME\nVIDEO",
                )
            CuratedList.DISNEY_PLUS ->
                originals("Disney+", R.drawable.cover_stream_disney, 0xFFA9C4FF)
            CuratedList.HBO_MAX -> originals("HBO Max", R.drawable.cover_stream_hbo, 0xFFD9C2FF)
            CuratedList.APPLE_TV ->
                originals("Apple TV+", R.drawable.cover_stream_apple, 0xFFDDE1E6)
            CuratedList.HULU -> originals("Hulu", R.drawable.cover_stream_hulu, 0xFF8FE6B4)
            CuratedList.PEACOCK -> originals("Peacock", R.drawable.cover_stream_peacock, 0xFFFFD27A)
            CuratedList.SHUDDER ->
                CuratedListStyle(
                    cover = R.drawable.cover_stream_shudder,
                    accent = Color(0xFFFF8A80),
                    nameRes = R.string.curated_name_shudder,
                    smallRes = R.string.curated_small_movies,
                    brand = "Shudder",
                )
        }
    }
