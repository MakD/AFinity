package com.makd.afinity.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.util.isInsecurePublicUrl

@Composable
fun InsecureConnectionBanner(serverUrl: String) {
    val showWarning = remember(serverUrl) { isInsecurePublicUrl(serverUrl) }

    AnimatedVisibility(
        visible = showWarning,
        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
    ) {
        AfinityErrorBanner(
            message = stringResource(R.string.warning_http_insecure),
            iconDescription = stringResource(R.string.cd_security_warning),
            modifier = Modifier.padding(bottom = 16.dp),
        )
    }
}
