package com.makd.afinity.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.tv.components.tvActionContainerColor
import com.makd.afinity.ui.tv.components.tvActionContentColor
import com.makd.afinity.ui.utils.LocalIsTelevision

private val GroupHeight = 56.dp
private val OuterCorner = 28.dp
private val InnerCorner = 8.dp
private val GroupGap = 2.dp
private val IconButtonWidth = 64.dp
private val GroupIconSize = 24.dp

sealed interface GroupButton {
    val icon: Painter
    val onClick: (() -> Unit)?
    val iconTint: Color?

    class Wide(
        val text: String,
        override val icon: Painter,
        override val onClick: (() -> Unit)?,
        val filled: Boolean = false,
        override val iconTint: Color? = null,
    ) : GroupButton

    class IconOnly(
        override val icon: Painter,
        val contentDescription: String,
        override val onClick: (() -> Unit)?,
        override val iconTint: Color? = null,
        val pop: TogglePop? = null,
        val focusedIconTint: Color? = null,
    ) : GroupButton
}

@Composable
fun ConnectedButtonGroup(
    buttons: List<GroupButton>,
    modifier: Modifier = Modifier,
    firstButtonFocus: FocusRequester? = null,
) {
    if (buttons.isEmpty()) return
    val isTelevision = LocalIsTelevision.current
    val rippleConfiguration = LocalRippleConfiguration.current

    CompositionLocalProvider(
        LocalRippleConfiguration provides if (isTelevision) null else rippleConfiguration,
    ) {
        Row(
            modifier =
                modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = GroupHeight),
            horizontalArrangement = Arrangement.spacedBy(GroupGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            buttons.forEachIndexed { index, button ->
                val interactionSource = remember { MutableInteractionSource() }
                val isFocused by interactionSource.collectIsFocusedAsState()
                val shape =
                    RoundedCornerShape(
                        topStart = if (index == 0) OuterCorner else InnerCorner,
                        bottomStart = if (index == 0) OuterCorner else InnerCorner,
                        topEnd = if (index == buttons.lastIndex) OuterCorner else InnerCorner,
                        bottomEnd = if (index == buttons.lastIndex) OuterCorner else InnerCorner,
                    )
                val filled = button is GroupButton.Wide && button.filled
                val colors =
                    when {
                        isTelevision ->
                            ButtonDefaults.buttonColors(
                                containerColor = tvActionContainerColor(isFocused),
                                contentColor = tvActionContentColor(isFocused),
                            )
                        filled ->
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            )
                        else -> ButtonDefaults.filledTonalButtonColors()
                    }
                val sizeModifier =
                    when (button) {
                        is GroupButton.Wide -> Modifier.weight(1f)
                        is GroupButton.IconOnly -> Modifier.width(IconButtonWidth)
                    }

                Button(
                    onClick = {
                        if (button is GroupButton.IconOnly) button.pop?.onTap()
                        button.onClick?.invoke()
                    },
                    enabled = button.onClick != null || isTelevision,
                    shape = shape,
                    colors = colors,
                    contentPadding =
                        if (button is GroupButton.Wide) PaddingValues(horizontal = 12.dp)
                        else PaddingValues(0.dp),
                    interactionSource = interactionSource,
                    modifier =
                        sizeModifier
                            .fillMaxHeight()
                            .heightIn(min = GroupHeight)
                            .then(
                                if (index == 0 && firstButtonFocus != null) {
                                    Modifier.focusRequester(firstButtonFocus)
                                } else {
                                    Modifier
                                },
                            ),
                ) {
                    when (button) {
                        is GroupButton.Wide -> {
                            Icon(
                                painter = button.icon,
                                contentDescription = null,
                                tint = button.iconTint ?: LocalContentColor.current,
                            )
                            Text(
                                text = button.text,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false).padding(start = 6.dp),
                            )
                        }
                        is GroupButton.IconOnly -> {
                            val stateTint =
                                button.focusedIconTint.takeIf { isTelevision && isFocused }
                                    ?: button.iconTint
                            val tint = stateTint ?: LocalContentColor.current
                            val pop = button.pop
                            Icon(
                                painter = button.icon,
                                contentDescription = button.contentDescription,
                                tint = tint,
                                modifier =
                                    (pop?.ring(tint, GroupIconSize)?.then(pop.icon()) ?: Modifier)
                                        .size(GroupIconSize),
                            )
                        }
                    }
                }
            }
        }
    }
}
