package com.makd.afinity.ui.settings.servers.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.EmptyState
import com.makd.afinity.ui.settings.servers.AudiobookshelfColor
import com.makd.afinity.ui.settings.servers.JellyseerrColor
import com.makd.afinity.ui.settings.servers.ServerWithUserCount
import com.makd.afinity.ui.settings.servers.UserServiceInfo
import com.makd.afinity.ui.utils.quietScrollStopOnTv

@Composable
internal fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(top = 12.dp, bottom = 4.dp, start = 4.dp),
    )
}

@Composable
internal fun ControlPanelSection(onClick: () -> Unit, disabledReason: String?) {
    val enabled = disabledReason == null
    val contentAlpha = if (enabled) 1f else 0.38f
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.section_administration))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier =
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .then(
                        if (enabled) Modifier.clickable { onClick() }
                        else Modifier.quietScrollStopOnTv(RoundedCornerShape(16.dp)),
                    ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false).padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_admin_panel_settings),
                        contentDescription = stringResource(R.string.cd_control_panel),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha),
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.action_open_control_panel),
                            style =
                                MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                        )
                        if (disabledReason != null) {
                            Text(
                                text = disabledReason,
                                style = MaterialTheme.typography.bodySmall,
                                color =
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                        }
                    }
                }
                Icon(
                    painter = painterResource(id = R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
internal fun DetailRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
internal fun LoadingState() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(32.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(24.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            stringResource(R.string.state_loading_data),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun StatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconTint: Color? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.quietScrollStopOnTv(RoundedCornerShape(16.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (iconRes != null) {
                    Box(
                        modifier =
                            Modifier.size(24.dp)
                                .background(
                                    (iconTint ?: MaterialTheme.colorScheme.primary).copy(
                                        alpha = 0.15f,
                                    ),
                                    CircleShape,
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = iconTint ?: MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun ServiceStatusIcon(
    modifier: Modifier = Modifier,
    @DrawableRes activeIconRes: Int,
    @DrawableRes inactiveIconRes: Int = activeIconRes,
    contentDescription: String,
    isActive: Boolean,
    haloColor: Color? = null,
) {
    val activeHalo =
        haloColor?.copy(alpha = 0.15f) ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val inactiveHalo = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)
    Box(
        modifier =
            modifier
                .size(32.dp)
                .background(
                    color = if (isActive) activeHalo else inactiveHalo,
                    shape = CircleShape,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(id = if (isActive) activeIconRes else inactiveIconRes),
            contentDescription = contentDescription,
            tint =
                if (isActive) Color.Unspecified
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
internal fun UserServiceRow(userInfo: UserServiceInfo) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().quietScrollStopOnTv(RoundedCornerShape(16.dp)),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = userInfo.userName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ServiceStatusIcon(
                    activeIconRes = R.drawable.ic_seerr_logo_colored,
                    inactiveIconRes = R.drawable.ic_seerr_logo,
                    contentDescription = stringResource(R.string.cd_jellyseerr),
                    isActive = userInfo.serviceStatus.jellyseerrConfigured,
                    haloColor = JellyseerrColor,
                )
                ServiceStatusIcon(
                    activeIconRes = R.drawable.ic_audiobookshelf_colored,
                    inactiveIconRes = R.drawable.ic_audiobookshelf_light,
                    contentDescription = stringResource(R.string.cd_audiobookshelf),
                    isActive = userInfo.serviceStatus.audiobookshelfConfigured,
                    haloColor = AudiobookshelfColor,
                )
                ServiceStatusIcon(
                    activeIconRes = R.drawable.ic_tmdb,
                    contentDescription = stringResource(R.string.cd_tmdb),
                    isActive = userInfo.serviceStatus.tmdbConfigured,
                )
                ServiceStatusIcon(
                    activeIconRes = R.drawable.ic_mdblist,
                    contentDescription = stringResource(R.string.cd_mdblist),
                    isActive = userInfo.serviceStatus.mdbListConfigured,
                )
                ServiceStatusIcon(
                    activeIconRes = R.drawable.ic_omdb,
                    contentDescription = stringResource(R.string.cd_omdb),
                    isActive = userInfo.serviceStatus.omdbConfigured,
                )
                if (userInfo.serviceStatus.lastFmConfigured) {
                    ServiceStatusIcon(
                        activeIconRes = R.drawable.ic_lastfm,
                        contentDescription = stringResource(R.string.cd_lastfm),
                        isActive = true,
                    )
                } else {
                    ServiceStatusIcon(
                        activeIconRes = R.drawable.ic_listenbrainz,
                        contentDescription = stringResource(R.string.cd_listenbrainz),
                        isActive = userInfo.serviceStatus.listenBrainzConfigured,
                    )
                }
                ServiceStatusIcon(
                    activeIconRes = R.drawable.ic_wikidata,
                    contentDescription = stringResource(R.string.cd_wikidata),
                    isActive = userInfo.serviceStatus.wikidataEnabled,
                )
                ServiceStatusIcon(
                    activeIconRes = R.drawable.ic_subtitledb,
                    contentDescription = stringResource(R.string.cd_subtitledb),
                    isActive = userInfo.serviceStatus.subtitleDbEnabled,
                )
            }
        }
    }
}

@Composable
internal fun EmptyServersState(modifier: Modifier = Modifier) {
    EmptyState(
        icon = painterResource(id = R.drawable.ic_server),
        title = stringResource(R.string.empty_servers_title),
        message = stringResource(R.string.empty_servers_message),
        modifier = modifier,
    )
}

@Composable
internal fun DeleteServerConfirmationDialog(
    serverWithCount: ServerWithUserCount,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AfinityConfirmDialog(
        title = stringResource(R.string.dialog_delete_server_title),
        message =
            stringResource(
                R.string.dialog_delete_server_message_fmt,
                serverWithCount.server.name,
            ),
        warning =
            if (serverWithCount.userCount > 0) {
                pluralStringResource(
                    R.plurals.dialog_delete_server_warning_fmt,
                    serverWithCount.userCount,
                    serverWithCount.userCount,
                )
            } else null,
        confirmLabel = stringResource(R.string.action_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun UnverifiedAddressDialog(url: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AfinityConfirmDialog(
        title = stringResource(R.string.unverified_address_title),
        message = stringResource(R.string.unverified_address_message, url.substringAfter("://")),
        confirmLabel = stringResource(R.string.unverified_address_confirm),
        destructive = false,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
