package com.makd.afinity.data.models

import com.makd.afinity.R
import java.time.LocalDate
import kotlin.math.roundToInt

enum class DiscoveryDensity(val key: String, val factor: Float, val labelRes: Int) {
    LIGHT("light", 0.5f, R.string.discovery_density_light),
    BALANCED("balanced", 1.0f, R.string.discovery_density_balanced),
    FULL("full", 1.5f, R.string.discovery_density_full),
    OFF("off", 0f, R.string.discovery_density_off),
    CUSTOM("custom", 1.0f, R.string.discovery_density_custom);

    companion object {
        val default = BALANCED

        val displayOrder = listOf(OFF, LIGHT, BALANCED, FULL, CUSTOM)

        fun fromKey(key: String?): DiscoveryDensity =
            entries.firstOrNull { it.key == key } ?: default
    }
}

enum class DiscoverySection(
    val key: String,
    val labelRes: Int,
    val defaultCount: Int,
    val ceiling: Int,
    val summaryRes: Int? = null,
) {
    GENRES("discovery_genres", R.string.discovery_section_genres, 15, 30),
    SPOTLIGHTS("discovery_spotlights", R.string.discovery_section_spotlights, 20, 32),
    STARRING("discovery_starring", R.string.discovery_section_starring, 15, 25),
    DIRECTED_BY("discovery_directed_by", R.string.discovery_section_directed_by, 8, 15),
    WRITTEN_BY("discovery_written_by", R.string.discovery_section_written_by, 7, 15),
    BECAUSE_YOU_WATCHED(
        "discovery_because_watched",
        R.string.discovery_section_because_watched,
        7,
        10,
    ),
    BECAUSE_YOU_LIKED("discovery_because_liked", R.string.discovery_section_because_liked, 3, 10),
    ACTOR_FROM_MOVIE("discovery_actor_from", R.string.discovery_section_actor_from, 3, 6),
    DIRECTOR_FROM_MOVIE("discovery_director_from", R.string.discovery_section_director_from, 2, 6),
    WRITER_FROM_MOVIE("discovery_writer_from", R.string.discovery_section_writer_from, 2, 6),
    DECADES("discovery_decades", R.string.discovery_section_decades, 2, 5),
    TOP_IMDB_MOVIES(
        "discovery_top_imdb_movies",
        R.string.discovery_section_top_imdb_movies,
        1,
        1,
        R.string.discovery_section_top_imdb_movies_summary,
    ),
    TOP_IMDB_SHOWS(
        "discovery_top_imdb_shows",
        R.string.discovery_section_top_imdb_shows,
        1,
        1,
        R.string.discovery_section_top_imdb_shows_summary,
    ),
    TRENDING_MOVIES(
        "discovery_trending_movies",
        R.string.discovery_section_trending_movies,
        1,
        1,
        R.string.discovery_section_trending_movies_summary,
    ),
    TRENDING_SHOWS(
        "discovery_trending_shows",
        R.string.discovery_section_trending_shows,
        1,
        1,
        R.string.discovery_section_trending_shows_summary,
    ),
    HIDDEN_GEMS(
        "discovery_hidden_gems",
        R.string.discovery_section_hidden_gems,
        1,
        1,
        R.string.discovery_section_hidden_gems_summary,
    ),
    FINISH_COLLECTIONS(
        "discovery_finish_collections",
        R.string.discovery_section_finish_collections,
        1,
        1,
        R.string.discovery_section_finish_collections_summary,
    );

    val isToggle: Boolean
        get() = ceiling == 1

    companion object {
        fun fromKey(key: String): DiscoverySection? = entries.firstOrNull { it.key == key }

        const val DENSITY_KEY = "__discovery_density"
    }
}

object DecadePicks {
    private const val KEY_PREFIX = "discovery_decade_"
    private const val FIRST_DECADE = 1950

    private val currentDecade: Int
        get() = LocalDate.now().year / 10 * 10

    fun offered(): List<Int> = (FIRST_DECADE..currentDecade step 10).toList()

    fun key(decade: Int): String = KEY_PREFIX + decade

    fun fromKey(key: String): Int? =
        key.takeIf { it.startsWith(KEY_PREFIX) }?.removePrefix(KEY_PREFIX)?.toIntOrNull()

    fun isValid(decade: Int): Boolean = decade % 10 == 0 && decade in FIRST_DECADE..currentDecade
}

data class DiscoveryConfig(
    val density: DiscoveryDensity = DiscoveryDensity.default,
    val disabled: Set<DiscoverySection> = emptySet(),
    val overrides: Map<DiscoverySection, Int> = emptyMap(),
    val pickedDecades: Set<Int> = emptySet(),
) {
    val isDiscoveryOff: Boolean = density == DiscoveryDensity.OFF

    fun isEnabled(section: DiscoverySection): Boolean = !isDiscoveryOff && section !in disabled

    fun countFor(section: DiscoverySection): Int {
        if (!isEnabled(section)) return 0
        overrides[section]?.let {
            return it.coerceIn(0, section.ceiling)
        }
        if (density == DiscoveryDensity.CUSTOM) return section.defaultCount
        return (section.defaultCount * density.factor).roundToInt().coerceIn(1, section.ceiling)
    }
}
