package com.makd.afinity.ui.tv.navigation

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.server.Server
import com.makd.afinity.ui.components.UserAvatar
import com.makd.afinity.ui.settings.ServerSessionGroup
import com.makd.afinity.ui.settings.SessionSwitcherViewModel
import com.makd.afinity.ui.settings.UserSession
import com.makd.afinity.ui.utils.bringIntoViewFromTopOnTv
import com.makd.afinity.ui.utils.ignoreHeldOkOnTv
import com.makd.afinity.ui.utils.requestFocusWhenReady

private val LeadingSize = 28.dp
private val LeadingIconSize = 20.dp
private val MenuTextMaxWidth = 256.dp
private const val DISABLED_ALPHA = 0.38f

val LocalTvProfileMenuHost = staticCompositionLocalOf<TvProfileMenuHost?> { null }

@Stable
class TvProfileMenuHost(
    val viewModelStoreOwner: ViewModelStoreOwner,
    val onAddAccount: (Server) -> Unit,
) {
    var isUsed by mutableStateOf(false)
        private set

    internal var switchingTo: String? = null

    fun use() {
        isUsed = true
    }
}

@Composable
internal fun TvProfileMenu(
    host: TvProfileMenuHost,
    expanded: Boolean,
    isOffline: Boolean,
    onDismissRequest: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    if (!host.isUsed) return
    val viewModel: SessionSwitcherViewModel = hiltViewModel(host.viewModelStoreOwner)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isLoaded = state.currentSession != null || state.sessionGroups.isNotEmpty()

    DropdownMenu(
        expanded = expanded && isLoaded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier.ignoreHeldOkOnTv(expanded),
    ) {
        val firstFocus = remember { FocusRequester() }
        val firstOther = remember {
            state.sessionGroups.flatMap { it.sessions }.find { !it.isCurrent && !isOffline }
        }
        LaunchedEffect(firstFocus) { firstFocus.requestFocusWhenReady() }

        state.sessionGroups.forEachIndexed { index, group ->
            if (index > 0) HorizontalDivider()
            ServerAccounts(
                group = group,
                isOffline = isOffline,
                accountModifier = { session ->
                    if (session.isSameAccount(firstOther)) Modifier.focusRequester(firstFocus)
                    else Modifier
                },
                onAccountClick = { session ->
                    onDismissRequest()
                    if (!session.isCurrent) {
                        host.switchingTo = session.username
                        viewModel.switchSession(session.serverId, session.userId)
                    }
                },
                onAddAccountClick = {
                    onDismissRequest()
                    host.onAddAccount(group.server)
                },
            )
        }
        if (isOffline) {
            Text(
                text = stringResource(R.string.tv_profile_switch_offline),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier =
                    Modifier.widthIn(max = MenuTextMaxWidth)
                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
            )
        }
        if (state.sessionGroups.isNotEmpty()) HorizontalDivider()
        ProfileMenuItem(
            text = stringResource(R.string.settings_title),
            onClick = {
                onDismissRequest()
                onSettingsClick()
            },
            modifier = if (firstOther == null) Modifier.focusRequester(firstFocus) else Modifier,
        ) {
            LeadingIcon(R.drawable.ic_settings)
        }
    }
}

@Composable
internal fun TvAccountSwitchMessages(host: TvProfileMenuHost) {
    if (!host.isUsed) return
    val viewModel: SessionSwitcherViewModel = hiltViewModel(host.viewModelStoreOwner)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.error) {
        if (state.error == null) return@LaunchedEffect
        val userName = host.switchingTo ?: return@LaunchedEffect
        host.switchingTo = null
        val message = context.getString(R.string.tv_profile_switch_failed_fmt, userName)
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        viewModel.clearError()
    }
    LaunchedEffect(state.switchSuccess) {
        if (!state.switchSuccess) return@LaunchedEffect
        host.switchingTo = null
        viewModel.resetSwitchSuccess()
    }
}

@Composable
private fun ServerAccounts(
    group: ServerSessionGroup,
    isOffline: Boolean,
    accountModifier: (UserSession) -> Modifier,
    onAccountClick: (UserSession) -> Unit,
    onAddAccountClick: () -> Unit,
) {
    val first = group.sessions.firstOrNull()
    Column(modifier = Modifier.fillMaxWidth().bringIntoViewFromTopOnTv()) {
        Text(
            text = group.server.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier.widthIn(max = MenuTextMaxWidth)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
        )
        if (first != null) {
            AccountItem(first, isOffline, onAccountClick, accountModifier(first))
        }
    }
    group.sessions.drop(1).forEach { session ->
        AccountItem(session, isOffline, onAccountClick, accountModifier(session))
    }
    ProfileMenuItem(
        text =
            stringResource(
                if (first == null) R.string.action_login_server else R.string.action_add_account,
            ),
        onClick = onAddAccountClick,
        enabled = !isOffline,
    ) {
        LeadingIcon(R.drawable.ic_plus)
    }
}

@Composable
private fun AccountItem(
    session: UserSession,
    isOffline: Boolean,
    onClick: (UserSession) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isEnabled = session.isCurrent || !isOffline
    ProfileMenuItem(
        text = session.username,
        onClick = { onClick(session) },
        modifier = modifier.semantics { selected = session.isCurrent },
        enabled = isEnabled,
        isCurrent = session.isCurrent,
    ) {
        UserAvatar(
            imageUrl = session.userAvatar,
            name = session.username,
            size = LeadingSize,
            modifier = if (isEnabled) Modifier else Modifier.alpha(DISABLED_ALPHA),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@Composable
private fun ProfileMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isCurrent: Boolean = false,
    leading: @Composable () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.Unspecified,
                fontWeight = if (isCurrent) FontWeight.Bold else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        leadingIcon = leading,
        trailingIcon =
            if (isCurrent) {
                {
                    Icon(
                        painter = painterResource(R.drawable.ic_circle_check),
                        contentDescription = stringResource(R.string.cd_current_session),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(LeadingIconSize),
                    )
                }
            } else {
                null
            },
    )
}

@Composable
private fun LeadingIcon(iconRes: Int) {
    Box(modifier = Modifier.size(LeadingSize), contentAlignment = Alignment.Center) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(LeadingIconSize),
        )
    }
}

private fun UserSession.isSameAccount(other: UserSession?): Boolean =
    other != null && serverId == other.serverId && userId == other.userId
