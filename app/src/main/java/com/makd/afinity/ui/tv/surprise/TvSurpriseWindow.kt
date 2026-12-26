package com.makd.afinity.ui.tv.surprise

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.makd.afinity.R
import com.makd.afinity.ui.components.MediaItemGridCardPlaceholder
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.surprise.SURPRISE_COUNT
import com.makd.afinity.ui.surprise.SurpriseHeader
import com.makd.afinity.ui.surprise.SurpriseMessage
import com.makd.afinity.ui.surprise.SurprisePick
import com.makd.afinity.ui.surprise.SurprisePickCard
import com.makd.afinity.ui.surprise.SurpriseType
import com.makd.afinity.ui.surprise.SurpriseTypeChips
import com.makd.afinity.ui.surprise.SurpriseUiState
import com.makd.afinity.ui.surprise.surpriseShuffleLabel
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.tv.components.TvButton
import com.makd.afinity.ui.utils.takeFocusOnTv

private val WindowWidth = 640.dp
private val WindowPadding = 24.dp
private val CoverWidth = 150.dp

@Composable
internal fun TvSurpriseWindow(
    uiState: SurpriseUiState,
    onTypeClick: (SurpriseType?) -> Unit,
    onShuffleClick: () -> Unit,
    onPickClick: (SurprisePick) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = afinityDialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.widthIn(max = WindowWidth).fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(
                    modifier = Modifier.padding(vertical = WindowPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SurpriseHeader(
                        scopeName = uiState.scopeName,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = WindowPadding),
                    )
                    SurpriseTypeChips(uiState, onTypeClick, sidePadding = WindowPadding)
                    TvSurpriseCovers(uiState, onPickClick)
                    TvButton(
                        text = surpriseShuffleLabel(uiState),
                        onClick = onShuffleClick,
                        iconRes = R.drawable.ic_dice5,
                        loading = uiState.isLoading,
                    )
                }
            }
        }
    }
}

@Composable
private fun TvSurpriseCovers(uiState: SurpriseUiState, onPickClick: (SurprisePick) -> Unit) {
    val isEmpty = !uiState.isLoading && uiState.picks.isEmpty()
    var hasShownPicks by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.picks) { if (uiState.picks.isNotEmpty()) hasShownPicks = true }
    Box(
        modifier = Modifier.takeFocusOnTv(enabled = hasShownPicks),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            if (uiState.picks.isEmpty()) {
                repeat(SURPRISE_COUNT) {
                    MediaItemGridCardPlaceholder(
                        aspectRatio = CardDimensions.ASPECT_RATIO_PORTRAIT,
                        modifier = Modifier.width(CoverWidth).alpha(if (isEmpty) 0f else 1f),
                    )
                }
            } else {
                uiState.picks.forEach { pick ->
                    SurprisePickCard(
                        pick = pick,
                        onClick = { onPickClick(pick) },
                        modifier = Modifier.width(CoverWidth),
                    )
                }
            }
        }
        if (isEmpty) SurpriseMessage(uiState)
    }
}
