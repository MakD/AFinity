package com.makd.afinity.ui.rewind.year

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.ui.rewind.RewindLockup
import com.makd.afinity.ui.rewind.RewindTileColors

private const val SHARE_WIDTH_PX = 1080
private const val SHARE_HEIGHT_PX = 1920
private const val DESIGN_WIDTH = 360f
private val DesignWidth = 360.dp
private val DesignHeight = 640.dp
private val WallFade = 120.dp
private val WallRowHeight = 96.dp
private const val WALL_ROWS = 6
private const val WALL_PER_ROW = 9

@Composable
private fun YearShareImageAt(widthPx: Float, year: YourYear, covers: Map<String, ImageBitmap>) {
    CompositionLocalProvider(
        LocalDensity provides Density(widthPx / DESIGN_WIDTH, fontScale = 1f),
    ) {
        YearShareImage(year = year, covers = covers)
    }
}

@Composable
internal fun YearShareImagePreview(
    width: Dp,
    year: YourYear,
    covers: Map<String, ImageBitmap>,
    modifier: Modifier = Modifier,
) {
    val widthPx = with(LocalDensity.current) { width.toPx() }
    Box(modifier = modifier.size(width, width * (DesignHeight / DesignWidth)).clipToBounds()) {
        YearShareImageAt(widthPx = widthPx, year = year, covers = covers)
    }
}

@Composable
internal fun YearShareImageRecorder(
    layer: GraphicsLayer,
    year: YourYear,
    covers: Map<String, ImageBitmap>,
) {
    Box(
        modifier =
            Modifier.layout { measurable, _ ->
                    val placeable =
                        measurable.measure(Constraints.fixed(SHARE_WIDTH_PX, SHARE_HEIGHT_PX))
                    layout(0, 0) { placeable.place(0, 0) }
                }
                .drawWithContent { layer.record { this@drawWithContent.drawContent() } },
    ) {
        YearShareImageAt(widthPx = SHARE_WIDTH_PX.toFloat(), year = year, covers = covers)
    }
}

private data class SharePart(
    val label: String,
    val ms: Long,
    val color: Color,
    val estimate: Boolean,
)

private data class ShareStat(val label: String, val value: String, val color: Color)

@Composable
private fun YearShareImage(year: YourYear, covers: Map<String, ImageBitmap>) {
    val recap = year.recap
    val books = recap.audiobooks
    val parts =
        listOf(
                SharePart(
                    stringResource(R.string.year_part_movies),
                    recap.movieMs,
                    YearColors.MoviesAccent,
                    true,
                ),
                SharePart(
                    stringResource(R.string.year_part_shows),
                    recap.showMs,
                    YearColors.ShowsAccent,
                    true,
                ),
                SharePart(
                    stringResource(R.string.year_part_music),
                    recap.musicMs,
                    YearColors.ArtistAccent,
                    true,
                ),
                SharePart(
                    stringResource(R.string.rewind_mix_audiobooks),
                    books?.bookMs ?: 0L,
                    YearColors.IntroAccent,
                    false,
                ),
                SharePart(
                    stringResource(R.string.rewind_mix_podcasts),
                    books?.podcastMs ?: 0L,
                    YearColors.ForgottenAccent,
                    false,
                ),
            )
            .filter { it.ms > 0L }
            .sortedByDescending { it.ms }
    val totalHours = hoursOf(parts.sumOf { it.ms })
    val stats =
        listOfNotNull(
            recap.topShows.firstOrNull()?.let {
                ShareStat(
                    stringResource(R.string.year_card_top_show),
                    it.name,
                    YearColors.ShowsAccent,
                )
            },
            recap.topArtist?.let {
                ShareStat(
                    stringResource(R.string.year_card_top_artist),
                    it.name,
                    YearColors.ArtistAccent,
                )
            },
            books?.topAuthor?.let {
                ShareStat(
                    stringResource(R.string.rewind_card_top_author),
                    it,
                    YearColors.SongsAccent,
                )
            },
            recap.topMovies.firstOrNull()?.let {
                ShareStat(
                    stringResource(R.string.year_card_top_movie),
                    it.name,
                    YearColors.MoviesAccent,
                )
            },
        )
    Box(
        modifier =
            Modifier.requiredSize(DesignWidth, DesignHeight)
                .background(YearColors.Intro)
                .clipToBounds(),
    ) {
        MixedWall(year = year, covers = covers)
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.weight(1f))
            Column(
                modifier =
                    Modifier.fillMaxWidth()
                        .drawBehind {
                            drawRect(
                                Brush.verticalGradient(
                                    0f to YearColors.Intro.copy(alpha = 0f),
                                    1f to YearColors.Intro,
                                    startY = 0f,
                                    endY = WallFade.toPx(),
                                ),
                            )
                        }
                        .padding(start = 26.dp, end = 26.dp, top = WallFade, bottom = 16.dp),
            ) {
                Text(
                    text = stringResource(R.string.rewind_image_kicker_fmt, recap.year),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = YearColors.IntroAccent,
                )
                Text(
                    text =
                        buildAnnotatedString {
                            append(stringResource(R.string.rewind_word))
                            withStyle(SpanStyle(color = YearColors.IntroAccent)) { append(".") }
                        },
                    style = MaterialTheme.typography.displayMedium,
                    fontSize = 44.sp,
                    lineHeight = 1.em,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.03).em,
                    color = Color.White,
                    maxLines = 1,
                )
                Row(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = totalHours.toString(),
                        style = MaterialTheme.typography.displayLarge,
                        fontSize = 96.sp,
                        lineHeight = 0.86.em,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.05).em,
                        color = YearColors.AudiobooksAccent,
                        maxLines = 1,
                    )
                    Column(modifier = Modifier.padding(bottom = 4.dp)) {
                        Text(
                            text = pluralStringResource(R.plurals.rewind_hours_unit, totalHours),
                            style = MaterialTheme.typography.titleLarge,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                        )
                        Text(
                            text = stringResource(R.string.year_image_of_everything),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                        )
                    }
                }
                if (parts.size > 1) {
                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .padding(top = 16.dp)
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        parts.forEach { part ->
                            Box(
                                modifier =
                                    Modifier.weight(part.ms.toFloat())
                                        .height(10.dp)
                                        .background(
                                            if (part.estimate) part.color.copy(alpha = 0.3f)
                                            else part.color,
                                        ),
                            )
                        }
                    }
                    FlowRow(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        parts.forEach { part ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier.size(7.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(part.color),
                                )
                                Text(
                                    text =
                                        stringResource(
                                            R.string.year_song_by_fmt,
                                            part.label,
                                            stringResource(
                                                R.string.rewind_hours_compact_fmt,
                                                hoursOf(part.ms),
                                            ),
                                        ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.8f),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                Column(
                    modifier = Modifier.padding(top = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    stats.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            pair.forEach { stat -> ShareStatCell(stat, Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RewindLockup(
                        fontSize = 14.sp,
                        logoSize = 16.dp,
                        year = recap.year,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text =
                            if (books != null)
                                stringResource(R.string.year_image_sources_fmt, year.serverName)
                            else year.serverName,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.55f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareStatCell(stat: ShareStat, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(
            text = stat.label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            color = stat.color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stat.value,
            style = MaterialTheme.typography.titleMedium,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun MixedWall(year: YourYear, covers: Map<String, ImageBitmap>) {
    val tiles = year.wall
    Column(
        modifier =
            Modifier.offset(y = (-60).dp)
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                .requiredWidth(560.dp)
                .graphicsLayer { rotationZ = -14f },
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        repeat(WALL_ROWS) { row ->
            Row(
                modifier = Modifier.wrapContentWidth(align = Alignment.Start, unbounded = true),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                repeat(WALL_PER_ROW) { column ->
                    val index = row * WALL_PER_ROW + column + row * 3
                    val tile = if (tiles.isEmpty()) null else tiles[index % tiles.size]
                    val width =
                        if (tile?.poster == true) WallRowHeight * (2f / 3f) else WallRowHeight
                    Box(
                        modifier =
                            Modifier.width(width)
                                .height(WallRowHeight)
                                .clip(RoundedCornerShape(9.dp))
                                .background(RewindTileColors[index % RewindTileColors.size]),
                    ) {
                        tile?.url?.let(covers::get)?.let { bitmap ->
                            Image(
                                bitmap = bitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}
