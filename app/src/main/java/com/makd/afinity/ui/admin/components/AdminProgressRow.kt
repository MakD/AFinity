package com.makd.afinity.ui.admin.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.components.SettingsItem

private const val FULL_PERCENT = 100f

@Composable
internal fun AdminProgressRow(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    percent: Int? = null,
) {
    val barModifier =
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp).height(4.dp)

    SettingsItem(icon = painterResource(id = iconRes), title = title, subtitle = subtitle)
    if (percent == null) {
        LinearProgressIndicator(modifier = barModifier)
    } else {
        LinearProgressIndicator(progress = { percent / FULL_PERCENT }, modifier = barModifier)
    }
}
