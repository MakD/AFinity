package com.makd.afinity.ui.rewind

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.formatRuntimeSeconds
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

internal val RewindMaxWidth = 520.dp
internal val RewindChromeSpace = 72.dp
internal val RewindLandscapeMaxWidth = 1040.dp
internal val LandscapeChromeSpace = 68.dp
internal val LandscapeSidePadding = 32.dp
internal val LandscapeBottomPadding = 16.dp
internal val LandscapePaneGap = 36.dp
internal val PageSidePadding = 28.dp
internal val PageTopGap = 24.dp
private val PageBottomPadding = 40.dp
private const val MIN_HERO_SP = 32f

internal val RewindTileColors =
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

internal val WaveHeights =
    listOf(
        18,
        30,
        52,
        40,
        76,
        96,
        64,
        110,
        84,
        128,
        100,
        70,
        118,
        90,
        54,
        80,
        136,
        104,
        72,
        96,
        120,
        66,
        44,
        88,
        112,
        60,
        36,
        74,
        50,
        30,
        46,
        26,
        16,
        10,
    )

internal data class RewindSpace(val width: Dp, val height: Dp)

internal val LocalRewindTwoPane = staticCompositionLocalOf { false }

internal fun isRewindLandscape(width: Dp, height: Dp): Boolean = width > height

@Composable
internal fun RewindPage(
    background: Color,
    content: @Composable ColumnScope.(RewindSpace) -> Unit,
) {
    RewindPage(background = background, lead = content, detail = null)
}

@Composable
internal fun RewindPage(
    background: Color,
    lead: @Composable ColumnScope.(RewindSpace) -> Unit,
    detail: (@Composable ColumnScope.(RewindSpace) -> Unit)?,
    gap: Dp? = 24.dp,
    leadWeight: Float = 1f,
) {
    BoxWithConstraints(
        modifier =
            Modifier.fillMaxSize()
                .background(background)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        val pageHeight = maxHeight
        if (isRewindLandscape(maxWidth, maxHeight)) {
            RewindPanes(
                pageWidth = maxWidth,
                pageHeight = pageHeight,
                lead = lead,
                detail = detail,
                leadWeight = leadWeight,
            )
        } else {
            RewindPortraitColumn(maxWidth, pageHeight, lead, detail, gap)
        }
    }
}

@Composable
private fun RewindPortraitColumn(
    pageWidth: Dp,
    pageHeight: Dp,
    lead: @Composable ColumnScope.(RewindSpace) -> Unit,
    detail: (@Composable ColumnScope.(RewindSpace) -> Unit)?,
    gap: Dp?,
) {
    val space =
        RewindSpace(
            width = min(pageWidth, RewindMaxWidth) - PageSidePadding * 2,
            height =
                (pageHeight - RewindChromeSpace - PageTopGap - PageBottomPadding).coerceAtLeast(
                    0.dp,
                ),
        )
    Column(
        modifier =
            Modifier.widthIn(max = RewindMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = pageHeight)
                .padding(
                    start = PageSidePadding,
                    end = PageSidePadding,
                    top = RewindChromeSpace + PageTopGap,
                    bottom = PageBottomPadding,
                ),
    ) {
        lead(space)
        if (detail != null) {
            if (gap != null) FlexGap(gap)
            detail(space)
        }
    }
}

@Composable
internal fun RewindPanes(
    pageWidth: Dp,
    pageHeight: Dp,
    lead: @Composable ColumnScope.(RewindSpace) -> Unit,
    detail: (@Composable ColumnScope.(RewindSpace) -> Unit)?,
    leadWeight: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val paneHeight =
        (pageHeight - LandscapeChromeSpace - LandscapeBottomPadding).coerceAtLeast(0.dp)
    val rowWidth = min(pageWidth, RewindLandscapeMaxWidth) - LandscapeSidePadding * 2
    CompositionLocalProvider(LocalRewindTwoPane provides true) {
        Row(
            modifier =
                modifier
                    .widthIn(max = RewindLandscapeMaxWidth)
                    .fillMaxSize()
                    .padding(
                        start = LandscapeSidePadding,
                        end = LandscapeSidePadding,
                        top = LandscapeChromeSpace,
                        bottom = LandscapeBottomPadding,
                    ),
            horizontalArrangement =
                Arrangement.spacedBy(LandscapePaneGap, Alignment.CenterHorizontally),
        ) {
            if (detail == null) {
                val width = min(rowWidth, RewindMaxWidth - PageSidePadding * 2)
                RewindPane(
                    space = RewindSpace(width, paneHeight),
                    modifier = Modifier.widthIn(max = width).fillMaxWidth(),
                    content = lead,
                )
            } else {
                val shared = rowWidth - LandscapePaneGap
                val leadWidth = shared * (leadWeight / (leadWeight + 1f))
                RewindPane(
                    space = RewindSpace(leadWidth, paneHeight),
                    modifier = Modifier.weight(leadWeight),
                    content = lead,
                )
                RewindPane(
                    space = RewindSpace(shared - leadWidth, paneHeight),
                    modifier = Modifier.weight(1f),
                    content = detail,
                )
            }
        }
    }
}

@Composable
private fun RewindPane(
    space: RewindSpace,
    modifier: Modifier,
    content: @Composable ColumnScope.(RewindSpace) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxHeight()) {
        val height = maxHeight
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = height),
            verticalArrangement = Arrangement.Center,
        ) {
            content(space)
        }
    }
}

@Composable
internal fun heightCappedSize(available: Dp, fraction: Float, max: TextUnit): TextUnit {
    val fromHeight = with(LocalDensity.current) { (available * fraction).toSp() }
    return minOf(fromHeight.value, max.value).coerceAtLeast(MIN_HERO_SP).sp
}

@Composable
internal fun ColumnScope.HeroSlot(
    portraitHeight: Dp,
    reserve: Dp = 0.dp,
    content: @Composable (height: Dp) -> Unit,
) {
    if (LocalRewindTwoPane.current) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            content((maxHeight - reserve).coerceAtLeast(MinLandscapeHero))
        }
    } else {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            content(portraitHeight)
        }
    }
}

private val MinLandscapeHero = 96.dp

@Composable
internal fun ColumnScope.FlexGap(minHeight: Dp) {
    if (LocalRewindTwoPane.current) {
        Spacer(modifier = Modifier.height(minHeight * 0.6f))
        return
    }
    Spacer(modifier = Modifier.height(minHeight))
    Spacer(modifier = Modifier.weight(1f))
}

@Composable
internal fun Kicker(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp,
        color = color,
    )
}

@Composable
internal fun Headline(text: String, fontSize: TextUnit = 44.sp) {
    val twoPane = LocalRewindTwoPane.current
    Text(
        text = text,
        style = MaterialTheme.typography.displaySmall,
        fontSize = if (twoPane) fontSize * LANDSCAPE_TEXT_SCALE else fontSize,
        lineHeight = 1.04.em,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.03).em,
        color = Color.White,
        modifier = Modifier.padding(top = if (twoPane) 10.dp else 18.dp),
    )
}

internal const val LANDSCAPE_TEXT_SCALE = 0.78f

@Composable
internal fun BigText(
    text: String,
    color: Color,
    maxFontSize: TextUnit,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    textAlign: TextAlign = TextAlign.Unspecified,
) {
    BasicText(
        text = text,
        style =
            MaterialTheme.typography.displayLarge.copy(
                color = color,
                fontWeight = FontWeight.Black,
                lineHeight = 0.95.em,
                letterSpacing = (-0.04).em,
                textAlign = textAlign,
            ),
        maxLines = maxLines,
        autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = maxFontSize),
        modifier = modifier,
    )
}

@Composable
internal fun CoverTile(url: String?, index: Int, modifier: Modifier, corner: Dp = 12.dp) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(corner))
                .background(RewindTileColors[index % RewindTileColors.size]),
    ) {
        if (url != null) {
            AsyncImage(imageUrl = url, contentDescription = null, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
internal fun CoverWall(urls: List<String>, columns: Int, rows: Int, modifier: Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(rows) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(columns) { column ->
                    val index = row * columns + column
                    CoverTile(
                        url = if (urls.isEmpty()) null else urls[index % urls.size],
                        index = index,
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun StatChip(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        modifier =
            Modifier.clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.22f))
                .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
internal fun InfoPill(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        modifier =
            Modifier.clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.12f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
internal fun rememberEntrance(delayMillis: Long = 150L, durationMillis: Int = 900): State<Float> {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMillis)
        progress.animateTo(1f, tween(durationMillis, easing = FastOutSlowInEasing))
    }
    return progress.asState()
}

@Composable
internal fun MonthBars(
    monthSeconds: List<Double>,
    highlight: Int,
    barColor: Color,
    highlightColor: Color,
    labelColor: Color,
    barsHeight: Dp,
    peakLabel: String?,
    modifier: Modifier = Modifier,
) {
    val grow by rememberEntrance(delayMillis = 250L)
    val peak = (monthSeconds.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val locale = Locale.getDefault()
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().height(barsHeight),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            monthSeconds.forEachIndexed { index, seconds ->
                val selected = index == highlight
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    if (selected && peakLabel != null) {
                        Text(
                            text = peakLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            color = highlightColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    Box(
                        modifier =
                            Modifier.fillMaxWidth()
                                .fillMaxHeight(
                                    ((seconds / peak).toFloat() * grow).coerceIn(0.04f, 1f),
                                )
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 8.dp,
                                        topEnd = 8.dp,
                                        bottomStart = 3.dp,
                                        bottomEnd = 3.dp,
                                    ),
                                )
                                .background(if (selected) highlightColor else barColor),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(12) { index ->
                Text(
                    text =
                        java.time.Month.of(index + 1)
                            .getDisplayName(JavaTextStyle.NARROW_STANDALONE, locale),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (index == highlight) highlightColor else labelColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun MixColumn(
    percent: Int,
    label: String,
    seconds: Double,
    fraction: Float,
    color: Color,
    @DrawableRes iconRes: Int,
    iconTint: Color,
    modifier: Modifier,
) {
    Column(modifier = modifier.fillMaxHeight(), verticalArrangement = Arrangement.Bottom) {
        Text(
            text = stringResource(R.string.rewind_percent_fmt, percent),
            style = MaterialTheme.typography.displayMedium,
            fontSize = 52.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.04).em,
            color = color,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            text = formatRuntimeSeconds(seconds),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .heightIn(min = 66.dp)
                    .fillMaxHeight(fraction.coerceIn(0.08f, 1f))
                    .clip(RoundedCornerShape(28.dp))
                    .background(color),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.padding(18.dp).size(30.dp),
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun fadedSideEffect(): RenderEffect {
    val matrix =
        android.graphics.ColorMatrix().apply {
            setSaturation(0f)
            postConcat(
                android.graphics.ColorMatrix().apply { setScale(0.75f, 0.75f, 0.75f, 1f) },
            )
        }
    return android.graphics.RenderEffect.createColorFilterEffect(
            android.graphics.ColorMatrixColorFilter(matrix),
        )
        .asComposeRenderEffect()
}

private const val FADED_SIDE_ALPHA = 0.55f

private data class FanSlot(val x: Float, val y: Float, val rotation: Float, val scale: Float)

private val FanSlots =
    listOf(
        FanSlot(x = -0.56f, y = 0.08f, rotation = -6f, scale = 0.9f),
        FanSlot(x = 0.56f, y = 0.08f, rotation = 6f, scale = 0.9f),
        FanSlot(x = -1.0f, y = 0.16f, rotation = -14f, scale = 0.82f),
        FanSlot(x = 1.0f, y = 0.16f, rotation = 14f, scale = 0.82f),
    )

@Composable
internal fun CoverFan(
    urls: List<String>,
    height: Dp,
    aspectRatio: Float = 1f,
    fadedSides: Boolean = false,
    frontOverlay: @Composable BoxScope.() -> Unit = {},
) {
    val sideEffect =
        remember(fadedSides) {
            if (fadedSides && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) fadedSideEffect()
            else null
        }
    val sideAlpha = if (fadedSides && sideEffect == null) FADED_SIDE_ALPHA else 1f
    val fan by rememberEntrance(delayMillis = 200L)
    val center = height * 0.8f
    val sides = urls.drop(1).take(FanSlots.size).let { it.take(it.size / 2 * 2) }
    Box(
        modifier = Modifier.fillMaxWidth().height(height),
        contentAlignment = Alignment.TopCenter,
    ) {
        sides.indices.reversed().forEach { index ->
            val slot = FanSlots[index]
            CoverTile(
                url = sides[index],
                index = index + 1,
                corner = 12.dp,
                modifier =
                    Modifier.size(
                            width = center * aspectRatio * slot.scale,
                            height = center * slot.scale,
                        )
                        .graphicsLayer {
                            translationX = slot.x * center.toPx() * 0.62f * fan
                            translationY = slot.y * center.toPx() * fan
                            rotationZ = slot.rotation * fan
                            alpha = fan * sideAlpha
                            renderEffect = sideEffect
                        }
                        .shadow(12.dp, RoundedCornerShape(12.dp)),
            )
        }
        Box(
            modifier =
                Modifier.size(width = center * aspectRatio, height = center).graphicsLayer {
                    scaleX = 0.9f + 0.1f * fan
                    scaleY = 0.9f + 0.1f * fan
                },
        ) {
            CoverTile(
                url = urls.first(),
                index = 0,
                corner = 14.dp,
                modifier = Modifier.fillMaxSize().shadow(16.dp, RoundedCornerShape(14.dp)),
            )
            frontOverlay()
        }
    }
}

@Composable
internal fun ShareRing(share: Float, accent: Color, modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2, stroke / 2)
            drawArc(
                color = Color.White.copy(alpha = 0.15f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke),
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * share,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        BigText(
            text = stringResource(R.string.rewind_percent_fmt, (share * 100).roundToInt()),
            color = Color.White,
            maxFontSize = 30.sp,
            modifier = Modifier.padding(horizontal = 18.dp),
        )
    }
}

@Composable
internal fun RankedList(
    title: String,
    entries: List<Pair<String, Double>>,
    firstRank: Int,
    accent: Color,
    covers: List<String?> = emptyList(),
) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black.copy(alpha = 0.22f))
                .padding(vertical = 8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            color = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 4.dp),
        )
        entries.forEachIndexed { position, (name, seconds) ->
            if (position > 0) {
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.padding(start = 64.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = (firstRank + position).toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = accent,
                    modifier = Modifier.widthIn(min = 28.dp),
                )
                covers.getOrNull(position)?.let { url ->
                    CoverTile(
                        url = url,
                        index = position + 1,
                        corner = 8.dp,
                        modifier = Modifier.size(36.dp),
                    )
                }
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatRuntimeSeconds(seconds),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.75f),
                )
            }
        }
    }
}

@Composable
internal fun WeekGrid(levels: List<Int>, accent: Color) {
    val shades =
        listOf(
            accent.copy(alpha = 0.08f),
            accent.copy(alpha = 0.2f),
            accent.copy(alpha = 0.38f),
            accent.copy(alpha = 0.62f),
            accent,
        )
    val reveal by rememberEntrance(delayMillis = 200L, durationMillis = 1100)
    val columns = 13
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black.copy(alpha = 0.2f))
                .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        levels.chunked(columns).forEachIndexed { row, week ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                week.forEachIndexed { column, level ->
                    val position = (row * columns + column).toFloat() / levels.size
                    val shown = reveal >= position
                    Box(
                        modifier =
                            Modifier.weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (shown) shades[level] else shades[0]),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.rewind_rhythm_legend),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.65f),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.rewind_rhythm_less),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.65f),
            )
            shades.drop(1).forEach { shade ->
                Box(
                    modifier =
                        Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(shade),
                )
            }
            Text(
                text = stringResource(R.string.rewind_rhythm_more),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.65f),
            )
        }
    }
}

@Composable
internal fun RhythmStat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black.copy(alpha = 0.2f))
                .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            color = Color.White,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 13.sp,
            color = Color.White.copy(alpha = 0.75f),
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
internal fun FinishedBadge(background: Color, contentColor: Color, modifier: Modifier) {
    Row(
        modifier =
            modifier
                .graphicsLayer { rotationZ = -4f }
                .clip(RoundedCornerShape(20.dp))
                .background(background)
                .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = stringResource(R.string.rewind_longest_finished),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
internal fun CoverStack(urls: List<String>, borderColor: Color) {
    Box {
        urls.forEachIndexed { index, url ->
            CoverTile(
                url = url,
                index = index + 2,
                corner = 8.dp,
                modifier =
                    Modifier.padding(start = 26.dp * index)
                        .size(40.dp)
                        .border(2.dp, borderColor, RoundedCornerShape(8.dp)),
            )
        }
    }
}
