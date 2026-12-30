package com.makd.afinity.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.makd.afinity.ui.utils.tvFocusIndication

private val BarInset = 4.dp
private val TabHeight = 40.dp
private val SharedWidthPadding = 8.dp
private val OwnWidthPadding = 16.dp
private val CountGap = 6.dp
private const val COUNT_ALPHA = 0.7f

data class SegmentedTab(val label: String, val count: Int? = null)

@Composable
fun AfinitySegmentedTabs(
    tabs: List<SegmentedTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
    horizontalPadding: Dp = 16.dp,
) {
    if (scrollable) {
        Row(modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Spacer(modifier = Modifier.width(horizontalPadding))
            SegmentedTabsRow(
                tabs = tabs,
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                sharesWidth = false,
            )
            Spacer(modifier = Modifier.width(horizontalPadding))
        }
    } else {
        SegmentedTabsRow(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            sharesWidth = true,
            modifier = modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
        )
    }
}

@Composable
private fun SegmentedTabsRow(
    tabs: List<SegmentedTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    sharesWidth: Boolean,
    modifier: Modifier = Modifier,
) {
    val pillColor = MaterialTheme.colorScheme.secondaryContainer
    val slide = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
    val places = remember { mutableStateMapOf<Int, Rect>() }
    var pill by remember { mutableStateOf<Animatable<Rect, AnimationVector4D>?>(null) }
    val target = places[selectedIndex]

    LaunchedEffect(target) {
        if (target == null) return@LaunchedEffect
        val current = pill
        if (current == null) {
            pill = Animatable(target, Rect.VectorConverter)
        } else {
            current.animateTo(target, slide)
        }
    }

    Row(
        modifier =
            modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(BarInset)
                .drawBehind {
                    val place = pill?.value ?: places[selectedIndex] ?: return@drawBehind
                    drawRoundRect(
                        color = pillColor,
                        topLeft = place.topLeft,
                        size = place.size,
                        cornerRadius = CornerRadius(place.height / 2),
                    )
                }
                .selectableGroup(),
    ) {
        tabs.forEachIndexed { index, tab ->
            SegmentedTabItem(
                tab = tab,
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                sidePadding = if (sharesWidth) SharedWidthPadding else OwnWidthPadding,
                modifier =
                    (if (sharesWidth) Modifier.weight(1f) else Modifier).onPlaced {
                        places[index] = Rect(it.positionInParent(), it.size.toSize())
                    },
            )
        }
    }
}

@Composable
private fun SegmentedTabItem(
    tab: SegmentedTab,
    selected: Boolean,
    onClick: () -> Unit,
    sidePadding: Dp,
    modifier: Modifier = Modifier,
) {
    val color by
        animateColorAsState(
            targetValue =
                if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
            label = "segmentedTabColor",
        )
    val style = MaterialTheme.typography.labelLarge

    Box(
        modifier =
            modifier
                .clip(CircleShape)
                .selectable(
                    selected = selected,
                    interactionSource = null,
                    indication = tvFocusIndication(shape = CircleShape) ?: LocalIndication.current,
                    role = Role.RadioButton,
                    onClick = onClick,
                )
                .heightIn(min = TabHeight)
                .padding(horizontal = sidePadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(CountGap)) {
            Text(
                text = tab.label,
                style = style,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
            )
            tab.count
                ?.takeIf { it > 0 }
                ?.let { count ->
                    Text(
                        text = count.toString(),
                        style = style.copy(fontWeight = FontWeight.Normal),
                        color = color.copy(alpha = COUNT_ALPHA),
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
        }
    }
}
