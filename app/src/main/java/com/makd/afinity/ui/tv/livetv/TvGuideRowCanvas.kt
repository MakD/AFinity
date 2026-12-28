package com.makd.afinity.ui.tv.livetv

import android.util.LruCache
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.livetv.AfinityProgram
import com.makd.afinity.data.models.livetv.GuideIndicator
import com.makd.afinity.data.models.livetv.LiveTvViewOptions
import com.makd.afinity.ui.livetv.components.RecordingRed
import com.makd.afinity.ui.livetv.components.categoryColor
import com.makd.afinity.ui.livetv.components.guideIndicator
import com.makd.afinity.ui.livetv.components.matchesCategories
import com.makd.afinity.ui.livetv.components.rememberProgramTimeFormatter
import com.makd.afinity.ui.utils.TvFocusColors
import com.makd.afinity.ui.utils.tvFocusColors
import java.time.format.DateTimeFormatter
import java.util.UUID
import org.jellyfin.sdk.model.api.RecordingStatus

internal const val NO_CURSOR = -1
private const val TEXT_CACHE_SIZE = 512
private const val TIME_CACHE_SIZE = 512

@Stable
internal class GuideCellStyle(
    val measurer: TextMeasurer,
    val titleStyle: TextStyle,
    val airingTitleStyle: TextStyle,
    val timeStyle: TextStyle,
    val badgeStyle: TextStyle,
    val cellColor: Color,
    val cellContentColor: Color,
    val airingColor: Color,
    val airingContentColor: Color,
    val pendingColor: Color,
    val accentColor: Color,
    val onAccentColor: Color,
    val focusColors: TvFocusColors,
    val recordIcon: Painter,
    val recordSeriesIcon: Painter,
    val noProgramText: String,
    private val untilFormat: String,
    private val rangeFormat: String,
    private val timeFormatter: DateTimeFormatter,
    private val badgeTexts: Map<GuideIndicator, String>,
    val gap: Float,
    val padPx: Float,
    val cornerPx: Float,
    val ringPx: Float,
) {
    private val untilTexts = LruCache<UUID, String>(TIME_CACHE_SIZE)
    private val rangeTexts = LruCache<UUID, String>(TIME_CACHE_SIZE)

    fun timeText(program: AfinityProgram, isAiring: Boolean): String {
        val known = if (isAiring) untilTexts else rangeTexts
        known[program.id]?.let {
            return it
        }
        val end = program.endDate?.format(timeFormatter).orEmpty()
        val text =
            if (isAiring) untilFormat.format(end)
            else rangeFormat.format(program.startDate?.format(timeFormatter).orEmpty(), end)
        known.put(program.id, text)
        return text
    }

    fun badgeText(indicator: GuideIndicator): String = badgeTexts[indicator].orEmpty()
}

@Composable
internal fun rememberGuideCellStyle(): GuideCellStyle {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = TEXT_CACHE_SIZE)
    val focusColors = tvFocusColors()
    val recordIcon = painterResource(R.drawable.ic_record)
    val recordSeriesIcon = painterResource(R.drawable.ic_record_series)
    val noProgramText = stringResource(R.string.tv_guide_no_program)
    val untilFormat = stringResource(R.string.livetv_until_fmt)
    val rangeFormat = stringResource(R.string.livetv_epg_time_range)
    val timeFormatter = rememberProgramTimeFormatter()
    val badgeTexts =
        mapOf(
            GuideIndicator.LIVE to stringResource(R.string.livetv_live_badge),
            GuideIndicator.NEW to stringResource(R.string.livetv_badge_new),
            GuideIndicator.PREMIERE to stringResource(R.string.livetv_badge_premiere),
            GuideIndicator.REPEAT to stringResource(R.string.livetv_badge_repeat),
            GuideIndicator.HD to stringResource(R.string.meta_res_hd),
        )
    return remember(colors, typography, density, measurer, focusColors, timeFormatter, badgeTexts) {
        with(density) {
            GuideCellStyle(
                measurer = measurer,
                titleStyle = typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                airingTitleStyle = typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                timeStyle = typography.bodySmall,
                badgeStyle = typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                cellColor = colors.surfaceVariant,
                cellContentColor = colors.onSurface,
                airingColor = colors.primaryContainer,
                airingContentColor = colors.onPrimaryContainer,
                pendingColor = colors.surfaceContainerLow,
                accentColor = colors.primary,
                onAccentColor = colors.onPrimary,
                focusColors = focusColors,
                recordIcon = recordIcon,
                recordSeriesIcon = recordSeriesIcon,
                noProgramText = noProgramText,
                untilFormat = untilFormat,
                rangeFormat = rangeFormat,
                timeFormatter = timeFormatter,
                badgeTexts = badgeTexts,
                gap = 4.dp.toPx(),
                padPx = 10.dp.toPx(),
                cornerPx = 8.dp.toPx(),
                ringPx = 3.dp.toPx(),
            )
        }
    }
}

@Composable
internal fun GuideRowCanvas(
    slots: List<GuideSlot>,
    isPending: Boolean,
    style: GuideCellStyle,
    viewOptions: LiveTvViewOptions,
    nowMinute: Int,
    pxPerMinute: Float,
    scrollMinute: () -> Float,
    cursorMinute: () -> Int,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier =
            modifier.clipToBounds().drawBehind {
                val scroll = scrollMinute()
                val cursor = cursorMinute()
                slots.forEach { slot ->
                    val x = (slot.startMinute - scroll) * pxPerMinute
                    val end = (slot.endMinute - scroll) * pxPerMinute - style.gap
                    val left = x.coerceAtLeast(0f)
                    if (end <= left || left >= size.width) return@forEach
                    drawGuideCell(
                        slot = slot,
                        left = left,
                        width = end - left,
                        isPending = isPending,
                        isAiring = nowMinute in slot,
                        isSelected = cursor != NO_CURSOR && cursor in slot,
                        style = style,
                        viewOptions = viewOptions,
                    )
                }
                val nowX = (nowMinute - scroll) * pxPerMinute
                if (nowMinute >= 0 && nowX >= 0f) {
                    drawRect(
                        color = style.accentColor,
                        topLeft = Offset(nowX, 0f),
                        size = Size(2.dp.toPx(), size.height),
                    )
                }
            },
    )
}

private fun DrawScope.drawGuideCell(
    slot: GuideSlot,
    left: Float,
    width: Float,
    isPending: Boolean,
    isAiring: Boolean,
    isSelected: Boolean,
    style: GuideCellStyle,
    viewOptions: LiveTvViewOptions,
) {
    val program = slot.program
    val height = size.height - style.gap
    val showContent = program == null || program.matchesCategories(viewOptions.guideCategories)
    val categoryColor =
        if (showContent && viewOptions.colorCodedBackgrounds && !isAiring) {
            program?.categoryColor()
        } else {
            null
        }
    val (container, content) =
        when {
            isPending -> style.pendingColor to style.cellContentColor
            program == null -> style.pendingColor to style.cellContentColor.copy(alpha = 0.6f)
            isAiring -> style.airingColor to style.airingContentColor
            categoryColor != null -> categoryColor to Color.White
            else -> style.cellColor to style.cellContentColor
        }
    val radius = CornerRadius(style.cornerPx)
    drawRoundRect(container, Offset(left, 0f), Size(width, height), radius)

    val textWidth = width - style.padPx * 2
    if (!isPending && showContent && textWidth > style.padPx) {
        if (program == null) {
            drawGapText(left + style.padPx, textWidth, height, content, style)
        } else {
            drawProgramText(
                program = program,
                isAiring = isAiring,
                left = left + style.padPx,
                width = textWidth,
                height = height,
                color = content,
                style = style,
                indicators = viewOptions.indicators,
            )
        }
    }

    if (isSelected) drawSelection(left, width, height, style)
}

private fun DrawScope.drawSelection(
    left: Float,
    width: Float,
    height: Float,
    style: GuideCellStyle,
) {
    fun ring(color: Color, inset: Float, strokeWidth: Float) {
        if (width <= inset * 2 || height <= inset * 2) return
        drawRoundRect(
            color = color,
            topLeft = Offset(left + inset, inset),
            size = Size(width - inset * 2, height - inset * 2),
            cornerRadius = CornerRadius((style.cornerPx - inset).coerceAtLeast(0f)),
            style = Stroke(strokeWidth),
        )
    }
    ring(style.focusColors.gap, style.ringPx * 1.25f, style.ringPx / 2)
    ring(style.focusColors.ring, style.ringPx / 2, style.ringPx)
}

private fun DrawScope.drawGapText(
    left: Float,
    width: Float,
    height: Float,
    color: Color,
    style: GuideCellStyle,
) {
    val text = style.measure(style.noProgramText, style.timeStyle, width)
    drawText(text, color, Offset(left, (height - text.size.height) / 2))
}

private fun DrawScope.drawProgramText(
    program: AfinityProgram,
    isAiring: Boolean,
    left: Float,
    width: Float,
    height: Float,
    color: Color,
    style: GuideCellStyle,
    indicators: Set<GuideIndicator>,
) {
    val badges =
        listOfNotNull(
            program.guideIndicator(indicators),
            GuideIndicator.HD.takeIf { program.isHd && it in indicators },
        )
    val badgePad = 4.dp.toPx()
    val spacing = 6.dp.toPx()
    val iconSize = 14.dp.toPx()
    val badgeLayouts = badges.map { it to style.measure(style.badgeText(it), style.badgeStyle) }
    val hasTimer = program.timerId != null || program.seriesTimerId != null
    val extrasWidth =
        badgeLayouts
            .sumOf { (_, text) -> (text.size.width + badgePad * 2 + spacing).toDouble() }
            .toFloat() + if (hasTimer) iconSize + spacing else 0f
    val fitsExtras = width - extrasWidth > iconSize * 2

    val title =
        style.measure(
            text = program.name,
            textStyle = if (isAiring) style.airingTitleStyle else style.titleStyle,
            maxWidth = if (fitsExtras) width - extrasWidth else width,
        )
    val time = style.measure(style.timeText(program, isAiring), style.timeStyle, width)
    val top = ((height - title.size.height - time.size.height) / 2).coerceAtLeast(0f)
    drawText(title, color, Offset(left, top))
    drawText(time, color.copy(alpha = color.alpha * 0.75f), Offset(left, top + title.size.height))
    if (!fitsExtras) return

    var x = left + title.size.width + spacing
    badgeLayouts.forEach { (indicator, text) ->
        val (background, textColor) = badgeColors(indicator, style)
        val badgeWidth = text.size.width + badgePad * 2
        val badgeTop = top + (title.size.height - text.size.height) / 2
        drawRoundRect(
            color = background,
            topLeft = Offset(x, badgeTop),
            size = Size(badgeWidth, text.size.height.toFloat()),
            cornerRadius = CornerRadius(badgePad),
        )
        drawText(text, textColor, Offset(x + badgePad, badgeTop))
        x += badgeWidth + spacing
    }
    if (hasTimer) {
        val isCancelled =
            (program.timerStatus ?: RecordingStatus.CANCELLED) == RecordingStatus.CANCELLED
        val isSeries = program.seriesTimerId != null
        translate(left = x, top = top + (title.size.height - iconSize) / 2) {
            with(if (isSeries) style.recordSeriesIcon else style.recordIcon) {
                draw(
                    size = Size(iconSize, iconSize),
                    colorFilter =
                        ColorFilter.tint(
                            if (isSeries && isCancelled) color.copy(alpha = 0.7f) else RecordingRed,
                        ),
                )
            }
        }
    }
}

private fun badgeColors(indicator: GuideIndicator, style: GuideCellStyle): Pair<Color, Color> =
    when (indicator) {
        GuideIndicator.LIVE -> Color.Red to Color.White
        GuideIndicator.NEW -> style.accentColor to style.onAccentColor
        else -> Color.Black.copy(alpha = 0.35f) to Color.White
    }

private fun GuideCellStyle.measure(
    text: String,
    textStyle: TextStyle,
    maxWidth: Float = Float.MAX_VALUE,
): TextLayoutResult {
    val full = measureLine(text, textStyle, Constraints())
    if (full.size.width <= maxWidth) return full
    return measureLine(
        text = text,
        textStyle = textStyle,
        constraints = Constraints(maxWidth = maxWidth.toInt().coerceAtLeast(0)),
    )
}

private fun GuideCellStyle.measureLine(
    text: String,
    textStyle: TextStyle,
    constraints: Constraints,
): TextLayoutResult =
    measurer.measure(
        text = text,
        style = textStyle,
        overflow = TextOverflow.Ellipsis,
        softWrap = false,
        maxLines = 1,
        constraints = constraints,
    )
