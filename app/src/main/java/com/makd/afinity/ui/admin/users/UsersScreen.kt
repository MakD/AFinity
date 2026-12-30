package com.makd.afinity.ui.admin.users

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.AfinityPasswordField
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.afinityDialogProperties
import java.util.UUID

@Composable
fun UsersScreen(
    onBackClick: () -> Unit,
    onOpenUser: (UUID) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UsersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playingUserIds by viewModel.playingUserIds.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val commandFailedMessage = stringResource(R.string.session_command_failed)

    LifecycleResumeEffect(Unit) {
        viewModel.load()
        onPauseOrDispose {}
    }

    LaunchedEffect(Unit) {
        viewModel.commandError.collect { snackbarHostState.showSnackbar(commandFailedMessage) }
    }

    LaunchedEffect(Unit) { viewModel.userCreated.collect { id -> onOpenUser(id) } }

    UsersContent(
        state = state,
        playingUserIds = playingUserIds,
        snackbarHostState = snackbarHostState,
        onBackClick = onBackClick,
        onRetry = viewModel::load,
        onOpenUser = onOpenUser,
        onCreate = viewModel::create,
        modifier = modifier,
    )
}

@Composable
private fun UsersContent(
    state: UsersUiState,
    playingUserIds: Set<UUID>,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    onRetry: () -> Unit,
    onOpenUser: (UUID) -> Unit,
    onCreate: (name: String, password: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreate by rememberSaveable { mutableStateOf(false) }

    if (showCreate) {
        CreateUserDialog(
            onConfirm = { name, password ->
                onCreate(name, password)
                showCreate = false
            },
            onDismiss = { showCreate = false },
        )
    }

    AdminScaffold(
        title = stringResource(R.string.title_users),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (state.users != null) {
                AddUserButton(onClick = { if (!state.isBusy) showCreate = true })
            }
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.users,
            failed = state.failed,
            onRetry = onRetry,
            contentPadding = contentPadding,
        ) { users ->
            UserGrid(
                total = users.size,
                admins = state.adminCount,
                disabled = state.disabledCount,
                contentPadding = contentPadding,
                bottomPadding = adminContentBottomPadding(hasFloatingButton = true),
            ) {
                items(items = users, key = { it.id }) { user ->
                    val isPlaying = user.id in playingUserIds
                    UserCard(
                        name = user.name,
                        imageUrl = user.imageUrl,
                        status =
                            userStatusText(
                                isDisabled = user.isDisabled,
                                isPlaying = isPlaying,
                                lastActivity = user.lastActivity,
                            ),
                        isAdmin = user.isAdmin,
                        isDisabled = user.isDisabled,
                        isPlaying = isPlaying,
                        onClick = { onOpenUser(user.id) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun AddUserButton(onClick: () -> Unit) {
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
        Text(stringResource(R.string.user_add))
    }
}

@Composable
internal fun CreateUserDialog(
    onConfirm: (name: String, password: String) -> Unit,
    onDismiss: () -> Unit,
    requiresPassword: Boolean = false,
    takenNames: Set<String> = emptySet(),
    extraFields: @Composable ColumnScope.() -> Unit = {},
) {
    var name by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val isTaken = name.trim() in takenNames
    val valid = name.isNotBlank() && !isTaken && (!requiresPassword || password.isNotEmpty())

    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = onDismiss,
        title = { AfinityDialogTitle(text = stringResource(R.string.user_add)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AfinityTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.user_name_label),
                    isError = isTaken,
                    supportingText =
                        if (isTaken) stringResource(R.string.user_name_taken) else null,
                )
                AfinityPasswordField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.user_password_optional_label),
                    supportingText =
                        if (requiresPassword) null
                        else stringResource(R.string.user_password_optional_hint),
                )
                extraFields()
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name, password) }, enabled = valid) {
                Text(stringResource(R.string.action_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}
