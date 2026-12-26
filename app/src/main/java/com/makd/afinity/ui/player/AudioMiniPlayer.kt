package com.makd.afinity.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.BookChapter
import com.makd.afinity.data.models.player.SeekStep
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.PlayPauseIcon
import com.makd.afinity.ui.player.components.BufferingIndicator
import com.makd.afinity.ui.player.components.MiniPlayerCoverSize
import com.makd.afinity.ui.player.components.MiniPlayerPadding
import com.makd.afinity.ui.player.components.PlayerSheetState
import com.makd.afinity.ui.player.components.miniPlayerControls
import com.makd.afinity.ui.player.components.miniPlayerCover
import com.makd.afinity.ui.player.components.miniPlayerFill
import com.makd.afinity.ui.player.components.miniPlayerText
import com.makd.afinity.ui.player.components.rememberDominantColor
import kotlinx.coroutines.flow.collectLatest

@Stable
class AudioMiniPlayerActions(
    val onPlayPause: () -> Unit,
    val onBackward: () -> Unit,
    val onForward: () -> Unit,
    val onStop: () -> Unit,
    val onOpen: () -> Unit,
)

sealed class AudioMiniPlayerState {
    abstract val isPlaying: Boolean
    abstract val isBuffering: Boolean
    abstract val coverUrl: String?

    data class Abs(
        val title: String,
        val author: String?,
        val currentChapter: BookChapter?,
        override val coverUrl: String?,
        val coverImageUrl: String?,
        override val isPlaying: Boolean,
        override val isBuffering: Boolean,
        val seekBackStep: SeekStep,
        val seekForwardStep: SeekStep,
    ) : AudioMiniPlayerState()

    data class Music(
        val title: String,
        val artist: String?,
        override val coverUrl: String?,
        val blurHash: String?,
        override val isPlaying: Boolean,
        override val isBuffering: Boolean,
    ) : AudioMiniPlayerState()
}

internal const val MINI_PLAYER_COVER_PX = 144

@Composable
fun AudioMiniPlayer(
    state: AudioMiniPlayerState,
    progress: () -> Float,
    sheet: PlayerSheetState,
    onPlayPauseClick: () -> Unit,
    onBackward: () -> Unit,
    onForward: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animatedProgress = remember {
        Animatable(Snapshot.withoutReadObservation(progress), MiniPlayerProgressThreshold)
    }
    val currentProgress by rememberUpdatedState(progress)
    LaunchedEffect(animatedProgress) {
        snapshotFlow { currentProgress() }
            .collectLatest { target ->
                animatedProgress.animateTo(target, MiniPlayerProgressSpring)
            }
    }

    val defaultColor = MaterialTheme.colorScheme.primaryContainer
    val dominantColor = rememberDominantColor(url = state.coverUrl, defaultColor = defaultColor)
    val animatedDominantColor by animateColorAsState(targetValue = dominantColor, label = "color")

    val interactionSource = remember { MutableInteractionSource() }
    val hasControls = { sheet.miniControlsAlpha > 0f }

    Box(modifier = modifier) {
        Box(
            modifier =
                Modifier.matchParentSize()
                    .miniPlayerFill(sheet)
                    .clip(RoundedCornerShape(32.dp))
                    .drawBehind {
                        drawRect(
                            color = animatedDominantColor.copy(alpha = 0.35f),
                            size =
                                Size(
                                    width = size.width * animatedProgress.value,
                                    height = size.height,
                                ),
                        )
                    }
                    .indication(interactionSource, LocalIndication.current),
        )
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                    .padding(MiniPlayerPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier.miniPlayerCover(sheet)
                        .size(MiniPlayerCoverSize)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                if (state.coverUrl != null || state is AudioMiniPlayerState.Music) {
                    val title =
                        when (state) {
                            is AudioMiniPlayerState.Abs -> state.title
                            is AudioMiniPlayerState.Music -> state.title
                        }
                    AsyncImage(
                        imageUrl =
                            when (state) {
                                is AudioMiniPlayerState.Abs -> state.coverImageUrl
                                is AudioMiniPlayerState.Music -> state.coverUrl
                            },
                        contentDescription = title,
                        blurHash = (state as? AudioMiniPlayerState.Music)?.blurHash,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                        targetWidth = 48.dp,
                        targetHeight = 48.dp,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f).miniPlayerText(sheet).padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                when (state) {
                    is AudioMiniPlayerState.Abs -> AbsTextContent(state)
                    is AudioMiniPlayerState.Music -> MusicTextContent(state)
                }
            }

            Row(
                modifier = Modifier.miniPlayerControls(sheet),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { if (hasControls()) onBackward() }) {
                    Icon(
                        painter =
                            painterResource(
                                when (state) {
                                    is AudioMiniPlayerState.Abs -> state.seekBackStep.backIcon
                                    is AudioMiniPlayerState.Music -> R.drawable.ic_player_skip_back
                                },
                            ),
                        contentDescription =
                            when (state) {
                                is AudioMiniPlayerState.Abs ->
                                    stringResource(
                                        R.string.cd_rewind_seconds_fmt,
                                        state.seekBackStep.seconds,
                                    )
                                is AudioMiniPlayerState.Music ->
                                    stringResource(R.string.cd_previous)
                            },
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }

                IconButton(onClick = { if (hasControls()) onPlayPauseClick() }) {
                    PlayPauseIcon(
                        isPlaying = state.isPlaying,
                        size = 32.dp,
                        tint = MaterialTheme.colorScheme.onSurface,
                        isBuffering = state.isBuffering && state.isPlaying,
                        bufferingIndicator = {
                            BufferingIndicator(
                                size = 22.dp,
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        },
                    )
                }

                IconButton(onClick = { if (hasControls()) onForward() }) {
                    Icon(
                        painter =
                            painterResource(
                                when (state) {
                                    is AudioMiniPlayerState.Abs -> state.seekForwardStep.forwardIcon
                                    is AudioMiniPlayerState.Music ->
                                        R.drawable.ic_player_skip_forward
                                },
                            ),
                        contentDescription =
                            when (state) {
                                is AudioMiniPlayerState.Abs ->
                                    stringResource(
                                        R.string.cd_forward_seconds_fmt,
                                        state.seekForwardStep.seconds,
                                    )
                                is AudioMiniPlayerState.Music -> stringResource(R.string.cd_next)
                            },
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun AbsTextContent(state: AudioMiniPlayerState.Abs) {
    val chapter = state.currentChapter
    if (chapter != null && chapter.title.isNotBlank()) {
        Text(
            text = chapter.title,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier =
                Modifier.basicMarquee(
                    iterations = if (state.isPlaying) Int.MAX_VALUE else 0,
                    velocity = 30.dp,
                ),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = state.title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    } else {
        Text(
            text = state.title,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier =
                Modifier.basicMarquee(
                    iterations = if (state.isPlaying) Int.MAX_VALUE else 0,
                    velocity = 30.dp,
                ),
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (state.author != null) {
            Text(
                text = state.author,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MusicTextContent(state: AudioMiniPlayerState.Music) {
    Text(
        text = state.title,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        modifier =
            Modifier.basicMarquee(
                iterations = if (state.isPlaying) Int.MAX_VALUE else 0,
                velocity = 30.dp,
            ),
        color = MaterialTheme.colorScheme.onSurface,
    )
    if (state.artist != null) {
        Text(
            text = state.artist,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val MiniPlayerProgressThreshold = 0.01f
private val MiniPlayerProgressSpring = spring(visibilityThreshold = MiniPlayerProgressThreshold)

fun audiobookMiniPlayerProgress(
    currentChapter: BookChapter?,
    currentTime: Double,
    duration: Double,
): Float =
    if (currentChapter != null) {
        val dur = currentChapter.end - currentChapter.start
        if (dur > 0) ((currentTime - currentChapter.start) / dur).toFloat().coerceIn(0f, 1f) else 0f
    } else {
        if (duration > 0) (currentTime / duration).toFloat().coerceIn(0f, 1f) else 0f
    }

fun musicMiniPlayerProgress(positionMs: Long, durationMs: Long): Float =
    if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
