package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsMediaShare
import com.makd.afinity.data.models.audiobookshelf.AbsShareUnit
import com.makd.afinity.data.models.audiobookshelf.absSharePath
import com.makd.afinity.ui.admin.components.AdminCodeBox
import com.makd.afinity.ui.admin.components.AdminDropdownField
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.components.AfinityErrorBanner
import com.makd.afinity.ui.components.AfinitySheetTitle
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.settings.servers.components.SessionSheetHost
import com.makd.afinity.ui.utils.LocalIsTelevision

@get:StringRes
private val AbsShareUnit.labelRes: Int
    get() =
        when (this) {
            AbsShareUnit.MINUTES -> R.string.abs_share_minutes
            AbsShareUnit.HOURS -> R.string.task_schedule_limit_hours_label
            AbsShareUnit.DAYS -> R.string.pref_next_up_max_days_label
        }

@Composable
internal fun AbsShareSheet(controller: AbsShareController) {
    val state by controller.state.collectAsStateWithLifecycle()
    if (!state.isOpen) return
    val title = stringResource(R.string.abs_share_title)

    SessionSheetHost(title = title, onDismiss = controller::dismiss) { modifier ->
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    AfinitySheetTitle(text = title, horizontalPadding = 0.dp)
                    Text(
                        text = stringResource(R.string.abs_share_summary),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.error?.let { AfinityErrorBanner(message = it.text()) }
                    val share = state.share
                    when {
                        share != null -> OpenShare(share, state, controller)
                        state.item != null -> NewShare(state, controller)
                        state.loadFailed ->
                            AdminStateMessage(
                                iconRes = R.drawable.ic_cloud_off,
                                title = title,
                                message = stringResource(R.string.abs_share_load_failed),
                                actionText = stringResource(R.string.action_retry),
                                onAction = controller::load,
                            )
                        else ->
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenShare(
    share: AbsMediaShare,
    state: AbsShareUiState,
    controller: AbsShareController,
) {
    val address = state.address + absSharePath(share.slug)
    val endsAt = share.endsAt
    AdminCodeBox(text = address)
    if (!LocalIsTelevision.current) {
        AbsAddressActions(
            address = address,
            clipboardLabel = stringResource(R.string.abs_share_title),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ShareFact(
            if (endsAt == null) stringResource(R.string.abs_share_never_ends)
            else stringResource(R.string.abs_share_ends_fmt, absMomentLabel(endsAt)),
        )
        if (share.isDownloadable) ShareFact(stringResource(R.string.abs_share_downloadable))
    }
    AbsDangerButton(
        label = stringResource(R.string.abs_share_stop),
        onClick = controller::close,
        enabled = !state.isBusy,
    )
}

@Composable
private fun ShareFact(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun NewShare(state: AbsShareUiState, controller: AbsShareController) {
    val form = state.form
    val endsAt = remember(form.amount, form.unit) { form.endsAt(System.currentTimeMillis()) }
    AfinityTextField(
        value = form.slug,
        onValueChange = controller::setSlug,
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.abs_share_slug),
        supportingText = state.address + absSharePath(form.slug),
        enabled = !state.isBusy,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AfinityTextField(
                value = form.amount,
                onValueChange = controller::setAmount,
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.abs_share_ends_after),
                enabled = !state.isBusy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            AdminDropdownField(
                label = stringResource(R.string.abs_share_unit),
                valueLabel = stringResource(form.unit.labelRes),
                entries = AbsShareUnit.entries.map { stringResource(it.labelRes) to it },
                isSelected = { it == form.unit },
                onSelect = controller::setUnit,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text =
                if (endsAt == null) stringResource(R.string.abs_share_never_ends)
                else stringResource(R.string.abs_share_ends_preview_fmt, absMomentLabel(endsAt)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    SettingsSwitchItem(
        title = stringResource(R.string.abs_share_allow_download),
        subtitle = stringResource(R.string.abs_share_allow_download_summary),
        checked = form.isDownloadable,
        onCheckedChange = controller::setDownloadable,
        enabled = !state.isBusy,
    )
    Button(
        onClick = controller::create,
        enabled = !state.isBusy && form.slug.isNotEmpty(),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(text = stringResource(R.string.abs_share_create))
    }
}
