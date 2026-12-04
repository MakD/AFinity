package com.makd.afinity.ui.audiobookshelf.rewind

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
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
import com.makd.afinity.ui.components.formatRuntimeSeconds
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

internal const val SHARE_IMAGE_WIDTH_PX = 1080
internal const val SHARE_IMAGE_HEIGHT_PX = 1920
private const val DESIGN_WIDTH = 360f
private val DesignWidth = 360.dp
private val DesignHeight = 640.dp
private val WallFade = 120.dp
private const val WALL_COLUMNS = 6
private const val WALL_ROWS = 7

private object ShareColors {
    val Background = Color(0xFF1B1530)
    val Accent = Color(0xFFD0BCFF)
    val Hours = Color(0xFFEADDFF)
    val Author = Color(0xFFFFB1C1)
    val Voice = Color(0xFF8DF0E0)
    val Month = Color(0xFFFFDCC2)
    val Books = Color(0xFFE8C6FF)
    val Longest = Color(0xFFB2C5FF)
    val Tiles =
        listOf(
            Color(0xFF5A5482),
            Color(0xFF965243),
            Color(0xFF50787A),
            Color(0xFF4F7E70),
            Color(0xFF7B4F8C),
            Color(0xFF8C6A3F),
            Color(0xFF3F5F8C),
            Color(0xFF6B4F4F),
        )
}

@Composable
internal fun RewindShareImageAt(
    widthPx: Float,
    rewind: AbsRewind,
    covers: Map<String, ImageBitmap>,
) {
    CompositionLocalProvider(
        LocalDensity provides Density(widthPx / DESIGN_WIDTH, fontScale = 1f),
    ) {
        RewindShareImage(rewind = rewind, covers = covers)
    }
}

@Composable
internal fun RewindShareImagePreview(
    width: Dp,
    rewind: AbsRewind,
    covers: Map<String, ImageBitmap>,
    modifier: Modifier = Modifier,
) {
    val widthPx = with(LocalDensity.current) { width.toPx() }
    Box(modifier = modifier.size(width, width * (DesignHeight / DesignWidth)).clipToBounds()) {
        RewindShareImageAt(widthPx = widthPx, rewind = rewind, covers = covers)
    }
}

@Composable
internal fun RewindShareImageRecorder(
    layer: GraphicsLayer,
    rewind: AbsRewind,
    covers: Map<String, ImageBitmap>,
) {
    Box(
        modifier =
            Modifier.layout { measurable, _ ->
                    val placeable =
                        measurable.measure(
                            Constraints.fixed(SHARE_IMAGE_WIDTH_PX, SHARE_IMAGE_HEIGHT_PX),
                        )
                    layout(0, 0) { placeable.place(0, 0) }
                }
                .drawWithContent { layer.record { this@drawWithContent.drawContent() } },
    ) {
        RewindShareImageAt(
            widthPx = SHARE_IMAGE_WIDTH_PX.toFloat(),
            rewind = rewind,
            covers = covers,
        )
    }
}

@Composable
private fun RewindShareImage(rewind: AbsRewind, covers: Map<String, ImageBitmap>) {
    val hours = (rewind.totalSeconds / 3600).toInt()
    val locale = Locale.getDefault()
    val stats = buildList {
        rewind.authors.firstOrNull()?.let {
            add(
                ShareStat(
                    stringResource(R.string.rewind_card_top_author),
                    it.name,
                    ShareColors.Author,
                ),
            )
        }
        rewind.narrator?.let {
            add(
                ShareStat(
                    stringResource(R.string.rewind_card_top_voice),
                    it.name,
                    ShareColors.Voice,
                ),
            )
        }
        rewind.month?.let {
            val name =
                java.time.Month.of(it.month + 1)
                    .getDisplayName(JavaTextStyle.FULL_STANDALONE, locale)
            add(
                ShareStat(
                    stringResource(R.string.rewind_card_month),
                    stringResource(
                        R.string.rewind_image_month_fmt,
                        name,
                        formatRuntimeSeconds(it.time),
                    ),
                    ShareColors.Month,
                ),
            )
        }
        add(
            ShareStat(
                stringResource(R.string.rewind_card_books),
                stringResource(
                    R.string.rewind_card_books_fmt,
                    rewind.booksListened,
                    rewind.booksFinished,
                ),
                ShareColors.Books,
            ),
        )
    }
    Box(
        modifier =
            Modifier.requiredSize(DesignWidth, DesignHeight)
                .background(ShareColors.Background)
                .clipToBounds(),
    ) {
        CoverWall(rewind.wallCoverUrls, covers)
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.weight(1f))
            Column(
                modifier =
                    Modifier.fillMaxWidth()
                        .drawBehind {
                            drawRect(
                                Brush.verticalGradient(
                                    0f to ShareColors.Background.copy(alpha = 0f),
                                    1f to ShareColors.Background,
                                    startY = 0f,
                                    endY = WallFade.toPx(),
                                ),
                            )
                        }
                        .padding(start = 26.dp, end = 26.dp, top = WallFade, bottom = 16.dp),
            ) {
                Text(
                    text = stringResource(R.string.rewind_image_kicker_fmt, rewind.year),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = ShareColors.Accent,
                )
                Text(
                    text =
                        buildAnnotatedString {
                            append(stringResource(R.string.rewind_word))
                            withStyle(SpanStyle(color = ShareColors.Accent)) { append(".") }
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
                        text = hours.toString(),
                        style = MaterialTheme.typography.displayLarge,
                        fontSize = 96.sp,
                        lineHeight = 0.86.em,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.05).em,
                        color = ShareColors.Hours,
                        maxLines = 1,
                    )
                    Column(modifier = Modifier.padding(bottom = 4.dp)) {
                        Text(
                            text = pluralStringResource(R.plurals.rewind_hours_unit, hours),
                            style = MaterialTheme.typography.titleLarge,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                        )
                        Text(
                            text = stringResource(R.string.rewind_image_of_stories),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                        )
                    }
                }
                Column(
                    modifier = Modifier.padding(top = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    stats.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            pair.forEach { stat -> ShareStatCell(stat, Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                rewind.longest?.let { book ->
                    LongestStrip(
                        title = book.title.orEmpty(),
                        length = formatRuntimeSeconds(book.duration),
                        cover = rewind.longestCoverUrl?.let(covers::get),
                        modifier = Modifier.padding(top = 20.dp),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ShareColors.Accent,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(R.string.service_name_audiobookshelf),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.55f),
                    )
                }
            }
        }
    }
}

private data class ShareStat(val label: String, val value: String, val color: Color)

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
private fun LongestStrip(
    title: String,
    length: String,
    cover: ImageBitmap?,
    modifier: Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoverSquare(cover = cover, index = 4, corner = 7.dp, modifier = Modifier.size(40.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text =
                    stringResource(R.string.rewind_image_longest_fmt, length)
                        .uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = ShareColors.Longest,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CoverWall(urls: List<String>, covers: Map<String, ImageBitmap>) {
    Column(
        modifier =
            Modifier.offset(x = (-80).dp, y = (-60).dp)
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                .requiredWidth(520.dp)
                .graphicsLayer { rotationZ = -14f },
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        repeat(WALL_ROWS) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                repeat(WALL_COLUMNS) { column ->
                    val index = row * WALL_COLUMNS + column
                    val url = if (urls.isEmpty()) null else urls[index % urls.size]
                    CoverSquare(
                        cover = url?.let(covers::get),
                        index = index,
                        corner = 9.dp,
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CoverSquare(cover: ImageBitmap?, index: Int, corner: Dp, modifier: Modifier) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(corner))
                .background(ShareColors.Tiles[index % ShareColors.Tiles.size]),
    ) {
        if (cover != null) {
            Image(
                bitmap = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
