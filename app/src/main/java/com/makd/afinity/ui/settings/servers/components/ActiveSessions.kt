package com.makd.afinity.ui.settings.servers.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.admin.devices.DeviceLogo
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.formatClock
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.utils.softwareBlurFraction
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

private const val POSITION_STEP_MS = 1_000L
private val ArtworkBlur = 24.dp

@Immutable
internal data class ActiveSession(
    val id: String?,
    val title: String?,
    val subtitle: String?,
    val artworkUrl: String?,
    val isArtworkBlurred: Boolean,
    val appName: String?,
    val deviceName: String?,
    val deviceIconUrl: String?,
    val deviceLogoUrl: String?,
    @param:StringRes val playMethodRes: Int?,
    val positionMs: Long,
    val durationMs: Long?,
    val isPaused: Boolean,
    val isShownPaused: Boolean,
    val userName: String?,
    val userImageUrl: String?,
)

@Composable
internal fun ActiveSessionsSection(
    sessions: List<ActiveSession>,
    idleCount: Int,
    loading: Boolean = false,
    onOpenSession: ((Int) -> Unit)? = null,
) {
    val totalCount = sessions.size + idleCount

    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text =
                    if (loading) stringResource(R.string.active_sessions_title)
                    else stringResource(R.string.active_sessions_count_fmt, totalCount),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            if (idleCount > 0) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_devices),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = stringResource(R.string.active_sessions_idle_fmt, idleCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }

        when {
            loading && sessions.isEmpty() ->
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            totalCount == 0 ->
                Text(
                    text = stringResource(R.string.active_sessions_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp),
                )
            else -> {
                val pagerState = rememberPagerState { sessions.size }
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth(),
                    pageSpacing = 12.dp,
                    key = { page -> sessions.getOrNull(page)?.id ?: page },
                ) { page ->
                    PlayingSessionCard(
                        session = sessions[page],
                        onClick = onOpenSession?.let { open -> { open(page) } },
                    )
                }
                if (sessions.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(sessions.size) { index ->
                            val selected = pagerState.currentPage == index
                            Box(
                                modifier =
                                    Modifier.padding(horizontal = 3.dp)
                                        .size(if (selected) 8.dp else 5.dp)
                                        .background(
                                            color =
                                                if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape,
                                        ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionCardFrame(
    onClick: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp)
    if (onClick != null) {
        ElevatedCard(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            elevation = elevation,
            content = content,
        )
    } else {
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            elevation = elevation,
            content = content,
        )
    }
}

@Composable
private fun PlayingSessionCard(session: ActiveSession, onClick: (() -> Unit)?) {
    val basePositionMs = session.positionMs
    val durationMs = session.durationMs

    var localPositionMs by remember(basePositionMs) { mutableLongStateOf(basePositionMs) }

    LaunchedEffect(basePositionMs, session.isPaused) {
        if (!session.isPaused) {
            while (true) {
                delay(1.seconds)
                localPositionMs += POSITION_STEP_MS
            }
        }
    }
    val progress =
        if (durationMs != null && durationMs > 0) {
            (localPositionMs.toDouble() / durationMs.toDouble()).toFloat().coerceIn(0f, 1f)
        } else null

    val deviceInfo = buildString {
        append(session.deviceName ?: stringResource(R.string.unknown_device))
        session.appName?.let { append(" · $it") }
    }
    val timeText =
        if (durationMs != null) "${formatClock(localPositionMs)} / ${formatClock(durationMs)}"
        else null
    val userName = session.userName ?: stringResource(R.string.unknown_user)

    SessionCardFrame(onClick = onClick) {
        Box(modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp)) {
            if (session.artworkUrl != null) {
                AsyncImage(
                    imageUrl = session.artworkUrl,
                    contentDescription = null,
                    modifier =
                        Modifier.matchParentSize()
                            .then(
                                if (session.isArtworkBlurred) Modifier.blur(ArtworkBlur)
                                else Modifier,
                            ),
                    contentScale = ContentScale.Crop,
                    softwareBlurFraction =
                        if (session.isArtworkBlurred) {
                            softwareBlurFraction(ArtworkBlur, windowWidthDp())
                        } else {
                            null
                        },
                )
            } else {
                Box(
                    modifier =
                        Modifier.matchParentSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow),
                )
            }

            Box(
                modifier =
                    Modifier.matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.55f),
                                0.35f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.85f),
                            ),
                        ),
            )

            Column(modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DeviceLogo(
                        appName = session.appName.orEmpty(),
                        deviceName = session.deviceName.orEmpty(),
                        iconUrl = session.deviceIconUrl,
                        logoUrl = session.deviceLogoUrl,
                        tint = Color.White,
                        logoSize = 14.dp,
                        iconSize = 16.dp,
                        iconCorner = 3.dp,
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = deviceInfo,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (session.playMethodRes != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(session.playMethodRes),
                            style =
                                MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = session.title ?: stringResource(R.string.unknown_title),
                        style =
                            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = session.subtitle.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (session.isShownPaused) {
                                SessionPausedTag()
                            }
                            if (timeText != null) {
                                Text(
                                    text = timeText,
                                    style =
                                        MaterialTheme.typography.bodySmall.copy(
                                            textDirection = TextDirection.Ltr,
                                        ),
                                    color = Color.White.copy(alpha = 0.9f),
                                )
                            }
                        }
                    }

                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(3.dp),
                            color =
                                if (session.isShownPaused) Color.White.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.primary,
                            trackColor = Color.White.copy(alpha = 0.25f),
                        )
                    }

                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SessionUserAvatar(
                            imageUrl = session.userImageUrl,
                            name = userName,
                            size = 22.dp,
                            textStyle = MaterialTheme.typography.labelSmall,
                        )
                        Text(
                            text = userName,
                            style =
                                MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionPausedTag() {
    Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.22f)) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_player_pause_filled),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = stringResource(R.string.session_paused),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
        }
    }
}
