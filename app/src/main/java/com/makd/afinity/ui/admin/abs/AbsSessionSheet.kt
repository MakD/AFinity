package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsSession
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.formatClockSeconds
import com.makd.afinity.ui.components.formatRuntimeSeconds
import com.makd.afinity.ui.settings.servers.components.SessionOwnerRow
import com.makd.afinity.ui.settings.servers.components.SessionSheetHost

private val CoverSize = 88.dp
private val CoverShape = RoundedCornerShape(12.dp)

@Composable
internal fun AbsSessionSheet(
    session: AbsSession,
    isOpen: Boolean,
    canDelete: Boolean,
    imageBase: String,
    onDismiss: () -> Unit,
    onOpenItem: (String) -> Unit,
    onPlay: (AbsSession) -> Unit,
    onClose: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember(session.id) { mutableStateOf(false) }

    if (confirmDelete) {
        AfinityConfirmDialog(
            title = stringResource(R.string.abs_session_delete_title),
            message = stringResource(R.string.abs_session_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }

    SessionSheetHost(title = absSessionTitle(session), onDismiss = onDismiss) { modifier ->
        Column(
            modifier =
                modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SessionItemRow(session = session, imageBase = imageBase, onOpenItem = onOpenItem)

            SessionOwnerRow(
                userName = absSessionOwner(session),
                userImageUrl = null,
                clientName = session.deviceInfo?.clientName,
                clientVersion = session.deviceInfo?.clientVersion,
                deviceName = session.deviceInfo?.deviceName,
                deviceIconUrl = null,
                deviceLogoUrl = null,
            )

            SessionFacts(session = session)

            SessionActions(
                session = session,
                isOpen = isOpen,
                canDelete = canDelete,
                onPlay = { onPlay(session) },
                onClose = onClose,
                onDelete = { confirmDelete = true },
            )
        }
    }
}

@Composable
private fun SessionItemRow(
    session: AbsSession,
    imageBase: String,
    onOpenItem: (String) -> Unit,
) {
    val itemId = session.libraryItemId
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(CoverShape)
                .then(
                    if (itemId != null) Modifier.clickable { onOpenItem(itemId) } else Modifier,
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AsyncImage(
            imageUrl = session.coverUrl(imageBase),
            contentDescription = null,
            modifier =
                Modifier.size(CoverSize)
                    .clip(CoverShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentScale = ContentScale.Crop,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = absSessionTitle(session),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = session.podcastTitle ?: session.displayAuthor.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (itemId != null) {
            Icon(
                painter = painterResource(id = R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SessionFacts(session: AbsSession) {
    val method = session.playMethodRes()?.let { stringResource(it) }
    val player =
        listOfNotNull(session.mediaPlayer.takeUnless { session.isSharedLink }, method)
            .joinToString(" · ")

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SessionFact(
            label = R.string.abs_session_listened,
            value = formatRuntimeSeconds(session.timeListening ?: 0.0),
        )
        session.startedAt?.let {
            SessionFact(label = R.string.abs_session_started, value = absMomentLabel(it))
        }
        session.updatedAt?.let {
            SessionFact(label = R.string.abs_session_last_update, value = absMomentLabel(it))
        }
        SessionFact(
            label = R.string.abs_session_from,
            value = formatClockSeconds(session.startTime ?: 0.0),
        )
        SessionFact(label = R.string.abs_session_to, value = absSessionPosition(session))
        if (player.isNotEmpty()) {
            SessionFact(label = R.string.abs_session_player, value = player)
        }
        session.deviceInfo?.ipAddress?.let {
            SessionFact(label = R.string.abs_session_ip_address, value = it)
        }
    }
}

@Composable
internal fun SessionFact(@StringRes label: Int, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SessionActions(
    session: AbsSession,
    isOpen: Boolean,
    canDelete: Boolean,
    onPlay: () -> Unit,
    onClose: () -> Unit,
    onDelete: () -> Unit,
) {
    if (session.isSharedLink) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isOpen) {
            Text(
                text = stringResource(R.string.abs_session_close_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        if (session.libraryItemId != null) {
            FilledTonalButton(
                onClick = onPlay,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_player_play_filled),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text =
                        stringResource(
                            R.string.abs_session_play_from_fmt,
                            formatClockSeconds(session.currentTime ?: 0.0),
                        ),
                )
            }
        }
        when {
            isOpen ->
                AbsDangerButton(
                    label = stringResource(R.string.abs_session_close),
                    onClick = onClose,
                )
            canDelete ->
                AbsDangerButton(
                    label = stringResource(R.string.abs_session_delete),
                    onClick = onDelete,
                )
        }
    }
}

@Composable
internal fun AbsDangerButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(text = label)
    }
}
