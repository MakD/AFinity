package com.makd.afinity.ui.item.components.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.curated.CuratedList
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.MediaItemCard
import com.makd.afinity.ui.curated.CuratedListCard
import com.makd.afinity.ui.curated.CuratedListCardState
import com.makd.afinity.ui.curated.style
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.portraitWidth

@Composable
fun InCollectionsSection(
    boxSets: List<AfinityBoxSet>,
    onBoxSetClick: (AfinityBoxSet) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    curatedLists: List<CuratedListCardState> = emptyList(),
    onCuratedListClick: (CuratedList) -> Unit = {},
) {
    val lists = curatedLists.filter { state ->
        val name = state.placement.list.style.name
        boxSets.none { it.name.equals(name, ignoreCase = true) }
    }
    if (boxSets.isEmpty() && lists.isEmpty()) return

    val cardWidth = widthSizeClass.portraitWidth
    val fixedRowHeight =
        CardDimensions.rowHeight(
            cardWidth,
            CardDimensions.ASPECT_RATIO_PORTRAIT,
            metadataHeight = 0.dp,
        )

    Column(verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap)) {
        DetailSectionTitle(text = stringResource(R.string.collections_included_in))

        CardRow(modifier = Modifier.height(fixedRowHeight)) {
            items(boxSets, key = { it.id.toString() }, contentType = { "box_set" }) { boxSet ->
                MediaItemCard(
                    item = boxSet,
                    onClick = { onBoxSetClick(boxSet) },
                    cardWidth = cardWidth,
                )
            }
            items(
                items = lists,
                key = { it.placement.list.id },
                contentType = { "curated_list" },
            ) { state ->
                CuratedListCard(
                    state = state,
                    onClick = { onCuratedListClick(state.placement.list) },
                    cardWidth = cardWidth,
                )
            }
        }
    }
}
