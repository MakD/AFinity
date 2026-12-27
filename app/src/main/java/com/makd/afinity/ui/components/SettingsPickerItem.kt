package com.makd.afinity.ui.components

import androidx.collection.intListOf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.makd.afinity.R

private val MenuEndInset = 16.dp

@Composable
fun BoxScope.RowDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val endInset = with(LocalDensity.current) { MenuEndInset.roundToPx() }
    val position = remember(endInset) { insideRowEnd(endInset) }

    Box(modifier = Modifier.matchParentSize()) {
        DropdownMenuPopup(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            popupPositionProvider =
                MenuDefaults.rememberDropdownMenuPopupPositionProvider(position),
        ) {
            Surface(
                shape = MenuDefaults.shape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = MenuDefaults.ShadowElevation,
            ) {
                Column(
                    modifier =
                        Modifier.padding(vertical = 8.dp).verticalScroll(rememberScrollState()),
                    content = content,
                )
            }
        }
    }
}

private fun insideRowEnd(endInset: Int): MenuAnchorPosition =
    MenuAnchorPosition.Custom(
        xCandidates = {
            intListOf(
                if (layoutDirection == LayoutDirection.Ltr) {
                    anchorBounds.right - endInset - menuSize.width
                } else {
                    anchorBounds.left + endInset
                },
            )
        },
        yCandidates = {
            val below = anchorBounds.bottom
            val above = anchorBounds.top - menuSize.height
            intListOf(below, above, below)
        },
    )

@Composable
fun <T> SettingsPickerItem(
    title: String,
    selectedOption: T,
    options: List<T>,
    onValueChange: (T) -> Unit,
    labelProvider: @Composable (T) -> String,
    icon: Painter? = null,
    hint: String? = null,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        Column {
            SettingsItem(
                icon = icon,
                title = title,
                subtitle = labelProvider(selectedOption),
                onClick = { expanded = true },
                enabled = enabled,
                trailing = { SettingsPickerArrow(enabled = enabled) },
            )
            if (hint != null) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall,
                    color =
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(
                            alpha = if (enabled) 0.7f else 0.38f,
                        ),
                    modifier =
                        Modifier.padding(
                            start = SETTINGS_TEXT_START_PADDING,
                            end = 16.dp,
                            bottom = 12.dp,
                        ),
                )
            }
        }

        RowDropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(labelProvider(option)) },
                    onClick = {
                        onValueChange(option)
                        expanded = false
                    },
                    leadingIcon =
                        if (option == selectedOption) {
                            { SelectedMenuCheck() }
                        } else null,
                )
            }
        }
    }
}

@Composable
fun SettingsPickerArrow(enabled: Boolean = true) {
    Icon(
        painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f),
        modifier = Modifier.size(24.dp),
    )
}

@Composable
fun SelectedMenuCheck() {
    Icon(
        painter = painterResource(id = R.drawable.ic_check),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
    )
}
