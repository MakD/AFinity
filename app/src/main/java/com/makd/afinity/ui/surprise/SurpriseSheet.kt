package com.makd.afinity.ui.surprise

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.navigation.LocalSideSheetEnabled
import com.makd.afinity.ui.components.AfinityModalBottomSheet
import com.makd.afinity.ui.components.MediaItemGridCardPlaceholder
import com.makd.afinity.ui.components.ModalSideSheet
import com.makd.afinity.ui.components.isCompactHeightWindow
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.theme.CardDimensions

private val SheetPadding = 24.dp
private val SidePanelCoverWidth = 100.dp
private val WideSheetWidth = 600.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SurpriseSheet(
    uiState: SurpriseUiState,
    onTypeClick: (SurpriseType?) -> Unit,
    onShuffleClick: () -> Unit,
    onPickClick: (SurprisePick) -> Unit,
    onDismiss: () -> Unit,
) {
    val isSidePanel =
        LocalSideSheetEnabled.current && isLandscapeWindow() && isCompactHeightWindow()
    val isWide = !isSidePanel && windowWidthDp() >= WideSheetWidth
    val body =
        @Composable { modifier: Modifier ->
            SurpriseSheetBody(
                uiState = uiState,
                coverWidth =
                    when {
                        isSidePanel -> SidePanelCoverWidth
                        isWide -> MaxCoverWidth
                        else -> Dp.Unspecified
                    },
                gap = if (isWide) 32.dp else CardDimensions.RowGap,
                isWideButton = !isWide,
                onTypeClick = onTypeClick,
                onShuffleClick = onShuffleClick,
                onPickClick = onPickClick,
                modifier = modifier,
            )
        }

    if (isSidePanel) {
        ModalSideSheet(
            onDismissRequest = onDismiss,
            title = stringResource(R.string.random_item_surprise),
        ) {
            body(
                Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Vertical + WindowInsetsSides.End,
                        ),
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 16.dp),
            )
        }
    } else {
        AfinityModalBottomSheet(onDismissRequest = onDismiss) {
            body(Modifier.verticalScroll(rememberScrollState()).padding(bottom = SheetPadding))
        }
    }
}

@Composable
private fun SurpriseSheetBody(
    uiState: SurpriseUiState,
    coverWidth: Dp,
    gap: Dp,
    isWideButton: Boolean,
    onTypeClick: (SurpriseType?) -> Unit,
    onShuffleClick: () -> Unit,
    onPickClick: (SurprisePick) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SurpriseHeader(
            scopeName = uiState.scopeName,
            modifier = Modifier.fillMaxWidth().padding(horizontal = SheetPadding),
        )
        SurpriseTypeChips(uiState, onTypeClick, sidePadding = SheetPadding)

        val cell = if (coverWidth == Dp.Unspecified) null else Modifier.width(coverWidth)
        val isWaiting = uiState.isLoading && uiState.picks.isEmpty()
        val isEmpty = !uiState.isLoading && uiState.picks.isEmpty()
        Box(contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = SheetPadding),
                horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            ) {
                repeat(SURPRISE_COUNT) { index ->
                    val slot = cell ?: Modifier.weight(1f)
                    val pick = uiState.picks.getOrNull(index)
                    when {
                        pick != null ->
                            SurprisePickCard(
                                pick = pick,
                                onClick = { onPickClick(pick) },
                                modifier = slot,
                            )
                        isWaiting || isEmpty ->
                            MediaItemGridCardPlaceholder(
                                aspectRatio = CardDimensions.ASPECT_RATIO_PORTRAIT,
                                modifier = if (isEmpty) slot.alpha(0f) else slot,
                            )
                        cell == null -> Spacer(modifier = slot)
                    }
                }
            }
            if (isEmpty) SurpriseMessage(uiState, Modifier.padding(horizontal = SheetPadding))
        }

        FilledTonalButton(
            onClick = { if (!uiState.isLoading) onShuffleClick() },
            modifier =
                Modifier.padding(horizontal = SheetPadding)
                    .heightIn(min = 48.dp)
                    .then(
                        if (isWideButton) Modifier.fillMaxWidth()
                        else Modifier.widthIn(min = 200.dp),
                    ),
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = LocalContentColor.current,
                )
            } else {
                Icon(
                    painter = painterResource(id = R.drawable.ic_dice5),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = surpriseShuffleLabel(uiState), maxLines = 1)
        }
    }
}
