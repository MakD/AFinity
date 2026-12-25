package com.makd.afinity.ui.components

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.makd.afinity.data.manager.AccountSwitch
import com.makd.afinity.data.manager.AccountSwitchPhase
import com.makd.afinity.data.manager.SwitchingAccount
import com.makd.afinity.ui.utils.LocalIsTelevision
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val FLIGHT_MILLIS = 400
private const val LABEL_MILLIS = 200
private const val LABEL_DELAY_MILLIS = 240
private const val RING_MILLIS = 300
private const val LANDING_MILLIS = 450
private const val LABEL_LEAVE_MILLIS = 150
private const val PICTURE_LEAVE_MILLIS = 220
private const val CENTER_HEIGHT_FRACTION = 0.42f
private const val LEAVING_SCALE = 0.8f
private val FlightEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val CenterPictureSize = 96.dp
private val RingSize = CenterPictureSize + 16.dp
private val LabelGap = 24.dp
private val LabelRise = 12.dp

@Composable
fun AccountSwitchOverlay(
    switch: AccountSwitch?,
    isHomeComing: () -> Boolean,
    onFinished: (AccountSwitch) -> Unit,
    onFailed: (accountName: String) -> Unit,
) {
    val motion = LocalAccountSwitchMotion.current ?: return
    val scope = rememberCoroutineScope()
    val currentIsHomeComing by rememberUpdatedState(isHomeComing)
    val currentOnFinished by rememberUpdatedState(onFinished)
    val currentOnFailed by rememberUpdatedState(onFailed)
    if (switch == null) return

    key(switch) {
        val flight = remember { PictureFlight(motion.takeOrigin(switch.account.key)) }

        LaunchedEffect(switch) {
            try {
                snapshotFlow { flight.window }.filterNotNull().first()
                awaitBothWindowsDrawn()
                motion.hideTappedPicture(switch.account.key)
                coroutineScope {
                    launch { flight.takeOff() }
                    launch {
                        motion.leaveScreen()
                        switch.onScreenLeft()
                    }
                }
                val canLand = flight.showRingUntil {
                    switch.awaitOutcome { motion.isHomeReady || !currentIsHomeComing() }
                }
                if (canLand) {
                    coroutineScope {
                        launch { motion.returnScreen() }
                        launch { flight.land(motion.landingBounds()) }
                    }
                    motion.holdDot()
                } else {
                    motion.putPicturesBack()
                    coroutineScope {
                        launch { motion.returnScreen() }
                        launch { flight.leave() }
                    }
                }
                motion.reset()
                if (canLand) scope.launch { motion.popDot() }
                awaitBothWindowsDrawn()
                currentOnFinished(switch)
                if (!canLand && !switch.isSignIn) currentOnFailed(switch.account.name)
            } finally {
                motion.reset()
            }
        }

        FlightWindow(account = switch.account, flight = flight, motion = motion)
    }
}

private suspend fun awaitBothWindowsDrawn() {
    repeat(2) { withFrameNanos {} }
}

private suspend fun AccountSwitch.awaitOutcome(isHomeReady: () -> Boolean): Boolean =
    combine(phase, snapshotFlow(isHomeReady)) { phase, homeReady ->
            when (phase) {
                AccountSwitchPhase.CHANGING -> null
                AccountSwitchPhase.LOADED -> true.takeIf { homeReady }
                AccountSwitchPhase.FAILED -> false
            }
        }
        .filterNotNull()
        .first()

@Stable
private class PictureFlight(val origin: PictureOrigin?) {
    private val flown = Animatable(0f)
    private val landed = Animatable(0f)
    private val named = Animatable(0f)
    private val ringing = Animatable(0f)
    private val present = Animatable(1f)
    private var isLeaving by mutableStateOf(false)
    private var target by mutableStateOf<Rect?>(null)
    var window by mutableStateOf<Rect?>(null)

    val ringAlpha: Float
        get() = ringing.value

    val labelAlpha: Float
        get() = named.value

    val labelRise: Float
        get() = if (isLeaving) 0f else 1f - named.value

    val landing: Float
        get() = landed.value

    val pictureAlpha: Float
        get() = if (origin == null) flown.value * present.value else present.value

    fun center(window: Rect, size: Float): Rect =
        Rect(
            center = Offset(window.width / 2f, window.height * CENTER_HEIGHT_FRACTION),
            radius = size / 2f,
        )

    fun pictureBounds(window: Rect, size: Float): Rect {
        val center = center(window, size)
        val start = origin?.bounds?.translate(-window.topLeft) ?: center
        val inFlight = lerp(start, center, flown.value)
        val end = target?.translate(-window.topLeft) ?: center
        val bounds = lerp(inFlight, end, landed.value)
        val scale = LEAVING_SCALE + (1f - LEAVING_SCALE) * present.value
        return Rect(bounds.center, bounds.width / 2f * scale)
    }

    suspend fun takeOff() = coroutineScope {
        launch { flown.animateTo(1f, tween(FLIGHT_MILLIS, easing = FlightEasing)) }
        launch { named.animateTo(1f, tween(LABEL_MILLIS, LABEL_DELAY_MILLIS)) }
    }

    suspend fun <T> showRingUntil(block: suspend () -> T): T = coroutineScope {
        val ring = launch { ringing.animateTo(1f, tween(RING_MILLIS)) }
        try {
            block()
        } finally {
            ring.cancel()
        }
    }

    suspend fun land(target: Rect?) = coroutineScope {
        this@PictureFlight.target = target
        clearCenter()
        if (target != null) {
            launch { landed.animateTo(1f, tween(LANDING_MILLIS, easing = FlightEasing)) }
        } else {
            launch { present.animateTo(0f, tween(PICTURE_LEAVE_MILLIS)) }
        }
    }

    suspend fun leave() = coroutineScope {
        clearCenter()
        launch { present.animateTo(0f, tween(PICTURE_LEAVE_MILLIS)) }
    }

    private fun CoroutineScope.clearCenter() {
        isLeaving = true
        launch { named.animateTo(0f, tween(LABEL_LEAVE_MILLIS)) }
        launch { ringing.animateTo(0f, tween(LABEL_LEAVE_MILLIS)) }
    }
}

@Composable
private fun FlightWindow(
    account: SwitchingAccount,
    flight: PictureFlight,
    motion: AccountSwitchMotion,
) {
    Dialog(
        onDismissRequest = {},
        properties =
            DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
                windowTitle = account.name,
                scrimAlpha = 0f,
            ),
    ) {
        FlightWindowEffect(motion)
        Box(
            modifier =
                Modifier.fillMaxSize().onGloballyPositioned {
                    flight.window = it.boundsOnScreen()
                },
        ) {
            FlightRing(flight)
            FlightPicture(account, flight)
            FlightLabel(account, flight)
        }
    }
}

@Composable
private fun FlightWindowEffect(motion: AccountSwitchMotion) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    val appWindow = LocalActivity.current?.window
    val isLightPage = MaterialTheme.colorScheme.background.luminance() > LIGHT_BACKGROUND_LUMINANCE
    val isScreenMostlyGone by remember(motion) { computedStateOf { motion.isScreenMostlyGone } }
    val showsPage = isScreenMostlyGone || appWindow == null
    SideEffect {
        window.setWindowAnimations(0)
        window.isNavigationBarContrastEnforced = false
        val bars = WindowCompat.getInsetsController(window, view)
        val appBars = appWindow?.let { WindowCompat.getInsetsController(it, it.decorView) }
        bars.isAppearanceLightStatusBars =
            if (showsPage) isLightPage else appBars?.isAppearanceLightStatusBars == true
        bars.isAppearanceLightNavigationBars =
            if (showsPage) isLightPage else appBars?.isAppearanceLightNavigationBars == true
    }
}

@Composable
private fun FlightRing(flight: PictureFlight) {
    val isVisible by remember(flight) { computedStateOf { flight.ringAlpha > 0f } }
    if (!isVisible) return
    CircularProgressIndicator(
        strokeWidth = 3.dp,
        modifier =
            Modifier.graphicsLayer {
                    val window = flight.window ?: return@graphicsLayer
                    val bounds = flight.center(window, size.width)
                    translationX = bounds.left
                    translationY = bounds.top
                    alpha = flight.ringAlpha
                }
                .size(RingSize),
    )
}

@Composable
private fun FlightPicture(account: SwitchingAccount, flight: PictureFlight) {
    val origin = flight.origin
    val containerColor = origin?.containerColor ?: MaterialTheme.colorScheme.primary
    val contentColor = origin?.contentColor ?: MaterialTheme.colorScheme.onPrimary
    Box(
        modifier =
            Modifier.graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    val window = flight.window
                    if (window == null) {
                        alpha = 0f
                        return@graphicsLayer
                    }
                    val bounds = flight.pictureBounds(window, size.width)
                    val scale = bounds.width / size.width
                    scaleX = scale
                    scaleY = scale
                    translationX = bounds.left
                    translationY = bounds.top
                    alpha = flight.pictureAlpha
                }
                .size(CenterPictureSize),
    ) {
        if (account.pictureUrl != null) {
            if (origin != null) TappedPicture(account, origin)
            UserAvatar(
                imageUrl = account.pictureUrl,
                name = account.name,
                size = CenterPictureSize,
                containerColor = Color.Transparent,
            )
        } else {
            UserAvatar(
                imageUrl = null,
                name = account.name,
                size = CenterPictureSize,
                modifier = Modifier.graphicsLayer { alpha = 1f - flight.landing },
                containerColor = containerColor,
                contentColor = contentColor,
            )
            UserAvatar(
                imageUrl = null,
                name = account.name,
                size = CenterPictureSize,
                modifier = Modifier.graphicsLayer { alpha = flight.landing },
                containerColor = profileControlColor(LocalIsTelevision.current),
                contentColor = Color.White,
            )
        }
    }
}

@Composable
private fun TappedPicture(account: SwitchingAccount, origin: PictureOrigin) {
    if (origin.painter != null) {
        Image(
            painter = origin.painter,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier.size(CenterPictureSize)
                    .background(origin.containerColor, CircleShape)
                    .clip(CircleShape),
        )
    } else {
        UserAvatar(
            imageUrl = account.pictureUrl,
            name = account.name,
            size = origin.size,
            modifier =
                Modifier.graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = CenterPictureSize / origin.size
                    scaleY = CenterPictureSize / origin.size
                },
            containerColor = origin.containerColor,
        )
    }
}

@Composable
private fun FlightLabel(account: SwitchingAccount, flight: PictureFlight) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier =
            Modifier.fillMaxWidth()
                .graphicsLayer {
                    val window = flight.window ?: return@graphicsLayer
                    val picture = flight.center(window, CenterPictureSize.toPx())
                    translationY =
                        picture.bottom + LabelGap.toPx() + LabelRise.toPx() * flight.labelRise
                    alpha = flight.labelAlpha
                }
                .padding(horizontal = 24.dp),
    ) {
        Text(
            text = account.name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!account.serverName.isNullOrBlank()) {
            Text(
                text = account.serverName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
