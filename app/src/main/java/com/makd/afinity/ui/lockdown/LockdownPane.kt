package com.makd.afinity.ui.lockdown

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.PaneSubPageFrame
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.utils.LocalLinksEnabled
import com.makd.afinity.ui.utils.scrollTextOnTv

private val CountdownMaxWidth = 480.dp

@Composable
fun LockdownPane(onBackClick: () -> Unit, showBackButton: Boolean) {
    val timeLeft = rememberLockdownTimeLeft()
    val hasEnded by remember(timeLeft) { derivedStateOf { timeLeft.value == null } }
    val date = lockdownDateText()

    PaneSubPageFrame(
        title = stringResource(R.string.lockdown_title),
        onBack = onBackClick,
        showBackButton = showBackButton,
    ) {
        val scrollState = rememberScrollState()
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .scrollTextOnTv(
                        state = scrollState,
                        shape = RoundedCornerShape(16.dp),
                        inset = 8.dp,
                    )
                    .verticalScroll(scrollState)
                    .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (hasEnded) {
                    EndedContent(date = date)
                } else {
                    CountingContent(timeLeft = { timeLeft.value }, date = date)
                }
            }
            KeepAndroidOpenLink()
        }
    }
}

@Composable
fun lockdownSummaryText(): String {
    val timeLeft = rememberLockdownTimeLeft()
    val days by remember(timeLeft) { derivedStateOf { timeLeft.value?.days } }
    val meaning = stringResource(R.string.lockdown_effect_title)
    return days?.let {
        stringResource(R.string.lockdown_summary, lockdownDaysLeftText(it), meaning)
    } ?: meaning
}

@Composable
private fun CountingContent(timeLeft: () -> LockdownTimeLeft?, date: String) {
    Column(
        modifier = Modifier.widthIn(max = CountdownMaxWidth),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        timeLeft()?.let { LockdownCountdown(timeLeft = it) }
        Text(
            text = stringResource(R.string.lockdown_until, date),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    InfoSection(
        title = stringResource(R.string.lockdown_change_title),
        body = stringResource(R.string.lockdown_change_body),
    )
    InfoSection(
        title = stringResource(R.string.lockdown_effect_title),
        body = stringResource(R.string.lockdown_effect_body),
    )
    InfoSection(
        title = stringResource(R.string.lockdown_options_title),
        body = stringResource(R.string.lockdown_options_body),
    )
    InfoSection(
        title = stringResource(R.string.lockdown_date_title),
        body = stringResource(R.string.lockdown_date_body, date),
    )
}

@Composable
private fun EndedContent(date: String) {
    Text(
        text = stringResource(R.string.lockdown_ended, date),
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
    )
    InfoSection(
        title = stringResource(R.string.lockdown_change_title),
        body = stringResource(R.string.lockdown_ended_change_body),
    )
    InfoSection(
        title = stringResource(R.string.lockdown_ended_options_title),
        body = stringResource(R.string.lockdown_options_body),
    )
}

@Composable
private fun InfoSection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun KeepAndroidOpenLink() {
    val uriHandler = LocalUriHandler.current
    val openWebsite: () -> Unit = { runCatching { uriHandler.openUri(KEEP_ANDROID_OPEN_URL) } }
    SettingsGroup {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_world),
            title = stringResource(R.string.lockdown_keep_android_open),
            subtitle = KEEP_ANDROID_OPEN_ADDRESS,
            onClick = openWebsite.takeIf { LocalLinksEnabled.current },
        )
    }
}
