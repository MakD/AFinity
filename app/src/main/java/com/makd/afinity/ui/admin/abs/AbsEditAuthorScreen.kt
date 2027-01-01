package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.Author
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitForm
import com.makd.afinity.ui.admin.components.ReportUnsavedChanges
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.richtext.RichTextField

private val SplitMinWidth = 720.dp
private val PictureSize = 96.dp

private enum class AuthorDialog {
    DISCARD,
    JOIN,
    PICTURE,
    REMOVE_PICTURE,
    REMOVE,
}

@Composable
fun AbsEditAuthorScreen(
    onClose: () -> Unit,
    viewModel: AbsEditAuthorViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnClose by rememberUpdatedState(onClose)
    val lifecycleOwner = LocalLifecycleOwner.current
    var dialog by rememberSaveable { mutableStateOf<AuthorDialog?>(null) }
    val hasChanges = state.isDirty && !state.isDone && !state.isMissing
    val message = state.message
    val messageText = message?.text()

    BackHandler(enabled = hasChanges) { dialog = AuthorDialog.DISCARD }
    ReportUnsavedChanges(hasChanges)

    LaunchedEffect(state.isDone, lifecycleOwner) {
        if (state.isDone) lifecycleOwner.withResumed { currentOnClose() }
    }
    LaunchedEffect(message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    AuthorDialogs(
        dialog = dialog,
        state = state,
        viewModel = viewModel,
        onClose = onClose,
        onDismiss = { dialog = null },
    )

    AdminScaffold(
        title = stringResource(R.string.abs_author_edit_title),
        onBackClick = null,
        modifier = modifier,
        navigationIcon = {
            AfinityTopBarButton(
                onClick = { if (hasChanges) dialog = AuthorDialog.DISCARD else onClose() },
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.action_close),
            )
        },
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (hasChanges) {
                AdminSaveButton(
                    saving = state.work == AbsAuthorWork.SAVING,
                    onSave = {
                        if (state.joinsAnother) dialog = AuthorDialog.JOIN else viewModel.save()
                    },
                    enabled = state.newName.isNotEmpty() && state.work == null,
                )
            }
        },
    ) { contentPadding ->
        if (state.isMissing) {
            FullScreenEmpty(
                message = stringResource(R.string.abs_author_missing),
                modifier = Modifier.padding(contentPadding),
            )
            return@AdminScaffold
        }
        AdminLoadContent(
            data = state.author,
            failed = state.loadFailed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) { author ->
            val isLandscape = isLandscapeWindow()
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                if (isLandscape && maxWidth >= SplitMinWidth) {
                    AdminSplitForm(
                        start = {
                            AuthorHeader(author, viewModel.imageBase)
                            AuthorActions(author, state, viewModel, onOpen = { dialog = it })
                            RemoveAuthorButton(state, onClick = { dialog = AuthorDialog.REMOVE })
                        },
                        end = { AuthorFields(state, viewModel) },
                    )
                } else {
                    Column(
                        modifier =
                            Modifier.fillMaxSize()
                                .padding(contentPadding)
                                .verticalScroll(rememberScrollState())
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = adminContentBottomPadding(hasFloatingButton = true),
                                ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AuthorHeader(author, viewModel.imageBase)
                        AuthorActions(author, state, viewModel, onOpen = { dialog = it })
                        AuthorFields(state, viewModel)
                        RemoveAuthorButton(state, onClick = { dialog = AuthorDialog.REMOVE })
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthorHeader(author: Author, imageBase: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AuthorPicture(author, imageBase, PictureSize)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = author.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = bookCountText(author.numBooks ?: 0),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AuthorActions(
    author: Author,
    state: AbsEditAuthorUiState,
    viewModel: AbsEditAuthorViewModel,
    onOpen: (AuthorDialog) -> Unit,
) {
    val enabled = state.work == null
    SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_search),
            title = stringResource(R.string.abs_author_find),
            subtitle =
                stringResource(
                    if (state.work == AbsAuthorWork.FINDING) R.string.abs_author_finding
                    else R.string.abs_author_find_summary,
                ),
            onClick = viewModel::findDetails,
            enabled = enabled,
        )
        if (state.canChangePicture) {
            SettingsDivider()
            SettingsItem(
                icon = painterResource(id = R.drawable.ic_link),
                title = stringResource(R.string.abs_author_picture_address),
                onClick = { onOpen(AuthorDialog.PICTURE) },
                enabled = enabled,
            )
        }
        if (state.canDelete && author.imagePath != null) {
            SettingsDivider()
            SettingsItem(
                icon = painterResource(id = R.drawable.ic_delete),
                iconTint = MaterialTheme.colorScheme.error,
                title = stringResource(R.string.abs_author_picture_remove),
                onClick = { onOpen(AuthorDialog.REMOVE_PICTURE) },
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun AuthorFields(state: AbsEditAuthorUiState, viewModel: AbsEditAuthorViewModel) {
    AfinityTextField(
        value = state.name,
        onValueChange = viewModel::setName,
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.label_name),
    )
    AfinityTextField(
        value = state.asin,
        onValueChange = viewModel::setAsin,
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.abs_edit_asin),
    )
    RichTextField(
        value = state.description,
        onValueChange = viewModel::setDescription,
        label = stringResource(R.string.abs_edit_description),
        resetKey = state.loadCount,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun RemoveAuthorButton(state: AbsEditAuthorUiState, onClick: () -> Unit) {
    if (!state.canDelete) return
    val color = MaterialTheme.colorScheme.error
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        OutlinedButton(
            onClick = onClick,
            enabled = state.work == null,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
            border = BorderStroke(1.dp, color),
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(text = stringResource(R.string.abs_author_remove))
        }
    }
}

@Composable
private fun AuthorDialogs(
    dialog: AuthorDialog?,
    state: AbsEditAuthorUiState,
    viewModel: AbsEditAuthorViewModel,
    onClose: () -> Unit,
    onDismiss: () -> Unit,
) {
    val author = state.author ?: return
    when (dialog) {
        null -> Unit
        AuthorDialog.DISCARD ->
            AdminDiscardDialog(
                message = stringResource(R.string.admin_discard_message),
                onDiscard = {
                    onDismiss()
                    onClose()
                },
                onDismiss = onDismiss,
            )
        AuthorDialog.JOIN ->
            AfinityConfirmDialog(
                title = stringResource(R.string.abs_author_join_title),
                subject = author.name,
                message =
                    stringResource(R.string.abs_author_join_message, state.newName, author.name),
                confirmLabel = stringResource(R.string.abs_terms_join),
                onConfirm = {
                    onDismiss()
                    viewModel.save()
                },
                onDismiss = onDismiss,
            )
        AuthorDialog.PICTURE ->
            AbsImageAddressDialog(
                confirmLabel = stringResource(R.string.action_save),
                onConfirm = { address ->
                    onDismiss()
                    viewModel.setPicture(address)
                },
                onDismiss = onDismiss,
            )
        AuthorDialog.REMOVE_PICTURE ->
            AfinityConfirmDialog(
                title = stringResource(R.string.abs_author_picture_remove_title),
                subject = author.name,
                message = stringResource(R.string.abs_author_picture_remove_message),
                confirmLabel = stringResource(R.string.action_remove),
                onConfirm = {
                    onDismiss()
                    viewModel.removePicture()
                },
                onDismiss = onDismiss,
            )
        AuthorDialog.REMOVE ->
            AfinityConfirmDialog(
                title = stringResource(R.string.abs_author_remove_title),
                subject = author.name,
                message = stringResource(R.string.abs_author_remove_message),
                confirmLabel = stringResource(R.string.action_remove),
                onConfirm = {
                    onDismiss()
                    viewModel.remove()
                },
                onDismiss = onDismiss,
            )
    }
}
