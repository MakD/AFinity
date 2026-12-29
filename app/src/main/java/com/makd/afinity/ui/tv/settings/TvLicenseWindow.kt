package com.makd.afinity.ui.tv.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.tv.components.TvWindow
import com.makd.afinity.ui.utils.scrollTextOnTv
import com.makd.afinity.ui.utils.takeFocusOnTv
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.ui.compose.util.author
import com.mikepenz.aboutlibraries.ui.compose.util.strippedLicenseContent

private const val MAX_HEIGHT_FRACTION = 0.88f
private val WindowMaxWidth = 680.dp

@Composable
internal fun TvLicenseWindow(library: Library, onDismiss: () -> Unit) {
    val scrollState = rememberScrollState()
    val facts =
        remember(library) {
            listOfNotNull(
                    library.author.takeIf { it.isNotBlank() },
                    library.artifactVersion?.takeIf { it.isNotBlank() },
                    library.licenses.joinToString(", ") { it.name }.takeIf { it.isNotBlank() },
                )
                .joinToString(" · ")
        }
    val text =
        remember(library) {
            listOfNotNull(library.description, library.strippedLicenseContent)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n\n")
        }

    TvWindow(
        onDismiss = onDismiss,
        maxWidth = WindowMaxWidth,
        maxHeightFraction = MAX_HEIGHT_FRACTION,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AfinityDialogTitle(text = library.name)
            if (facts.isNotEmpty()) {
                Text(
                    text = facts,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (text.isNotEmpty()) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier.fillMaxWidth()
                            .takeFocusOnTv(enabled = true)
                            .scrollTextOnTv(scrollState, RoundedCornerShape(16.dp))
                            .verticalScroll(scrollState)
                            .padding(16.dp),
                )
            }
        }
    }
}
