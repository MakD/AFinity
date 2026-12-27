package com.makd.afinity.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R

private val MenuIconSize = 20.dp

@Composable
fun AfinityMenuItem(
    text: String,
    @DrawableRes iconRes: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    iconTint: Color? = null,
    enabled: Boolean = true,
    trailingText: String? = null,
    supportingText: String? = null,
    selected: Boolean = false,
) {
    val errorColor = MaterialTheme.colorScheme.error
    val defaultIconTint =
        when {
            destructive -> errorColor
            selected -> MaterialTheme.colorScheme.primary
            else -> LocalContentColor.current
        }
    DropdownMenuItem(
        text = {
            val label: @Composable () -> Unit = {
                Text(text = text, color = if (destructive) errorColor else Color.Unspecified)
            }
            if (supportingText == null) {
                label()
            } else {
                Column {
                    label()
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        leadingIcon = {
            if (iconRes != null) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = iconTint ?: defaultIconTint,
                    modifier = Modifier.size(MenuIconSize),
                )
            } else {
                Spacer(modifier = Modifier.size(MenuIconSize))
            }
        },
        trailingIcon =
            when {
                trailingText != null -> {
                    {
                        Text(
                            text = trailingText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                selected -> {
                    {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                else -> null
            },
    )
}
