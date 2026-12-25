package com.makd.afinity.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import com.makd.afinity.data.manager.accountKey
import java.util.UUID
import kotlinx.coroutines.flow.filter

private const val SCREEN_LEAVE_DELAY_MILLIS = 80
private const val SCREEN_LEAVE_MILLIS = 300
private const val SCREEN_RETURN_MILLIS = 350
private const val DOT_POP_MILLIS = 220
private val DotPopEasing = CubicBezierEasing(0.2f, 1.3f, 0.4f, 1f)

val LocalAccountSwitchMotion = staticCompositionLocalOf<AccountSwitchMotion?> { null }

internal class PictureOrigin(
    val accountKey: String,
    val bounds: Rect,
    val size: Dp,
    val containerColor: Color,
    val contentColor: Color,
    val painter: Painter?,
)

@Stable
class AccountSwitchMotion {
    private var origin: PictureOrigin? = null
    private var landingSpot: LayoutCoordinates? = null
    private var screenAlpha by mutableFloatStateOf(1f)
    private val dotScale = Animatable(1f)
    private var isDotLanding by mutableStateOf(false)

    var isScreenGone by mutableStateOf(false)
        private set

    var isHomeReady by mutableStateOf(false)
        internal set

    internal var liftedAccountKey by mutableStateOf<String?>(null)
        private set

    internal var isPictureAway by mutableStateOf(false)
        private set

    val screenFade: Modifier = Modifier.graphicsLayer { alpha = screenAlpha }

    internal val pictureLanding: Modifier =
        Modifier.onPlaced { landingSpot = it }
            .graphicsLayer { alpha = if (isPictureAway) 0f else 1f }

    internal val dotLanding: Modifier = Modifier.graphicsLayer {
        val scale = if (isPictureAway) 0f else dotScale.value
        scaleX = scale
        scaleY = scale
    }

    internal val isScreenMostlyGone: Boolean
        get() = screenAlpha < 0.5f

    internal fun lift(from: PictureOrigin) {
        origin = from
    }

    internal fun takeOrigin(accountKey: String): PictureOrigin? {
        val taken = origin?.takeIf { it.accountKey == accountKey }
        origin = null
        return taken
    }

    internal fun hideTappedPicture(accountKey: String) {
        liftedAccountKey = accountKey
    }

    internal fun landingBounds(): Rect? = landingSpot?.boundsOnScreen()

    internal suspend fun leaveScreen() {
        animate(
            initialValue = screenAlpha,
            targetValue = 0f,
            animationSpec = tween(SCREEN_LEAVE_MILLIS, SCREEN_LEAVE_DELAY_MILLIS, LinearEasing),
        ) { value, _ ->
            screenAlpha = value
        }
        isPictureAway = true
        isHomeReady = false
        isScreenGone = true
    }

    internal suspend fun returnScreen() {
        animate(
            initialValue = screenAlpha,
            targetValue = 1f,
            animationSpec = tween(SCREEN_RETURN_MILLIS, easing = LinearEasing),
        ) { value, _ ->
            screenAlpha = value
        }
    }

    internal suspend fun holdDot() {
        dotScale.snapTo(0f)
    }

    internal suspend fun popDot() {
        isDotLanding = true
        try {
            dotScale.animateTo(1f, tween(DOT_POP_MILLIS, easing = DotPopEasing))
        } finally {
            isDotLanding = false
        }
    }

    internal fun putPicturesBack() {
        liftedAccountKey = null
        isPictureAway = false
    }

    internal fun reset() {
        putPicturesBack()
        screenAlpha = 1f
        isScreenGone = false
    }

    internal suspend fun onEachDotLanding(action: suspend () -> Unit) {
        snapshotFlow { isDotLanding }.filter { it }.collect { action() }
    }
}

internal fun LayoutCoordinates.boundsOnScreen(): Rect? {
    if (!isAttached) return null
    val topLeft = localToScreen(Offset.Zero)
    val bottomRight = localToScreen(Offset(size.width.toFloat(), size.height.toFloat()))
    return Rect(topLeft, bottomRight)
}

@Stable
class AccountPicture
internal constructor(
    private val motion: AccountSwitchMotion?,
    private val accountKey: String,
    private val size: Dp,
    private val containerColor: Color,
    private val contentColor: Color,
) {
    private var coordinates: LayoutCoordinates? = null
    var painter: Painter? = null

    val modifier: Modifier =
        Modifier.onPlaced { coordinates = it }
            .graphicsLayer { alpha = if (motion?.liftedAccountKey == accountKey) 0f else 1f }

    fun lift() {
        val bounds = coordinates?.boundsOnScreen() ?: return
        motion?.lift(
            PictureOrigin(accountKey, bounds, size, containerColor, contentColor, painter),
        )
    }
}

@Composable
fun rememberAccountPicture(
    serverId: String,
    userId: UUID,
    size: Dp,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
): AccountPicture {
    val motion = LocalAccountSwitchMotion.current
    return remember(motion, serverId, userId, size, containerColor, contentColor) {
        AccountPicture(motion, accountKey(serverId, userId), size, containerColor, contentColor)
    }
}

@Composable
internal fun ReportHomeReady(isReady: Boolean) {
    val motion = LocalAccountSwitchMotion.current ?: return
    DisposableEffect(motion, isReady) {
        motion.isHomeReady = isReady
        onDispose { motion.isHomeReady = false }
    }
}

@Composable
internal fun RingOnDotLanding(motion: AccountSwitchMotion?, pulse: ConnectionPulse, color: Color) {
    if (motion == null) return
    LaunchedEffect(motion, pulse, color) { motion.onEachDotLanding { pulse.ring(color) } }
}
