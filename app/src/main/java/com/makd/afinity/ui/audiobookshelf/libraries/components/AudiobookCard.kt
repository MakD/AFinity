package com.makd.afinity.ui.audiobookshelf.libraries.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.coverUrl
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.CardProgressBar
import com.makd.afinity.ui.components.MediaCountBadge
import com.makd.afinity.ui.components.PlayedBadge
import com.makd.afinity.ui.components.SelectionIndicator

@Composable
fun AudiobookCard(
    item: LibraryItem,
    imageBase: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    isSelected: Boolean? = null,
) {
    val screenWidthPx = LocalWindowInfo.current.containerSize.width
    val coverUrl =
        if (imageBase != null && item.media.coverPath != null) {
            val coverPx = (screenWidthPx / 2).coerceAtLeast(100)
            item.coverUrl(imageBase, width = coverPx)
        } else null

    Column(modifier = modifier) {
        Card(
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            shape = MaterialTheme.shapes.medium,
            colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            border =
                BorderStroke(3.dp, MaterialTheme.colorScheme.primary).takeIf {
                    isSelected == true
                },
        ) {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .semantics { if (isSelected != null) selected = isSelected }
                        .combinedClickable(
                            role = Role.Button,
                            onClick = onClick,
                            onLongClick = onLongClick,
                        ),
            ) {
                if (coverUrl != null) {
                    AsyncImage(
                        imageUrl = coverUrl,
                        contentDescription =
                            stringResource(
                                R.string.cd_abs_cover_fmt,
                                item.media.metadata.title ?: "",
                            ),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }

                val progress = item.userMediaProgress
                val isPodcast = item.mediaType.equals("podcast", ignoreCase = true)
                val isFinished =
                    if (isPodcast) item.numEpisodesIncomplete == 0 else progress?.isFinished == true
                val unheardCount = item.numEpisodesIncomplete ?: 0

                if (isSelected != null) {
                    SelectionIndicator(
                        selected = isSelected,
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    )
                } else if (isFinished) {
                    PlayedBadge(
                        modifier = Modifier.align(Alignment.TopEnd),
                        contentDescription = stringResource(R.string.cd_finished),
                    )
                } else {
                    MediaCountBadge(
                        count = unheardCount,
                        modifier = Modifier.align(Alignment.TopEnd),
                        episodes = true,
                    )
                }

                if (!isFinished && progress != null && !progress.isFinished) {
                    CardProgressBar(progress = progress.progress.toFloat())
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = item.media.metadata.title ?: stringResource(R.string.unknown_title),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        val subtitle = item.recentEpisode?.title ?: item.media.metadata.authorName
        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
