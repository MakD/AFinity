package com.makd.afinity.ui.rewind

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R

private val ActionHeight = 56.dp
private val ActionGap = 10.dp
private val PairButtonWidth = 128.dp
private val ReplayLabelMinWidth = 460.dp
private val TonalContainer = Color.White.copy(alpha = 0.12f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RewindFinaleActions(
    accent: Color,
    onAccent: Color,
    enabled: Boolean,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onWatchAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val replayLabel = maxWidth >= ReplayLabelMinWidth
        val pairWidth =
            ((maxWidth - ActionHeight - ActionGap * 2) / 2).coerceIn(0.dp, PairButtonWidth)
        val watchAgain = stringResource(R.string.rewind_watch_again)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ActionGap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onShare,
                enabled = enabled,
                colors =
                    ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.width(pairWidth).heightIn(min = ActionHeight),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_share),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.rewind_share),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            Button(
                onClick = onSave,
                enabled = enabled,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = TonalContainer,
                        contentColor = Color.White,
                    ),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.width(pairWidth).heightIn(min = ActionHeight),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_download),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.rewind_save),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            if (replayLabel) {
                Button(
                    onClick = onWatchAgain,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = TonalContainer,
                            contentColor = Color.White,
                        ),
                    modifier = Modifier.heightIn(min = ActionHeight),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_rotate),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = watchAgain,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            } else {
                TooltipBox(
                    positionProvider =
                        TooltipDefaults.rememberTooltipPositionProvider(
                            TooltipAnchorPosition.Above,
                        ),
                    tooltip = { PlainTooltip { Text(watchAgain) } },
                    state = rememberTooltipState(),
                ) {
                    FilledIconButton(
                        onClick = onWatchAgain,
                        colors =
                            IconButtonDefaults.filledIconButtonColors(
                                containerColor = TonalContainer,
                                contentColor = Color.White,
                            ),
                        modifier = Modifier.size(ActionHeight),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_rotate),
                            contentDescription = watchAgain,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
