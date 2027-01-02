package com.makd.afinity.ui.tv.login

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.models.user.User
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AfinityPasswordField
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.FieldWithActions
import com.makd.afinity.ui.components.InsecureConnectionBanner
import com.makd.afinity.ui.login.LoginErrorBanner
import com.makd.afinity.ui.theme.TvScreenInset
import com.makd.afinity.ui.tv.components.TvButton
import com.makd.afinity.ui.tv.components.TvButtonStyle
import com.makd.afinity.ui.utils.rememberHideKeyboard
import com.makd.afinity.ui.utils.requestFocusWhenReady
import java.util.UUID

private val AccountPictureSize = 96.dp
private val PasswordPictureSize = 112.dp
private val PhonePanelWidth = 348.dp
private const val QUICK_CONNECT_CODE_GROUP = 3

@Composable
internal fun TvAccountStep(
    accounts: List<User>,
    savedAccounts: List<User>,
    signedInUserId: UUID?,
    accountsReady: Boolean,
    serverUrl: String,
    error: String?,
    quickConnectCode: String?,
    signingIn: User?,
    onAccountClick: (User) -> Unit,
    onForgetAccount: (User) -> Unit,
    onOtherUserClick: () -> Unit,
    onSwitchServerClick: () -> Unit,
) {
    val startTile = remember { FocusRequester() }
    val startIndex = accounts.indexOfFirst { it.id != signedInUserId }
    LaunchedEffect(accountsReady) { if (accountsReady) startTile.requestFocusWhenReady() }

    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = TvScreenInset),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        Column(modifier = Modifier.weight(1f).fillMaxHeight().padding(top = 40.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ServerPill(serverUrl = serverUrl, modifier = Modifier.weight(1f, fill = false))
                TextButton(onClick = onSwitchServerClick) {
                    Text(stringResource(R.string.login_switch_server))
                }
            }
            if (accountsReady) AccountStepTitle(isReturning = savedAccounts.isNotEmpty())
            LoginErrorBanner(error = error)
            InsecureConnectionBanner(serverUrl = serverUrl)
            if (accountsReady) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = AccountPictureSize + 12.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    itemsIndexed(accounts, key = { _, user -> user.id.toString() }) { index, user ->
                        val isSaved = savedAccounts.any { it.id == user.id }
                        TvUserTile(
                            user = user,
                            serverUrl = serverUrl,
                            size = AccountPictureSize,
                            isSaved = isSaved,
                            loading = signingIn?.id == user.id,
                            onClick = { if (signingIn == null) onAccountClick(user) },
                            onLongClick = if (isSaved) ({ onForgetAccount(user) }) else null,
                            modifier =
                                if (index == startIndex) Modifier.focusRequester(startTile)
                                else Modifier,
                        )
                    }
                    item(key = "other_user") {
                        TvAccountTile(
                            name = stringResource(R.string.tv_login_other_user),
                            size = AccountPictureSize,
                            onClick = { if (signingIn == null) onOtherUserClick() },
                            modifier =
                                if (startIndex < 0) Modifier.focusRequester(startTile)
                                else Modifier,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_plus),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier.width(PhonePanelWidth).fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            FadingPhonePanel(code = quickConnectCode)
        }
    }
}

@Composable
private fun AccountStepTitle(isReturning: Boolean) {
    val chooseAccount = stringResource(R.string.tv_login_choose_account)
    Text(
        text = if (isReturning) stringResource(R.string.login_welcome_back) else chooseAccount,
        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 12.dp, bottom = if (isReturning) 0.dp else 12.dp),
    )
    if (isReturning) {
        Text(
            text = chooseAccount,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
    }
}

@Composable
private fun FadingPhonePanel(code: String?) {
    var lastCode by remember { mutableStateOf("") }
    LaunchedEffect(code) { code?.let { lastCode = it } }
    AnimatedVisibility(visible = code != null, enter = fadeIn(), exit = fadeOut()) {
        PhonePanel(code = code ?: lastCode)
    }
}

@Composable
private fun ServerPill(serverUrl: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_server),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = serverUrl.removePrefix("http://").removePrefix("https://"),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PhonePanel(code: String) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surfaceContainerLow,
                    RoundedCornerShape(24.dp),
                )
                .padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_device_mobile),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = stringResource(R.string.tv_login_phone_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = code.chunked(QUICK_CONNECT_CODE_GROUP).joinToString(" "),
            style =
                MaterialTheme.typography.displayLarge.copy(
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp,
                ),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                    R.string.tv_login_phone_step_open,
                    R.string.tv_login_phone_step_settings,
                    R.string.tv_login_phone_step_code,
                )
                .forEachIndexed { index, stepRes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${index + 1}.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(stepRes),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(
                text = stringResource(R.string.tv_login_phone_waiting),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun TvPasswordStep(
    user: User?,
    serverUrl: String,
    username: String,
    password: String,
    error: String?,
    isSigningIn: Boolean,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSignIn: () -> Unit,
    onBack: () -> Unit,
) {
    val autofillManager = LocalAutofillManager.current
    val hideKeyboard = rememberHideKeyboard()
    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    var passwordVisible by remember { mutableStateOf(false) }
    val submit = {
        if (!isSigningIn) {
            autofillManager?.commit()
            hideKeyboard()
            onSignIn()
        }
    }

    LaunchedEffect(Unit) {
        (if (user == null) usernameFocus else passwordFocus).requestFocusWhenReady()
    }

    Row(
        modifier =
            Modifier.fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = TvScreenInset, vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(40.dp, Alignment.CenterHorizontally),
    ) {
        if (user != null) {
            Box(
                modifier =
                    Modifier.size(PasswordPictureSize)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                TvUserPicture(user = user, serverUrl = serverUrl)
            }
        }
        Column(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text =
                    if (user != null) {
                        stringResource(R.string.tv_login_password_title_fmt, user.name)
                    } else {
                        stringResource(R.string.login_btn_sign_in)
                    },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (user == null) {
                AfinityTextField(
                    value = username,
                    onValueChange = onUsernameChange,
                    label = stringResource(R.string.login_username_label),
                    leadingIcon = painterResource(R.drawable.ic_user),
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                        ),
                    keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                    modifier =
                        Modifier.fillMaxWidth().focusRequester(usernameFocus).semantics {
                            contentType = ContentType.Username
                        },
                    keyboardOnFocus = true,
                )
            }
            FieldWithActions(
                actions = { actionsModifier ->
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = actionsModifier,
                    ) {
                        Icon(
                            painter =
                                painterResource(
                                    if (passwordVisible) R.drawable.ic_visibility
                                    else R.drawable.ic_visibility_off,
                                ),
                            contentDescription = null,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { fieldModifier, trailingIcon ->
                AfinityPasswordField(
                    value = password,
                    onValueChange = onPasswordChange,
                    label = stringResource(R.string.login_password_label),
                    leadingIcon = painterResource(R.drawable.ic_lock_filled),
                    trailingIcon = trailingIcon,
                    revealed = passwordVisible,
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                    onImeAction = submit,
                    modifier =
                        fieldModifier.focusRequester(passwordFocus).semantics {
                            contentType = ContentType.Password
                        },
                    keyboardOnFocus = true,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvButton(
                    text = stringResource(R.string.login_btn_sign_in),
                    onClick = submit,
                    style = TvButtonStyle.Primary,
                    loading = isSigningIn,
                )
                TvButton(text = stringResource(R.string.action_back), onClick = onBack)
            }
            LoginErrorBanner(error = error)
            InsecureConnectionBanner(serverUrl = serverUrl)
        }
    }
}
