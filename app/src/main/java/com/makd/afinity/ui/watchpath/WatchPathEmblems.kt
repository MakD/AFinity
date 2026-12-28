package com.makd.afinity.ui.watchpath

import androidx.annotation.DrawableRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import com.makd.afinity.R
import com.makd.afinity.ui.components.LIGHT_BACKGROUND_LUMINANCE

val LocalWatchPathAccent = staticCompositionLocalOf { Color.Unspecified }

@Composable
@ReadOnlyComposable
internal fun watchPathAccent(): Color =
    LocalWatchPathAccent.current.takeOrElse { MaterialTheme.colorScheme.primary }

@Composable
internal fun WatchPathAccentProvider(hex: String?, content: @Composable () -> Unit) {
    val background = MaterialTheme.colorScheme.background
    val accent =
        remember(hex, background) { watchPathAccentColor(hex, background) ?: Color.Unspecified }
    CompositionLocalProvider(LocalWatchPathAccent provides accent, content = content)
}

@DrawableRes
fun watchPathEmblemRes(name: String?): Int? =
    when (name) {
        "mask" -> R.drawable.ic_emblem_mask
        "starfighter" -> R.drawable.ic_emblem_starfighter
        "ring" -> R.drawable.ic_emblem_ring
        "ringed-planet" -> R.drawable.ic_emblem_ringed_planet
        "dna1" -> R.drawable.ic_emblem_dna1
        "sparrow" -> R.drawable.ic_emblem_sparrow
        "focused-lightning" -> R.drawable.ic_emblem_focused_lightning
        "alien-skull" -> R.drawable.ic_emblem_alien_skull
        "domino-mask" -> R.drawable.ic_emblem_domino_mask
        "gargoyle" -> R.drawable.ic_emblem_gargoyle
        "skull-crack" -> R.drawable.ic_emblem_skull_crack
        "steelwing-emblem" -> R.drawable.ic_emblem_steelwing_emblem
        "mecha-mask" -> R.drawable.ic_emblem_mecha_mask
        "holy-water" -> R.drawable.ic_emblem_holy_water
        "velociraptor-tracks" -> R.drawable.ic_emblem_velociraptor_tracks
        "fluffy-swirl" -> R.drawable.ic_emblem_fluffy_swirl
        "james-bond-aperture" -> R.drawable.ic_emblem_james_bond_aperture
        "steering-wheel" -> R.drawable.ic_emblem_steering_wheel
        "sitting-dog" -> R.drawable.ic_emblem_sitting_dog
        "time-bomb" -> R.drawable.ic_emblem_time_bomb
        "boxing-glove" -> R.drawable.ic_emblem_boxing_glove
        "outback-hat" -> R.drawable.ic_emblem_outback_hat
        "jerrycan" -> R.drawable.ic_emblem_jerrycan
        "pill" -> R.drawable.ic_emblem_pill
        "high-shot" -> R.drawable.ic_emblem_high_shot
        "divided-spiral" -> R.drawable.ic_emblem_divided_spiral
        "bubbling-flask" -> R.drawable.ic_emblem_bubbling_flask
        "chainsaw" -> R.drawable.ic_emblem_chainsaw
        "cracked-glass" -> R.drawable.ic_emblem_cracked_glass
        "footprint" -> R.drawable.ic_emblem_footprint
        "unicorn" -> R.drawable.ic_emblem_unicorn
        "robot-helmet" -> R.drawable.ic_emblem_robot_helmet
        "portal" -> R.drawable.ic_emblem_portal
        "dragon-head" -> R.drawable.ic_emblem_dragon_head
        else -> null
    }

fun watchPathAccentColor(hex: String?, background: Color): Color? {
    val parsed = parseHexColor(hex) ?: return null
    val target = if (isLightBackground(background)) Color.Black else Color.White
    var color = parsed
    var step = 0
    while (contrast(color, background) < MIN_CONTRAST && step < MAX_STEPS) {
        step++
        color = lerp(parsed, target, step / MAX_STEPS.toFloat())
    }
    return color
}

fun watchPathAccentOnArtwork(hex: String?, background: Color): Color? =
    watchPathAccentColor(hex, if (isLightBackground(background)) Color.Black else background)

private fun isLightBackground(background: Color): Boolean =
    background.luminance() > LIGHT_BACKGROUND_LUMINANCE

private fun parseHexColor(hex: String?): Color? {
    val digits = hex?.removePrefix("#")?.takeIf { it.length == 6 } ?: return null
    val value = digits.toLongOrNull(16) ?: return null
    return Color(0xFF000000 or value)
}

private fun contrast(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

private const val MIN_CONTRAST = 3f
private const val MAX_STEPS = 20
