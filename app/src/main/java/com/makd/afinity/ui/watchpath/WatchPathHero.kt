package com.makd.afinity.ui.watchpath

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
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
import com.makd.afinity.ui.components.CoverLettering
import com.makd.afinity.ui.components.DetailBackdrop
import com.makd.afinity.ui.components.HeroFadeHeight
import com.makd.afinity.ui.components.HeroFadeStops
import com.makd.afinity.ui.components.ImageHeroOverlap
import com.makd.afinity.ui.components.coverLines
import com.makd.afinity.ui.components.formatRuntimeTicks
import com.makd.afinity.ui.components.formatTimeLeftTicks
import com.makd.afinity.ui.components.imageHeroFade
import com.makd.afinity.ui.components.portraitHeroHeight
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.item.components.shared.DetailPrimaryButton
import com.makd.afinity.ui.theme.CardDimensions

private val HERO_BUTTON_HEIGHT = 56.dp
private val HERO_ACTION_GAP = 12.dp
private val HERO_ACTIONS_TOP_GAP = 8.dp
private val HERO_TEXT_GAP = 6.dp
private val HERO_NOTE_GAP = 4.dp
private val HERO_KICKER_MIN_HEIGHT = 20.dp
private val HERO_TEXT_ROUNDING = 2.dp
private val WIDE_ACTIONS_WIDTH = 392.dp
private val MIN_VISIBLE_PICTURE_HEIGHT = 200.dp
private val CHAPTER_FADE_TAIL = listOf(0.5f to 0.34f, 0.8f to 0.13f, 1f to 0f)
private const val CHAPTER_FADE_SHARED_STOPS = 7
private const val HERO_OVERVIEW_LINES = 3
private const val CHAPTER_LINE_WIDTH_FRACTION = 0.19f
private const val CHAPTER_WORD_WIDTH_FRACTION = 0.3f
private const val CHAPTER_WORD_HEIGHT_FRACTION = 0.78f
private const val DIMMED_PICTURE_ALPHA = 0.4f
private const val DIMMED_CINEMATIC_ALPHA = 0.6f

@Composable
internal fun WatchPathPictureHero(
    state: WatchPathUiState,
    minHeight: Dp,
    modifier: Modifier = Modifier,
    text: @Composable () -> Unit,
) {
    val isChapter = state.selected is WatchPathEntry.Divider
    var textHeight by remember { mutableIntStateOf(0) }
    val pictureContent: @Composable () -> Unit = {
        Box {
            WatchPathPicture(
                state = state,
                fade =
                    if (isChapter) Modifier.chapterFade { textHeight }
                    else Modifier.imageHeroFade(),
            )
        }
    }
    val textContent: @Composable () -> Unit = { Box { text() } }
    Layout(
        contents = listOf(pictureContent, textContent),
        modifier = modifier,
    ) { (pictureMeasurables, textMeasurables), constraints ->
        val width = constraints.maxWidth
        val textPlaceable = textMeasurables.first().measure(Constraints.fixedWidth(width))
        textHeight = textPlaceable.height
        val overlap = if (isChapter) textPlaceable.height else ImageHeroOverlap.roundToPx()
        val visibleHeight =
            (minHeight.roundToPx() - textPlaceable.height).coerceAtLeast(
                MIN_VISIBLE_PICTURE_HEIGHT.roundToPx(),
            )
        val picturePlaceable =
            pictureMeasurables.first().measure(Constraints.fixed(width, visibleHeight + overlap))
        layout(width, visibleHeight + textPlaceable.height) {
            picturePlaceable.place(0, 0)
            textPlaceable.place(0, visibleHeight)
        }
    }
}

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
            verticalArrangement = Arrangement.spacedBy(HERO_TEXT_GAP),
        ) {
            if (stop != null) {
                StopHeroText(
                    state = state,
                    stop = stop,
                    stopIndex = stopIndex,
                    showPackName = true,
                )
                val item = stop.playableItem
                val actions: @Composable RowScope.(Modifier, Modifier) -> Unit =
                    { mainModifier, secondaryModifier ->
                        if (item != null) {
                            DetailPrimaryButton(
                                text =
                                    stringResource(
                                        if (stop.status == WatchPathStatus.IN_PROGRESS)
                                            R.string.action_resume
                                        else R.string.action_play,
                                    ),
                                onClick = { onPlay(stopIndex) },
                                modifier = mainModifier,
                                icon = painterResource(R.drawable.ic_player_play_filled),
                                enabled = !state.isStartingPlayback,
                                isLoading = state.isStartingPlayback,
                            )
                            HeroSecondaryButton(
                                onClick = { onItemClick(item) },
                                modifier = secondaryModifier,
                            ) {
                                Text(stringResource(R.string.watch_path_details))
                            }
                        } else {
                            if (seerrAvailable) {
                                DetailPrimaryButton(
                                    text = stringResource(R.string.watch_path_request),
                                    onClick = { onRequestClick(stop.node) },
                                    modifier = mainModifier,
                                )
                            }
                            HeroSecondaryButton(
                                onClick = { onMarkWatched(stopIndex, !stop.markedElsewhere) },
                                enabled = !state.isMarking,
                                modifier = secondaryModifier,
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
                    val hasMainButton = item != null || seerrAvailable
                    WideActions(extraButtons) {
                        actions(
                            Modifier.weight(1f),
                            if (hasMainButton) Modifier else Modifier.weight(1f),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = HERO_ACTIONS_TOP_GAP),
                        horizontalArrangement = Arrangement.spacedBy(HERO_ACTION_GAP),
                    ) {
                        actions(Modifier.weight(1f), Modifier.weight(1f))
                    }
                }
            } else if (phase != null) {
                if (wide) {
                    WideChapterText(state = state, phase = phase, extraButtons = extraButtons)
                } else {
                    val actionsHeight = HERO_TEXT_GAP + HERO_ACTIONS_TOP_GAP + HERO_BUTTON_HEIGHT
                    PhaseHeroText(
                        state = state,
                        phase = phase,
                        modifier = Modifier.height(watchPathHeroTextHeight() + actionsHeight),
                        showPackName = true,
                    )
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
private fun WatchPathPicture(state: WatchPathUiState, fade: Modifier) {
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
                    .then(fade),
        )
    } else {
        Box(
            Modifier.fillMaxSize()
                .then(fade)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        )
    }
}

private fun Modifier.chapterFade(textHeight: () -> Int): Modifier = graphicsLayer {
    alpha = 0.99f
}
    .drawWithCache {
        val textTop = size.height - textHeight()
        val start = (textTop - HeroFadeHeight.toPx()).coerceAtLeast(0f)
        val textAt = (textTop - start) / (size.height - start).coerceAtLeast(1f)
        val aboveText =
            HeroFadeStops.take(CHAPTER_FADE_SHARED_STOPS).mapIndexed { index, color ->
                textAt * index / (CHAPTER_FADE_SHARED_STOPS - 1) to color
            }
        val behindText = CHAPTER_FADE_TAIL.map { (position, alpha) ->
            textAt + (1f - textAt) * position to Color.Black.copy(alpha = alpha)
        }
        val gradient =
            Brush.verticalGradient(
                *(aboveText + behindText).toTypedArray(),
                startY = start,
                endY = size.height,
            )
        onDrawWithContent {
            drawContent()
            drawRect(gradient, blendMode = BlendMode.DstIn)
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
    HeroKicker {
        watchPathEmblemRes(pack.theme?.emblem)?.let { emblem ->
            Icon(
                painter = painterResource(emblem),
                contentDescription = null,
                tint = watchPathAccent(),
                modifier = Modifier.padding(end = 8.dp).size(HERO_KICKER_MIN_HEIGHT),
            )
        }
        KickerText(text = pack.name.uppercase(), modifier = Modifier.weight(1f, fill = false))
        KickerText(text = " · $detail".uppercase())
    }
}

@Composable
private fun HeroKicker(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.heightIn(min = HERO_KICKER_MIN_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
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
    modifier: Modifier = Modifier,
    showPackName: Boolean = false,
) {
    val years = watchPathYears(phase.firstYear, phase.lastYear)
    val pack = state.pack.takeIf { showPackName }
    val phaseStops = state.stops.subList(phase.start, phase.end + 1)
    Column(modifier = modifier) {
        if (pack != null) PackKicker(pack = pack, detail = years)
        else HeroKicker { KickerText(text = years) }
        ChapterName(
            name = phase.name.orEmpty(),
            modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = HERO_TEXT_GAP),
        )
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
            maxLines = 1,
        )
    }
}

@Composable
private fun ChapterName(name: String, modifier: Modifier = Modifier) {
    val lines = remember(name) { coverLines(name).map { it.uppercase() } }
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.CenterStart) {
        val isOneWord = lines.size < 2
        val fromHeight = maxHeight * if (isOneWord) CHAPTER_WORD_HEIGHT_FRACTION else 0.5f
        val fromWidth =
            maxWidth * if (isOneWord) CHAPTER_WORD_WIDTH_FRACTION else CHAPTER_LINE_WIDTH_FRACTION
        CoverLettering(
            lines = lines,
            size = min(fromHeight, fromWidth),
            color = MaterialTheme.colorScheme.onBackground,
            modifier =
                Modifier.clearAndSetSemantics {
                    contentDescription = name
                    heading()
                },
        )
    }
}

@Composable
private fun WideChapterText(
    state: WatchPathUiState,
    phase: WatchPathPhase,
    extraButtons: @Composable () -> Unit,
) {
    val textHeight = watchPathHeroTextHeight()
    val stopActions: @Composable () -> Unit = {
        WideActions(extraButtons) { Spacer(Modifier.height(HERO_BUTTON_HEIGHT)) }
    }
    val buttons: @Composable () -> Unit = {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(HERO_ACTION_GAP),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            extraButtons()
        }
    }
    val text: @Composable () -> Unit = {
        PhaseHeroText(state = state, phase = phase, showPackName = true)
    }
    Layout(
        contents = listOf(stopActions, buttons, text),
    ) { (stopActionMeasurables, buttonMeasurables, textMeasurables), constraints ->
        val available = constraints.copy(minWidth = 0, minHeight = 0)
        val stopActionsHeight = stopActionMeasurables.first().measure(available).height
        val buttonsPlaceable = buttonMeasurables.first().measure(available)
        val gap = HERO_TEXT_GAP.roundToPx()
        val height = textHeight.roundToPx() + gap + stopActionsHeight
        val textPlaceable =
            textMeasurables
                .first()
                .measure(
                    Constraints.fixed(
                        constraints.maxWidth,
                        height - gap - buttonsPlaceable.height,
                    ),
                )
        layout(constraints.maxWidth, height) {
            textPlaceable.placeRelative(0, 0)
            buttonsPlaceable.placeRelative(0, height - buttonsPlaceable.height)
        }
    }
}

@Composable
private fun WideActions(
    extraButtons: @Composable () -> Unit,
    stopButtons: @Composable RowScope.() -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(HERO_ACTION_GAP),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.widthIn(max = WIDE_ACTIONS_WIDTH).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(HERO_ACTION_GAP),
            content = stopButtons,
        )
        extraButtons()
    }
}

@Composable
internal fun watchPathHeroTextHeight(overviewLines: Int = HERO_OVERVIEW_LINES): Dp {
    val typography = MaterialTheme.typography
    return with(LocalDensity.current) {
        val kicker = max(typography.labelLarge.lineHeight.toDp(), HERO_KICKER_MIN_HEIGHT)
        val title = typography.headlineMedium.lineHeight.toDp()
        val facts = typography.bodyMedium.lineHeight.toDp()
        val overview = typography.bodyMedium.lineHeight.toDp() * overviewLines
        kicker + title + facts + overview + HERO_TEXT_GAP * 3 + HERO_TEXT_ROUNDING
    }
}

@Composable
internal fun StopHeroText(
    state: WatchPathUiState,
    stop: WatchPathStop,
    stopIndex: Int,
    titleLines: Int = 2,
    overviewLines: Int = HERO_OVERVIEW_LINES,
    showPackName: Boolean = false,
) {
    val position = stringResource(R.string.watch_path_position, stopIndex + 1, state.stops.size)
    val pack = state.pack.takeIf { showPackName }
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
    val overview =
        if (stop.inLibrary) item?.overview?.takeIf { it.isNotBlank() }
        else state.missingArt[stop.node.key]?.overview ?: item?.overview?.takeIf { it.isNotBlank() }
    val note =
        when {
            stop.markedElsewhere -> stringResource(R.string.watch_path_marked_note)
            !stop.inLibrary -> stringResource(R.string.watch_path_mark_hint)
            else -> null
        }
    Column(
        modifier = Modifier.height(watchPathHeroTextHeight(overviewLines)),
        verticalArrangement = Arrangement.spacedBy(HERO_TEXT_GAP),
    ) {
        if (pack != null) {
            PackKicker(pack = pack, detail = position)
        } else {
            val kicker = buildList {
                add(position)
                stop.node.group?.let { add(it) }
                if (stopIndex == state.nextIndex) add(stringResource(R.string.watch_path_up_next))
            }
            HeroKicker { KickerText(text = kicker.joinToString(" · ").uppercase()) }
        }
        Text(
            text = stop.node.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = titleLines,
            overflow = TextOverflow.Ellipsis,
        )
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
        StopDescription(
            overview = overview,
            note = note,
            overviewLines = overviewLines,
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
    }
}

@Composable
private fun StopDescription(
    overview: String?,
    note: String?,
    overviewLines: Int,
    modifier: Modifier = Modifier,
) {
    val overviewStyle = MaterialTheme.typography.bodyMedium
    val overviewContent: @Composable () -> Unit = {
        if (overview != null) {
            Text(
                text = overview,
                style = overviewStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = overviewLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    val noteContent: @Composable () -> Unit = {
        if (note != null) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Layout(
        contents = listOf(overviewContent, noteContent),
        modifier = modifier,
    ) { (overviewMeasurables, noteMeasurables), constraints ->
        val available = constraints.copy(minWidth = 0, minHeight = 0)
        val notePlaceable = noteMeasurables.firstOrNull()?.measure(available)
        val noteSpace = notePlaceable?.let { it.height + HERO_NOTE_GAP.roundToPx() } ?: 0
        val overviewSpace = constraints.maxHeight - noteSpace
        val overviewPlaceable =
            overviewMeasurables
                .firstOrNull()
                ?.takeIf { overviewSpace >= overviewStyle.lineHeight.roundToPx() }
                ?.measure(available.copy(maxHeight = overviewSpace))
        layout(constraints.maxWidth, constraints.maxHeight) {
            overviewPlaceable?.placeRelative(0, 0)
            val noteTop = overviewPlaceable?.let { it.height + HERO_NOTE_GAP.roundToPx() } ?: 0
            notePlaceable?.placeRelative(0, noteTop)
        }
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
