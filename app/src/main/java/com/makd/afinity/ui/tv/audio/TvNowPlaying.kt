package com.makd.afinity.ui.tv.audio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.tvhome.OtherAppMusic
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.player.AudioMiniPlayerActions
import com.makd.afinity.ui.player.AudioMiniPlayerState
import com.makd.afinity.ui.tv.components.TvMenuHeader
import com.makd.afinity.ui.tv.components.tvActionContainerColor
import com.makd.afinity.ui.tv.components.tvActionContentColor
import com.makd.afinity.ui.utils.LocalTvTopBarFocus
import com.makd.afinity.ui.utils.tvTopBarReturnTarget

private val ButtonHeight = 36.dp
private val CoverSize = 28.dp
private val CoverModifier = Modifier.size(CoverSize).clip(CircleShape)
private val TitleMaxWidth = 130.dp

private val ProgressWidth = 2.dp
private const val OPEN_MILLIS = 150
private const val NOW_PLAYING_BUTTON = "now_playing"

@Immutable
sealed interface TvNowPlaying {
    val title: String
    val isPlaying: Boolean
    val progress: (() -> Float)?
    val onOpen: () -> Unit

    data class FromAfinity(
        val state: AudioMiniPlayerState,
        val actions: AudioMiniPlayerActions,
        override val progress: () -> Float,
    ) : TvNowPlaying {
        override val title: String
            get() =
                when (state) {
                    is AudioMiniPlayerState.Abs -> state.title
                    is AudioMiniPlayerState.Music -> state.title
                }

        override val isPlaying: Boolean
            get() = state.isPlaying

        override val onOpen: () -> Unit
            get() = actions.onOpen
    }

    data class FromOtherApp(
        val music: OtherAppMusic,
        val actions: OtherAppMusicActions,
        override val progress: (() -> Float)?,
    ) : TvNowPlaying {
        override val title: String
            get() = music.title

        override val isPlaying: Boolean
            get() = music.isPlaying

        override val onOpen: () -> Unit
            get() = actions.onOpen
    }
}

@Stable
class OtherAppMusicActions(
    val onOpen: () -> Unit,
    val onPlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
)

val LocalTvNowPlaying = compositionLocalOf<TvNowPlaying?> { null }

@Composable
internal fun TvNowPlayingButton(nowPlaying: TvNowPlaying, isCompact: Boolean) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val focusManager = LocalFocusManager.current
    val title = nowPlaying.title
    val topBarFocus = LocalTvTopBarFocus.current

    Box {
        Row(
            modifier =
                Modifier.tvTopBarReturnTarget(NOW_PLAYING_BUTTON)
                    .height(ButtonHeight)
                    .background(tvActionContainerColor(isFocused), CircleShape)
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.cd_music_now_playing),
                        onLongClickLabel = stringResource(R.string.cd_music_more_options),
                        onLongClick = { isMenuOpen = true },
                        onClick = {
                            topBarFocus?.onRowFocused(NOW_PLAYING_BUTTON)
                            nowPlaying.onOpen()
                        },
                    )
                    .semantics { contentDescription = title },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProgressRing(
                progress = nowPlaying.progress,
                isPlaying = nowPlaying.isPlaying,
                isFocused = isFocused,
            ) {
                NowPlayingCover(nowPlaying)
            }
            AnimatedVisibility(
                visible = !isCompact || isFocused || isMenuOpen,
                enter = fadeIn(tween(OPEN_MILLIS)) + expandHorizontally(tween(OPEN_MILLIS)),
                exit = fadeOut(tween(OPEN_MILLIS)) + shrinkHorizontally(tween(OPEN_MILLIS)),
            ) {
                NowPlayingTitle(
                    title = title,
                    isPlaying = nowPlaying.isPlaying,
                    isFocused = isFocused,
                )
            }
        }
        AfinityActionMenu(
            expanded = isMenuOpen,
            onDismissRequest = { isMenuOpen = false },
            header =
                (nowPlaying as? TvNowPlaying.FromOtherApp)?.let {
                    { OtherAppHeader(it.music) }
                },
            actions =
                when (nowPlaying) {
                    is TvNowPlaying.FromAfinity ->
                        nowPlayingActions(
                            state = nowPlaying.state,
                            actions = nowPlaying.actions,
                            onStop = {
                                focusManager.moveFocus(FocusDirection.Next)
                                nowPlaying.actions.onStop()
                            },
                        )
                    is TvNowPlaying.FromOtherApp ->
                        otherAppActions(nowPlaying.music, nowPlaying.actions)
                },
        )
    }
}

@Composable
private fun NowPlayingTitle(title: String, isPlaying: Boolean, isFocused: Boolean) {
    val contentColor = tvActionContentColor(isFocused)
    Row(
        modifier = Modifier.padding(start = 6.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = TitleMaxWidth),
        )
        Icon(
            painter =
                painterResource(
                    if (isPlaying) R.drawable.ic_volume_up else R.drawable.ic_player_pause_filled,
                ),
            contentDescription = null,
            tint = if (isFocused) contentColor else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun ProgressRing(
    progress: (() -> Float)?,
    isPlaying: Boolean,
    isFocused: Boolean,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val contentColor = tvActionContentColor(isFocused)
    val trackColor = contentColor.copy(alpha = 0.2f)
    val progressColor =
        when {
            isFocused -> contentColor
            isPlaying -> colors.primary
            else -> colors.onSurfaceVariant
        }
    Box(
        modifier =
            Modifier.size(ButtonHeight).drawBehind {
                if (progress == null) return@drawBehind
                val width = ProgressWidth.toPx()
                val topLeft = Offset(width / 2, width / 2)
                val ringSize = Size(size.width - width, size.height - width)
                val stroke = Stroke(width = width, cap = StrokeCap.Round)
                drawArc(trackColor, 0f, 360f, false, topLeft, ringSize, style = stroke)
                drawArc(
                    color = progressColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress().coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = ringSize,
                    style = stroke,
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun NowPlayingCover(nowPlaying: TvNowPlaying) {
    when (nowPlaying) {
        is TvNowPlaying.FromAfinity -> AfinityCover(nowPlaying.state)
        is TvNowPlaying.FromOtherApp -> OtherAppCover(nowPlaying.music)
    }
}

@Composable
private fun OtherAppCover(music: OtherAppMusic) {
    val picture = music.cover ?: music.appIcon.takeIf { music.coverUrl == null }
    if (picture != null) {
        Image(
            bitmap = remember(picture) { picture.asImageBitmap() },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Medium,
            modifier = CoverModifier.background(MaterialTheme.colorScheme.surfaceVariant),
        )
        return
    }
    AsyncImage(
        imageUrl = music.coverUrl,
        contentDescription = null,
        error =
            remember(music.appIcon) {
                music.appIcon?.let { BitmapPainter(it.asImageBitmap()) }
            },
        contentScale = ContentScale.Crop,
        targetWidth = CoverSize,
        targetHeight = CoverSize,
        modifier = CoverModifier.background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

@Composable
private fun AfinityCover(state: AudioMiniPlayerState) {
    AsyncImage(
        imageUrl =
            when (state) {
                is AudioMiniPlayerState.Abs -> state.coverImageUrl
                is AudioMiniPlayerState.Music -> state.coverUrl
            },
        contentDescription = null,
        blurHash = (state as? AudioMiniPlayerState.Music)?.blurHash,
        contentScale = ContentScale.Crop,
        targetWidth = CoverSize,
        targetHeight = CoverSize,
        modifier = CoverModifier.background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

@Composable
private fun nowPlayingActions(
    state: AudioMiniPlayerState,
    actions: AudioMiniPlayerActions,
    onStop: () -> Unit,
): List<DetailMenuAction> =
    listOf(
        playPauseAction(isPlaying = state.isPlaying, onClick = actions.onPlayPause),
        DetailMenuAction(
            label =
                when (state) {
                    is AudioMiniPlayerState.Abs ->
                        stringResource(
                            R.string.cd_forward_seconds_fmt,
                            state.seekForwardStep.seconds,
                        )
                    is AudioMiniPlayerState.Music -> stringResource(R.string.cd_next)
                },
            iconRes =
                when (state) {
                    is AudioMiniPlayerState.Abs -> state.seekForwardStep.forwardIcon
                    is AudioMiniPlayerState.Music -> R.drawable.ic_player_skip_forward
                },
            onClick = actions.onForward,
        ),
        DetailMenuAction(
            label =
                when (state) {
                    is AudioMiniPlayerState.Abs ->
                        stringResource(R.string.cd_rewind_seconds_fmt, state.seekBackStep.seconds)
                    is AudioMiniPlayerState.Music -> stringResource(R.string.cd_previous)
                },
            iconRes =
                when (state) {
                    is AudioMiniPlayerState.Abs -> state.seekBackStep.backIcon
                    is AudioMiniPlayerState.Music -> R.drawable.ic_player_skip_back
                },
            onClick = actions.onBackward,
        ),
        DetailMenuAction(
            label = stringResource(R.string.tv_now_playing_stop),
            iconRes = R.drawable.ic_player_stop_filled,
            onClick = onStop,
        ),
    )

@Composable
private fun playPauseAction(isPlaying: Boolean, onClick: () -> Unit): DetailMenuAction =
    DetailMenuAction(
        label = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
        iconRes =
            if (isPlaying) R.drawable.ic_player_pause_filled else R.drawable.ic_player_play_filled,
        onClick = onClick,
    )

@Composable
private fun OtherAppHeader(music: OtherAppMusic) {
    TvMenuHeader(title = music.title, details = listOfNotNull(music.artist, music.appName))
}

@Composable
private fun otherAppActions(
    music: OtherAppMusic,
    actions: OtherAppMusicActions,
): List<DetailMenuAction> = buildList {
    add(playPauseAction(isPlaying = music.isPlaying, onClick = actions.onPlayPause))
    if (music.canSkipToNext) {
        add(
            DetailMenuAction(
                label = stringResource(R.string.cd_next),
                iconRes = R.drawable.ic_player_skip_forward,
                onClick = actions.onNext,
            ),
        )
    }
    if (music.canSkipToPrevious) {
        add(
            DetailMenuAction(
                label = stringResource(R.string.cd_previous),
                iconRes = R.drawable.ic_player_skip_back,
                onClick = actions.onPrevious,
            ),
        )
    }
}
