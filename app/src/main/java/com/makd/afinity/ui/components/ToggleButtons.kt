package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.theme.isDarkSurface
import com.makd.afinity.ui.tv.components.TvActionButtonSize
import com.makd.afinity.ui.tv.components.TvFavoriteButton
import com.makd.afinity.ui.tv.components.TvWatchedButton
import com.makd.afinity.ui.tv.components.TvWatchlistButton
import com.makd.afinity.ui.utils.LocalIsTelevision

private val ToggleIconSize = 28.dp
private val WatchlistLight = Color(0xFFC66900)
private val WatchlistDark = Color(0xFFFFB74D)
private val WatchedLight = Color(0xFF2E7D32)
private val WatchedDark = Color(0xFF81C784)
private val FavoriteLight = Color(0xFFB3261E)
private val FavoriteDark = Color(0xFFF2B8B5)

@Composable
internal fun inWatchlistColor(isOnFocusFill: Boolean = false): Color =
    if (isDarkSurface() != isOnFocusFill) WatchlistDark else WatchlistLight

@Composable
internal fun watchedColor(isOnFocusFill: Boolean = false): Color =
    if (isDarkSurface() != isOnFocusFill) WatchedDark else WatchedLight

@Composable
internal fun favoriteOnFocusFillColor(): Color =
    if (isDarkSurface()) FavoriteLight else FavoriteDark

@Composable
fun FavoriteToggleButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    favoriteColor: Color = MaterialTheme.colorScheme.error,
    iconSize: Dp = ToggleIconSize,
) {
    if (LocalIsTelevision.current) {
        TvFavoriteButton(isFavorite = isFavorite, onClick = onClick, size = TvActionButtonSize)
        return
    }
    val pop = rememberTogglePop(isFavorite)
    IconButton(
        onClick = {
            pop.onTap()
            onClick()
        },
        modifier = modifier.then(pop.ring(favoriteColor, iconSize)),
    ) {
        Icon(
            painter =
                if (isFavorite) painterResource(id = R.drawable.ic_favorite_filled)
                else painterResource(id = R.drawable.ic_favorite),
            contentDescription =
                if (isFavorite) stringResource(R.string.cd_favorite_remove)
                else stringResource(R.string.cd_favorite_add),
            tint = if (isFavorite) favoriteColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = pop.icon().size(iconSize),
        )
    }
}

@Composable
fun WatchlistToggleButton(
    isInWatchlist: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalIsTelevision.current) {
        TvWatchlistButton(
            isInWatchlist = isInWatchlist,
            onClick = onClick,
            size = TvActionButtonSize,
        )
        return
    }
    val pop = rememberTogglePop(isInWatchlist)
    IconButton(
        onClick = {
            pop.onTap()
            onClick()
        },
        modifier = modifier.then(pop.ring(inWatchlistColor(), ToggleIconSize)),
    ) {
        Icon(
            painter =
                if (isInWatchlist) painterResource(id = R.drawable.ic_bookmark_filled)
                else painterResource(id = R.drawable.ic_bookmark),
            contentDescription =
                if (isInWatchlist) stringResource(R.string.cd_watchlist_remove)
                else stringResource(R.string.cd_watchlist_add),
            tint =
                if (isInWatchlist) inWatchlistColor()
                else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = pop.icon().size(ToggleIconSize),
        )
    }
}

@Composable
fun WatchedToggleButton(
    isPlayed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    markLabel: String = stringResource(R.string.cd_watched_mark),
    unmarkLabel: String = stringResource(R.string.cd_watched_unmark),
) {
    if (LocalIsTelevision.current) {
        TvWatchedButton(
            isPlayed = isPlayed,
            onClick = onClick,
            size = TvActionButtonSize,
            enabled = enabled,
        )
        return
    }
    val pop = rememberTogglePop(isPlayed)
    IconButton(
        onClick = {
            pop.onTap()
            onClick()
        },
        enabled = enabled,
        modifier = modifier.then(pop.ring(watchedColor(), ToggleIconSize)),
    ) {
        Icon(
            painter =
                if (isPlayed) painterResource(id = R.drawable.ic_circle_check)
                else painterResource(id = R.drawable.ic_circle_check_outline),
            contentDescription = if (isPlayed) unmarkLabel else markLabel,
            tint =
                when {
                    isPlayed -> watchedColor()
                    enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                },
            modifier = pop.icon().size(ToggleIconSize),
        )
    }
}
