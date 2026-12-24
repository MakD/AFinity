package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.utils.LocalIsTelevision

@Composable
fun FieldWithActions(
    actions: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
    insidePadding: PaddingValues = PaddingValues(),
    field: @Composable (modifier: Modifier, trailingIcon: (@Composable () -> Unit)?) -> Unit,
) {
    if (LocalIsTelevision.current) {
        Row(modifier = modifier) {
            field(Modifier.weight(1f), null)
            if (actions != null) {
                Box(
                    modifier = Modifier.height(TextFieldDefaults.MinHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    actions(Modifier.padding(start = 8.dp))
                }
            }
        }
    } else {
        field(modifier, actions?.let { content -> { content(Modifier.padding(insidePadding)) } })
    }
}
