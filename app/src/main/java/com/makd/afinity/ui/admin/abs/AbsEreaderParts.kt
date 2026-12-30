package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEreader
import com.makd.afinity.data.models.audiobookshelf.AbsEreaderAccess
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.ui.admin.components.AdminDropdownField
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityToggleChip

@get:StringRes
private val AbsEreaderAccess.labelRes: Int
    get() =
        when (this) {
            AbsEreaderAccess.ADMINS -> R.string.abs_ereaders_who_admins
            AbsEreaderAccess.USERS -> R.string.abs_ereaders_who_users
            AbsEreaderAccess.EVERYONE -> R.string.abs_ereaders_who_everyone
            AbsEreaderAccess.SELECTED -> R.string.abs_ereaders_who_selected
        }

@Composable
internal fun ereaderAccessLabel(ereader: AbsEreader, users: List<AbsUser>): String =
    if (ereader.access == AbsEreaderAccess.SELECTED) {
        users
            .filter { it.id in ereader.userIds }
            .joinToString { it.username }
            .ifEmpty { stringResource(R.string.abs_ereaders_who_selected) }
    } else {
        stringResource(ereader.access.labelRes)
    }

@Composable
internal fun AbsEreaderPanels(
    editor: AbsEreaderEditor,
    users: List<AbsUser> = emptyList(),
    canPickPeople: Boolean = false,
) {
    val state by editor.state.collectAsStateWithLifecycle()

    when (val panel = state.panel) {
        null -> Unit
        is AbsEreaderPanel.Edit ->
            EreaderDialog(
                current = panel.current,
                state = state,
                users = users,
                canPickPeople = canPickPeople,
                onConfirm = editor::save,
                onDismiss = editor::dismiss,
            )
        is AbsEreaderPanel.Remove ->
            AfinityConfirmDialog(
                title = stringResource(R.string.abs_ereaders_remove_title),
                subject = panel.ereader.name,
                message = stringResource(R.string.abs_ereaders_remove_message),
                confirmLabel = stringResource(R.string.action_remove),
                working = state.isBusy,
                warning = state.error?.text(),
                onConfirm = editor::remove,
                onDismiss = editor::dismiss,
            )
    }
}

@Composable
private fun EreaderDialog(
    current: AbsEreader?,
    state: AbsEreaderEditorState,
    users: List<AbsUser>,
    canPickPeople: Boolean,
    onConfirm: (AbsEreader) -> Unit,
    onDismiss: () -> Unit,
) {
    var typedName by rememberSaveable { mutableStateOf(current?.name.orEmpty()) }
    var typedEmail by rememberSaveable { mutableStateOf(current?.email.orEmpty()) }
    var access by rememberSaveable { mutableStateOf(current?.access ?: AbsEreaderAccess.ADMINS) }
    var pickedIds by rememberSaveable { mutableStateOf(current?.userIds.orEmpty()) }
    val name = typedName.trim()
    val email = typedEmail.trim()
    val isTaken = name.isNotEmpty() && name == state.takenName
    val userIds =
        when {
            access != AbsEreaderAccess.SELECTED -> emptyList()
            users.isEmpty() -> pickedIds
            else -> pickedIds.filter { id -> users.any { it.id == id } }
        }
    val isMissingPeople = canPickPeople && access == AbsEreaderAccess.SELECTED && userIds.isEmpty()

    AfinityConfirmDialog(
        title =
            stringResource(
                if (current == null) R.string.abs_ereaders_new else R.string.abs_ereaders_edit,
            ),
        message = null,
        confirmLabel =
            stringResource(if (current == null) R.string.action_add else R.string.action_save),
        destructive = false,
        enabled = name.isNotEmpty() && email.isNotEmpty() && !isTaken && !isMissingPeople,
        working = state.isBusy,
        warning = state.error?.text(),
        onConfirm = {
            onConfirm(
                AbsEreader(
                    name = name,
                    email = email,
                    accessKey = access.key,
                    userIds = userIds,
                ),
            )
        },
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = typedName,
                onValueChange = { typedName = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.label_name),
                enabled = !state.isBusy,
                isError = isTaken,
                supportingText =
                    if (isTaken) stringResource(R.string.abs_ereaders_name_taken) else null,
            )
            AfinityTextField(
                value = typedEmail,
                onValueChange = { typedEmail = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.abs_ereaders_email),
                enabled = !state.isBusy,
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        autoCorrectEnabled = false,
                    ),
            )
            if (canPickPeople) {
                AdminDropdownField(
                    label = stringResource(R.string.abs_ereaders_who),
                    valueLabel = stringResource(access.labelRes),
                    entries = AbsEreaderAccess.entries.map { stringResource(it.labelRes) to it },
                    isSelected = { it == access },
                    onSelect = { access = it },
                )
                if (access == AbsEreaderAccess.SELECTED) {
                    PeopleChips(
                        users = users,
                        pickedIds = userIds,
                        enabled = !state.isBusy,
                        onPickedChange = { pickedIds = it },
                    )
                }
            }
        },
    )
}

@Composable
private fun PeopleChips(
    users: List<AbsUser>,
    pickedIds: List<String>,
    enabled: Boolean,
    onPickedChange: (List<String>) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.abs_ereaders_pick_people),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            users.forEach { user ->
                key(user.id) {
                    AfinityToggleChip(
                        label = user.username,
                        selected = user.id in pickedIds,
                        onSelectedChange = { isPicked ->
                            onPickedChange(
                                if (isPicked) pickedIds + user.id else pickedIds - user.id,
                            )
                        },
                        enabled = enabled,
                    )
                }
            }
        }
    }
}
