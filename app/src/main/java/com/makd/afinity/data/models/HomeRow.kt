package com.makd.afinity.data.models

import com.makd.afinity.R

enum class HomeRow(
    val key: String,
    val labelRes: Int,
    val defaultVisible: Boolean = true,
    val mandatory: Boolean = false,
    val summaryRes: Int? = null,
) {
    HERO_CAROUSEL("hero_carousel", R.string.home_row_hero_carousel),
    LIBRARIES("libraries_section", R.string.home_row_libraries, mandatory = true),
    CONTINUE_WATCHING("continue_watching", R.string.home_row_continue_watching, mandatory = true),
    NEXT_UP("next_up", R.string.home_row_next_up),
    SEASONAL(
        "seasonal",
        R.string.home_row_seasonal,
        summaryRes = R.string.home_row_seasonal_summary,
    ),
    WEEKEND("weekend", R.string.home_row_weekend, summaryRes = R.string.home_row_weekend_summary),
    CONTINUE_READING("continue_reading", R.string.home_row_continue_reading),
    CONTINUE_LISTENING("continue_listening", R.string.home_row_continue_listening),
    LATEST_MOVIES("latest_movies", R.string.home_row_latest_movies),
    LATEST_TV("latest_tv", R.string.home_row_latest_tv),
    LATEST_BOOKS("latest_books", R.string.home_row_latest_books),
    LATEST_AUDIOBOOKS("latest_audiobooks", R.string.home_row_latest_audiobooks),
    LATEST_HOME_VIDEOS("latest_home_videos", R.string.home_row_latest_home_videos),
    LATEST_MUSIC_VIDEOS("latest_music_videos", R.string.home_row_latest_music_videos),
    UPCOMING_EPISODES("upcoming_episodes", R.string.home_row_upcoming),
    CRITICS_CHOICE("critics_choice", R.string.home_row_critics_choice),
    FRANCHISES(
        "franchises",
        R.string.home_row_franchises,
        summaryRes = R.string.home_row_franchises_summary,
    ),
    WATCH_PATHS(
        "watch_paths",
        R.string.home_row_watch_paths,
        summaryRes = R.string.home_row_watch_paths_summary,
    ),
    WATCH_AGAIN("watch_again", R.string.home_row_watch_again),
    POPULAR_STUDIOS("popular_studios", R.string.home_row_popular_studios);

    companion object {
        fun fromKey(key: String): HomeRow? = entries.firstOrNull { it.key == key }

        val configurable: List<HomeRow> = entries.filterNot { it.mandatory }

        val alwaysOn: List<HomeRow> = entries.filter { it.mandatory }
    }
}
