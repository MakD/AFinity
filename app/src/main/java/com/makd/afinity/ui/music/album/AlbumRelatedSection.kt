package com.makd.afinity.ui.music.album

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.makd.afinity.data.models.music.AfinityAlbum
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.DetailGutter
import com.makd.afinity.ui.home.components.HomeSectionHeader
import com.makd.afinity.ui.music.components.MusicAlbumCard
import com.makd.afinity.ui.theme.CardDimensions

@Composable
fun AlbumRelatedSection(
    title: String,
    albums: List<AfinityAlbum>,
    onAlbumClick: (AfinityAlbum) -> Unit,
    coverPlace: String,
    modifier: Modifier = Modifier,
    showArtist: Boolean = true,
    onViewAllClick: (() -> Unit)? = null,
) {
    if (albums.isEmpty()) return

    val cardWidth = CardDimensions.posterCardWidth

    Column(modifier = modifier.padding(horizontal = DetailGutter)) {
        HomeSectionHeader(
            title = title,
            modifier = Modifier.padding(top = CardDimensions.RowSectionGap),
            onViewAllClick = onViewAllClick,
        )

        val fixedRowHeight = CardDimensions.rowHeight(cardWidth, CardDimensions.ASPECT_RATIO_SQUARE)

        CardRow(modifier = Modifier.height(fixedRowHeight)) {
            items(albums, key = { it.id }) { album ->
                Box(modifier = Modifier.width(cardWidth)) {
                    MusicAlbumCard(
                        album = album,
                        onClick = { onAlbumClick(album) },
                        showArtist = showArtist,
                        coverPlace = coverPlace,
                    )
                }
            }
        }
    }
}
