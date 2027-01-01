package com.makd.afinity.ui.admin.libraries

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.admin.components.AdminPill
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.theme.CardDimensions

private val CoverShape = RoundedCornerShape(12.dp)
private val CoverElevation = 6.dp

@Composable
internal fun LibrariesHeader(
    total: Int,
    scanning: Int,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AdminPill(text = stringResource(R.string.libraries_count_fmt, total))
            if (scanning > 0) {
                AdminPill(
                    text = stringResource(R.string.libraries_scanning_fmt, scanning),
                    emphasised = true,
                )
            }
        }
        action()
    }
}

@Composable
internal fun AddLibraryButton(onClick: () -> Unit) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(16.dp),
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_add),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.library_add))
    }
}

@Composable
internal fun AdminLibraryCard(
    name: String,
    status: String,
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
    imageUrl: String? = null,
    isWorking: Boolean = false,
    progress: Float? = null,
    statusColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    coverElevation: Dp = CoverElevation,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    val clickModifier =
        if (onClick != null) {
            Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
        } else {
            Modifier
        }

    Column(
        modifier = modifier.then(clickModifier),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LibraryCover(
            iconRes = iconRes,
            imageUrl = imageUrl,
            isWorking = isWorking,
            progress = progress,
            elevation = coverElevation,
        )
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = status,
                    style =
                        if (isWorking) {
                            MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            MaterialTheme.typography.bodySmall
                        },
                    color = if (isWorking) MaterialTheme.colorScheme.primary else statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            trailing()
        }
    }
}

@Composable
private fun LibraryCover(
    @DrawableRes iconRes: Int,
    imageUrl: String?,
    isWorking: Boolean,
    progress: Float?,
    elevation: Dp,
) {
    Box(modifier = Modifier.fillMaxWidth().aspectRatio(CardDimensions.ASPECT_RATIO_LANDSCAPE)) {
        Card(
            modifier = Modifier.fillMaxSize(),
            shape = CoverShape,
            colors =
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                ),
            elevation = CardDefaults.cardElevation(defaultElevation = elevation),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (imageUrl != null) {
                    AsyncImage(
                        imageUrl = imageUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp),
                    )
                }
                if (isWorking) {
                    val barModifier =
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp)
                    if (progress != null) {
                        LinearProgressIndicator(progress = { progress }, modifier = barModifier)
                    } else {
                        LinearProgressIndicator(modifier = barModifier)
                    }
                }
            }
        }
        if (imageUrl != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(20.dp),
            )
        }
    }
}

@Composable
internal fun LibraryMenu(
    actions: List<DetailMenuAction>,
    enabled: Boolean = true,
    contentDescription: String = stringResource(R.string.cd_library_actions),
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(36.dp),
            enabled = enabled,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_dots_vertical),
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        AfinityActionMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            actions = actions,
        )
    }
}
