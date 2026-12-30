package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEreader
import com.makd.afinity.data.models.audiobookshelf.EbookFile
import com.makd.afinity.ui.admin.components.AdminRemoveButton
import com.makd.afinity.ui.admin.components.AdminRowButton
import com.makd.afinity.ui.components.AfinityErrorBanner
import com.makd.afinity.ui.components.AfinityOptionRow
import com.makd.afinity.ui.components.AfinitySheetTitle
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.LoadingButton
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.settings.servers.components.SessionSheetHost
import com.makd.afinity.util.formatFileSize

@Composable
internal fun sendEbookMenuAction(onClick: () -> Unit): DetailMenuAction =
    DetailMenuAction(
        label = stringResource(R.string.abs_send_ebook_action),
        iconRes = R.drawable.ic_mail,
        onClick = onClick,
    )

@Composable
internal fun AbsSendEbookPanels(
    controller: AbsSendEbookController,
    title: String,
    ebook: EbookFile?,
    onShowMessage: (String) -> Unit,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val currentOnShowMessage by rememberUpdatedState(onShowMessage)
    val messageText = state.message?.text()

    LaunchedEffect(messageText) {
        if (messageText != null) {
            currentOnShowMessage(messageText)
            controller.consumeMessage()
        }
    }

    if (state.isOpen && ebook != null) {
        SendEbookSheet(state = state, controller = controller, title = title, ebook = ebook)
        AbsEreaderPanels(editor = controller.editor)
    }
}

@Composable
private fun SendEbookSheet(
    state: AbsSendEbookUiState,
    controller: AbsSendEbookController,
    title: String,
    ebook: EbookFile,
) {
    val picked = state.picked

    SessionSheetHost(
        title = stringResource(R.string.abs_send_ebook_action),
        onDismiss = controller::dismiss,
    ) { modifier ->
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "header") {
                SheetHeader(
                    title = title,
                    ebook = ebook,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
            if (state.ereaders.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.abs_ereaders_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            items(items = state.ereaders) { ereader ->
                EreaderOption(
                    ereader = ereader,
                    isPicked = ereader == picked,
                    isOwn = ereader.name in state.ownNames,
                    enabled = !state.isSending,
                    controller = controller,
                )
            }
            if (state.canManageOwn) {
                item(key = "add") {
                    SettingsItem(
                        icon = painterResource(id = R.drawable.ic_add),
                        title = stringResource(R.string.abs_ereaders_add),
                        onClick = controller.editor::add,
                        enabled = !state.isSending,
                        trailing = {},
                    )
                }
            }
            state.error?.let { error ->
                item(key = "error") {
                    AfinityErrorBanner(
                        message = error.text(),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            item(key = "send") {
                LoadingButton(
                    loading = state.isSending,
                    text =
                        stringResource(
                            if (state.isSending) R.string.abs_notifications_testing
                            else R.string.action_send,
                        ),
                    onClick = { picked?.let { controller.send(it.name) } },
                    modifier = Modifier.padding(top = 12.dp),
                    enabled = picked != null,
                )
            }
        }
    }
}

@Composable
private fun SheetHeader(title: String, ebook: EbookFile, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val file =
        listOfNotNull(
                ebook.ebookFormat.uppercase(),
                ebook.metadata.size?.let { formatFileSize(context, it) },
            )
            .joinToString(", ")

    Column(modifier = modifier) {
        AfinitySheetTitle(
            text = stringResource(R.string.abs_send_ebook_action),
            horizontalPadding = 0.dp,
        )
        Text(
            text = "$title · $file",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EreaderOption(
    ereader: AbsEreader,
    isPicked: Boolean,
    isOwn: Boolean,
    enabled: Boolean,
    controller: AbsSendEbookController,
) {
    AfinityOptionRow(
        label = AnnotatedString(ereader.name),
        selected = isPicked,
        onClick = { controller.pick(ereader.name) },
        description = ereader.email,
        enabled = enabled,
        trailing =
            if (isOwn) {
                {
                    AdminRowButton(
                        iconRes = R.drawable.ic_edit,
                        contentDescription =
                            stringResource(R.string.cd_abs_ereaders_edit_fmt, ereader.name),
                        onClick = { controller.editor.edit(ereader) },
                        enabled = enabled,
                    )
                    AdminRemoveButton(
                        contentDescription =
                            stringResource(R.string.cd_abs_notifications_remove_fmt, ereader.name),
                        onClick = { controller.editor.askToRemove(ereader) },
                        enabled = enabled,
                    )
                }
            } else {
                null
            },
    )
}
