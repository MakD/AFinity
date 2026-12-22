package com.makd.afinity.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.tvFocusFill

@Composable
fun SeeMoreButton(expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (LocalIsTelevision.current) {
            CompositionLocalProvider(
                LocalRippleConfiguration provides null,
                LocalMinimumInteractiveComponentSize provides 0.dp,
            ) {
                ToggleButton(expanded, onToggle)
            }
        } else {
            ToggleButton(expanded, onToggle)
        }
    }
}

@Composable
private fun ToggleButton(expanded: Boolean, onToggle: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onToggle,
        modifier = Modifier.tvFocusFill(interactionSource, CircleShape),
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 10.dp),
        interactionSource = interactionSource,
    ) {
        Crossfade(targetState = expanded, label = "see_more_label") { isExpanded ->
            Text(
                text =
                    stringResource(
                        if (isExpanded) R.string.action_see_less else R.string.action_see_more,
                    ),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
