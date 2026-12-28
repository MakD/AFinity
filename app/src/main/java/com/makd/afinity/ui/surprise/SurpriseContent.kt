package com.makd.afinity.ui.surprise

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.components.AfinitySheetTitle
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.CardMetadataLine
import com.makd.afinity.ui.components.SelectableChipRow
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.tvFocusRing

@Composable
internal fun SurpriseHeader(scopeName: String?, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AfinitySheetTitle(
            text = stringResource(R.string.random_item_surprise),
            modifier = Modifier.alignByBaseline(),
            horizontalPadding = 0.dp,
        )
        if (scopeName != null) {
            Text(
                text = stringResource(R.string.surprise_from_fmt, scopeName),
                modifier = Modifier.alignByBaseline(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun SurpriseTypeChips(
    uiState: SurpriseUiState,
    onTypeClick: (SurpriseType?) -> Unit,
    sidePadding: Dp,
) {
    if (uiState.types.size < 2) return
    SelectableChipRow(
        options = listOf(null) + uiState.types,
        selected = uiState.selected,
        label = { type -> stringResource(type?.labelRes ?: R.string.surprise_type_anything) },
        onSelect = onTypeClick,
        sideMargin = sidePadding,
    )
}

@Composable
internal fun SurprisePickCard(
    pick: SurprisePick,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier =
            modifier.clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(CardDimensions.ASPECT_RATIO_PORTRAIT),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Card(
                modifier =
                    Modifier.fillMaxWidth()
                        .aspectRatio(pick.type.coverRatio)
                        .tvFocusRing(interactionSource, MaterialTheme.shapes.medium),
                shape = MaterialTheme.shapes.medium,
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            ) {
                AsyncImage(
                    imageUrl = pick.imageUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    blurHash = pick.blurHash,
                    targetWidth = MaxCoverWidth,
                    targetHeight =
                        CardDimensions.calculateHeight(MaxCoverWidth, pick.type.coverRatio),
                )
            }
        }
        Text(
            text = pick.title,
            modifier = Modifier.padding(top = CardDimensions.CardTextSpacing),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        SurprisePickMetadata(pick)
    }
}

@Composable
internal fun surpriseShuffleLabel(uiState: SurpriseUiState): String =
    stringResource(if (uiState.hasFailed) R.string.action_retry else R.string.cd_music_shuffle)

@Composable
internal fun SurpriseMessage(uiState: SurpriseUiState, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text =
                stringResource(
                    when {
                        uiState.hasFailed -> R.string.error_something_went_wrong
                        uiState.isWatchable -> R.string.random_item_none
                        else -> R.string.random_item_none_here
                    },
                ),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

internal val MaxCoverWidth = 170.dp

@Composable
private fun SurprisePickMetadata(pick: SurprisePick) {
    val creator = pick.creator?.takeIf { it.isNotBlank() }
    if (pick.type.isWatchable && creator == null) {
        val showRatings = LocalShowRatings.current
        CardMetadataLine(
            year = pick.year,
            communityRating = pick.communityRating.takeIf { showRatings },
            criticRating = pick.criticRating.takeIf { showRatings },
        )
        return
    }
    Text(
        text = listOfNotNull(pick.year?.toString(), creator).joinToString(" \u00b7 "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
