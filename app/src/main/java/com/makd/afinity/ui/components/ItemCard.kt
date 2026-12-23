package com.makd.afinity.ui.components

import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.ui.tv.components.LocalTvCardActions
import com.makd.afinity.ui.tv.components.TvItemCard
import com.makd.afinity.ui.tv.components.hasTvCardMenu

@Composable
internal fun ItemCard(
    item: AfinityItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CardDefaults.shape,
    colors: CardColors = CardDefaults.cardColors(),
    elevation: CardElevation = CardDefaults.cardElevation(),
    onDetailsClick: () -> Unit = onClick,
    content: @Composable () -> Unit,
) {
    val tvActions = LocalTvCardActions.current
    if (tvActions != null && item.hasTvCardMenu) {
        TvItemCard(
            item = item,
            actions = tvActions,
            onDetailsClick = onDetailsClick,
            modifier = modifier,
            shape = shape,
            colors = colors,
            elevation = elevation,
            content = content,
        )
    } else {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = colors,
            elevation = elevation,
        ) {
            content()
        }
    }
}
