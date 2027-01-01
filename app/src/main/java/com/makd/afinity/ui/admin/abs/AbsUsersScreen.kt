package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsAccountType
import com.makd.afinity.data.models.audiobookshelf.AbsNewUser
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.admin.users.AddUserButton
import com.makd.afinity.ui.admin.users.CreateUserDialog
import com.makd.afinity.ui.admin.users.UserCard
import com.makd.afinity.ui.admin.users.UserGrid
import com.makd.afinity.ui.admin.users.userStatusText
import com.makd.afinity.ui.components.AfinitySelectableChip
import com.makd.afinity.ui.components.AfinityTextField

@Composable
fun AbsUsersScreen(
    onBackClick: () -> Unit,
    onOpenUser: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsUsersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val commandFailedMessage = stringResource(R.string.session_command_failed)
    val currentOnOpenUser by rememberUpdatedState(onOpenUser)
    var showCreate by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.commandError.collect { message ->
            snackbarHostState.showSnackbar(message ?: commandFailedMessage)
        }
    }

    LaunchedEffect(Unit) { viewModel.userCreated.collect { currentOnOpenUser(it) } }

    if (showCreate) {
        AddAbsUserDialog(
            takenNames = state.users.orEmpty().map { it.username }.toSet(),
            onConfirm = { user ->
                viewModel.create(user)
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
            if (state.users != null) AddUserButton(onClick = { showCreate = true })
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.users,
            failed = state.failed,
            onRetry = viewModel::retry,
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
                    val isPlaying = user.id in state.playingIds
                    UserCard(
                        name = user.username,
                        imageUrl = null,
                        status =
                            userStatusText(
                                isDisabled = !user.isActive,
                                isPlaying = isPlaying,
                                lastActivity = user.lastSeen?.toLocalDateTime(),
                                isOnline = user.isOnline,
                            ),
                        isAdmin = user.isAdmin,
                        isDisabled = !user.isActive,
                        isPlaying = isPlaying,
                        onClick = { onOpenUser(user.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AddAbsUserDialog(
    takenNames: Set<String>,
    onConfirm: (AbsNewUser) -> Unit,
    onDismiss: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(AbsAccountType.USER) }

    CreateUserDialog(
        onConfirm = { name, password ->
            onConfirm(
                AbsNewUser(
                    name = name.trim(),
                    password = password,
                    email = email.trim(),
                    type = type,
                ),
            )
        },
        onDismiss = onDismiss,
        requiresPassword = true,
        takenNames = takenNames,
    ) {
        AfinityTextField(
            value = email,
            onValueChange = { email = it },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.user_email_optional_label),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
        Column {
            Text(
                text = stringResource(R.string.user_account_type),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AbsAccountType.entries.forEach { option ->
                    AfinitySelectableChip(
                        text = stringResource(option.labelRes),
                        isSelected = option == type,
                        onClick = { type = option },
                    )
                }
            }
        }
    }
}
