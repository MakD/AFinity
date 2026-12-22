package com.makd.afinity.ui.player.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.components.AfinityModalBottomSheet
import com.makd.afinity.ui.components.ModalSideSheet
import com.makd.afinity.ui.components.rememberAfinitySheetState
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.takeFocusOnTv

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSheet(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    takesFocus: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    PlayerSheet(
        onDismissRequest = onDismissRequest,
        title = title,
        sheetState = rememberAfinitySheetState(),
        modifier = modifier,
        takesFocus = takesFocus,
        content = content,
    )
}

@ExperimentalMaterial3Api
@Composable
fun PlayerSheet(
    onDismissRequest: () -> Unit,
    title: String,
    sheetState: SheetState,
    modifier: Modifier = Modifier,
    takesFocus: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalIsTelevision.current) {
        ModalSideSheet(onDismissRequest = onDismissRequest, title = title, modifier = modifier) {
            Column(
                modifier =
                    Modifier.fillMaxSize().padding(top = 24.dp).takeFocusOnTv(enabled = takesFocus),
                content = content,
            )
        }
    } else {
        AfinityModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState,
            content = content,
        )
    }
}
