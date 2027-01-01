package com.makd.afinity.ui.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.episodeBlur
import com.makd.afinity.ui.components.episodeSoftwareBlur
import com.makd.afinity.ui.components.formatClockTicks
import com.makd.afinity.ui.components.shouldBlurEpisode
import com.makd.afinity.ui.components.watchedColor
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.episodeDesignator
import com.makd.afinity.ui.utils.rowClickWithTvMenu

@Composable
fun PlaylistVideoRow(
    modifier: Modifier = Modifier,
    item: AfinityItem,
    onClick: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    var showMenu by remember { mutableStateOf(false) }
    val isTelevision = LocalIsTelevision.current

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .rowClickWithTvMenu(
                    onClick = onClick,
                    onOpenMenu = if (onRemoveFromPlaylist != null) ({ showMenu = true }) else null,
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier.size(48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            val imageUrl = item.images.primaryImageUrl
            val shouldBlur = shouldBlurEpisode(item, imageUrl)
            AsyncImage(
                imageUrl = imageUrl,
                contentDescription = item.name,
                blurHash = item.images.primaryBlurHash,
                targetWidth = 48.dp,
                targetHeight = 48.dp,
                modifier = Modifier.size(48.dp).aspectRatio(1f).episodeBlur(shouldBlur),
                contentScale = ContentScale.Crop,
                softwareBlurFraction = episodeSoftwareBlur(shouldBlur, 48.dp),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlistVideoTitle(item),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = playlistVideoSubtitle(item)
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (item.played) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = stringResource(R.string.cd_watched),
                tint = watchedColor(),
                modifier = Modifier.padding(start = 6.dp).size(14.dp),
            )
        }

        Text(
            text = formatClockTicks(item.runtimeTicks),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp),
        )

        if (onRemoveFromPlaylist != null) {
            Box {
                if (!isTelevision) {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_dots_vertical),
                            contentDescription = stringResource(R.string.cd_music_more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                AfinityActionMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    actions =
                        listOfNotNull(
                            onMoveUp
                                ?.takeIf { isTelevision }
                                ?.let {
                                    DetailMenuAction(
                                        label = stringResource(R.string.tv_playlist_move_up),
                                        iconRes = R.drawable.ic_keyboard_arrow_up,
                                        onClick = it,
                                    )
                                },
                            onMoveDown
                                ?.takeIf { isTelevision }
                                ?.let {
                                    DetailMenuAction(
                                        label = stringResource(R.string.tv_playlist_move_down),
                                        iconRes = R.drawable.ic_keyboard_arrow_down,
                                        onClick = it,
                                    )
                                },
                            DetailMenuAction(
                                label = stringResource(R.string.music_action_remove_from_playlist),
                                iconRes = R.drawable.ic_delete,
                                onClick = onRemoveFromPlaylist,
                                destructive = true,
                            ),
                        ),
                )
            }
        }
    }
}

@Composable
private fun playlistVideoTitle(item: AfinityItem): String =
    when (item) {
        is AfinityEpisode -> item.seriesName
        else -> item.name
    }

@Composable
private fun playlistVideoSubtitle(item: AfinityItem): String =
    when (item) {
        is AfinityEpisode -> listOf(episodeDesignator(item), item.name).joinToString(" · ")
        is AfinityMovie ->
            listOfNotNull(
                    stringResource(R.string.playlist_entry_kind_movie),
                    item.productionYear?.toString(),
                )
                .joinToString(" · ")
        else -> ""
    }
