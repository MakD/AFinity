package com.makd.afinity.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

private const val MORPH_MILLIS = 333
private const val VIEWPORT = 24f

@Composable
internal fun PlayPauseMorph(
    showsPause: Boolean,
    size: Dp,
    tint: Color,
    description: String?,
    modifier: Modifier = Modifier,
) {
    val progress by
        animateFloatAsState(
            targetValue = if (showsPause) 1f else 0f,
            animationSpec = tween(MORPH_MILLIS, 0, EmphasizedEasing),
            label = "playPauseMorph",
        )
    val path = remember { Path() }

    Spacer(
        modifier =
            modifier
                .then(
                    if (description != null) {
                        Modifier.semantics {
                            contentDescription = description
                            role = Role.Image
                        }
                    } else {
                        Modifier
                    },
                )
                .size(size)
                .drawBehind {
                    val scale = this.size.minDimension / VIEWPORT
                    path.rewind()
                    path.addBlend(PlayStart, PauseStart, progress, scale)
                    path.addBlend(PlayEnd, PauseEnd, progress, scale)
                    drawPath(path, tint)
                },
    )
}

private fun Path.addBlend(from: FloatArray, to: FloatArray, fraction: Float, scale: Float) {
    fun at(index: Int) = (from[index] + (to[index] - from[index]) * fraction) * scale

    moveTo(at(0), at(1))
    for (corner in 0 until CORNERS) {
        val first = corner * FLOATS_PER_CORNER
        if (corner > 0) lineTo(at(first), at(first + 1))
        cubicTo(
            at(first + 2),
            at(first + 3),
            at(first + 4),
            at(first + 5),
            at(first + 6),
            at(first + 7),
        )
    }
    close()
}

private const val CORNERS = 4
private const val FLOATS_PER_CORNER = 8

private const val HALF_TURN = PI.toFloat()
private const val QUARTER_TURN = HALF_TURN / 2f

private const val PLAY_CORNER_RADIUS = 1f
private const val PLAY_LEFT_CENTER = 7f
private const val PLAY_TOP_CENTER = 4f
private const val PLAY_BOTTOM_CENTER = 20f
private const val PLAY_TIP_CENTER = 20f
private const val PLAY_MIDDLE = 12f
private const val PLAY_EDGE_X = 7.524f
private const val PLAY_EDGE_Y = 3.148f
private const val PLAY_SLOPE = 8f / 13f
private const val PLAY_SPLIT = 12f
private const val PLAY_OVERLAP = 0.2f

private const val PAUSE_CORNER_RADIUS = 2f
private const val PAUSE_TOP = 4f
private const val PAUSE_BOTTOM = 20f

private val PlayTilt = atan2(-0.852f, 0.524f)

private val PlayStart =
    roundCorner(PLAY_LEFT_CENTER, PLAY_TOP_CENTER, PLAY_CORNER_RADIUS, -HALF_TURN, PlayTilt) +
        playSplitCorner(PLAY_SPLIT + PLAY_OVERLAP, isTop = true) +
        playSplitCorner(PLAY_SPLIT + PLAY_OVERLAP, isTop = false) +
        roundCorner(
            PLAY_LEFT_CENTER,
            PLAY_BOTTOM_CENTER,
            PLAY_CORNER_RADIUS,
            -PlayTilt,
            HALF_TURN,
        )

private val PlayEnd =
    playSplitCorner(PLAY_SPLIT, isTop = true) +
        roundCorner(PLAY_TIP_CENTER, PLAY_MIDDLE, PLAY_CORNER_RADIUS, PlayTilt, 0f) +
        roundCorner(PLAY_TIP_CENTER, PLAY_MIDDLE, PLAY_CORNER_RADIUS, 0f, -PlayTilt) +
        playSplitCorner(PLAY_SPLIT, isTop = false)

private val PauseStart = pauseBar(left = 5f, right = 11f)
private val PauseEnd = pauseBar(left = 13f, right = 19f)

private fun pauseBar(left: Float, right: Float): FloatArray {
    val radius = PAUSE_CORNER_RADIUS
    val start = left + radius
    val end = right - radius
    val top = PAUSE_TOP + radius
    val bottom = PAUSE_BOTTOM - radius
    return roundCorner(start, top, radius, -HALF_TURN, -QUARTER_TURN) +
        roundCorner(end, top, radius, -QUARTER_TURN, 0f) +
        roundCorner(end, bottom, radius, 0f, QUARTER_TURN) +
        roundCorner(start, bottom, radius, QUARTER_TURN, HALF_TURN)
}

private fun playSplitCorner(x: Float, isTop: Boolean): FloatArray {
    val top = PLAY_EDGE_Y + (x - PLAY_EDGE_X) * PLAY_SLOPE
    val y = if (isTop) top else VIEWPORT - top
    return floatArrayOf(x, y, x, y, x, y, x, y)
}

private fun roundCorner(
    centerX: Float,
    centerY: Float,
    radius: Float,
    from: Float,
    to: Float,
): FloatArray {
    val handle = 4f / 3f * tan((to - from) / 4f)
    return floatArrayOf(
        centerX + radius * cos(from),
        centerY + radius * sin(from),
        centerX + radius * (cos(from) - handle * sin(from)),
        centerY + radius * (sin(from) + handle * cos(from)),
        centerX + radius * (cos(to) + handle * sin(to)),
        centerY + radius * (sin(to) - handle * cos(to)),
        centerX + radius * cos(to),
        centerY + radius * sin(to),
    )
}
