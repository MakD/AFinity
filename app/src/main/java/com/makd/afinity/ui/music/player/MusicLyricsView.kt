package com.makd.afinity.ui.music.player

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.music.AfinityLyricLine
import com.makd.afinity.data.models.music.MusicPlaybackState
import com.makd.afinity.data.models.music.isSynced
import com.makd.afinity.ui.player.utils.KeepScreenOn
import com.makd.afinity.ui.theme.isDarkSurface
import com.makd.afinity.ui.utils.tvFocusIndication
import kotlinx.coroutines.flow.first

@Composable
fun MusicLyricsView(
    lyrics: List<AfinityLyricLine>,
    playback: MusicPlaybackState,
    isLoading: Boolean,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    MusicLyricsView(
        lyrics = lyrics,
        playback = rememberUpdatedState(playback),
        isLoading = isLoading,
        onSeek = onSeek,
        modifier = modifier,
        accentColor = accentColor,
    )
}

@Composable
fun MusicLyricsView(
    lyrics: List<AfinityLyricLine>,
    playback: State<MusicPlaybackState>,
    isLoading: Boolean,
    onSeek: ((Long) -> Unit)?,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    lineStyle: TextStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
) {
    val listState = rememberLazyListState()
    val synced = lyrics.isSynced
    val playbackState = playback
    val seekState = rememberUpdatedState(onSeek)
    val clockMs = remember {
        mutableLongStateOf(
            Snapshot.withoutReadObservation {
                playback.value.positionAt(SystemClock.uptimeMillis())
            },
        )
    }
    val isPlaying by remember(playback) { derivedStateOf { playback.value.isPlaying } }
    val currentLineIndex by
        remember(lyrics, synced) {
            derivedStateOf { if (synced) lineIndexAt(lyrics, clockMs.longValue / 1000.0) else -1 }
        }
    val isDark = isDarkSurface()

    KeepScreenOn(keepOn = isPlaying)

    LaunchedEffect(synced) { if (synced) runLyricsClock(clockMs, playbackState) }

    LaunchedEffect(currentLineIndex) {
        if (currentLineIndex >= 0) {
            listState.animateScrollToItem((currentLineIndex - 2).coerceAtLeast(0))
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            isLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = if (isDark) Color.White else MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp,
                )
            }
            lyrics.isEmpty() -> {
                Text(
                    text = stringResource(R.string.music_player_no_lyrics),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    item { Spacer(Modifier.height(48.dp)) }
                    if (!synced) {
                        item { UnsyncedLabel(isDark = isDark) }
                        items(lyrics) { line -> PlainLyricLine(text = line.text, isDark = isDark) }
                    } else {
                        itemsIndexed(lyrics) { index, line ->
                            LyricLineRow(
                                line = line,
                                nextLineStartSeconds = lyrics.getOrNull(index + 1)?.startSeconds,
                                isCurrent = index == currentLineIndex,
                                isPast = index < currentLineIndex,
                                clockMs = clockMs,
                                seekState = seekState,
                                accentColor = accentColor,
                                isDark = isDark,
                                lineStyle = lineStyle,
                            )
                        }
                    }
                    item { Spacer(Modifier.height(48.dp)) }
                }
            }
        }
    }
}

@Composable
private fun LyricLineRow(
    line: AfinityLyricLine,
    nextLineStartSeconds: Double?,
    isCurrent: Boolean,
    isPast: Boolean,
    clockMs: LongState,
    seekState: State<((Long) -> Unit)?>,
    accentColor: Color,
    isDark: Boolean,
    lineStyle: TextStyle,
) {
    val readableAccent =
        remember(accentColor, isDark) {
            if (isDark) accentColor.readableOnDark() else accentColor.readableOnLight()
        }
    val defaultLyricColor = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
    val lineAlpha =
        animateFloatAsState(
            targetValue =
                when {
                    isCurrent -> 1f
                    isPast -> 0.45f
                    else -> 0.35f
                },
            animationSpec = tween(durationMillis = 300),
            label = "lyricAlpha",
        )

    val lineScale =
        animateFloatAsState(
            targetValue = if (isCurrent) 1.05f else 1f,
            animationSpec = tween(durationMillis = 300),
            label = "lyricScale",
        )

    val textStyle =
        lineStyle.copy(fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal)
    val scaleOrigin =
        if (lineStyle.textAlign == TextAlign.Center) TransformOrigin.Center
        else TransformOrigin(0f, 0.5f)
    val clickModifier =
        if (seekState.value != null) {
            Modifier.clickable(
                indication = tvFocusIndication(),
                interactionSource = remember { MutableInteractionSource() },
            ) {
                line.startSeconds?.let { seekState.value?.invoke((it * 1000).toLong()) }
            }
        } else {
            Modifier
        }

    val rowModifier =
        Modifier.fillMaxWidth()
            .then(clickModifier)
            .padding(horizontal = 24.dp, vertical = 10.dp)
            .graphicsLayer {
                alpha = lineAlpha.value
                scaleX = lineScale.value
                scaleY = lineScale.value
                transformOrigin = scaleOrigin
            }

    if (isCurrent && line.cues.isNotEmpty()) {
        val layoutResult = remember(line) { mutableStateOf<TextLayoutResult?>(null) }

        Box(modifier = rowModifier) {
            Text(
                text = line.text,
                style = textStyle,
                color = defaultLyricColor,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = line.text,
                style = textStyle,
                color = readableAccent,
                onTextLayout = { layoutResult.value = it },
                modifier =
                    Modifier.fillMaxWidth().drawWithContent {
                        drawKaraokeFill(
                            layoutResult.value,
                            charProgressAt(line, clockMs.longValue / 1000.0, nextLineStartSeconds),
                        )
                    },
            )
        }
    } else {
        Text(
            text = line.text,
            style = textStyle,
            color = if (isCurrent) readableAccent else defaultLyricColor,
            modifier = rowModifier,
        )
    }
}

@Composable
internal fun UnsyncedLabel(isDark: Boolean) {
    Text(
        text = stringResource(R.string.music_player_lyrics_unsynced),
        style = MaterialTheme.typography.labelMedium,
        color =
            if (isDark) Color.White.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

@Composable
internal fun PlainLyricLine(text: String, isDark: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
        color = if (isDark) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
    )
}

private fun Color.readableOnDark(minLuminance: Float = 0.45f): Color {
    val current = luminance()
    if (current >= minLuminance) return this
    val lift = (((minLuminance - current) / minLuminance) * 0.7f).coerceIn(0f, 0.7f)
    return lerp(this, Color.White, lift)
}

private fun Color.readableOnLight(maxLuminance: Float = 0.35f): Color {
    val current = luminance()
    if (current <= maxLuminance) return this
    val drop = (((current - maxLuminance) / (1f - maxLuminance)) * 0.7f).coerceIn(0f, 0.7f)
    return lerp(this, Color.Black, drop)
}

private fun ContentDrawScope.drawKaraokeFill(layout: TextLayoutResult?, progress: Float) {
    if (layout == null) return
    val length = layout.layoutInput.text.length
    if (length == 0 || progress <= 0f) return

    val content = this
    val clamped = progress.coerceIn(0f, length.toFloat())
    val index = clamped.toInt().coerceIn(0, length)
    val lineIndex = layout.getLineForOffset(index.coerceAtMost(length - 1))

    if (lineIndex > 0) {
        clipRect(0f, 0f, size.width, layout.getLineBottom(lineIndex - 1)) { content.drawContent() }
    }

    val start = layout.getHorizontalPosition(index, usePrimaryDirection = true)
    val end =
        if (index < length && layout.getLineForOffset(index + 1) == lineIndex) {
            layout.getHorizontalPosition(index + 1, usePrimaryDirection = true)
        } else {
            start
        }
    val x = start + (end - start) * (clamped - index)

    clipRect(0f, layout.getLineTop(lineIndex), x, layout.getLineBottom(lineIndex)) {
        content.drawContent()
    }
}

private suspend fun runLyricsClock(
    clockMs: MutableLongState,
    playbackState: State<MusicPlaybackState>,
) {
    var epoch: Long? = null
    fun follow(sample: MusicPlaybackState) {
        val candidate = sample.positionAt(SystemClock.uptimeMillis())
        clockMs.longValue =
            if (sample.positionEpoch == epoch) maxOf(clockMs.longValue, candidate) else candidate
        epoch = sample.positionEpoch
    }
    while (true) {
        val sample = playbackState.value
        if (sample.isPlaying) {
            withFrameNanos { follow(playbackState.value) }
        } else {
            follow(sample)
            snapshotFlow { playbackState.value }.first { it !== sample }
        }
    }
}

private fun lineIndexAt(lyrics: List<AfinityLyricLine>, seconds: Double): Int {
    if (lyrics.isEmpty()) return -1
    var low = 0
    var high = lyrics.lastIndex
    var result = 0
    while (low <= high) {
        val mid = (low + high) / 2
        if ((lyrics[mid].startSeconds ?: Double.MAX_VALUE) <= seconds) {
            result = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return result
}

private fun charProgressAt(
    line: AfinityLyricLine,
    seconds: Double,
    nextLineStartSeconds: Double?,
): Float {
    val cues = line.cues
    if (cues.isEmpty()) return 0f

    for (index in cues.indices) {
        val cue = cues[index]
        if (seconds < cue.startSeconds) return cue.position.toFloat()

        val end =
            cue.endSeconds
                ?: cues.getOrNull(index + 1)?.startSeconds
                ?: nextLineStartSeconds
                ?: (cue.startSeconds + 0.5)

        if (seconds < end) {
            val span = (end - cue.startSeconds).coerceAtLeast(0.001)
            val fraction = ((seconds - cue.startSeconds) / span).coerceIn(0.0, 1.0)
            return cue.position + (cue.endPosition - cue.position) * fraction.toFloat()
        }
    }
    return line.text.length.toFloat()
}
