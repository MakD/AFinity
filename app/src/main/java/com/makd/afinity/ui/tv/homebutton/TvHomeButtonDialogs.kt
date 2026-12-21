package com.makd.afinity.ui.tv.homebutton

import android.os.SystemClock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.utils.takeFocusOnTv
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

private const val MILLIS_PER_SECOND = 1_000

@Composable
fun TvHomeButtonDialogs(viewModel: TvHomeButtonViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val trialEndsAt = state.trialEndsAt

    if (trialEndsAt != null) {
        KeepDialog(
            trialEndsAt = trialEndsAt,
            onKeep = viewModel::keep,
            onGoBack = viewModel::turnOff,
        )
    } else if (state.stoppedItself) {
        StoppedDialog(onDismiss = viewModel::onStopNoticeSeen)
    }
}

@Composable
private fun KeepDialog(trialEndsAt: Long, onKeep: () -> Unit, onGoBack: () -> Unit) {
    val secondsLeft by
        produceState(initialValue = secondsUntil(trialEndsAt), trialEndsAt) {
            while (value > 0) {
                delay(1.seconds)
                value = secondsUntil(trialEndsAt)
            }
        }

    AlertDialog(
        properties = afinityDialogProperties(dismissOnClickOutside = false),
        onDismissRequest = onGoBack,
        title = { AfinityDialogTitle(text = stringResource(R.string.home_button_keep_title)) },
        text = {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.home_button_keep_message,
                        secondsLeft,
                        secondsLeft,
                    ),
            )
        },
        confirmButton = {
            TextButton(onClick = onKeep, modifier = Modifier.takeFocusOnTv(enabled = true)) {
                Text(stringResource(R.string.home_button_keep))
            }
        },
        dismissButton = {
            TextButton(onClick = onGoBack) {
                Text(stringResource(R.string.home_button_go_back))
            }
        },
    )
}

@Composable
private fun StoppedDialog(onDismiss: () -> Unit) {
    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = onDismiss,
        title = { AfinityDialogTitle(text = stringResource(R.string.home_button_stopped_title)) },
        text = { Text(stringResource(R.string.home_button_stopped_message)) },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.takeFocusOnTv(enabled = true)) {
                Text(stringResource(R.string.action_ok))
            }
        },
    )
}

private fun secondsUntil(time: Long): Int =
    ((time - SystemClock.elapsedRealtime()).coerceAtLeast(0L) / MILLIS_PER_SECOND).toInt()
