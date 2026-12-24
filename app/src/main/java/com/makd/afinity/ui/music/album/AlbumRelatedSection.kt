package com.makd.afinity.ui.music.album

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.music.AfinityAlbum
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.DetailGutter
import com.makd.afinity.ui.components.afinitySectionChevronSize
import com.makd.afinity.ui.components.afinitySectionTitleStyle
import com.makd.afinity.ui.music.components.MusicAlbumCard
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.tvFocusUnderline

@Composable
fun AlbumRelatedSection(
    title: String,
    albums: List<AfinityAlbum>,
    onAlbumClick: (AfinityAlbum) -> Unit,
    modifier: Modifier = Modifier,
    showArtist: Boolean = true,
    onViewAllClick: (() -> Unit)? = null,
) {
    if (albums.isEmpty()) return

    val cardWidth = CardDimensions.posterCardWidth

    Column(modifier = modifier.padding(horizontal = DetailGutter)) {
        val interactionSource = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier.then(
                        if (onViewAllClick != null)
                            Modifier.clickable(
                                indication = null,
                                interactionSource = interactionSource,
                                onClick = onViewAllClick,
                            )
                        else Modifier,
                    )
                    .padding(
                        top = CardDimensions.RowSectionGap,
                        bottom = CardDimensions.RowTitleGap,
                    )
                    .tvFocusUnderline(interactionSource),
        ) {
            Text(
                text = title,
                style = afinitySectionTitleStyle(),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    if (onViewAllClick != null) Modifier.weight(1f, fill = false) else Modifier,
            )

            if (onViewAllClick != null) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_chevron_right),
                    contentDescription = stringResource(R.string.cd_view_all),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp).size(afinitySectionChevronSize()),
                )
            }
        }

        val fixedRowHeight = CardDimensions.rowHeight(cardWidth, CardDimensions.ASPECT_RATIO_SQUARE)

        CardRow(modifier = Modifier.height(fixedRowHeight)) {
            items(albums, key = { it.id }) { album ->
                Box(modifier = Modifier.width(cardWidth)) {
                    MusicAlbumCard(
                        album = album,
                        onClick = { onAlbumClick(album) },
                        showArtist = showArtist,
                    )
                }
            }
        }
    }
}
