package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.makd.afinity.R

@Composable
fun AfinityErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    iconDescription: String? = null,
    actionLabel: String = stringResource(R.string.action_retry),
    actionEnabled: Boolean = true,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier.padding(
                    start = 16.dp,
                    end = if (onAction == null) 16.dp else 4.dp,
                    top = if (onAction == null) 12.dp else 4.dp,
                    bottom = if (onAction == null) 12.dp else 4.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_exclamation_circle),
                contentDescription = iconDescription,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier =
                    Modifier.weight(1f).padding(vertical = if (onAction == null) 0.dp else 8.dp),
            ) {
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(text = message, style = MaterialTheme.typography.bodyMedium)
            }
            if (onAction != null) {
                TextButton(
                    onClick = onAction,
                    enabled = actionEnabled,
                    colors =
                        ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            disabledContentColor =
                                MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.38f),
                        ),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
