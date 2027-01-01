package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_TEST_EVENT
import com.makd.afinity.data.models.audiobookshelf.appriseServiceName
import com.makd.afinity.ui.admin.components.AdminNumberDialog
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.util.isHttpAddress

private val LIMIT_RANGE = 0..Int.MAX_VALUE

private enum class EventText(
    @param:StringRes val titleRes: Int,
    @param:StringRes val helpRes: Int,
) {
    EPISODE(
        R.string.abs_notifications_event_episode,
        R.string.abs_notifications_event_episode_help,
    ),
    BACKUP_DONE(
        R.string.abs_notifications_event_backup_done,
        R.string.abs_notifications_event_backup_done_help,
    ),
    BACKUP_FAILED(
        R.string.abs_notifications_event_backup_failed,
        R.string.abs_notifications_event_backup_failed_help,
    ),
    FEED_FAILED(
        R.string.abs_notifications_event_feed_failed,
        R.string.abs_notifications_event_feed_failed_help,
    ),
    FEED_OFF(
        R.string.abs_notifications_event_feed_off,
        R.string.abs_notifications_event_feed_off_help,
    ),
    TEST(R.string.abs_notifications_event_test, R.string.abs_notifications_event_test_help),
}

private fun eventText(eventName: String): EventText? =
    when (eventName) {
        "onPodcastEpisodeDownloaded" -> EventText.EPISODE
        "onBackupCompleted" -> EventText.BACKUP_DONE
        "onBackupFailed" -> EventText.BACKUP_FAILED
        "onRSSFeedFailed" -> EventText.FEED_FAILED
        "onRSSFeedDisabled" -> EventText.FEED_OFF
        ABS_TEST_EVENT -> EventText.TEST
        else -> null
    }

@Composable
internal fun notificationEventTitle(eventName: String): String =
    eventText(eventName)?.let { stringResource(it.titleRes) } ?: eventName

@Composable
internal fun notificationEventHelp(eventName: String, serverText: String?): String? =
    eventText(eventName)?.let { stringResource(it.helpRes) } ?: serverText

@Composable
internal fun AppriseServerDialog(
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(current) }
    val address = text.trim()
    val isValid = address.isEmpty() || isHttpAddress(address)

    AfinityConfirmDialog(
        title = stringResource(R.string.abs_notifications_apprise_address),
        message = null,
        confirmLabel = stringResource(R.string.action_save),
        destructive = false,
        enabled = isValid && address != current,
        onConfirm = { onConfirm(address) },
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.abs_notifications_address),
                isError = !isValid,
                supportingText =
                    stringResource(
                        if (isValid) R.string.abs_notifications_apprise_address_help
                        else R.string.plugin_repository_url_hint,
                    ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
        },
    )
}

@Composable
internal fun FailedTriesDialog(current: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    AdminNumberDialog(
        title = stringResource(R.string.abs_notifications_failed_tries),
        label = stringResource(R.string.abs_notifications_failed_tries_label),
        help = stringResource(R.string.abs_notifications_failed_tries_help),
        invalidText = stringResource(R.string.abs_notifications_number_invalid),
        range = LIMIT_RANGE,
        current = current,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun WaitingMessagesDialog(
    current: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AdminNumberDialog(
        title = stringResource(R.string.abs_notifications_queue),
        label = stringResource(R.string.abs_notifications_queue_label),
        help = stringResource(R.string.abs_notifications_queue_help),
        invalidText = stringResource(R.string.abs_notifications_number_invalid),
        range = LIMIT_RANGE,
        current = current,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun ServiceAddressDialog(
    current: String?,
    taken: List<String>,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(current) { mutableStateOf(current.orEmpty()) }
    val address = text.trim()
    val isValid = appriseServiceName(address).isNotEmpty()
    val isTaken = address != current && address in taken

    AfinityConfirmDialog(
        title =
            stringResource(
                if (current == null) R.string.abs_notifications_add_address
                else R.string.abs_notifications_edit_address,
            ),
        message = null,
        confirmLabel =
            stringResource(if (current == null) R.string.action_add else R.string.action_save),
        destructive = false,
        enabled = isValid && !isTaken && address != current,
        onConfirm = { onConfirm(address) },
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.abs_notifications_address),
                isError = address.isNotEmpty() && (!isValid || isTaken),
                supportingText =
                    stringResource(
                        if (isTaken) R.string.abs_notifications_address_taken
                        else R.string.abs_notifications_address_help,
                    ),
                keyboardOptions =
                    KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
            )
        },
    )
}
