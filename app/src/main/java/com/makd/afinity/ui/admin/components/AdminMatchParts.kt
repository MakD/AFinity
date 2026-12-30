package com.makd.afinity.ui.admin.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.makd.afinity.R

internal val AdminSearchButtonSize = 56.dp
internal val AdminSearchFieldGap = 8.dp

data class AdminArtwork(
    val url: String?,
    val isSquare: Boolean,
    @param:DrawableRes val placeholderRes: Int,
)

@Composable
internal fun AdminArtworkImage(
    artwork: AdminArtwork,
    corner: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .aspectRatio(if (artwork.isSquare) 1f else 2f / 3f)
                .clip(RoundedCornerShape(corner))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (artwork.url != null) {
            AsyncImage(
                model = artwork.url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                painterResource(artwork.placeholderRes),
                contentDescription = stringResource(R.string.cd_admin_no_image),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
internal fun AdminTargetCard(
    artwork: AdminArtwork,
    title: String,
    byline: String?,
    location: String?,
    label: String? = stringResource(R.string.admin_identify_current_match),
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(AdminCardShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AdminArtworkImage(
            artwork = artwork,
            corner = 8.dp,
            modifier = Modifier.width(if (artwork.isSquare) 52.dp else 44.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!byline.isNullOrBlank()) {
                Text(
                    text = byline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!location.isNullOrBlank()) {
                Text(
                    text = location,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
internal fun AdminMatchCard(
    artwork: AdminArtwork,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    overview: String? = null,
    pills: @Composable () -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(AdminCardShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable(onClick = onClick)
                .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AdminArtworkImage(artwork = artwork, corner = 12.dp, modifier = Modifier.width(60.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            pills()
            if (!overview.isNullOrBlank()) {
                Text(
                    text = overview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun AdminResultsHeader(count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.admin_identify_results),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
internal fun AdminSearchButton(
    searching: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onStop: (() -> Unit)? = null,
) {
    val buttonColors = ButtonDefaults.buttonColors()
    val canStop = searching && onStop != null
    Button(
        onClick = if (searching && onStop != null) onStop else onClick,
        enabled = enabled,
        shape = AdminCardShape,
        colors =
            if (searching && !canStop) {
                buttonColors.copy(
                    containerColor = buttonColors.disabledContainerColor,
                    contentColor = buttonColors.disabledContentColor,
                )
            } else {
                buttonColors
            },
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.size(AdminSearchButtonSize),
    ) {
        if (canStop) {
            Icon(
                painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.cd_admin_stop_search),
                modifier = Modifier.size(24.dp),
            )
        } else if (searching) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.dp,
                color = LocalContentColor.current,
            )
        } else {
            Icon(
                painterResource(R.drawable.ic_search),
                contentDescription = stringResource(R.string.admin_identify_search),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
