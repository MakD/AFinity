package com.makd.afinity.ui.item.components.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.theme.CardDimensions

@Composable
internal fun SeasonPosterCard(
    name: String,
    imageUrl: String?,
    blurHash: String?,
    subtitle: String?,
    cardWidth: Dp,
    onClick: (() -> Unit)?,
    isMissing: Boolean = false,
    overlay: @Composable BoxScope.() -> Unit,
) {
    val cardModifier = Modifier.fillMaxWidth().aspectRatio(CardDimensions.ASPECT_RATIO_PORTRAIT)
    val cardColors =
        CardDefaults.cardColors(
            containerColor =
                if (isMissing) MaterialTheme.colorScheme.surfaceContainerLow
                else MaterialTheme.colorScheme.surfaceVariant,
        )
    val cardElevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    val poster: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                imageUrl = imageUrl,
                contentDescription = name,
                blurHash = blurHash,
                targetWidth = cardWidth,
                targetHeight = cardWidth / CardDimensions.ASPECT_RATIO_PORTRAIT,
                contentScale = ContentScale.Crop,
                alpha = if (isMissing) CardDimensions.MISSING_POSTER_ALPHA else 1f,
                modifier = Modifier.fillMaxSize(),
            )
            overlay()
        }
    }

    Column(modifier = Modifier.width(cardWidth)) {
        if (onClick != null) {
            Card(
                onClick = onClick,
                modifier = cardModifier,
                colors = cardColors,
                elevation = cardElevation,
            ) {
                poster()
            }
        } else {
            Card(modifier = cardModifier, colors = cardColors, elevation = cardElevation) {
                poster()
            }
        }

        Spacer(modifier = Modifier.height(CardDimensions.CardTextSpacing))

        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color =
                if (isMissing) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
