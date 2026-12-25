package com.makd.afinity.ui.components

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.makd.afinity.data.models.media.AfinityUserDataOwner
import java.util.UUID

val LocalCoverMotion = staticCompositionLocalOf<CoverMotion?> { null }

private const val COVER_MILLIS = 450
private const val TV_COVER_MILLIS = 300
private val CoverEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

fun coverKey(place: String, itemId: UUID): String = "cover/$place/$itemId"

@Stable
class CoverMotion(internal val scope: SharedTransitionScope, isTelevision: Boolean) {
    private class Tapped(val item: AfinityUserDataOwner, val coverKey: String?)

    private var tapped: Tapped? = null

    internal val boundsTransform = BoundsTransform { _, _ ->
        tween(
            durationMillis = if (isTelevision) TV_COVER_MILLIS else COVER_MILLIS,
            easing = CoverEasing,
        )
    }

    fun onCardTapped(item: AfinityUserDataOwner, coverKey: String?) {
        tapped = Tapped(item, coverKey)
    }

    fun tappedItem(id: UUID): AfinityUserDataOwner? = tapped?.item?.takeIf { it.id == id }

    fun tappedCoverKey(id: UUID): String? = tapped?.takeIf { it.item.id == id }?.coverKey

    fun onPageOpened(id: UUID) {
        if (tapped?.item?.id == id) tapped = null
    }
}

@Composable
fun Modifier.flyingCover(key: String?): Modifier {
    val motion = LocalCoverMotion.current
    if (motion == null || key == null) return this
    val visibilityScope = LocalNavAnimatedContentScope.current
    return with(motion.scope) {
        this@flyingCover.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibilityScope,
            boundsTransform = motion.boundsTransform,
        )
    }
}
