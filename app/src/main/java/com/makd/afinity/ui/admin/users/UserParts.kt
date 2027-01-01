package com.makd.afinity.ui.admin.users

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.admin.components.AdminPill
import com.makd.afinity.ui.settings.servers.utils.formatRelativeTime
import java.time.LocalDateTime

private val USER_CARD_MIN_WIDTH = 148.dp
private val USER_CARD_AVATAR_SIZE = 72.dp
private val USER_HEADER_AVATAR_SIZE = 96.dp
private val AccessTileShape = RoundedCornerShape(24.dp)
private const val DISABLED_USER_ALPHA = 0.5f

@Composable
internal fun userStatusText(
    isDisabled: Boolean,
    isPlaying: Boolean,
    lastActivity: LocalDateTime?,
    isSelf: Boolean = false,
    isOnline: Boolean = false,
): String {
    val context = LocalContext.current
    return when {
        isDisabled -> stringResource(R.string.user_disabled)
        isPlaying -> stringResource(R.string.user_playing_now)
        isSelf -> stringResource(R.string.user_this_account)
        isOnline -> stringResource(R.string.user_online)
        lastActivity != null ->
            stringResource(
                R.string.admin_last_active_fmt,
                formatRelativeTime(context, lastActivity),
            )
        else -> stringResource(R.string.admin_never_active)
    }
}

@Composable
internal fun UserGrid(
    total: Int,
    admins: Int,
    disabled: Int,
    contentPadding: PaddingValues,
    bottomPadding: Dp,
    cards: LazyGridScope.() -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = USER_CARD_MIN_WIDTH),
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding =
            PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = bottomPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "counts", span = { GridItemSpan(maxLineSpan) }) {
            UserCounts(total = total, admins = admins, disabled = disabled)
        }
        cards()
    }
}

@Composable
private fun UserCounts(total: Int, admins: Int, disabled: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AdminPill(text = stringResource(R.string.users_count_fmt, total))
        AdminPill(text = stringResource(R.string.users_admins_fmt, admins), emphasised = true)
        if (disabled > 0) {
            AdminPill(text = stringResource(R.string.users_disabled_fmt, disabled))
        }
    }
}

@Composable
internal fun UserCard(
    name: String,
    imageUrl: String?,
    status: String,
    isAdmin: Boolean,
    isDisabled: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val contentAlpha = if (isDisabled) DISABLED_USER_ALPHA else 1f
    val showsPlaying = isPlaying && !isDisabled

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box {
            Column(
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(start = 12.dp, top = 20.dp, end = 12.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AdminUserAvatar(
                    imageUrl = imageUrl,
                    name = name,
                    size = USER_CARD_AVATAR_SIZE,
                    modifier = Modifier.alpha(contentAlpha),
                    isPlaying = showsPlaying,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = name,
                    style =
                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.alpha(contentAlpha),
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (showsPlaying) FontWeight.SemiBold else FontWeight.Normal,
                    color =
                        if (showsPlaying) UserPlayingColor
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp).alpha(contentAlpha),
                )
            }
            if (isAdmin) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_shield_check_filled),
                    contentDescription = stringResource(R.string.role_admin),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).size(18.dp),
                )
            }
        }
    }
}

@Composable
internal fun UserHeader(
    name: String,
    imageUrl: String?,
    status: String,
    isDisabled: Boolean,
    isPlaying: Boolean,
    role: String?,
    isAdmin: Boolean,
    footnote: String? = null,
    avatarAction: @Composable BoxScope.() -> Unit = {},
) {
    val contentAlpha = if (isDisabled) DISABLED_USER_ALPHA else 1f
    val showsPlaying = isPlaying && !isDisabled

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            AdminUserAvatar(
                imageUrl = imageUrl,
                name = name,
                size = USER_HEADER_AVATAR_SIZE,
                modifier = Modifier.alpha(contentAlpha),
            )
            avatarAction()
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.alpha(contentAlpha),
        )
        Text(
            text = status,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (showsPlaying) FontWeight.SemiBold else FontWeight.Normal,
            color =
                if (showsPlaying) UserPlayingColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp).alpha(contentAlpha),
        )
        if (role != null) {
            AdminPill(
                text = role,
                modifier = Modifier.padding(top = 10.dp),
                emphasised = isAdmin,
            )
        }
        if (footnote != null) {
            Text(
                text = footnote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
internal fun AccessTile(
    @DrawableRes icon: Int,
    label: String,
    value: String,
    isOff: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.surfaceContainerLow
    val content =
        @Composable { AccessTileContent(icon = icon, label = label, value = value, isOff = isOff) }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = AccessTileShape,
            color = color,
            modifier = modifier,
            content = content,
        )
    } else {
        Surface(shape = AccessTileShape, color = color, modifier = modifier, content = content)
    }
}

@Composable
private fun AccessTileContent(
    @DrawableRes icon: Int,
    label: String,
    value: String,
    isOff: Boolean,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (isOff) FontWeight.Medium else FontWeight.SemiBold,
            color =
                if (isOff) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
