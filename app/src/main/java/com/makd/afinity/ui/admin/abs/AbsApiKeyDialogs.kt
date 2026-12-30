package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsApiKey
import com.makd.afinity.data.models.audiobookshelf.AbsNewApiKey
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.ui.admin.components.AdminDateField
import com.makd.afinity.ui.admin.components.AdminDropdownField
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinitySwitchRow
import com.makd.afinity.ui.components.AfinityTextField
import java.time.LocalDate

@Composable
internal fun NewAbsApiKeyDialog(
    users: List<AbsUser>,
    onConfirm: (AbsNewApiKey) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var userId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastDay by rememberSaveable { mutableStateOf<String?>(null) }
    var isActive by rememberSaveable { mutableStateOf(true) }
    val tomorrow = remember { LocalDate.now().plusDays(1) }
    val chosenUser = users.firstOrNull { it.id == userId }

    AfinityConfirmDialog(
        title = stringResource(R.string.api_key_new_title),
        message = null,
        confirmLabel = stringResource(R.string.action_create),
        destructive = false,
        enabled = name.isNotBlank() && chosenUser != null,
        onConfirm = {
            if (chosenUser != null) {
                onConfirm(
                    AbsNewApiKey(
                        name = name.trim(),
                        userId = chosenUser.id,
                        lastDay = lastDay?.let(LocalDate::parse),
                        isActive = isActive,
                    ),
                )
            }
        },
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.abs_api_key_name_label),
            )
            ApiKeyUserField(users = users, selected = chosenUser, onSelect = { userId = it.id })
            AdminDateField(
                label = stringResource(R.string.abs_api_key_expires_label),
                value = lastDay,
                onPick = { lastDay = it },
                clearable = true,
                modifier = Modifier.fillMaxWidth(),
                firstDay = tomorrow,
                supportingText = stringResource(R.string.abs_api_key_new_help),
            )
            ApiKeySwitch(isActive = isActive, onChange = { isActive = it })
        },
    )
}

@Composable
internal fun EditAbsApiKeyDialog(
    key: AbsApiKey,
    users: List<AbsUser>,
    onConfirm: (userId: String?, isActive: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var userId by rememberSaveable { mutableStateOf(key.userId) }
    var isActive by rememberSaveable { mutableStateOf(key.isActive) }

    AfinityConfirmDialog(
        title = stringResource(R.string.abs_api_key_edit_title),
        subject = key.name,
        message = null,
        confirmLabel = stringResource(R.string.action_save),
        destructive = false,
        enabled = userId != key.userId || isActive != key.isActive,
        onConfirm = { onConfirm(userId, isActive) },
        onDismiss = onDismiss,
        extra = {
            ApiKeyUserField(
                users = users,
                selected = users.firstOrNull { it.id == userId },
                onSelect = { userId = it.id },
            )
            ApiKeySwitch(isActive = isActive, onChange = { isActive = it })
        },
    )
}

@Composable
private fun ApiKeyUserField(
    users: List<AbsUser>,
    selected: AbsUser?,
    onSelect: (AbsUser) -> Unit,
) {
    AdminDropdownField(
        label = stringResource(R.string.abs_api_key_acts_as_label),
        valueLabel = selected?.username.orEmpty(),
        entries =
            users.map { user ->
                val role =
                    stringResource(
                        if (user.isRoot) R.string.abs_role_root else user.accountType.labelRes,
                    )
                "${user.username} · $role" to user
            },
        isSelected = { it.id == selected?.id },
        onSelect = onSelect,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ApiKeySwitch(isActive: Boolean, onChange: (Boolean) -> Unit) {
    AfinitySwitchRow(checked = isActive, onCheckedChange = onChange) {
        Text(
            text = stringResource(R.string.abs_api_key_turned_on),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
    }
}
