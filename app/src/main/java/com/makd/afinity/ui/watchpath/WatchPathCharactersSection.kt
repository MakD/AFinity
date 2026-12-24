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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.item.components.shared.DetailSectionTitle
import com.makd.afinity.ui.theme.CardDimensions

@Composable
internal fun WatchPathCharacters(
    state: WatchPathUiState,
    onCharactersClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val characters = state.selectedCharacters()
    if (characters.isEmpty()) return
    val source = state.selectedSourceTitle()
    val grayscale = rememberGrayscale()

    val inset = 20.dp
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f))
                .padding(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap),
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
                        state.actorPortraits,
                    )
                CharacterBubble(
                    name = c.character.name,
                    imageUrl = portrait?.uri?.toString(),
                    blurHash = portrait?.blurHash,
                    met = c.met,
                    missing = c.missing,
                    grayscale = grayscale,
                    minNameLines = 2,
                )
            }
        }
    }
}

private fun WatchPathUiState.selectedCharacters(): List<WatchPathCharacterState> {
    val stopIndices =
        when (val entry = selected ?: return emptyList()) {
            is WatchPathEntry.Stop -> entry.index..entry.index
            is WatchPathEntry.Divider ->
                phases.getOrNull(entry.phaseIndex)?.let { it.start..it.end } ?: return emptyList()
        }
    return characters.filter { it.stopIndex in stopIndices }
}

@Composable
private fun WatchPathUiState.selectedSourceTitle(): String? =
    when (val entry = selected) {
        is WatchPathEntry.Stop ->
            stops.getOrNull(entry.index)?.let { watchPathTitle(it.node.title, it.part) }
        is WatchPathEntry.Divider -> phases.getOrNull(entry.phaseIndex)?.name
        null -> null
    }

@Composable
internal fun WatchPathCharacterChips(
    state: WatchPathUiState,
    onCharactersClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.characters.isEmpty()) return
    val characters = state.selectedCharacters()
    val grayscale = rememberGrayscale()
    Column(
        modifier = modifier.fillMaxWidth().height(CHIPS_SECTION_HEIGHT),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(start = CardDimensions.RowGutter, end = CHIPS_LINK_END_INSET),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text =
                    stringResource(
                        R.string.watch_path_introduced_in,
                        state.selectedSourceTitle().orEmpty(),
                    ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onCharactersClick) {
                Text(
                    stringResource(
                        R.string.watch_path_phase_met,
                        state.characters.count { it.met },
                        state.characters.size,
                    ),
                )
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (characters.isEmpty()) {
            Box(
                modifier =
                    Modifier.fillMaxWidth()
                        .height(CHIP_HEIGHT)
                        .padding(horizontal = CardDimensions.RowGutter),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = stringResource(R.string.watch_path_no_new_characters),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = CardDimensions.RowGutter),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(
                    characters,
                    key = { i, c -> "${c.stopIndex}_${c.character.name}_$i" },
                ) { _, c ->
                    val portrait =
                        state.cast.portraitFor(
                            state.stops.getOrNull(c.stopIndex)?.item?.id,
                            c.character.actor,
                            state.actorPortraits,
                        )
                    CharacterChip(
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
}

@Composable
private fun CharacterChip(
    name: String,
    imageUrl: String?,
    blurHash: String?,
    met: Boolean,
    missing: Boolean,
    grayscale: ColorFilter,
) {
    val description =
        stringResource(
            if (met) R.string.watch_path_character_met else R.string.watch_path_character_not_met,
            name,
        )
    Row(
        modifier =
            Modifier.height(CHIP_HEIGHT)
                .alpha(if (missing) 0.45f else 1f)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(start = 4.dp, end = 14.dp)
                .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CharacterAvatar(
            name = name,
            imageUrl = imageUrl,
            blurHash = blurHash,
            met = met,
            grayscale = grayscale,
            size = 32.dp,
            ring = 1.5.dp,
            initialsStyle = MaterialTheme.typography.labelMedium,
        )
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

private val CHIP_HEIGHT = 40.dp
private val CHIPS_SECTION_HEIGHT = 92.dp
private val CHIPS_LINK_END_INSET = 4.dp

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
    minNameLines: Int = 1,
) {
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
        CharacterAvatar(
            name = name,
            imageUrl = imageUrl,
            blurHash = blurHash,
            met = met,
            grayscale = grayscale,
            size = 68.dp,
            ring = 2.dp,
            initialsStyle = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            minLines = minNameLines,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CharacterAvatar(
    name: String,
    imageUrl: String?,
    blurHash: String?,
    met: Boolean,
    grayscale: ColorFilter,
    size: Dp,
    ring: Dp,
    initialsStyle: TextStyle,
) {
    val initials =
        name.split(' ', '-').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }
    Box(
        modifier =
            Modifier.size(size)
                .then(
                    if (met)
                        Modifier.border(ring, MaterialTheme.colorScheme.primary, CircleShape)
                            .padding(ring * 2)
                    else Modifier,
                )
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials.uppercase(),
            style = initialsStyle,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (imageUrl != null) {
            AsyncImage(
                imageUrl = imageUrl,
                contentDescription = null,
                blurHash = blurHash,
                targetWidth = size,
                targetHeight = size,
                contentScale = ContentScale.Crop,
                colorFilter = if (met) null else grayscale,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
