package com.makd.afinity.ui.music.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.repository.lastfm.PopularitySource
import com.makd.afinity.ui.utils.LocalLinksEnabled
import java.net.URLEncoder

@Composable
fun PopularityAttribution(
    source: PopularitySource,
    artistName: String?,
    musicBrainzId: String?,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val url =
        when (source) {
            PopularitySource.LAST_FM ->
                artistName
                    ?.takeIf { it.isNotBlank() }
                    ?.let { "https://www.last.fm/music/" + URLEncoder.encode(it, "UTF-8") }
                    ?: "https://www.last.fm"
            PopularitySource.LISTENBRAINZ ->
                musicBrainzId?.let { "https://listenbrainz.org/artist/$it/" }
                    ?: "https://listenbrainz.org"
        }
    val textRes =
        when (source) {
            PopularitySource.LAST_FM -> R.string.lastfm_attribution
            PopularitySource.LISTENBRAINZ -> R.string.listenbrainz_attribution
        }
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            modifier
                .clickable(enabled = LocalLinksEnabled.current) {
                    runCatching { uriHandler.openUri(url) }
                }
                .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}
