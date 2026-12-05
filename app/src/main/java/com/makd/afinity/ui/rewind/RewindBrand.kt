package com.makd.afinity.ui.rewind

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.makd.afinity.R

internal val BrandGradient =
    Brush.horizontalGradient(
        0f to Color(0xFF9C60A7),
        0.12f to Color(0xFF916DAF),
        0.41f to Color(0xFF7286C1),
        0.66f to Color(0xFF5097D0),
        0.87f to Color(0xFF29A0D8),
        1f to Color(0xFF03A4DC),
    )

internal val BrandLightGradient =
    Brush.horizontalGradient(0f to Color(0xFFD7A6E0), 1f to Color(0xFF7FD3F5))

internal fun rewindFileName(year: Int, source: String): String {
    val safeSource = source.replace(Regex("[^A-Za-z0-9]+"), "-").trim('-').ifEmpty { "Server" }
    return "AFinity-Rewind-$year-$safeSource.png"
}

@Composable
internal fun RewindBrandLabel(
    year: Int,
    yearColor: Color,
    modifier: Modifier = Modifier,
    chip: Boolean = false,
) {
    val style =
        MaterialTheme.typography.labelLarge.copy(
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
        )
    Row(
        modifier =
            if (chip) {
                modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(RewindChipColor)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            } else {
                modifier
            },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = stringResource(R.string.app_name).uppercase(),
            style = style.copy(brush = BrandLightGradient),
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = stringResource(R.string.rewind_word).uppercase(),
            style = style,
            color = Color.White.copy(alpha = 0.9f),
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = year.toString(),
            style = style,
            color = yearColor,
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

@Composable
internal fun RewindLockup(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 26.sp,
    logoSize: Dp = 30.dp,
    year: Int? = null,
) {
    val style =
        MaterialTheme.typography.headlineMedium.copy(
            fontSize = fontSize,
            lineHeight = 1.em,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.02).em,
        )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(logoSize * 0.3f),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_afinity_logo),
            contentDescription = null,
            modifier =
                Modifier.size(logoSize)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(brush = BrandGradient, blendMode = BlendMode.SrcIn)
                    },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(fontSize.value.times(0.25f).dp)) {
            Text(
                text = stringResource(R.string.app_name),
                style = style.copy(brush = BrandGradient),
                maxLines = 1,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                text = stringResource(R.string.rewind_word),
                style = style,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.alignByBaseline(),
            )
            if (year != null) {
                Text(
                    text = year.toString(),
                    style = style,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
    }
}
