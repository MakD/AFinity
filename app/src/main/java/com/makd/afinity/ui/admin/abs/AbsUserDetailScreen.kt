package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.users.AccessTile
import com.makd.afinity.ui.admin.users.SetPasswordDialog
import com.makd.afinity.ui.admin.users.UserHeader
import com.makd.afinity.ui.admin.users.userStatusText
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityNameDialog
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.StatTile
import com.makd.afinity.ui.components.formatRuntimeSeconds
import com.makd.afinity.ui.settings.servers.utils.formatRelativeTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val NO_VALUE = "–"

private enum class AbsUserDialog {
    RENAME,
    EMAIL,
    PASSWORD,
    DISABLE,
    UNLINK,
    DELETE,
}

@Composable
fun AbsUserDetailScreen(
    onBackClick: () -> Unit,
    onOpenSessions: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenPermissions: () -> Unit,
    viewModel: AbsUserDetailViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val commandFailedMessage = stringResource(R.string.session_command_failed)
    val currentOnBackClick by rememberUpdatedState(onBackClick)
    var dialog by rememberSaveable { mutableStateOf<AbsUserDialog?>(null) }

    LifecycleResumeEffect(viewModel) {
        viewModel.load()
        onPauseOrDispose {}
    }

    LaunchedEffect(Unit) {
        viewModel.commandError.collect { message ->
            snackbarHostState.showSnackbar(message ?: commandFailedMessage)
        }
    }

    LaunchedEffect(Unit) { viewModel.deleted.collect { currentOnBackClick() } }

    state.user?.let { user ->
        AbsUserDialogs(
            dialog = dialog,
            user = user,
            isSelf = state.isSelf,
            viewModel = viewModel,
            onClose = { dialog = null },
        )
    }

    AdminScaffold(
        title = stringResource(R.string.title_user),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        if (state.missing) {
            FullScreenEmpty(
                message = stringResource(R.string.user_not_found),
                modifier = Modifier.padding(contentPadding),
            )
        } else {
            AdminLoadContent(
                data = state.user,
                failed = state.failed,
                onRetry = viewModel::load,
                contentPadding = contentPadding,
            ) { user ->
                Column(
                    modifier =
                        Modifier.fillMaxSize()
                            .padding(contentPadding)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    AbsUserHeader(user = user, state = state)
                    ListeningTiles(state = state)
                    ListeningGroup(
                        state = state,
                        onOpenSessions = onOpenSessions,
                        onOpenProgress = onOpenProgress,
                    )
                    AbsAccessTiles(
                        user = user,
                        libraryIds = state.libraryIds,
                        onClick = onOpenPermissions.takeIf { state.canEditAccess },
                    )
                    if (state.canEditAccess) {
                        SettingsGroup {
                            SettingsItem(
                                icon = painterResource(id = R.drawable.ic_security),
                                title = stringResource(R.string.title_user_permissions),
                                subtitle = stringResource(R.string.abs_permissions_summary),
                                onClick = onOpenPermissions,
                            )
                        }
                    }
                    if (state.canEdit) {
                        AbsAccountGroup(
                            user = user,
                            state = state,
                            onOpenDialog = { dialog = it },
                            onEnable = { viewModel.setActive(true) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AbsUserDialogs(
    dialog: AbsUserDialog?,
    user: AbsUser,
    isSelf: Boolean,
    viewModel: AbsUserDetailViewModel,
    onClose: () -> Unit,
) {
    val signOutHint =
        if (isSelf) stringResource(R.string.user_set_password_summary_self)
        else stringResource(R.string.user_set_password_summary)

    when (dialog) {
        AbsUserDialog.RENAME ->
            AfinityNameDialog(
                title = stringResource(R.string.user_rename_title),
                label = stringResource(R.string.user_name_label),
                confirmLabel = stringResource(R.string.action_save),
                initialName = user.username,
                supportingText = signOutHint,
                onConfirm = { name ->
                    viewModel.rename(name)
                    onClose()
                },
                onDismiss = onClose,
            )
        AbsUserDialog.EMAIL ->
            AfinityNameDialog(
                title = stringResource(R.string.user_email),
                label = stringResource(R.string.user_email),
                confirmLabel = stringResource(R.string.action_save),
                initialName = user.email.orEmpty(),
                supportingText = stringResource(R.string.user_email_keep_hint),
                onConfirm = { email ->
                    viewModel.setEmail(email)
                    onClose()
                },
                onDismiss = onClose,
            )
        AbsUserDialog.PASSWORD ->
            SetPasswordDialog(
                needsCurrentPassword = isSelf,
                allowEmpty = user.isRoot,
                onConfirm = { newPassword, currentPassword ->
                    viewModel.setPassword(newPassword, currentPassword)
                    onClose()
                },
                onDismiss = onClose,
            )
        AbsUserDialog.DISABLE ->
            AfinityConfirmDialog(
                title = stringResource(R.string.user_disable_title),
                message = stringResource(R.string.user_disable_message, user.username),
                confirmLabel = stringResource(R.string.user_disable),
                onConfirm = {
                    viewModel.setActive(false)
                    onClose()
                },
                onDismiss = onClose,
            )
        AbsUserDialog.UNLINK ->
            AfinityConfirmDialog(
                title = stringResource(R.string.abs_unlink_openid_title),
                message = stringResource(R.string.abs_unlink_openid_message, user.username),
                confirmLabel = stringResource(R.string.abs_unlink_openid),
                onConfirm = {
                    viewModel.unlinkOpenId()
                    onClose()
                },
                onDismiss = onClose,
            )
        AbsUserDialog.DELETE ->
            AfinityConfirmDialog(
                title = stringResource(R.string.user_delete_title),
                message = stringResource(R.string.abs_user_delete_message, user.username),
                confirmLabel = stringResource(R.string.action_delete),
                onConfirm = {
                    viewModel.delete()
                    onClose()
                },
                onDismiss = onClose,
            )
        null -> Unit
    }
}

@Composable
private fun AbsAccountGroup(
    user: AbsUser,
    state: AbsUserDetailUiState,
    onOpenDialog: (AbsUserDialog) -> Unit,
    onEnable: () -> Unit,
) {
    val enabled = !state.isBusy

    SettingsGroup(title = stringResource(R.string.section_user_account)) {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_edit),
            title = stringResource(R.string.action_rename),
            onClick = { onOpenDialog(AbsUserDialog.RENAME) },
            enabled = enabled,
        )
        SettingsDivider()
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_mail),
            title = stringResource(R.string.user_email),
            subtitle =
                user.email?.takeIf { it.isNotBlank() } ?: stringResource(R.string.user_email_none),
            onClick = { onOpenDialog(AbsUserDialog.EMAIL) },
            enabled = enabled,
        )
        SettingsDivider()
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_lock_filled),
            title = stringResource(R.string.user_set_password),
            subtitle =
                if (state.isSelf) stringResource(R.string.user_set_password_summary_self)
                else stringResource(R.string.user_set_password_summary),
            onClick = { onOpenDialog(AbsUserDialog.PASSWORD) },
            enabled = enabled,
        )
        if (user.hasOpenIDLink) {
            SettingsDivider()
            SettingsItem(
                icon = painterResource(id = R.drawable.ic_link_rotated),
                title = stringResource(R.string.abs_unlink_openid),
                subtitle = stringResource(R.string.abs_unlink_openid_summary),
                onClick = { onOpenDialog(AbsUserDialog.UNLINK) },
                enabled = enabled,
            )
        }
        if (state.canEditAccess) {
            SettingsDivider()
            if (user.isActive) {
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_close),
                    title = stringResource(R.string.user_disable),
                    subtitle =
                        if (state.isSelf) stringResource(R.string.user_disable_self_summary)
                        else stringResource(R.string.user_disable_summary),
                    onClick = { onOpenDialog(AbsUserDialog.DISABLE) },
                    enabled = enabled && !state.isSelf,
                )
            } else {
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_circle_check_outline),
                    title = stringResource(R.string.user_enable),
                    subtitle = stringResource(R.string.user_enable_summary),
                    onClick = onEnable,
                    enabled = enabled,
                )
            }
            SettingsDivider()
            SettingsItem(
                icon = painterResource(id = R.drawable.ic_delete),
                iconTint = MaterialTheme.colorScheme.error,
                title = stringResource(R.string.user_delete),
                subtitle =
                    if (state.isSelf) stringResource(R.string.user_delete_self_summary)
                    else stringResource(R.string.user_delete_summary),
                onClick = { onOpenDialog(AbsUserDialog.DELETE) },
                enabled = enabled && !state.isSelf,
            )
        }
    }
}

@Composable
private fun AbsUserHeader(user: AbsUser, state: AbsUserDetailUiState) {
    val createdOn =
        remember(user.createdAt) {
            user.createdAt
                ?.toLocalDateTime()
                ?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        }

    UserHeader(
        name = user.username,
        imageUrl = null,
        status =
            userStatusText(
                isDisabled = !user.isActive,
                isPlaying = state.isPlaying,
                lastActivity = user.lastSeen?.toLocalDateTime(),
                isSelf = state.isSelf,
                isOnline = user.isOnline,
            ),
        isDisabled = !user.isActive,
        isPlaying = state.isPlaying,
        role =
            stringResource(
                when {
                    user.isRoot -> R.string.abs_role_root
                    user.isAdmin -> R.string.role_admin
                    user.isGuest -> R.string.abs_role_guest
                    else -> R.string.role_user
                },
            ),
        isAdmin = user.isAdmin,
        footnote = createdOn?.let { stringResource(R.string.api_key_created_fmt, it) },
    )
}

@Composable
private fun ListeningTiles(state: AbsUserDetailUiState) {
    val stats = state.listeningStats
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatTile(
            iconRes = R.drawable.ic_headphones,
            value = stats?.let { formatRuntimeSeconds(it.totalTime) } ?: NO_VALUE,
            label = stringResource(R.string.abs_session_sort_time_listened),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        StatTile(
            iconRes = R.drawable.ic_clock,
            value = stats?.let { formatRuntimeSeconds(it.today ?: 0.0) } ?: NO_VALUE,
            label = stringResource(R.string.time_today),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        StatTile(
            iconRes = R.drawable.ic_history,
            value = state.sessionCount?.toString() ?: NO_VALUE,
            label = stringResource(R.string.user_tile_sessions),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

@Composable
private fun ListeningGroup(
    state: AbsUserDetailUiState,
    onOpenSessions: () -> Unit,
    onOpenProgress: () -> Unit,
) {
    val context = LocalContext.current
    val latest = state.latestSession
    val sessionsSummary =
        when {
            latest != null ->
                listOfNotNull(
                        absSessionTitle(latest),
                        latest.updatedAt?.let {
                            formatRelativeTime(context, it.toLocalDateTime())
                        },
                    )
                    .joinToString(" · ")
            state.sessionCount == 0 -> stringResource(R.string.abs_sessions_empty)
            else -> stringResource(R.string.abs_sessions_summary)
        }

    SettingsGroup(title = stringResource(R.string.abs_section_listening)) {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_history),
            title = stringResource(R.string.abs_sessions_title),
            subtitle = sessionsSummary,
            onClick = onOpenSessions,
        )
        SettingsDivider()
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_book_audio),
            title = stringResource(R.string.abs_saved_progress),
            subtitle =
                state.progressCount?.let {
                    stringResource(R.string.abs_saved_progress_count_fmt, it)
                },
            onClick = onOpenProgress,
        )
    }
}

@Composable
private fun AbsAccessTiles(user: AbsUser, libraryIds: Set<String>?, onClick: (() -> Unit)?) {
    val permissions = user.permissions
    val all = stringResource(R.string.user_tile_all)
    val on = stringResource(R.string.state_toggle_on)
    val off = stringResource(R.string.state_toggle_off)

    val allLibraries = permissions.accessAllLibraries == true
    val libraries =
        when {
            allLibraries -> all
            libraryIds != null ->
                stringResource(
                    R.string.user_tile_count_of_fmt,
                    user.librariesAccessible.count { it in libraryIds },
                    libraryIds.size,
                )
            else -> user.librariesAccessible.size.toString()
        }
    val allTags = permissions.accessAllTags == true
    val tagCount = user.itemTagsSelected.size
    val tags =
        when {
            allTags -> all
            permissions.selectedTagsNotAccessible == true ->
                stringResource(R.string.abs_access_tags_except_fmt, tagCount)
            else -> tagCount.toString()
        }
    val switches =
        listOf(
            Triple(
                R.drawable.ic_download,
                R.string.user_tile_downloads,
                permissions.download == true,
            ),
            Triple(
                R.drawable.ic_explicit,
                R.string.abs_access_explicit,
                permissions.accessExplicitContent == true,
            ),
            Triple(R.drawable.ic_edit, R.string.abs_access_edit, permissions.update == true),
            Triple(R.drawable.ic_delete, R.string.action_delete, permissions.delete == true),
        )

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AccessTile(
                icon = R.drawable.ic_folder,
                label = stringResource(R.string.libraries_title),
                value = libraries,
                isOff = !allLibraries && user.librariesAccessible.isEmpty(),
                onClick = onClick,
                modifier = Modifier.weight(1f),
            )
            AccessTile(
                icon = R.drawable.ic_bookmarks,
                label = stringResource(R.string.abs_tags),
                value = tags,
                isOff = !allTags && permissions.selectedTagsNotAccessible != true && tagCount == 0,
                onClick = onClick,
                modifier = Modifier.weight(1f),
            )
        }
        switches.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (icon, label, isAllowed) ->
                    AccessTile(
                        icon = icon,
                        label = stringResource(label),
                        value = if (isAllowed) on else off,
                        isOff = !isAllowed,
                        onClick = onClick,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
