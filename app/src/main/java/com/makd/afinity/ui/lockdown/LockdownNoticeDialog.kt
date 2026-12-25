package com.makd.afinity.ui.lockdown

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.utils.LocalLinksEnabled
import com.makd.afinity.ui.utils.scrollTextOnTv
import com.makd.afinity.ui.utils.takeFocusOnTv

@Composable
fun LockdownNoticeDialog(onDismiss: () -> Unit) {
    val timeLeft by rememberLockdownTimeLeft()
    val shownTimeLeft = timeLeft ?: return
    val date = lockdownDateText()
    val linksEnabled = LocalLinksEnabled.current
    val uriHandler = LocalUriHandler.current
    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = afinityDialogProperties(dismissOnClickOutside = false),
        icon = {
            Icon(
                painter = painterResource(id = R.drawable.ic_alert_triangle),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = {
            AfinityDialogTitle(
                text = stringResource(R.string.lockdown_notice_title),
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                modifier =
                    Modifier.scrollTextOnTv(
                            state = scrollState,
                            shape = MaterialTheme.shapes.medium,
                            enabled = scrollState.canScrollForward || scrollState.canScrollBackward,
                        )
                        .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LockdownCountdown(timeLeft = shownTimeLeft)
                    Text(
                        text = date,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                NoticeText(stringResource(R.string.lockdown_notice_reason))
                NoticeText(stringResource(R.string.lockdown_notice_effect))
                NoticeText(stringResource(R.string.lockdown_notice_date_source))
                if (!linksEnabled) {
                    NoticeText(
                        stringResource(R.string.lockdown_read_more_at, KEEP_ANDROID_OPEN_ADDRESS),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.takeFocusOnTv(enabled = true)) {
                Text(text = stringResource(R.string.action_got_it))
            }
        },
        dismissButton =
            if (linksEnabled) {
                {
                    TextButton(
                        onClick = {
                            runCatching { uriHandler.openUri(KEEP_ANDROID_OPEN_URL) }
                                .onSuccess { onDismiss() }
                        },
                    ) {
                        Text(text = stringResource(R.string.action_learn_more))
                    }
                }
            } else {
                null
            },
    )
}

@Composable
private fun NoticeText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium)
}
