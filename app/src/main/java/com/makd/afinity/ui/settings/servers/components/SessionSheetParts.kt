package com.makd.afinity.ui.settings.servers.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.navigation.LocalSideSheetEnabled
import com.makd.afinity.ui.admin.devices.DeviceLogo
import com.makd.afinity.ui.components.AfinityModalBottomSheet
import com.makd.afinity.ui.components.ModalSideSheet
import com.makd.afinity.ui.components.isLandscapeWindow

@Composable
internal fun SessionSheetHost(
    title: String,
    onDismiss: () -> Unit,
    body: @Composable (Modifier) -> Unit,
) {
    if (LocalSideSheetEnabled.current && isLandscapeWindow()) {
        ModalSideSheet(onDismissRequest = onDismiss, title = title) {
            body(
                Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Vertical + WindowInsetsSides.End,
                        ),
                    )
                    .padding(top = 20.dp),
            )
        }
    } else {
        AfinityModalBottomSheet(onDismissRequest = onDismiss) { body(Modifier) }
    }
}

@Composable
internal fun SessionOwnerRow(
    userName: String,
    userImageUrl: String?,
    clientName: String?,
    clientVersion: String?,
    deviceName: String?,
    deviceIconUrl: String?,
    deviceLogoUrl: String?,
) {
    val app = listOfNotNull(clientName, clientVersion).joinToString(" ")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SessionUserAvatar(
            imageUrl = userImageUrl,
            name = userName,
            size = 40.dp,
            textStyle = MaterialTheme.typography.titleMedium,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = userName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DeviceLogo(
                    appName = clientName.orEmpty(),
                    deviceName = deviceName.orEmpty(),
                    iconUrl = deviceIconUrl,
                    logoUrl = deviceLogoUrl,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    logoSize = 16.dp,
                    iconSize = 18.dp,
                    iconCorner = 4.dp,
                )
                Text(
                    text =
                        listOfNotNull(
                                deviceName ?: stringResource(R.string.unknown_device),
                                app.takeIf { it.isNotBlank() },
                            )
                            .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
