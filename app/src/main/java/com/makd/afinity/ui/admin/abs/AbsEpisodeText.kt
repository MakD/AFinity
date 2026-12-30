package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeField
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeType
import com.makd.afinity.ui.components.formatRuntimeSeconds
import com.makd.afinity.util.DateSkeleton
import com.makd.afinity.util.formatFileSize
import com.makd.afinity.util.localizedDateFormatter

private const val FACT_SEPARATOR = " • "

@get:StringRes
internal val AbsEpisodeType.labelRes: Int
    get() =
        when (this) {
            AbsEpisodeType.FULL -> R.string.abs_episode_type_full
            AbsEpisodeType.TRAILER -> R.string.abs_episode_type_trailer
            AbsEpisodeType.BONUS -> R.string.abs_episode_type_bonus
        }

@get:StringRes
internal val AbsEpisodeField.labelRes: Int
    get() =
        when (this) {
            AbsEpisodeField.TITLE -> R.string.abs_episode_field_title
            AbsEpisodeField.SUBTITLE -> R.string.abs_episode_field_subtitle
            AbsEpisodeField.DESCRIPTION -> R.string.abs_episode_field_description
            AbsEpisodeField.SEASON -> R.string.abs_episode_field_season
            AbsEpisodeField.EPISODE -> R.string.abs_episode_field_episode
            AbsEpisodeField.TYPE -> R.string.abs_episode_field_type
            AbsEpisodeField.PUBLISHED -> R.string.abs_episode_field_published
        }

@Composable
internal fun episodeDateLabel(publishedAt: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(publishedAt, locale) {
        publishedAt
            .toLocalDateTime()
            .format(localizedDateFormatter(locale, DateSkeleton.MONTH_DAY_YEAR))
    }
}

@Composable
internal fun episodeFacts(
    publishedAt: Long?,
    durationSeconds: Double? = null,
    sizeBytes: Long? = null,
    lead: String? = null,
): String {
    val context = LocalContext.current
    return listOfNotNull(
            lead?.ifBlank { null },
            publishedAt?.let { episodeDateLabel(it) },
            durationSeconds?.takeIf { it > 0 }?.let { formatRuntimeSeconds(it) },
            sizeBytes?.let { formatFileSize(context, it) },
        )
        .joinToString(FACT_SEPARATOR)
}
