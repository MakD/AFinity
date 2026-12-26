package com.makd.afinity.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.forgetRowOnTvFocus

@Composable
fun <T> SelectableChipRow(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    sideMargin: Dp = CardDimensions.RowGutter,
) {
    val isTelevision = LocalIsTelevision.current
    val selectedFocus = remember { FocusRequester() }
    val selectedVisibility = remember { BringIntoViewRequester() }

    LaunchedEffect(selected) {
        withFrameNanos {}
        selectedVisibility.bringIntoView()
    }

    Row(
        modifier =
            modifier
                .then(if (isTelevision) Modifier else Modifier.padding(horizontal = sideMargin))
                .fillMaxWidth()
                .forgetRowOnTvFocus()
                .focusProperties {
                    if (isTelevision) onEnter = { selectedFocus.requestFocus() }
                }
                .focusGroup()
                .horizontalScroll(rememberScrollState())
                .then(if (isTelevision) Modifier.padding(horizontal = sideMargin) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { option ->
            key(option) {
                val isSelected = option == selected
                AfinitySelectableChip(
                    text = label(option),
                    isSelected = isSelected,
                    onClick = { onSelect(option) },
                    modifier =
                        if (isSelected) {
                            Modifier.bringIntoViewRequester(selectedVisibility)
                                .focusRequester(selectedFocus)
                        } else {
                            Modifier
                        },
                )
            }
        }
    }
}
