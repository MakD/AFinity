package com.makd.afinity.ui.tv.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.tvhome.TvNetwork
import com.makd.afinity.ui.components.AfinityMenuItem
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.tv.components.TvButton
import com.makd.afinity.ui.utils.ignoreHeldOkOnTv
import java.util.Date

val LocalIsTvHomeScreen = staticCompositionLocalOf { false }

@Composable
internal fun TvSystemButton(modifier: Modifier = Modifier) {
    var isOpen by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        AfinityTopBarButton(
            onClick = { isOpen = true },
            iconRes = R.drawable.ic_device_tv,
            contentDescription = stringResource(R.string.tv_system_title),
        )
        TvSystemMenu(expanded = isOpen, onDismissRequest = { isOpen = false })
    }
}

@Composable
internal fun TvAppsAndSystemButtons(onAllAppsClick: () -> Unit, modifier: Modifier = Modifier) {
    var isOpen by remember { mutableStateOf(false) }
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TvButton(
            text = stringResource(R.string.tv_apps_all),
            onClick = onAllAppsClick,
            iconRes = R.drawable.ic_layout_grid,
        )
        Box {
            TvButton(
                text = stringResource(R.string.tv_system_title),
                onClick = { isOpen = true },
                iconRes = R.drawable.ic_device_tv,
            )
            TvSystemMenu(expanded = isOpen, onDismissRequest = { isOpen = false })
        }
    }
}

@Composable
private fun TvSystemMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    viewModel: TvAppsViewModel = hiltViewModel(),
) {
    val inputs by viewModel.inputs.collectAsStateWithLifecycle()
    val network by viewModel.network.collectAsStateWithLifecycle()
    val open = rememberOpenOnTv()
    val closeAndOpen: (() -> Boolean) -> Unit = { action ->
        onDismissRequest()
        open(action)
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier.ignoreHeldOkOnTv(expanded),
    ) {
        if (inputs.isNotEmpty()) {
            Text(
                text = stringResource(R.string.tv_apps_inputs),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
            inputs.forEach { input ->
                AfinityMenuItem(
                    text = input.shownName(),
                    iconRes = input.icon,
                    onClick = { closeAndOpen { viewModel.open(input) } },
                    supportingText = input.device,
                )
            }
            HorizontalDivider()
        }
        AfinityMenuItem(
            text = stringResource(R.string.tv_system_network),
            iconRes =
                when (network) {
                    TvNetwork.WIFI -> R.drawable.ic_wifi
                    TvNetwork.CABLE -> R.drawable.ic_world
                    TvNetwork.NONE -> R.drawable.ic_cloud_off
                },
            onClick = { closeAndOpen(viewModel::openNetworkSettings) },
            supportingText =
                stringResource(
                    when (network) {
                        TvNetwork.WIFI -> R.string.tv_system_network_wifi
                        TvNetwork.CABLE -> R.string.tv_system_network_cable
                        TvNetwork.NONE -> R.string.tv_system_network_none
                    },
                ),
        )
        AfinityMenuItem(
            text = stringResource(R.string.tv_system_settings),
            iconRes = R.drawable.ic_settings,
            onClick = { closeAndOpen(viewModel::openTvSettings) },
        )
        AfinityMenuItem(
            text = stringResource(R.string.tv_system_own_home),
            iconRes = R.drawable.ic_home,
            onClick = { closeAndOpen(viewModel::openTvHome) },
        )
    }
}

@Composable
internal fun TvClock(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val time by
        produceState(initialValue = context.currentTime(), context) {
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(receiverContext: Context, intent: Intent) {
                        value = context.currentTime()
                    }
                }
            val changes =
                IntentFilter().apply {
                    addAction(Intent.ACTION_TIME_TICK)
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                }
            ContextCompat.registerReceiver(
                context,
                receiver,
                changes,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            value = context.currentTime()
            awaitDispose { context.unregisterReceiver(receiver) }
        }
    Text(
        text = time,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        modifier = modifier,
    )
}

private fun Context.currentTime(): String = DateFormat.getTimeFormat(this).format(Date())
