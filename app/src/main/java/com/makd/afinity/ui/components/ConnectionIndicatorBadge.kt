package com.makd.afinity.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toOffset
import com.makd.afinity.R
import com.makd.afinity.data.models.server.ConnectionType

@Composable
fun connectionIndicatorColor(connectionType: ConnectionType): Color =
    when (connectionType) {
        ConnectionType.LOCAL -> Color(0xFF4CAF50)
        ConnectionType.TAILSCALE -> Color(0xFF2196F3)
        ConnectionType.VPN -> Color(0xFF2196F3)
        ConnectionType.REMOTE -> Color(0xFFFF9800)
        ConnectionType.OFFLINE -> Color(0xFFF44336)
    }

@Composable
fun connectionLabel(connectionType: ConnectionType): String =
    when (connectionType) {
        ConnectionType.LOCAL -> stringResource(R.string.connection_label_local)
        ConnectionType.TAILSCALE -> stringResource(R.string.connection_label_tailscale)
        ConnectionType.VPN -> stringResource(R.string.connection_label_vpn)
        ConnectionType.REMOTE -> stringResource(R.string.connection_label_remote)
        ConnectionType.OFFLINE -> stringResource(R.string.connection_label_offline)
    }

fun connectionTypeIcon(connectionType: ConnectionType): Int =
    when (connectionType) {
        ConnectionType.LOCAL -> R.drawable.ic_wifi
        ConnectionType.TAILSCALE -> R.drawable.ic_security
        ConnectionType.VPN -> R.drawable.ic_security
        ConnectionType.REMOTE -> R.drawable.ic_link
        ConnectionType.OFFLINE -> R.drawable.ic_cloud_off
    }

@Composable
private fun connectionIndicatorContentDescription(connectionType: ConnectionType): String =
    when (connectionType) {
        ConnectionType.LOCAL -> stringResource(R.string.cd_local_connection)
        ConnectionType.TAILSCALE -> stringResource(R.string.cd_tailscale_connection)
        ConnectionType.VPN -> stringResource(R.string.cd_vpn_connection)
        ConnectionType.REMOTE -> stringResource(R.string.cd_remote_connection)
        ConnectionType.OFFLINE -> stringResource(R.string.cd_offline_mode)
    }

private const val DOT_COLOR_MILLIS = 250
private const val PULSE_MILLIS = 800
private const val PULSE_GROWTH = 1.6f
private const val PULSE_FILL_ALPHA = 0.3f
private val PulseStroke = 1.6.dp
private val PulseEasing = CubicBezierEasing(0.2f, 0.6f, 0.3f, 1f)

@Stable
class ConnectionPulse internal constructor(private var shownType: ConnectionType) {
    private val progress = Animatable(1f)
    private var color = Color.Unspecified
    private var host: LayoutCoordinates? = null
    private var dot: LayoutCoordinates? = null

    internal suspend fun show(connectionType: ConnectionType, newColor: Color) {
        if (connectionType == shownType) return
        shownType = connectionType
        ring(newColor)
    }

    internal suspend fun ring(newColor: Color) {
        color = newColor
        progress.snapTo(0f)
        progress.animateTo(1f, tween(PULSE_MILLIS, easing = PulseEasing))
    }

    internal fun hostModifier(): Modifier =
        Modifier.onPlaced { host = it }
            .drawWithContent {
                drawContent()
                drawPulse()
            }

    internal fun dotModifier(): Modifier = Modifier.onPlaced { dot = it }

    private fun DrawScope.drawPulse() {
        val fraction = progress.value
        if (fraction >= 1f) return
        val host = host?.takeIf { it.isAttached } ?: return
        val dot = dot?.takeIf { it.isAttached } ?: return
        val center = host.localPositionOf(dot, dot.size.center.toOffset())
        val dotRadius = dot.size.width / 2f
        val scale = 1f + PULSE_GROWTH * fraction
        val outer = dotRadius * scale
        val inner = (outer - PulseStroke.toPx() * scale).coerceAtLeast(dotRadius)
        val alpha = 1f - fraction
        drawBand(center, dotRadius, inner, color.copy(alpha = alpha * PULSE_FILL_ALPHA))
        drawBand(center, inner, outer, color.copy(alpha = alpha))
    }

    private fun DrawScope.drawBand(center: Offset, inner: Float, outer: Float, color: Color) {
        if (outer <= inner) return
        drawCircle(
            color = color,
            radius = (inner + outer) / 2f,
            center = center,
            style = Stroke(width = outer - inner),
        )
    }
}

@Composable
fun rememberConnectionPulse(connectionType: ConnectionType): ConnectionPulse {
    val pulse = remember { ConnectionPulse(connectionType) }
    val color = connectionIndicatorColor(connectionType)
    LaunchedEffect(connectionType) { pulse.show(connectionType, color) }
    return pulse
}

fun Modifier.connectionPulseHost(pulse: ConnectionPulse): Modifier = then(pulse.hostModifier())

@Composable
fun ConnectionIndicatorBadge(
    connectionType: ConnectionType,
    pulse: ConnectionPulse,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    iconSize: Dp = 10.dp,
    ringPadding: Dp = 1.5.dp,
) {
    val color =
        animateColorAsState(
            targetValue = connectionIndicatorColor(connectionType),
            animationSpec = tween(DOT_COLOR_MILLIS),
            label = "connectionDotColor",
        )
    Box(
        modifier =
            modifier
                .size(size)
                .then(pulse.dotModifier())
                .drawBehind { drawCircle(color = Color.Black, blendMode = BlendMode.Clear) }
                .padding(ringPadding)
                .drawBehind { drawCircle(color = color.value) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(id = connectionTypeIcon(connectionType)),
            contentDescription = connectionIndicatorContentDescription(connectionType),
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}
