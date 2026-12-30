package com.makd.afinity.ui.admin.abs

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsSession
import com.makd.afinity.data.models.audiobookshelf.AbsSessionSort
import com.makd.afinity.data.models.audiobookshelf.PlayMethod
import com.makd.afinity.ui.admin.components.dayLabel
import com.makd.afinity.ui.admin.components.timeLabel
import com.makd.afinity.ui.components.formatClockSeconds
import com.makd.afinity.ui.components.formatRuntimeSeconds
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

private const val COVER_WIDTH_PX = 400

internal fun Long.toLocalDateTime(): LocalDateTime =
    LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault())

internal fun absCoverUrl(imageBase: String, libraryItemId: String?): String? =
    libraryItemId
        ?.takeIf { imageBase.isNotEmpty() }
        ?.let { "$imageBase/api/items/$it/cover?width=$COVER_WIDTH_PX" }

internal fun AbsSession.coverUrl(imageBase: String): String? =
    absCoverUrl(imageBase = imageBase, libraryItemId = libraryItemId)

internal val AbsSession.podcastTitle: String?
    get() = mediaMetadata?.title?.takeIf { episodeId != null && it.isNotBlank() }

internal fun AbsSession.playMethodRes(): Int? =
    when (playMethod) {
        PlayMethod.DIRECT_PLAY.value -> R.string.session_method_direct_play
        PlayMethod.DIRECT_STREAM.value -> R.string.session_method_direct_stream
        PlayMethod.TRANSCODE.value -> R.string.session_method_transcode
        PlayMethod.LOCAL.value -> R.string.abs_session_method_local
        else -> null
    }

internal fun AbsSessionSort.labelRes(): Int =
    when (this) {
        AbsSessionSort.LAST_UPDATE -> R.string.abs_session_last_update
        AbsSessionSort.TITLE -> R.string.sort_option_title
        AbsSessionSort.TIME_LISTENED -> R.string.abs_session_sort_time_listened
        AbsSessionSort.POSITION -> R.string.abs_session_sort_position
        AbsSessionSort.PLAY_METHOD -> R.string.abs_session_sort_play_method
    }

@Composable
internal fun absSessionTitle(session: AbsSession): String =
    session.displayTitle?.takeIf { it.isNotBlank() } ?: stringResource(R.string.unknown_title)

@Composable
internal fun absSessionOwner(session: AbsSession): String =
    session.user?.username
        ?: stringResource(
            if (session.isSharedLink) R.string.abs_session_shared_link else R.string.unknown_user,
        )

@Composable
internal fun absSessionPosition(session: AbsSession): String {
    val position = formatClockSeconds(session.currentTime ?: 0.0)
    val duration = session.duration?.takeIf { it > 0.0 } ?: return position
    return stringResource(
        R.string.abs_session_position_fmt,
        position,
        formatClockSeconds(duration),
    )
}

@Composable
internal fun absSessionDetail(session: AbsSession, sort: AbsSessionSort): String? {
    val lead =
        when (sort) {
            AbsSessionSort.POSITION -> absSessionPosition(session)
            AbsSessionSort.PLAY_METHOD -> session.playMethodRes()?.let { stringResource(it) }
            else -> session.timeListening?.takeIf { it > 0.0 }?.let { formatRuntimeSeconds(it) }
        }
    val device =
        listOfNotNull(session.deviceInfo?.deviceName, session.deviceInfo?.clientName)
            .distinct()
            .joinToString(", ")
    return listOfNotNull(lead, device.takeIf { it.isNotBlank() }).joinToString(" · ").takeIf {
        it.isNotEmpty()
    }
}

@Composable
internal fun absMomentLabel(epochMs: Long): String {
    val moment = epochMs.toLocalDateTime()
    return "${dayLabel(moment.toLocalDate())}, ${timeLabel(moment)}"
}
