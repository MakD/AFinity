package com.makd.afinity.ui.admin.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.SuccessResult
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AfinityModalBottomSheet
import com.makd.afinity.ui.components.rememberAfinitySheetState
import com.makd.afinity.ui.components.rememberRatingMetadataScale
import com.makd.afinity.util.formatFileSize

internal val AdminImageTileShape = RoundedCornerShape(12.dp)
private val SheetButtonShape = RoundedCornerShape(28.dp)

internal enum class AdminImageShape(val ratio: Float, val minCell: Dp, val thumbWidth: Dp) {
    PORTRAIT(2f / 3f, 104.dp, 96.dp),
    SQUARE(1f, 104.dp, 96.dp),
    LANDSCAPE(16f / 9f, 160.dp, 136.dp),
    BANNER(1000f / 185f, 280.dp, 136.dp),
}

internal fun imageResolutionText(width: Int, height: Int): String? =
    if (width > 0 && height > 0) "$width × $height" else null

@Composable
internal fun AdminImageSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(vertical = 8.dp, horizontal = 4.dp),
    )
}

@Composable
internal fun AdminImageArtwork(
    model: Any?,
    modifier: Modifier = Modifier,
    fit: Boolean = false,
    onLoaded: ((SuccessResult) -> Unit)? = null,
    onFailed: (() -> Unit)? = null,
) {
    if (model != null) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
            onSuccess = { onLoaded?.invoke(it.result) },
            onError = { onFailed?.invoke() },
            modifier = modifier.fillMaxSize().padding(if (fit) 12.dp else 0.dp),
        )
    } else {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                painterResource(R.drawable.ic_broken_image),
                contentDescription = stringResource(R.string.cd_admin_no_image),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

@Composable
internal fun AdminCurrentImageCard(
    shape: AdminImageShape,
    enabled: Boolean,
    resolution: String?,
    fileSizeBytes: Long,
    emptyMessage: String,
    onUpload: (() -> Unit)?,
    onPreview: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    extraAction: @Composable () -> Unit = {},
    artwork: (@Composable () -> Unit)?,
) {
    val cardModifier =
        Modifier.fillMaxWidth()
            .clip(AdminCardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp)
    val thumbnail: @Composable (Modifier) -> Unit = { modifier ->
        CurrentThumbnail(
            shape = shape,
            enabled = enabled,
            onClick = if (artwork != null) onPreview else onUpload,
            artwork = artwork,
            modifier = modifier,
        )
    }
    val details: @Composable (Modifier) -> Unit = { modifier ->
        CurrentDetails(
            hasImage = artwork != null,
            enabled = enabled,
            resolution = resolution,
            fileSizeBytes = fileSizeBytes,
            emptyMessage = emptyMessage,
            onUpload = onUpload,
            onDelete = onDelete,
            extraAction = extraAction,
            modifier = modifier,
        )
    }

    if (shape == AdminImageShape.BANNER) {
        Column(modifier = cardModifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            thumbnail(Modifier.fillMaxWidth())
            details(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = cardModifier,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            thumbnail(Modifier.width(shape.thumbWidth))
            details(Modifier.weight(1f))
        }
    }
}

@Composable
private fun CurrentThumbnail(
    shape: AdminImageShape,
    enabled: Boolean,
    onClick: (() -> Unit)?,
    artwork: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .aspectRatio(shape.ratio)
                .clip(AdminImageTileShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(enabled = enabled && onClick != null) { onClick?.invoke() },
        contentAlignment = Alignment.Center,
    ) {
        if (artwork != null) {
            artwork()
        } else {
            Icon(
                painterResource(
                    if (onClick != null) R.drawable.ic_add else R.drawable.ic_broken_image,
                ),
                contentDescription =
                    stringResource(
                        if (onClick != null) R.string.admin_upload_image
                        else R.string.cd_admin_no_image,
                    ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun CurrentDetails(
    hasImage: Boolean,
    enabled: Boolean,
    resolution: String?,
    fileSizeBytes: Long,
    emptyMessage: String,
    onUpload: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    extraAction: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            if (!hasImage) {
                Text(
                    text = stringResource(R.string.admin_images_none_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                if (resolution != null) {
                    Text(
                        text = resolution,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (fileSizeBytes > 0) {
                    Text(
                        text = formatFileSize(context, fileSizeBytes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (onUpload != null) {
                Button(
                    onClick = onUpload,
                    enabled = enabled,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.admin_upload_image),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            extraAction()
            if (hasImage && onDelete != null) {
                IconButton(onClick = onDelete, enabled = enabled) {
                    Icon(
                        painterResource(R.drawable.ic_delete),
                        contentDescription = stringResource(R.string.action_remove),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
internal fun AdminImageTile(
    shape: AdminImageShape,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    overlay: @Composable BoxScope.() -> Unit = {},
    trailing: @Composable RowScope.(TextStyle) -> Unit = {},
    artwork: @Composable () -> Unit,
) {
    val metadataScale = rememberRatingMetadataScale()
    val metadataStyle =
        MaterialTheme.typography.bodySmall.copy(
            fontSize = MaterialTheme.typography.bodySmall.fontSize * metadataScale.textScale,
        )

    Column(modifier = modifier) {
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .aspectRatio(shape.ratio)
                    .clip(AdminImageTileShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(enabled = enabled, onClick = onClick),
        ) {
            artwork()
            overlay()
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = metadataStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            trailing(metadataStyle)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdminImagePreviewSheet(
    ratio: Float,
    facts: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    isNarrow: Boolean = ratio < 1f,
    artwork: @Composable () -> Unit,
    action: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberAfinitySheetState()
    val imageRatio = ratio.coerceIn(0.4f, 6f)

    AfinityModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(
                modifier =
                    Modifier.widthIn(max = if (isNarrow) 280.dp else 560.dp)
                        .fillMaxWidth(if (isNarrow) 0.7f else 1f)
                        .aspectRatio(imageRatio)
                        .clip(AdminCardShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                artwork()
            }

            if (facts.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    facts.chunked(2).forEach { rowFacts ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            rowFacts.forEach { (label, value) ->
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            if (rowFacts.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            action()
        }
    }
}

@Composable
internal fun AdminImageRemoveButton(enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
        shape = SheetButtonShape,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        Text(stringResource(R.string.action_remove))
    }
}

@Composable
internal fun AdminImageConfirmButton(
    label: String,
    notes: List<String>,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (notes.isNotEmpty()) {
            Text(
                text = notes.joinToString(" "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = SheetButtonShape,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text(label)
        }
    }
}
