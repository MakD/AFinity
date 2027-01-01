package com.makd.afinity.ui.utils

import androidx.compose.foundation.Indication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role

internal val OkKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

private class HeldOk {
    var isReleased = false
}

@Composable
fun Modifier.rowClickWithTvMenu(
    onClick: () -> Unit,
    onOpenMenu: (() -> Unit)?,
    phoneIndication: Indication? = null,
    onPhoneLongClick: (() -> Unit)? = null,
    role: Role = Role.Button,
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val indication = tvFocusIndication() ?: phoneIndication
    val onLongClick = if (LocalIsTelevision.current) onOpenMenu else onPhoneLongClick
    return if (onLongClick != null) {
        combinedClickable(
            interactionSource = interactionSource,
            indication = indication,
            role = role,
            onLongClick = onLongClick,
            onClick = onClick,
        )
    } else {
        clickable(
            interactionSource = interactionSource,
            indication = indication,
            role = role,
            onClick = onClick,
        )
    }
}

@Composable
fun Modifier.ignoreHeldOkOnTv(isMenuOpen: Boolean): Modifier {
    if (!LocalIsTelevision.current) return this
    val heldOk = remember(isMenuOpen) { HeldOk() }
    return onPreviewKeyEvent { event ->
        if (event.key !in OkKeys) return@onPreviewKeyEvent false
        val isNewPress = event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0
        if (isNewPress) heldOk.isReleased = true
        !heldOk.isReleased
    }
}
