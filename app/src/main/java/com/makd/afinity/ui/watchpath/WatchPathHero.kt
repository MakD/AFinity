package com.makd.afinity.ui.watchpath

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.backdropBlurHash
import com.makd.afinity.data.models.extensions.backdropImageUrl
import com.makd.afinity.data.models.extensions.primaryBlurHash
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.watchpath.WatchPathNode
import com.makd.afinity.data.models.watchpath.WatchPathNodeType
import com.makd.afinity.data.models.watchpath.WatchPathPack
import com.makd.afinity.data.models.watchpath.WatchPathPart
import com.makd.afinity.data.models.watchpath.WatchPathStatus
import com.makd.afinity.data.repository.watchpath.WatchPathPhase
import com.makd.afinity.data.repository.watchpath.WatchPathStop
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.BackdropStyle
import com.makd.afinity.ui.components.DetailBackdrop
import com.makd.afinity.ui.components.ImageHeroOverlap
import com.makd.afinity.ui.components.formatRuntimeTicks
import com.makd.afinity.ui.components.formatTimeLeftTicks
import com.makd.afinity.ui.components.imageHeroFade
import com.makd.afinity.ui.components.portraitHeroHeight
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.item.components.shared.DetailPrimaryButton
import com.makd.afinity.ui.theme.CardDimensions

private val HERO_BUTTON_HEIGHT = 56.dp
private val WIDE_ACTION_MAX_WIDTH = 280.dp
private val MIN_VISIBLE_PICTURE_HEIGHT = 200.dp
private const val DIMMED_PICTURE_ALPHA = 0.4f
private const val DIMMED_CINEMATIC_ALPHA = 0.6f

@Composable
internal fun WatchPathPictureHero(
    state: WatchPathUiState,
    minHeight: Dp,
    modifier: Modifier = Modifier,
    text: @Composable () -> Unit,
) {
    val pictureContent: @Composable () -> Unit = { Box { WatchPathPicture(state) } }
    val textContent: @Composable () -> Unit = { Box { text() } }
    Layout(
        contents = listOf(pictureContent, textContent),
        modifier = modifier,
    ) { (pictureMeasurables, textMeasurables), constraints ->
        val width = constraints.maxWidth
        val textPlaceable = textMeasurables.first().measure(Constraints.fixedWidth(width))
        val visibleHeight =
            (minHeight.roundToPx() - textPlaceable.height).coerceAtLeast(
                MIN_VISIBLE_PICTURE_HEIGHT.roundToPx(),
            )
        val picturePlaceable =
            pictureMeasurables
                .first()
                .measure(Constraints.fixed(width, visibleHeight + ImageHeroOverlap.roundToPx()))
        layout(width, visibleHeight + textPlaceable.height) {
            picturePlaceable.place(0, 0)
            textPlaceable.place(0, visibleHeight)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WatchPathHeroText(
    state: WatchPathUiState,
    seerrAvailable: Boolean,
    wide: Boolean,
    onPlay: (Int) -> Unit,
    onItemClick: (AfinityItem) -> Unit,
    onRequestClick: (WatchPathNode) -> Unit,
    onMarkWatched: (Int, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    extraButtons: @Composable () -> Unit = {},
    sidePanel: (@Composable () -> Unit)? = null,
) {
    val entry = state.selected
    val stopIndex = (entry as? WatchPathEntry.Stop)?.index
    val stop = stopIndex?.let { state.stops.getOrNull(it) }
    val phase =
        (entry as? WatchPathEntry.Divider)?.let { state.phases.getOrNull(it.phaseIndex) }
            ?: stopIndex?.let { state.phases.getOrNull(state.phaseOfStop(it)) }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (wide) {
                        Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = CardDimensions.RowGutter),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (stop != null) {
                StopHeroText(
                    state = state,
                    stop = stop,
                    stopIndex = stopIndex,
                    showPackName = true,
                )
                val item = stop.playableItem
                val actions: @Composable RowScope.(Modifier) -> Unit = { buttonModifier ->
                    if (item != null) {
                        DetailPrimaryButton(
                            text =
                                stringResource(
                                    if (stop.status == WatchPathStatus.IN_PROGRESS)
                                        R.string.action_resume
                                    else R.string.action_play,
                                ),
                            onClick = { onPlay(stopIndex) },
                            modifier = buttonModifier,
                            icon = painterResource(R.drawable.ic_player_play_filled),
                            enabled = !state.isStartingPlayback,
                            isLoading = state.isStartingPlayback,
                        )
                        HeroSecondaryButton(
                            onClick = { onItemClick(item) },
                            modifier = buttonModifier,
                        ) {
                            Text(stringResource(R.string.watch_path_details))
                        }
                    } else {
                        if (seerrAvailable) {
                            DetailPrimaryButton(
                                text = stringResource(R.string.watch_path_request),
                                onClick = { onRequestClick(stop.node) },
                                modifier = buttonModifier,
                            )
                        }
                        HeroSecondaryButton(
                            onClick = { onMarkWatched(stopIndex, !stop.markedElsewhere) },
                            enabled = !state.isMarking,
                            modifier = buttonModifier,
                        ) {
                            if (!stop.markedElsewhere) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                stringResource(
                                    if (stop.markedElsewhere) R.string.watch_path_unmark_watched
                                    else R.string.watch_path_mark_watched,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (wide) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        actions(Modifier.widthIn(max = WIDE_ACTION_MAX_WIDTH))
                        extraButtons()
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        actions(Modifier.weight(1f))
                    }
                }
            } else if (phase != null) {
                PhaseHeroText(state = state, phase = phase, showPackName = true)
                if (wide) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        extraButtons()
                    }
                }
            }
        }
        sidePanel?.invoke()
    }
}

private class WatchPathArt(val imageUrl: String?, val blurHash: String?, val isDimmed: Boolean)

private fun watchPathArt(state: WatchPathUiState): WatchPathArt {
    val entry = state.selected
    val stop = (entry as? WatchPathEntry.Stop)?.let { state.stops.getOrNull(it.index) }
    val phase = (entry as? WatchPathEntry.Divider)?.let { state.phases.getOrNull(it.phaseIndex) }
    val phaseStops = phase?.let { state.stops.subList(it.start, it.end + 1) }.orEmpty()
    val phaseScene =
        if (stop == null) {
            phaseStops.lastOrNull { it.item?.images?.backdropImageUrl != null }?.item
        } else {
            null
        }
    val missingBackdrop =
        if (stop != null) {
            stop.takeIf { it.item == null }?.let { state.missingArt[it.node.key]?.backdropUrl }
        } else if (phaseScene == null) {
            phaseStops.lastOrNull()?.let { state.missingArt[it.node.key]?.backdropUrl }
        } else {
            null
        }
    val backdropItem =
        if (missingBackdrop != null) null
        else stop?.item ?: phaseScene ?: phaseStops.firstNotNullOfOrNull { it.item }
    val imageUrl =
        missingBackdrop
            ?: backdropItem?.images?.backdropImageUrl
            ?: backdropItem?.images?.primaryImageUrl
    val blurHash =
        when {
            backdropItem == null -> null
            backdropItem.images.backdropImageUrl != null -> backdropItem.images.backdropBlurHash
            else -> backdropItem.images.primaryBlurHash
        }
    val dimmed = stop != null && !stop.inLibrary && !stop.markedElsewhere
    return WatchPathArt(imageUrl, blurHash, dimmed)
}

@Composable
private fun WatchPathPicture(state: WatchPathUiState) {
    val art = watchPathArt(state)
    if (art.imageUrl != null) {
        AsyncImage(
            imageUrl = art.imageUrl,
            contentDescription = null,
            blurHash = art.blurHash,
            targetWidth = windowWidthDp(),
            targetHeight = portraitHeroHeight(),
            useLowResPlaceholder = true,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier =
                Modifier.fillMaxSize()
                    .alpha(if (art.isDimmed) DIMMED_PICTURE_ALPHA else 1f)
                    .imageHeroFade(),
        )
    } else {
        Box(
            Modifier.fillMaxSize()
                .imageHeroFade()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        )
    }
}

@Composable
internal fun WatchPathCinematicBackdrop(state: WatchPathUiState, modifier: Modifier = Modifier) {
    val art = watchPathArt(state)
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.fillMaxSize().alpha(if (art.isDimmed) DIMMED_CINEMATIC_ALPHA else 1f)) {
            DetailBackdrop(BackdropStyle.Cinematic, art.imageUrl, art.blurHash)
        }
    }
}

@Composable
private fun PackKicker(pack: WatchPathPack, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        watchPathEmblemRes(pack.theme?.emblem)?.let { emblem ->
            Icon(
                painter = painterResource(emblem),
                contentDescription = null,
                tint = watchPathAccent(),
                modifier = Modifier.padding(end = 8.dp).size(20.dp),
            )
        }
        KickerText(text = pack.name.uppercase(), modifier = Modifier.weight(1f, fill = false))
        KickerText(text = " · $detail".uppercase())
    }
}

@Composable
private fun KickerText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
internal fun PhaseHeroText(
    state: WatchPathUiState,
    phase: WatchPathPhase,
    showPackName: Boolean = false,
) {
    val years = watchPathYears(phase.firstYear, phase.lastYear)
    val pack = state.pack.takeIf { showPackName }
    if (pack != null) PackKicker(pack = pack, detail = years) else KickerText(text = years)
    Text(
        text = phase.name.orEmpty(),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Black,
        color = MaterialTheme.colorScheme.onBackground,
    )
    val phaseStops = state.stops.subList(phase.start, phase.end + 1)
    Text(
        text =
            pluralStringResource(
                R.plurals.watch_path_phase_titles,
                phaseStops.size,
                phaseStops.size,
                phaseStops.count { it.status == WatchPathStatus.WATCHED },
            ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun StopHeroText(
    state: WatchPathUiState,
    stop: WatchPathStop,
    stopIndex: Int,
    titleLines: Int = 2,
    overviewLines: Int = 3,
    showPackName: Boolean = false,
) {
    val position = stringResource(R.string.watch_path_position, stopIndex + 1, state.stops.size)
    val pack = state.pack.takeIf { showPackName }
    if (pack != null) {
        PackKicker(pack = pack, detail = position)
    } else {
        val kicker = buildList {
            add(position)
            stop.node.group?.let { add(it) }
            if (stopIndex == state.nextIndex) add(stringResource(R.string.watch_path_up_next))
        }
        KickerText(text = kicker.joinToString(" · ").uppercase())
    }
    Text(
        text = stop.node.title,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Black,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = titleLines,
        overflow = TextOverflow.Ellipsis,
    )
    val item = stop.item
    val fraction =
        when {
            stop.status != WatchPathStatus.IN_PROGRESS -> null
            stop.node.type == WatchPathNodeType.TV && stop.progress.ownedEpisodes > 0 ->
                stop.progress.watchedEpisodes.toFloat() / stop.progress.ownedEpisodes
            item != null && item.runtimeTicks > 0 ->
                item.playbackPositionTicks.toFloat() / item.runtimeTicks
            else -> null
        }
    val facts =
        listOfNotNull(
                stop.part?.let { watchPathPartLabel(it) },
                stop.node.year.toString(),
                item
                    ?.takeIf { stop.node.type == WatchPathNodeType.MOVIE && it.runtimeTicks > 0 }
                    ?.let { formatRuntimeTicks(it.runtimeTicks) },
                when (item) {
                    is AfinityMovie -> item.officialRating
                    is AfinityShow -> item.officialRating
                    else -> null
                }?.takeIf { it.isNotBlank() },
            )
            .joinToString(" · ")
    val status = watchPathStatusText(stop)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = if (fraction == null) "$facts · $status" else facts,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (fraction != null) {
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                modifier = Modifier.width(48.dp),
                color = watchPathAccent(),
                drawStopIndicator = {},
            )
            Text(
                text = status,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
    val overview =
        if (stop.inLibrary) item?.overview?.takeIf { it.isNotBlank() }
        else state.missingArt[stop.node.key]?.overview ?: item?.overview?.takeIf { it.isNotBlank() }
    val note =
        when {
            stop.markedElsewhere -> stringResource(R.string.watch_path_marked_note)
            !stop.inLibrary -> stringResource(R.string.watch_path_mark_hint)
            else -> null
        }
    overview?.let {
        Text(
            text = it,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (note == null) overviewLines else minOf(overviewLines, 2),
            overflow = TextOverflow.Ellipsis,
        )
    }
    note?.let {
        Text(
            text = it,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HeroSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = HERO_BUTTON_HEIGHT),
        shape = RoundedCornerShape(HERO_BUTTON_HEIGHT / 2),
        content = content,
    )
}

@Composable
internal fun watchPathYears(firstYear: Int, lastYear: Int): String =
    if (firstYear == lastYear) firstYear.toString()
    else stringResource(R.string.watch_path_years, firstYear, lastYear)

@Composable
internal fun watchPathPartLabel(part: WatchPathPart): String {
    if (part.season == 0) {
        val isSingle = part.episodes != null && part.episodes.to == part.episodes.from
        return stringResource(
            if (isSingle) R.string.watch_path_part_special else R.string.watch_path_part_specials,
        )
    }
    val range = part.episodes ?: return stringResource(R.string.watch_path_part_season, part.season)
    val to = range.to
    return when (to) {
        null -> stringResource(R.string.watch_path_part_from, part.season, range.from)
        range.from -> stringResource(R.string.seerr_download_episode_fmt, part.season, range.from)
        else ->
            stringResource(R.string.seerr_download_episode_range_fmt, part.season, range.from, to)
    }
}

@Composable
internal fun watchPathTitle(title: String, part: WatchPathPart?): String =
    if (part == null) title else "$title · ${watchPathPartLabel(part)}"

@Composable
internal fun watchPathStatusText(stop: WatchPathStop): String {
    val item = stop.item
    return when {
        stop.markedElsewhere -> stringResource(R.string.watch_path_watched_elsewhere)
        !stop.inLibrary -> stringResource(R.string.watch_path_status_missing)
        stop.node.type == WatchPathNodeType.TV && stop.progress.ownedEpisodes > 0 ->
            stringResource(
                R.string.watch_path_episodes,
                stop.progress.watchedEpisodes,
                stop.progress.ownedEpisodes,
            )
        stop.status == WatchPathStatus.WATCHED -> stringResource(R.string.watch_path_status_watched)
        stop.status == WatchPathStatus.IN_PROGRESS && item != null ->
            formatTimeLeftTicks(item.runtimeTicks - item.playbackPositionTicks)
        else -> stringResource(R.string.watch_path_status_ready)
    }
}
