package com.makd.afinity.ui.settings

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.server.Server
import com.makd.afinity.ui.components.AFinitySnackbar
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AfinityModalBottomSheet
import com.makd.afinity.ui.components.ForgetAccountDialog
import com.makd.afinity.ui.components.UserAvatar
import kotlinx.coroutines.launch

@Composable
internal fun SessionSwitcherContent(
    onDismiss: () -> Unit,
    onAddAccountClick: (Server) -> Unit,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
    showHeader: Boolean = true,
    viewModel: SessionSwitcherViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var sessionToForget by remember { mutableStateOf<UserSession?>(null) }

    sessionToForget?.let { session ->
        ForgetAccountDialog(
            userName = session.username,
            onConfirm = { viewModel.forgetSession(session) },
            onDismiss = { sessionToForget = null },
        )
    }

    LaunchedEffect(state.error) {
        state.error?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.clearError()
        }
    }

    LaunchedEffect(state.switchSuccess) {
        if (state.switchSuccess) {
            viewModel.resetSwitchSuccess()
            onDismiss()
        }
    }

    Column(modifier = modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        if (showHeader) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_user),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.session_switcher_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (onClose != null) {
                    IconButton(onClick = onClose) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close),
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        Crossfade(targetState = state.isSwitching, label = "session_switch_animation") { isSwitching
            ->
            if (isSwitching) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else if (state.sessionGroups.isEmpty()) {
                EmptySessionsState(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp))
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    items(items = state.sessionGroups, key = { it.server.id }) { sessionGroup ->
                        ServerSessionGroupItem(
                            sessionGroup = sessionGroup,
                            onSessionClick = { session ->
                                viewModel.switchSession(session.serverId, session.userId)
                                onDismiss()
                            },
                            onForgetSession = { session -> sessionToForget = session },
                            onAddAccountClick = {
                                onDismiss()
                                onAddAccountClick(sessionGroup.server)
                            },
                        )
                    }
                }
            }
        }

        SnackbarHost(hostState = snackbarHostState, snackbar = { AFinitySnackbar(it) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionSwitcherBottomSheet(
    onDismiss: () -> Unit,
    onAddAccountClick: (Server) -> Unit,
    sheetState: SheetState,
    modifier: Modifier = Modifier,
    viewModel: SessionSwitcherViewModel = hiltViewModel(),
) {
    val coroutineScope = rememberCoroutineScope()

    AfinityModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        SessionSwitcherContent(
            onDismiss = {
                coroutineScope.launch {
                    sheetState.hide()
                    onDismiss()
                }
            },
            onAddAccountClick = { server ->
                coroutineScope.launch {
                    sheetState.hide()
                    onDismiss()
                    onAddAccountClick(server)
                }
            },
            viewModel = viewModel,
        )
    }
}

@Composable
internal fun ServerSessionGroupItem(
    sessionGroup: ServerSessionGroup,
    onSessionClick: (UserSession) -> Unit,
    onForgetSession: (UserSession) -> Unit,
    onAddAccountClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isManaging by rememberSaveable(sessionGroup.server.id) { mutableStateOf(false) }
    val canManage = sessionGroup.sessions.any { !it.isCurrent }
    val managing = isManaging && canManage

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_server),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = sessionGroup.server.name,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (canManage) {
                TextButton(onClick = { isManaging = !managing }) {
                    Text(
                        text =
                            stringResource(
                                if (managing) R.string.action_done else R.string.action_manage,
                            ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        ) {
            sessionGroup.sessions.forEachIndexed { index, session ->
                SessionItem(
                    session = session,
                    isManaging = managing,
                    onClick = { onSessionClick(session) },
                    onForget = { onForgetSession(session) },
                )
                if (!managing || index < sessionGroup.sessions.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f),
                    )
                }
            }

            if (!managing)
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .clickable(role = Role.Button, onClick = onAddAccountClick)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier =
                            Modifier.size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_plus),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Text(
                        text =
                            if (sessionGroup.sessions.isEmpty())
                                stringResource(R.string.action_login_server)
                            else stringResource(R.string.action_add_account),
                        style =
                            MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }
        }
    }
}

@Composable
private fun SessionItem(
    session: UserSession,
    isManaging: Boolean,
    onClick: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showRemove = isManaging && !session.isCurrent
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .combinedClickable(
                    enabled = !session.isCurrent && !isManaging,
                    role = Role.Button,
                    onClick = onClick,
                    onLongClick = onForget,
                )
                .padding(
                    start = 16.dp,
                    end = if (showRemove) 6.dp else 16.dp,
                    top = 12.dp,
                    bottom = 12.dp,
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        UserAvatar(
            imageUrl = session.userAvatar,
            name = session.username,
            size = 40.dp,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            contentDescription = stringResource(R.string.cd_user_avatar),
        )

        Text(
            text = session.username,
            style =
                MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (session.isCurrent) FontWeight.Bold else FontWeight.Normal,
                ),
            color =
                if (session.isCurrent) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (session.isCurrent) {
            Icon(
                painter = painterResource(id = R.drawable.ic_circle_check),
                contentDescription = stringResource(R.string.cd_current_session),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        } else if (showRemove) {
            IconButton(onClick = onForget, modifier = Modifier.size(40.dp)) {
                Box(
                    modifier =
                        Modifier.size(22.dp)
                            .background(MaterialTheme.colorScheme.error, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_minus),
                        contentDescription =
                            stringResource(R.string.cd_forget_account_fmt, session.username),
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            Icon(
                painter = painterResource(id = R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun EmptySessionsState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_user),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Text(
            text = stringResource(R.string.empty_sessions_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.empty_sessions_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
    }
}
