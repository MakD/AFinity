package com.makd.afinity.ui.components.filter

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.components.windowHeightDp
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.takeFocusOnTv

@Composable
fun FilterDialog(
    onClearAll: () -> Unit,
    onApply: () -> Unit,
    clearAllEnabled: Boolean = true,
    bodyBottomPadding: Dp = 16.dp,
    title: String = stringResource(R.string.discover_filter_title),
    content: @Composable ColumnScope.() -> Unit,
) {
    val maxDialogHeight = windowHeightDp() * 0.92f
    val currentOnApply by rememberUpdatedState(onApply)

    Dialog(
        onDismissRequest = { currentOnApply() },
        properties =
            afinityDialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = true,
            ),
    ) {
        Box(
            modifier =
                Modifier.fillMaxSize().imePadding().pointerInput(Unit) {
                    detectTapGestures { currentOnApply() }
                },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier =
                    Modifier.widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .heightIn(max = maxDialogHeight)
                        .padding(16.dp)
                        .takeFocusOnTv(enabled = true)
                        .pointerInput(Unit) { detectTapGestures {} },
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier =
                            Modifier.weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                                .padding(
                                    start = 24.dp,
                                    end = 24.dp,
                                    top = 24.dp,
                                    bottom = bodyBottomPadding,
                                ),
                    ) {
                        AfinityDialogTitle(text = title)
                        content()
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = onClearAll,
                            enabled = clearAllEnabled || LocalIsTelevision.current,
                        ) {
                            Text(stringResource(R.string.discover_filter_clear_all))
                        }
                        Button(onClick = onApply) { Text(stringResource(R.string.action_apply)) }
                    }
                }
            }
        }
    }
}
