package com.makd.afinity.ui.watchpath

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.item.components.shared.DetailSectionTitle
import com.makd.afinity.ui.theme.CardDimensions

@Composable
internal fun WatchPathCharacters(
    state: WatchPathUiState,
    onCharactersClick: () -> Unit,
    asCard: Boolean,
    modifier: Modifier = Modifier,
) {
    val entry = state.selected ?: return
    val stopIndices =
        when (entry) {
            is WatchPathEntry.Stop -> listOf(entry.index)
            is WatchPathEntry.Divider ->
                state.phases.getOrNull(entry.phaseIndex)?.let { (it.start..it.end).toList() }
                    ?: emptyList()
        }
    val characters = state.characters.filter { it.stopIndex in stopIndices }
    if (characters.isEmpty()) return
    val source =
        when (entry) {
            is WatchPathEntry.Stop -> state.stops.getOrNull(entry.index)?.node?.title
            is WatchPathEntry.Divider -> state.phases.getOrNull(entry.phaseIndex)?.name
        }
    val grayscale = rememberGrayscale()

    val inset = if (asCard) 20.dp else CardDimensions.RowGutter
    Column(
        modifier =
            modifier.then(
                if (asCard)
                    Modifier.clip(RoundedCornerShape(24.dp))
                        .background(
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
                        )
                        .padding(vertical = 20.dp)
                else Modifier.fillMaxWidth(),
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = inset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DetailSectionTitle(
                text = stringResource(R.string.watch_path_introduced_in, source.orEmpty()),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onCharactersClick) {
                Text(stringResource(R.string.watch_path_all_characters))
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = inset),
            horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        ) {
            itemsIndexed(characters, key = { i, c -> "${c.stopIndex}_${c.character.name}_$i" }) {
                _,
                c ->
                val portrait =
                    state.cast.portraitFor(
                        state.stops.getOrNull(c.stopIndex)?.item?.id,
                        c.character.actor,
                    )
                CharacterBubble(
                    name = c.character.name,
                    imageUrl = portrait?.uri?.toString(),
                    blurHash = portrait?.blurHash,
                    met = c.met,
                    missing = c.missing,
                    grayscale = grayscale,
                )
            }
        }
    }
}

@Composable
internal fun rememberGrayscale(): ColorFilter = remember {
    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
}

@Composable
internal fun CharacterBubble(
    name: String,
    imageUrl: String?,
    blurHash: String?,
    met: Boolean,
    missing: Boolean,
    grayscale: ColorFilter,
    modifier: Modifier = Modifier,
) {
    val initials =
        name.split(' ', '-').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }
    val description =
        stringResource(
            if (met) R.string.watch_path_character_met else R.string.watch_path_character_not_met,
            name,
        )
    Column(
        modifier =
            modifier.width(76.dp).alpha(if (missing) 0.45f else 1f).clearAndSetSemantics {
                contentDescription = description
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier =
                Modifier.size(68.dp)
                    .then(
                        if (met)
                            Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                .padding(4.dp)
                        else Modifier,
                    )
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (imageUrl != null) {
                AsyncImage(
                    imageUrl = imageUrl,
                    contentDescription = null,
                    blurHash = blurHash,
                    targetWidth = 68.dp,
                    targetHeight = 68.dp,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (met) null else grayscale,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
