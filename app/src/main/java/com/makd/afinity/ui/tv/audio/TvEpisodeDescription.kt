package com.makd.afinity.ui.tv.audio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import com.makd.afinity.ui.components.ModalSideSheet
import com.makd.afinity.ui.utils.scrollTextOnTv
import com.makd.afinity.ui.utils.takeFocusOnTv

@Composable
internal fun TvEpisodeDescription(title: String, html: String, onDismiss: () -> Unit) {
    val scrollState = rememberScrollState()
    val text =
        remember(html) {
            HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
        }
    ModalSideSheet(onDismissRequest = onDismiss, title = title) {
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .padding(12.dp)
                    .takeFocusOnTv(enabled = true)
                    .scrollTextOnTv(state = scrollState, shape = RoundedCornerShape(20.dp))
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
