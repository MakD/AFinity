package com.makd.afinity.ui.item.components.shared

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.runtimeTicksFor
import com.makd.afinity.ui.components.formatRuntimeTicks
import com.makd.afinity.ui.components.formatTimeLeftTicks
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.util.DateSkeleton
import com.makd.afinity.util.localizedDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MetadataRow(
    item: AfinityItem,
    totalChildRuntimeTicks: Long = 0L,
    boxSetItems: List<AfinityItem> = emptyList(),
    selectedSourceId: String? = null,
    positionTicks: Long = item.playbackPositionTicks,
    resumeEpisode: AfinityEpisode? = null,
    showStreamBadges: Boolean = true,
    endsAtInline: Boolean = false,
    inlineRatings: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val isLandscape = isLandscapeWindow()

    val versionRuntimeTicks = item.runtimeTicksFor(selectedSourceId)
    val lastRuntimeTicks = remember(item.id) { longArrayOf(versionRuntimeTicks) }
    if (versionRuntimeTicks > 0L) {
        lastRuntimeTicks[0] = versionRuntimeTicks
    }
    val stableRuntimeTicks = lastRuntimeTicks[0]

    val rawEpCount =
        (item as? AfinityShow)?.episodeCount ?: (item as? AfinitySeason)?.episodeCount ?: 0
    val lastEpCount = remember(item.id) { intArrayOf(rawEpCount) }
    if (rawEpCount > 0) {
        lastEpCount[0] = rawEpCount
    }
    val stableEpCount = lastEpCount[0]

    val actualTotalChildTicks =
        if (boxSetItems.isNotEmpty()) {
            boxSetItems
                .filter { it.hasVideoRuntime() }
                .sumOf { child ->
                    val epCount =
                        (child as? AfinityShow)?.episodeCount
                            ?: (child as? AfinitySeason)?.episodeCount
                            ?: 1
                    if ((child is AfinityShow || child is AfinitySeason) && epCount > 0) {
                        child.runtimeTicks * epCount
                    } else {
                        child.runtimeTicks
                    }
                }
        } else {
            totalChildRuntimeTicks
        }

    val unplayedCount =
        (item as? AfinityShow)?.unplayedItemCount
            ?: (item as? AfinitySeason)?.unplayedItemCount
            ?: stableEpCount
    val isSingleMedia =
        item is AfinityMovie ||
            item is AfinityEpisode ||
            item is AfinityVideo ||
            item is AfinityMusicVideo
    val isContainerItem = item is AfinityShow || item is AfinitySeason || item is AfinityBoxSet

    val endsInTicks =
        when {
            isContainerItem -> {
                val totalTicks =
                    if (stableRuntimeTicks > 0 && stableEpCount > 0) {
                        stableRuntimeTicks * stableEpCount
                    } else {
                        actualTotalChildTicks
                    }
                val resumedTicks =
                    resumeEpisode
                        ?.takeIf { !it.played && it.playbackPositionTicks > 0 }
                        ?.playbackPositionTicks ?: 0L
                val remainingTicks =
                    if (!item.played && unplayedCount > 0 && stableRuntimeTicks > 0) {
                        (stableRuntimeTicks * unplayedCount - resumedTicks).coerceAtLeast(0L)
                    } else {
                        totalTicks
                    }
                remainingTicks.takeIf { it > 0 }
            }
            isSingleMedia && stableRuntimeTicks > 0 ->
                (stableRuntimeTicks - positionTicks.coerceAtLeast(0L)).coerceAtLeast(0L)
            else -> null
        }
    val endsAtText = endsInTicks?.let { ticks ->
        stringResource(R.string.meta_ends_at, getFormattedEndTime(context, ticks / 10_000L))
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (showStreamBadges) {
            if (item !is AfinityBoxSet && item.sources.isNotEmpty()) {
                MetadataFlowRow {
                    val source =
                        item.sources.find { it.id == selectedSourceId }
                            ?: item.sources.firstOrNull()

                    MediaStreamBadges(source = source)
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
        }

        MetadataFlowRow(
            itemVerticalAlignment =
                if (inlineRatings != null) Alignment.CenterVertically else Alignment.Top,
        ) {
            var needsSeparator = false
            if (isSingleMedia && positionTicks > 0 && stableRuntimeTicks > 0) {
                MetadataTimeLeft(
                    progress = positionTicks.toFloat() / stableRuntimeTicks.toFloat(),
                    remainingTicks = stableRuntimeTicks - positionTicks,
                )
                needsSeparator = true
            }

            if (item is AfinityBoxSet) {
                item.itemCount?.let { count ->
                    MetadataText(pluralStringResource(R.plurals.meta_boxset_count, count, count))
                    needsSeparator = true
                }
                if (actualTotalChildTicks > 0) {
                    if (needsSeparator) MetadataDot()
                    MetadataText(formatRuntimeTicks(actualTotalChildTicks))
                    needsSeparator = true
                }
            }

            if (item is AfinitySeason) {
                item.episodeCount
                    ?.takeIf { it > 0 }
                    ?.let { count ->
                        MetadataText(
                            pluralStringResource(R.plurals.meta_episode_count, count, count),
                        )
                        needsSeparator = true
                    }
            }

            when (item) {
                is AfinityMovie -> item.productionYear?.toString()
                is AfinityShow -> item.productionYear?.toString()
                is AfinityBoxSet -> item.productionYear?.toString()
                is AfinitySeason -> item.productionYear?.toString()
                is AfinityVideo -> item.productionYear?.toString()
                is AfinityMusicVideo -> item.productionYear?.toString()
                else -> null
            }?.let { year ->
                if (needsSeparator) MetadataDot()
                MetadataText(year)
                needsSeparator = true
            }

            when {
                item is AfinityShow || item is AfinitySeason -> {
                    val totalTicks =
                        if (actualTotalChildTicks > 0) {
                            actualTotalChildTicks
                        } else if (stableRuntimeTicks > 0 && stableEpCount > 0) {
                            stableRuntimeTicks * stableEpCount
                        } else {
                            0L
                        }

                    val unplayedTicks =
                        if (!item.played && unplayedCount > 0) {
                            stableRuntimeTicks * unplayedCount
                        } else {
                            totalTicks
                        }

                    val displayTicks = if (unplayedTicks > 0) unplayedTicks else totalTicks

                    if (displayTicks > 0) {
                        if (needsSeparator) MetadataDot()
                        MetadataText(formatRuntimeTicks(totalTicks))
                        needsSeparator = true
                    }
                }

                isSingleMedia && stableRuntimeTicks > 0 -> {
                    if (needsSeparator) MetadataDot()
                    MetadataText(formatRuntimeTicks(stableRuntimeTicks))
                    needsSeparator = true
                }
            }

            when (item) {
                is AfinityMovie -> item.officialRating
                is AfinityShow -> item.officialRating
                is AfinityBoxSet -> item.officialRating
                is AfinityMusicVideo -> item.officialRating
                else -> null
            }?.let { rating ->
                if (needsSeparator) MetadataDot()
                MetadataText(rating)
                needsSeparator = true
            }

            val partCount =
                when (item) {
                    is AfinityMovie -> item.partCount
                    is AfinityEpisode -> item.partCount
                    else -> null
                }
            if ((partCount ?: 0) > 1) {
                if (needsSeparator) MetadataDot()
                MetadataText(pluralStringResource(R.plurals.meta_parts_fmt, partCount!!, partCount))
                needsSeparator = true
            }

            val genres =
                when (item) {
                    is AfinityMovie -> item.genres
                    is AfinityShow -> item.genres
                    is AfinityBoxSet -> item.genres
                    is AfinityMusicVideo -> item.genres
                    else -> emptyList()
                }

            if (genres.isNotEmpty()) {
                if (needsSeparator) MetadataDot()
                MetadataText(genres.take(2).joinToString(", "))
                needsSeparator = true
            }

            if (inlineRatings != null) {
                if (needsSeparator) MetadataDot()
                inlineRatings()
                needsSeparator = true
            }

            if (endsAtInline && endsAtText != null) {
                if (needsSeparator) MetadataDot()
                MetadataText(endsAtText)
            }
        }

        if (!endsAtInline && endsAtText != null) {
            Text(
                text = endsAtText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                textAlign = if (isLandscape) TextAlign.Start else TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetadataFlowRow(
    modifier: Modifier = Modifier,
    itemVerticalAlignment: Alignment.Vertical = Alignment.Top,
    content: @Composable FlowRowScope.() -> Unit,
) {
    val horizontalAlignment =
        if (isLandscapeWindow()) Alignment.Start else Alignment.CenterHorizontally

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, horizontalAlignment),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        itemVerticalAlignment = itemVerticalAlignment,
        modifier = modifier.fillMaxWidth(),
        content = content,
    )
}

@Composable
fun MetadataText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f),
    )
}

@Composable
fun MetadataDot() {
    Text(
        text = "•",
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
        textAlign = TextAlign.Center,
    )
}

@Composable
fun MetadataTimeLeft(progress: Float, remainingTicks: Long) {
    val remainingText = formatTimeLeftTicks(remainingTicks)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        CircularProgressIndicator(
            progress = { progress },
            modifier = Modifier.size(16.dp),
            color = Color(0xFFFFC107),
            strokeWidth = 2.dp,
            trackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f),
        )

        MetadataText(remainingText)
    }
}

private fun AfinityItem.hasVideoRuntime(): Boolean =
    this is AfinityMovie ||
        this is AfinityShow ||
        this is AfinitySeason ||
        this is AfinityEpisode ||
        this is AfinityVideo ||
        this is AfinityMusicVideo

internal fun getFormattedEndTime(context: Context, totalMs: Long): String {
    val endDate = Date(System.currentTimeMillis() + totalMs)
    val twentyFourHoursMs = 24 * 60 * 60 * 1000L

    return if (totalMs > twentyFourHoursMs) {
        val is24Hour = DateFormat.is24HourFormat(context)
        val skeleton = DateSkeleton.withTime(DateSkeleton.WEEKDAY_MONTH_DAY, is24Hour)
        localizedDateFormat(Locale.getDefault(), skeleton).format(endDate)
    } else {
        DateFormat.getTimeFormat(context).format(endDate)
    }
}
