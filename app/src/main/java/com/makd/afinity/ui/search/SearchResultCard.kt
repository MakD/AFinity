package com.makd.afinity.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.CardProgressBar
import com.makd.afinity.ui.components.MetadataOverflowRow
import com.makd.afinity.ui.components.PlayedBadge

@Composable
internal fun SearchResultCard(
    title: String,
    imageUrl: String?,
    imageSize: DpSize,
    facts: List<@Composable () -> Unit>,
    description: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    blurHash: String? = null,
    imageModifier: Modifier = Modifier,
    softwareBlurFraction: Float? = null,
    subtitle: String? = null,
    descriptionLines: Int = 3,
    isFinished: Boolean = false,
    finishedDescription: String = stringResource(R.string.cd_watched),
    progress: Float = 0f,
    badge: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val content: @Composable ColumnScope.() -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(modifier = Modifier.size(imageSize), shape = RoundedCornerShape(8.dp)) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        imageUrl = imageUrl,
                        contentDescription = title,
                        blurHash = blurHash,
                        modifier = Modifier.fillMaxSize().then(imageModifier),
                        contentScale = ContentScale.Crop,
                        targetWidth = imageSize.width,
                        targetHeight = imageSize.height,
                        softwareBlurFraction = softwareBlurFraction,
                    )
                    if (isFinished) {
                        PlayedBadge(
                            modifier = Modifier.align(Alignment.TopEnd),
                            contentDescription = finishedDescription,
                            cardWidth = imageSize.width,
                        )
                    } else {
                        CardProgressBar(progress = progress)
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style =
                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (subtitle != null) SearchResultFact(subtitle)

                if (facts.isNotEmpty() || badge != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MetadataOverflowRow(
                            items = facts,
                            modifier = Modifier.weight(1f, fill = false),
                            spacing = 6.dp,
                        )
                        badge?.invoke()
                    }
                }

                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = descriptionLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (action != null) {
                Box(modifier = Modifier.align(Alignment.CenterVertically)) { action() }
            }
        }
    }

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            colors = colors,
            content = content,
        )
    } else {
        Card(modifier = modifier.fillMaxWidth(), colors = colors, content = content)
    }
}

@Composable
internal fun SearchResultFact(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
