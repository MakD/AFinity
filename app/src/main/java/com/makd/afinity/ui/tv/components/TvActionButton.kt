package com.makd.afinity.ui.tv.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.inWatchlistColor
import com.makd.afinity.ui.components.watchedColor
import com.makd.afinity.ui.utils.tvFocusFill
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

internal val TvActionButtonSize = 44.dp
internal val TvActionSpacing = 10.dp

private const val LABEL_MILLIS = 150
private const val CONTAINER_ALPHA = 0.88f
private const val DISABLED_ALPHA = 0.38f
private val IconSize = 22.dp
private val LabelMaxWidth = 240.dp

@Composable
internal fun TvActionRow(
    spacing: Dp,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
internal fun TvActionButton(
    @DrawableRes iconRes: Int,
    label: String,
    onClick: () -> Unit,
    size: Dp,
    modifier: Modifier = Modifier,
    description: String = label,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    showsLabel: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val visibility = remember { BringIntoViewRequester() }
    val contentAlpha = if (enabled) 1f else DISABLED_ALPHA

    LaunchedEffect(isFocused) {
        if (isFocused) {
            delay(LABEL_MILLIS.milliseconds)
            visibility.bringIntoView()
        }
    }

    Row(
        modifier =
            modifier
                .bringIntoViewRequester(visibility)
                .height(size)
                .widthIn(min = size)
                .clip(CircleShape)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = CONTAINER_ALPHA),
                )
                .tvFocusFill(interactionSource, CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics { contentDescription = description }
                .padding(horizontal = (size - IconSize) / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = iconTint.copy(alpha = iconTint.alpha * contentAlpha),
            modifier = Modifier.size(IconSize),
        )
        AnimatedVisibility(
            visible = isFocused && showsLabel,
            enter = fadeIn(tween(LABEL_MILLIS)) + expandHorizontally(tween(LABEL_MILLIS)),
            exit = fadeOut(tween(LABEL_MILLIS)) + shrinkHorizontally(tween(LABEL_MILLIS)),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp, end = 6.dp).widthIn(max = LabelMaxWidth),
            )
        }
    }
}

@Composable
internal fun TvWatchlistButton(isInWatchlist: Boolean, onClick: () -> Unit, size: Dp) {
    TvActionButton(
        iconRes = if (isInWatchlist) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
        label = stringResource(R.string.filter_watchlist),
        onClick = onClick,
        size = size,
        description =
            stringResource(
                if (isInWatchlist) R.string.cd_watchlist_remove else R.string.cd_watchlist_add,
            ),
        iconTint = if (isInWatchlist) inWatchlistColor() else MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
internal fun TvFavoriteButton(isFavorite: Boolean, onClick: () -> Unit, size: Dp) {
    TvActionButton(
        iconRes = if (isFavorite) R.drawable.ic_favorite_filled else R.drawable.ic_favorite,
        label = stringResource(R.string.cd_favorite),
        onClick = onClick,
        size = size,
        description =
            stringResource(
                if (isFavorite) R.string.cd_favorite_remove else R.string.cd_favorite_add,
            ),
        iconTint =
            if (isFavorite) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
internal fun TvWatchedButton(
    isPlayed: Boolean,
    onClick: () -> Unit,
    size: Dp,
    enabled: Boolean = true,
) {
    TvActionButton(
        iconRes = if (isPlayed) R.drawable.ic_circle_check else R.drawable.ic_circle_check_outline,
        label = stringResource(R.string.cd_watched),
        onClick = onClick,
        size = size,
        description =
            stringResource(
                if (isPlayed) R.string.cd_watched_unmark else R.string.cd_watched_mark,
            ),
        iconTint = if (isPlayed) watchedColor() else MaterialTheme.colorScheme.onSurface,
        enabled = enabled,
    )
}

@Composable
internal fun TvMoreButton(actions: List<DetailMenuAction>, size: Dp) {
    if (actions.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    Box {
        TvActionButton(
            iconRes = R.drawable.ic_options,
            label = stringResource(R.string.cd_music_more_options),
            onClick = { expanded = true },
            size = size,
        )
        AfinityActionMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            actions = actions,
        )
    }
}
