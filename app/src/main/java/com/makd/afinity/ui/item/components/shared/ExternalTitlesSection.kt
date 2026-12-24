package com.makd.afinity.ui.item.components.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import com.makd.afinity.data.models.external.ExternalTitles
import com.makd.afinity.data.models.external.ExternalTitlesSource
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.SectionRowHeader
import com.makd.afinity.ui.requests.DiscoverMediaCard
import com.makd.afinity.ui.theme.CardDimensions

@Composable
fun ExternalTitlesSection(
    title: String,
    titles: ExternalTitles,
    onSeerrItemClick: (SearchResultItem) -> Unit,
    cardWidth: Dp,
    onViewAllClick: (() -> Unit)? = null,
) {
    val uriHandler = LocalUriHandler.current
    val fixedRowHeight = CardDimensions.rowHeight(cardWidth, CardDimensions.ASPECT_RATIO_PORTRAIT)

    Column(verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap)) {
        SectionRowHeader(title = title, onViewAllClick = onViewAllClick)

        CardRow(modifier = Modifier.height(fixedRowHeight)) {
            items(titles.items, key = { "${it.mediaType}_${it.id}" }) { item ->
                DiscoverMediaCard(
                    item = item,
                    onClick = {
                        when (titles.source) {
                            ExternalTitlesSource.SEERR -> onSeerrItemClick(item)
                            ExternalTitlesSource.TMDB ->
                                uriHandler.openUri(
                                    "https://www.themoviedb.org/${item.mediaType}/${item.id}",
                                )
                        }
                    },
                    cardWidth = cardWidth,
                )
            }
        }
    }
}
