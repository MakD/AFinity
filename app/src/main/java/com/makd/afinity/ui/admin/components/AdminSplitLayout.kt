package com.makd.afinity.ui.admin.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.components.BackdropStyle
import com.makd.afinity.ui.components.DetailGutter
import com.makd.afinity.ui.components.LandscapeDetailArrangement
import com.makd.afinity.ui.components.LandscapeDetailLayout
import com.makd.afinity.ui.components.LocalTvTopBarActions

private val ItemSpacing = 12.dp

@Composable
internal fun AdminSplitLayout(
    pane: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentTop: Dp = DetailGutter,
    itemSpacing: Dp = ItemSpacing,
    items: LazyListScope.() -> Unit,
) {
    CompositionLocalProvider(LocalTvTopBarActions provides null) {
        LandscapeDetailLayout(
            backdropStyle = BackdropStyle.BlurredCover,
            backdrop = emptyList(),
            listState = listState,
            arrangement = LandscapeDetailArrangement.Split,
            items = items,
            modifier = modifier.imePadding(),
            listVerticalArrangement = Arrangement.spacedBy(itemSpacing),
            contentTop = contentTop,
            splitListGutter = DetailGutter,
            customBackdrop = {},
            pane = { AdminFieldColumn(content = pane) },
        )
    }
}

@Composable
internal fun AdminSplitForm(
    start: @Composable ColumnScope.() -> Unit,
    end: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    contentTop: Dp = DetailGutter,
) {
    AdminSplitLayout(
        pane = {
            start()
            FloatingButtonSpace()
        },
        modifier = modifier,
        contentTop = contentTop,
    ) {
        item {
            AdminFieldColumn {
                end()
                FloatingButtonSpace()
            }
        }
    }
}

@Composable
internal fun AdminFieldColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ItemSpacing),
        content = content,
    )
}

@Composable
internal fun FloatingButtonSpace() {
    Spacer(
        modifier =
            Modifier.height(
                adminContentBottomPadding(hasFloatingButton = true) -
                    adminContentBottomPadding(hasFloatingButton = false) -
                    ItemSpacing,
            ),
    )
}
