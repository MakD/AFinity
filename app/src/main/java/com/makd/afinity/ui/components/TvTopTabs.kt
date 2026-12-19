package com.makd.afinity.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.makd.afinity.navigation.Destination

private val TabHeight = 40.dp
private val TabPadding = 14.dp
private val TabUnderlineHeight = 3.dp
private const val TAB_FOCUS_ATTEMPTS = 10

val LocalTvTopTabs = compositionLocalOf<TvTopTabs?> { null }

class TvTopTabs(
    val destinations: List<Destination>,
    val selected: Destination?,
    private val pendingFocus: MutableState<Boolean>,
    private val onNavigate: (Destination) -> Boolean,
) {
    val isFocusPending: Boolean
        get() = pendingFocus.value

    fun select(destination: Destination) {
        if (destination != selected) pendingFocus.value = onNavigate(destination)
    }

    fun clearPendingFocus() {
        pendingFocus.value = false
    }
}

@Composable
fun TvTopTabsRow(tabs: TvTopTabs, modifier: Modifier = Modifier) {
    val selectedRequester = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!tabs.isFocusPending) return@LaunchedEffect
        var attempts = 0
        while (attempts < TAB_FOCUS_ATTEMPTS && !selectedRequester.requestFocus()) {
            attempts++
            withFrameNanos {}
        }
        tabs.clearPendingFocus()
    }

    Row(
        modifier =
            modifier
                .offset(x = -TabPadding)
                .onFocusChanged { hasFocus = it.hasFocus }
                .focusProperties {
                    onEnter = {
                        if (requestedFocusDirection == FocusDirection.Up) {
                            selectedRequester.requestFocus()
                        }
                    }
                }
                .focusGroup()
                .selectableGroup()
                .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.destinations.forEach { destination ->
            val selected = destination == tabs.selected
            TvTopTab(
                text = stringResource(destination.titleRes),
                selected = selected,
                underlineWhenSelected = !hasFocus,
                onClick = { tabs.select(destination) },
                modifier = if (selected) Modifier.focusRequester(selectedRequester) else Modifier,
            )
        }
    }
}

@Composable
private fun TvTopTab(
    text: String,
    selected: Boolean,
    underlineWhenSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            modifier
                .selectable(
                    selected = selected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                )
                .height(TabHeight)
                .padding(horizontal = TabPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected || focused) colors.onSurface else colors.onSurfaceVariant,
            maxLines = 1,
        )
        if (focused || (selected && underlineWhenSelected)) {
            Box(
                modifier = Modifier.matchParentSize().padding(bottom = 2.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier =
                        Modifier.fillMaxWidth()
                            .height(TabUnderlineHeight)
                            .background(colors.primary, CircleShape),
                )
            }
        }
    }
}
