package com.makd.afinity.ui.home.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.components.SectionRowHeader
import com.makd.afinity.ui.theme.CardDimensions

@Composable
fun HomeSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    startPadding: Dp = 0.dp,
    bottomPadding: Dp = CardDimensions.RowTitleGap,
    onViewAllClick: (() -> Unit)? = null,
) {
    SectionRowHeader(
        title = title,
        modifier = modifier,
        contentPadding = PaddingValues(start = startPadding, bottom = bottomPadding),
        onViewAllClick = onViewAllClick,
    )
}
