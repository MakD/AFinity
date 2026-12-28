package com.makd.afinity.ui.tv.surprise

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.MediaItemGridCardPlaceholder
import com.makd.afinity.ui.components.ModalSideSheet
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

private val SheetPadding = 24.dp

@Composable
internal fun TvSurpriseSheet(
    uiState: SurpriseUiState,
    onTypeClick: (SurpriseType?) -> Unit,
    onShuffleClick: () -> Unit,
    onPickClick: (SurprisePick) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalSideSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.random_item_surprise),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = SheetPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SurpriseHeader(
                scopeName = uiState.scopeName,
                modifier = Modifier.fillMaxWidth().padding(horizontal = SheetPadding),
            )
            SurpriseTypeChips(uiState, onTypeClick, sidePadding = SheetPadding)
            TvSurpriseCovers(uiState, onPickClick)
            TvButton(
                text = surpriseShuffleLabel(uiState),
                onClick = onShuffleClick,
                modifier = Modifier.padding(horizontal = SheetPadding),
                iconRes = R.drawable.ic_dice5,
                loading = uiState.isLoading,
            )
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
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = SheetPadding),
            horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        ) {
            repeat(SURPRISE_COUNT) { index ->
                val pick = uiState.picks.getOrNull(index)
                when {
                    pick != null ->
                        SurprisePickCard(
                            pick = pick,
                            onClick = { onPickClick(pick) },
                            modifier = Modifier.weight(1f),
                        )
                    uiState.picks.isEmpty() ->
                        MediaItemGridCardPlaceholder(
                            aspectRatio = CardDimensions.ASPECT_RATIO_PORTRAIT,
                            modifier = Modifier.weight(1f).alpha(if (isEmpty) 0f else 1f),
                        )
                    else -> Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        if (isEmpty) SurpriseMessage(uiState, Modifier.padding(horizontal = SheetPadding))
    }
}
