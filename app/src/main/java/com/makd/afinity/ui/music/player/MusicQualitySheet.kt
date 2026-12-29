package com.makd.afinity.ui.music.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.player.MusicQuality
import com.makd.afinity.ui.components.AfinityOptionRow
import com.makd.afinity.ui.player.components.PlayerSheet
import com.makd.afinity.ui.player.components.musicQualityLabel
import com.makd.afinity.ui.utils.takeFocusOnTv

@Composable
fun MusicQualitySheet(
    currentQuality: MusicQuality,
    onSelect: (MusicQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    PlayerSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.music_player_quality_title),
        takesFocus = false,
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 48.dp),
        ) {
            Text(
                text = stringResource(R.string.music_player_quality_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.music_quality_sheet_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(16.dp))

            MusicQuality.options().forEach { option ->
                val selected = option.maxBitrate == currentQuality.maxBitrate
                AfinityOptionRow(
                    label = musicQualityLabel(option),
                    selected = selected,
                    onClick = {
                        onSelect(option)
                        onDismiss()
                    },
                    modifier = Modifier.takeFocusOnTv(enabled = selected),
                )
            }
        }
    }
}
