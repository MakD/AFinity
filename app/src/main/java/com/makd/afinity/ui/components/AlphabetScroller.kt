package com.makd.afinity.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.tvFocusIndication

private val TvScrollerWidth = 44.dp
private val TvLetterHeight = 16.sp
private val TvAllMinTextSize = 7.sp

private const val ALL_KEY = "all"
private const val DISABLED_ALPHA = 0.38f

@Composable
fun AlphabetScroller(
    selectedLetter: String?,
    onLetterSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val letters = remember { listOf("#") + ('A'..'Z').map { it.toString() } }
    val isTelevision = LocalIsTelevision.current

    val selectedFocus = remember { FocusRequester() }
    val hasSelection = selectedLetter != null
    val focusModifier =
        if (isTelevision) {
            Modifier.focusProperties {
                    onEnter = { if (hasSelection) selectedFocus.requestFocus() }
                }
                .focusGroup()
        } else {
            Modifier
        }

    LazyColumn(
        modifier =
            modifier
                .then(focusModifier)
                .width(if (isTelevision) TvScrollerWidth else 32.dp)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (isTelevision) 0.dp else 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isTelevision) {
            item(key = ALL_KEY) {
                ScrollerEntry(
                    text = stringResource(R.string.filter_all),
                    isSelected = !hasSelection,
                    onClick = { selectedLetter?.let(onLetterSelected) },
                    enabled = enabled,
                    shrinksToFit = true,
                )
            }
        }
        items(items = letters, key = { it }) { letter ->
            val isSelected = selectedLetter == letter
            ScrollerEntry(
                text = letter,
                isSelected = isSelected,
                onClick = { onLetterSelected(letter) },
                enabled = enabled,
                modifier = if (isSelected) Modifier.focusRequester(selectedFocus) else Modifier,
            )
        }
    }
}

@Composable
private fun ScrollerEntry(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    shrinksToFit: Boolean = false,
) {
    val isTelevision = LocalIsTelevision.current
    val hasPill = isTelevision && isSelected
    val style =
        if (isTelevision) {
            MaterialTheme.typography.labelMedium.copy(lineHeight = TvLetterHeight)
        } else {
            MaterialTheme.typography.labelSmall
        }
    Text(
        text = text,
        style = style.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
        color =
            when {
                hasPill -> MaterialTheme.colorScheme.onPrimary
                isSelected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        textAlign = TextAlign.Center,
        maxLines = 1,
        autoSize =
            if (shrinksToFit) {
                TextAutoSize.StepBased(
                    minFontSize = TvAllMinTextSize,
                    maxFontSize = style.fontSize,
                )
            } else {
                null
            },
        modifier =
            modifier
                .clickable(
                    indication = tvFocusIndication(verticalOutset = 2.dp),
                    interactionSource = remember { MutableInteractionSource() },
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .then(
                    if (hasPill) {
                        Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 4.dp, vertical = if (isTelevision) 0.dp else 2.dp)
                .fillMaxWidth(),
    )
}
