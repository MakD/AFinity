package com.makd.afinity.ui.utils

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityEpisode

fun formatEpisodeDesignator(
    context: Context,
    season: Int,
    episode: Int,
    episodeEnd: Int? = null,
): String =
    if (episodeEnd != null && episodeEnd != episode) {
        context.getString(R.string.episode_designator_short_range_fmt, season, episode, episodeEnd)
    } else {
        context.getString(R.string.episode_designator_short_fmt, season, episode)
    }

fun formatEpisodeDesignator(context: Context, episode: AfinityEpisode): String =
    formatEpisodeDesignator(
        context,
        episode.parentIndexNumber,
        episode.indexNumber,
        episode.indexNumberEnd,
    )

fun formatEpisodeDesignatorWithTitle(context: Context, designator: String, title: String): String =
    context.getString(R.string.episode_designator_title_fmt, designator, title)

@Composable
fun episodeDesignator(season: Int, episode: Int, episodeEnd: Int? = null): String =
    formatEpisodeDesignator(LocalContext.current, season, episode, episodeEnd)

@Composable
fun episodeDesignator(episode: AfinityEpisode): String =
    formatEpisodeDesignator(LocalContext.current, episode)

@Composable
fun episodeDesignatorWithTitle(episode: AfinityEpisode, title: String): String {
    val context = LocalContext.current
    return formatEpisodeDesignatorWithTitle(
        context,
        formatEpisodeDesignator(context, episode),
        title,
    )
}
