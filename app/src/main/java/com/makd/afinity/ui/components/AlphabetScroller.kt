package com.makd.afinity.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.tvFocusIndication

private val TvScrollerWidth = 44.dp
private val TvLetterHeight = 17.sp

@Composable
fun AlphabetScroller(
    selectedLetter: String?,
    onLetterSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val letters = remember { listOf("#") + ('A'..'Z').map { it.toString() } }
    val isTelevision = LocalIsTelevision.current
    val letterStyle =
        if (isTelevision) {
            MaterialTheme.typography.labelMedium.copy(lineHeight = TvLetterHeight)
        } else {
            MaterialTheme.typography.labelSmall
        }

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
                .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (isTelevision) 0.dp else 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(items = letters, key = { it }) { letter ->
            val isSelected = selectedLetter == letter
            Text(
                text = letter,
                style =
                    letterStyle.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                color =
                    if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier =
                    (if (isSelected) Modifier.focusRequester(selectedFocus) else Modifier)
                        .clickable(
                            indication = tvFocusIndication(verticalOutset = 2.dp),
                            interactionSource = remember { MutableInteractionSource() },
                            role = Role.Button,
                        ) {
                            onLetterSelected(letter)
                        }
                        .padding(horizontal = 4.dp, vertical = if (isTelevision) 0.dp else 2.dp)
                        .fillMaxWidth(),
            )
        }
    }
}
