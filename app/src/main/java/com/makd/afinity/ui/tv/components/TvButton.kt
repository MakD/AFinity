package com.makd.afinity.ui.tv.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

private const val MUTED_ALPHA = 0.6f

internal enum class TvButtonStyle {
    Primary,
    Normal,
    Danger,
    Muted,
}

@Composable
internal fun TvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    style: TvButtonStyle = TvButtonStyle.Normal,
    loading: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        Button(
            onClick = { if (!loading) onClick() },
            modifier = modifier.heightIn(min = 44.dp),
            colors = tvButtonColors(style, isFocused),
            interactionSource = interactionSource,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = LocalContentColor.current,
                )
                Spacer(modifier = Modifier.width(8.dp))
            } else if (iconRes != null) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(text = text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun tvButtonColors(style: TvButtonStyle, isFocused: Boolean): ButtonColors {
    if (style == TvButtonStyle.Danger && !isFocused) {
        return ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
    val contentColor = tvActionContentColor(isFocused)
    return ButtonDefaults.buttonColors(
        containerColor = tvActionContainerColor(isFocused),
        contentColor =
            if (style == TvButtonStyle.Muted) contentColor.copy(alpha = MUTED_ALPHA)
            else contentColor,
    )
}
