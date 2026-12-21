package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.utils.LocalIsTelevision

@Composable
fun SeasonSelector(
    availableSeasons: Int,
    selectedSeasons: List<Int>,
    onSeasonsChange: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
    disabledSeasons: List<Int> = emptyList(),
    seasonNumbers: List<Int> = (1..availableSeasons).toList(),
    firstSeasonFocus: FocusRequester? = null,
) {
    val selectableSeasons = seasonNumbers.filter { it !in disabledSeasons }
    val allSelectableSelected = selectableSeasons.all { it in selectedSeasons }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.season_selector_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (disabledSeasons.isNotEmpty()) {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.season_already_available,
                        disabledSeasons.size,
                        disabledSeasons.joinToString(", "),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Medium,
            )
        }

        if (selectableSeasons.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = allSelectableSelected && selectableSeasons.isNotEmpty(),
                    onClick = {
                        onSeasonsChange(
                            if (allSelectableSelected) {
                                emptyList()
                            } else {
                                selectableSeasons
                            },
                        )
                    },
                    label = {
                        Text(
                            if (disabledSeasons.isEmpty())
                                stringResource(R.string.season_all_seasons)
                            else stringResource(R.string.season_all_remaining_seasons),
                        )
                    },
                )
            }
        }

        val seasonChip: @Composable (Int, Modifier) -> Unit = { seasonNumber, chipModifier ->
            SeasonChip(
                seasonNumber = seasonNumber,
                isSelected = seasonNumber in selectedSeasons,
                isDisabled = seasonNumber in disabledSeasons,
                onClick = {
                    onSeasonsChange(
                        if (selectedSeasons.contains(seasonNumber)) {
                            selectedSeasons - seasonNumber
                        } else {
                            selectedSeasons + seasonNumber
                        },
                    )
                },
                modifier = chipModifier,
            )
        }

        if (seasonNumbers.isEmpty()) {
            Text(
                text = stringResource(R.string.season_no_info),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        } else if (LocalIsTelevision.current) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val firstSelectable = selectableSeasons.firstOrNull()
                seasonNumbers.forEach { seasonNumber ->
                    key(seasonNumber) {
                        seasonChip(
                            seasonNumber,
                            if (firstSeasonFocus != null && seasonNumber == firstSelectable) {
                                Modifier.focusRequester(firstSeasonFocus)
                            } else {
                                Modifier
                            },
                        )
                    }
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(seasonNumbers, key = { it }) { seasonNumber ->
                    seasonChip(seasonNumber, Modifier)
                }
            }
        }
    }
}

@Composable
private fun SeasonChip(
    seasonNumber: Int,
    isSelected: Boolean,
    isDisabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = isDisabled || isSelected,
        onClick = { if (!isDisabled) onClick() },
        modifier = modifier,
        enabled = !isDisabled,
        label = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    if (seasonNumber == 0) stringResource(R.string.season_specials)
                    else stringResource(R.string.season_n_fmt, seasonNumber),
                )

                if (isDisabled) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_check),
                        contentDescription = stringResource(R.string.cd_included),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        },
    )
}
