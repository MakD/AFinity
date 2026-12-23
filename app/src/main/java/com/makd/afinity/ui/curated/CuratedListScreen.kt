package com.makd.afinity.ui.curated

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.curated.CuratedList
import com.makd.afinity.data.models.curated.CuratedListEntry
import com.makd.afinity.data.models.curated.CuratedListTitle
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.DetailGutter
import com.makd.afinity.ui.components.FAB_CONTENT_BOTTOM_PADDING
import com.makd.afinity.ui.components.FilterSortToolbar
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.GridCardArtworkFallbackWidth
import com.makd.afinity.ui.components.HideTvTopBarWhenScrolled
import com.makd.afinity.ui.components.RequestDarkNavigationBar
import com.makd.afinity.ui.components.RequestDarkStatusBar
import com.makd.afinity.ui.components.SortOptionsDialog
import com.makd.afinity.ui.components.TvGridCard
import com.makd.afinity.ui.components.TvGridFocus
import com.makd.afinity.ui.components.afinitySectionTitleStyle
import com.makd.afinity.ui.components.afinityTopAppBarHeight
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberFilterSortToolbarScrollBehavior
import com.makd.afinity.ui.components.rememberGridCellWidth
import com.makd.afinity.ui.components.rememberTvGridFocus
import com.makd.afinity.ui.components.tvGridFocus
import com.makd.afinity.ui.components.windowHeightDp
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.item.components.shared.LandscapeDetailTheme
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.IBMPlexSansCondensed
import com.makd.afinity.ui.utils.IntentUtils
import com.makd.afinity.ui.utils.LocalIsTelevision
import kotlinx.coroutines.delay

private enum class CuratedFilter(val labelRes: Int) {
    ALL(R.string.filter_all),
    OWNED(R.string.watch_path_legend_in_library),
    MISSING(R.string.not_in_library_title),
}

private enum class CuratedSort(val labelRes: Int) {
    OWNED_FIRST(R.string.curated_sort_owned_first),
    LIST_ORDER(R.string.curated_sort_list_order),
    TITLE(R.string.sort_option_title),
    RELEASE_DATE(R.string.sort_option_release_date),
}

private class CuratedRow(val title: CuratedListTitle, val item: AfinityItem?) {
    val displayName: String
        get() = item?.name ?: title.entry.title
}

private class CuratedSections(
    val main: List<CuratedRow>,
    val missing: List<CuratedRow> = emptyList(),
    val hasHeadings: Boolean = false,
)

@Composable
fun CuratedListScreen(
    onBackClick: () -> Unit,
    onHomeClick: (() -> Unit)?,
    onItemClick: (AfinityItem) -> Unit,
    onRequestClick: (mediaType: String, tmdbId: Int, title: String) -> Unit,
    onShowSnackbar: (String) -> Unit,
    viewModel: CuratedListViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isSeerrConnected by viewModel.isSeerrConnected.collectAsStateWithLifecycle()
    val isTelevision = LocalIsTelevision.current
    val isWide = isTelevision || isLandscapeWindow()
    val context = LocalContext.current
    val gridState = rememberLazyGridState()
    val heroHeight = heroHeight()
    val heroHeightPx = with(LocalDensity.current) { heroHeight.toPx() }
    val headerGone = { gridState.headerScrollFraction(heroHeightPx) }
    val name = uiState.list?.style?.name.orEmpty()
    val openFailed = stringResource(R.string.curated_open_failed)
    val isLoaded = !uiState.isLoading && !uiState.hasError

    RequestDarkStatusBar(enabled = true)
    RequestDarkNavigationBar(enabled = true)

    LandscapeDetailTheme {
        AfinityScreen(
            topBar = { backgroundOpacity ->
                AfinityTopAppBar(
                    title = {
                        if (!isWide || !isLoaded) {
                            AfinityTopAppBarTitle(
                                text = name,
                                modifier =
                                    Modifier.graphicsLayer {
                                        alpha = if (isLoaded) headerGone() else 1f
                                    },
                            )
                        }
                    },
                    onBackClick = onBackClick,
                    onHomeClick = onHomeClick,
                    backgroundOpacity = backgroundOpacity,
                    modifier =
                        if (isWide && !isTelevision && isLoaded) Modifier.width(paneWidth())
                        else Modifier,
                )
            },
            mode = if (isWide) AfinityScreenMode.Hero else AfinityScreenMode.Immersive,
            scrollOpacity = headerGone,
            modifier = modifier.fillMaxSize(),
        ) { innerPadding ->
            val list = uiState.list
            when {
                uiState.isLoading -> FullScreenLoading(modifier = Modifier.padding(innerPadding))

                uiState.hasError || list == null ->
                    FullScreenError(
                        message = stringResource(R.string.curated_load_failed),
                        actionText = stringResource(R.string.action_retry),
                        onActionClick = viewModel::load,
                        modifier = Modifier.padding(innerPadding),
                    )

                else ->
                    CuratedListContent(
                        list = list,
                        name = name,
                        uiState = uiState,
                        gridState = gridState,
                        isWide = isWide,
                        heroHeight = heroHeight,
                        innerPadding = innerPadding,
                        onItemClick = onItemClick,
                        onMissingClick = { entry ->
                            val tmdbId = entry.tmdbId
                            val mediaType = if (entry.isSeries) "tv" else "movie"
                            if (tmdbId != null && isSeerrConnected) {
                                onRequestClick(mediaType, tmdbId, entry.title)
                            } else {
                                val url =
                                    when {
                                        tmdbId != null ->
                                            "https://www.themoviedb.org/$mediaType/$tmdbId"
                                        entry.imdbId != null ->
                                            "https://www.imdb.com/title/${entry.imdbId}/"
                                        else -> null
                                    }
                                if (url == null || !IntentUtils.openCustomTab(context, url)) {
                                    onShowSnackbar(openFailed)
                                }
                            }
                        },
                    )
            }
        }
    }
}

@Composable
private fun CuratedListContent(
    list: CuratedList,
    name: String,
    uiState: CuratedListUiState,
    gridState: LazyGridState,
    isWide: Boolean,
    heroHeight: Dp,
    innerPadding: PaddingValues,
    onItemClick: (AfinityItem) -> Unit,
    onMissingClick: (CuratedListEntry) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf(CuratedFilter.ALL) }
    var sort by rememberSaveable { mutableStateOf(CuratedSort.OWNED_FIRST) }
    var descending by rememberSaveable { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }

    val rows =
        remember(uiState.titles, uiState.items) {
            val byId = uiState.items.associateBy { it.id }
            uiState.titles.map { title -> CuratedRow(title, title.itemId?.let { byId[it] }) }
        }
    val sections =
        remember(rows, filter, sort, descending) { rows.arranged(filter, sort, descending) }
    val ownedCount = remember(rows) { rows.count { it.item != null } }

    val playerClearance = playerClearance()
    val isTelevision = LocalIsTelevision.current
    val toolbarScroll = rememberFilterSortToolbarScrollBehavior()
    val cellWidth = rememberGridCellWidth()
    val tvFocus = rememberTvGridFocus(gridState)
    val layoutDirection = LocalLayoutDirection.current
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val gutter = CardDimensions.RowGutter
    val startInset = innerPadding.calculateStartPadding(layoutDirection)
    val paneEnd = if (isWide) startInset + paneWidth() else 0.dp
    val gridStart = if (isWide) gutter else startInset + gutter
    val gridEnd = innerPadding.calculateEndPadding(layoutDirection) + gutter
    val gridTop =
        when {
            !isWide -> 0.dp
            isTelevision -> statusBarHeight + afinityTopAppBarHeight() + 8.dp
            else -> statusBarHeight + 12.dp
        }

    val artworkWidth = cellWidth.orElse(GridCardArtworkFallbackWidth)
    val columns = cellWidth.columnCount.takeIf { it > 0 } ?: FALLBACK_COLUMNS
    val missingColumns = columns + 1
    val missingRows =
        remember(sections, missingColumns) { sections.missing.chunked(missingColumns) }
    val missingWidth = (artworkWidth * columns - CardDimensions.RowGap) / missingColumns
    val accent = list.style.accent

    var focusedPosition by rememberSaveable { mutableStateOf<Int?>(null) }
    var spotlightPosition by rememberSaveable { mutableStateOf<Int?>(null) }
    var hasMoved by rememberSaveable { mutableStateOf(false) }
    val onCardFocused: (CuratedRow) -> Unit = { row ->
        val position = row.title.position
        if (focusedPosition != null && focusedPosition != position) hasMoved = true
        focusedPosition = position
    }
    val spotlight =
        remember(rows, spotlightPosition) {
            rows
                .firstOrNull { it.title.position == spotlightPosition }
                ?.let { row ->
                    row.item?.let { item ->
                        CuratedSpotlight(
                            item = item,
                            rank = row.title.position.takeIf { list.isRanked },
                            year = row.title.entry.year,
                        )
                    }
                }
        }

    if (isTelevision) {
        LaunchedEffect(focusedPosition, hasMoved) {
            if (!hasMoved) return@LaunchedEffect
            delay(SPOTLIGHT_DELAY_MILLIS)
            spotlightPosition = focusedPosition
        }

        HideTvTopBarWhenScrolled(
            key = gridState,
            barHeight = afinityTopAppBarHeight(),
            firstVisibleItemIndex = { gridState.firstVisibleItemIndex },
            firstVisibleItemScrollOffset = { gridState.firstVisibleItemScrollOffset },
        )
    }

    Box(modifier = Modifier.fillMaxSize().nestedScroll(toolbarScroll)) {
        if (isWide) {
            CuratedPaneBackdrop(
                list = list,
                spotlight = spotlight,
                paneEnd = paneEnd,
                detailsStart = startInset + DetailGutter,
                detailsTop = gridTop,
            )
            CuratedListSummary(
                list = list,
                name = name,
                ownedCount = ownedCount,
                totalCount = rows.size,
                titleSize = paneWidth() * PANE_TITLE_FRACTION,
                modifier =
                    Modifier.align(Alignment.BottomStart)
                        .width(paneEnd)
                        .padding(
                            start = startInset + DetailGutter,
                            end = DetailGutter,
                            bottom =
                                innerPadding.calculateBottomPadding() + 24.dp + playerClearance,
                        ),
            )
        } else {
            HeroBackdrop(list = list, height = heroHeight, gridState = gridState)
        }

        LazyVerticalGrid(
            columns = cellWidth.track(CardDimensions.gridCells()),
            modifier = Modifier.fillMaxSize().padding(start = paneEnd).tvGridFocus(tvFocus),
            state = gridState,
            contentPadding =
                PaddingValues(
                    start = gridStart,
                    top = gridTop,
                    end = gridEnd,
                    bottom =
                        innerPadding.calculateBottomPadding() +
                            FAB_CONTENT_BOTTOM_PADDING +
                            playerClearance,
                ),
            horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
            verticalArrangement = Arrangement.spacedBy(CardDimensions.GridRowGap),
        ) {
            if (!isWide) {
                fullWidthItem("header") {
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = heroHeight),
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        CuratedListSummary(
                            list = list,
                            name = name,
                            ownedCount = ownedCount,
                            totalCount = rows.size,
                            titleSize = HeroTitleSize,
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(
                                        top = statusBarHeight + afinityTopAppBarHeight(),
                                        bottom = 8.dp,
                                    ),
                        )
                    }
                }
            }

            if (sections.hasHeadings && sections.main.isNotEmpty()) {
                fullWidthItem("main_heading") {
                    SectionHeading(text = stringResource(R.string.watch_path_legend_in_library))
                }
            }
            itemsIndexed(
                items = sections.main,
                key = { _, row -> row.title.position },
                contentType = { _, row -> row.item != null },
            ) { index, row ->
                CuratedGridCell(tvFocus, index, onFocused = { onCardFocused(row) }) {
                    val rank = row.title.position.takeIf { list.isRanked }
                    val item = row.item
                    if (item != null) {
                        OwnedTitleCard(
                            item = item,
                            rank = rank,
                            accent = accent,
                            artworkWidth = artworkWidth,
                            onClick = { onItemClick(item) },
                        )
                    } else {
                        MissingTitleCard(
                            entry = row.title.entry,
                            rank = rank,
                            artworkWidth = artworkWidth,
                            showCaption = true,
                            onClick = { onMissingClick(row.title.entry) },
                        )
                    }
                }
            }

            if (missingRows.isNotEmpty()) {
                fullWidthItem("missing_heading") {
                    SectionHeading(
                        text = stringResource(R.string.not_in_library_title),
                        count = sections.missing.size,
                    )
                }
                itemsIndexed(
                    items = missingRows,
                    key = { _, row -> "missing_${row.first().title.position}" },
                    span = { _, _ -> GridItemSpan(maxLineSpan) },
                    contentType = { _, _ -> "missing_row" },
                ) { rowIndex, row ->
                    MissingRow(
                        rows = row,
                        columns = missingColumns,
                        isRanked = list.isRanked,
                        artworkWidth = missingWidth,
                        firstIndex = sections.main.size + rowIndex * missingColumns,
                        tvFocus = tvFocus,
                        onCardFocused = onCardFocused,
                        onMissingClick = onMissingClick,
                    )
                }
            }
        }

        FilterSortToolbar(
            modifier =
                Modifier.align(Alignment.BottomCenter)
                    .padding(
                        start = paneEnd,
                        bottom = innerPadding.calculateBottomPadding() + 16.dp + playerClearance,
                    ),
            onFilterClick = { showFilterDialog = true },
            filterActive = filter != CuratedFilter.ALL,
            onSortClick = { showSortDialog = true },
            scrollBehavior = toolbarScroll,
            sortLabel = stringResource(sort.labelRes),
        )
    }

    if (showFilterDialog) {
        SortOptionsDialog(
            options = CuratedFilter.entries,
            current = filter,
            currentDescending = false,
            optionLabel = { stringResource(it.labelRes) },
            onDismiss = { showFilterDialog = false },
            onSortSelected = { selected, _ -> filter = selected },
            title = stringResource(R.string.cd_filter_fab),
            showDirection = false,
        )
    }

    if (showSortDialog) {
        SortOptionsDialog(
            options = CuratedSort.entries,
            current = sort,
            currentDescending = descending,
            optionLabel = { stringResource(it.labelRes) },
            onDismiss = { showSortDialog = false },
            onSortSelected = { selected, isDescending ->
                sort = selected
                descending = isDescending
            },
        )
    }
}

private fun LazyGridScope.fullWidthItem(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = key) { content() }
}

@Composable
private fun HeroBackdrop(list: CuratedList, height: Dp, gridState: LazyGridState) {
    val background = MaterialTheme.colorScheme.background
    Box(
        modifier =
            Modifier.fillMaxWidth().height(height).graphicsLayer {
                val scrolled =
                    if (gridState.firstVisibleItemIndex > 0) size.height
                    else gridState.firstVisibleItemScrollOffset.toFloat()
                translationY = -scrolled
                alpha = if (scrolled >= size.height) 0f else 1f
            },
    ) {
        CuratedListArtwork(list = list, modifier = Modifier.fillMaxSize())
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to background.copy(alpha = 0.35f),
                            0.2f to background.copy(alpha = 0f),
                            0.45f to background.copy(alpha = 0.1f),
                            1f to background,
                        ),
                    ),
        )
    }
}

@Composable
private fun CuratedGridCell(
    tvFocus: TvGridFocus?,
    index: Int,
    onFocused: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (tvFocus == null) {
        content()
        return
    }
    TvGridCard(tvFocus, index) {
        Box(modifier = Modifier.onFocusChanged { if (it.hasFocus) onFocused() }) { content() }
    }
}

@Composable
private fun CuratedListSummary(
    list: CuratedList,
    name: String,
    ownedCount: Int,
    totalCount: Int,
    titleSize: Dp,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        CuratedListLettering(
            list = list,
            smallSize = titleSize * SMALL_TITLE_FRACTION,
            bigSize = titleSize,
            modifier =
                Modifier.fillMaxWidth().clearAndSetSemantics {
                    contentDescription = name
                    heading()
                },
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = libraryCountText(ownedCount, totalCount, list.style.accent),
            style =
                MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    lineHeight = CountLineHeight,
                ),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(list.sourceRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun libraryCountText(ownedCount: Int, totalCount: Int, accent: Color): AnnotatedString {
    val template =
        stringResource(R.string.watch_path_in_library_of)
            .replace(TOTAL_PLACEHOLDER, totalCount.toString())
    val countStyle =
        SpanStyle(
            color = accent,
            fontSize = CountSize,
            fontWeight = FontWeight.Bold,
            fontFamily = IBMPlexSansCondensed,
        )
    return buildAnnotatedString {
        append(template.substringBefore(OWNED_PLACEHOLDER))
        withStyle(countStyle) { append(ownedCount.toString()) }
        append(template.substringAfter(OWNED_PLACEHOLDER))
    }
}

@Composable
private fun SectionHeading(text: String, count: Int? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = text,
            style = afinitySectionTitleStyle(),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f).alignByBaseline(),
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}

@Composable
private fun MissingRow(
    rows: List<CuratedRow>,
    columns: Int,
    isRanked: Boolean,
    artworkWidth: Dp,
    firstIndex: Int,
    tvFocus: TvGridFocus?,
    onCardFocused: (CuratedRow) -> Unit,
    onMissingClick: (CuratedListEntry) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
    ) {
        repeat(columns) { column ->
            Box(modifier = Modifier.weight(1f)) {
                rows.getOrNull(column)?.let { row ->
                    CuratedGridCell(
                        tvFocus = tvFocus,
                        index = firstIndex + column,
                        onFocused = { onCardFocused(row) },
                    ) {
                        MissingTitleCard(
                            entry = row.title.entry,
                            rank = row.title.position.takeIf { isRanked },
                            artworkWidth = artworkWidth,
                            showCaption = false,
                            onClick = { onMissingClick(row.title.entry) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun heroHeight(): Dp =
    minOf(windowWidthDp() * HERO_WIDTH_FRACTION, windowHeightDp() * HERO_HEIGHT_FRACTION)

@Composable
private fun paneWidth(): Dp = (windowWidthDp() * PANE_WIDTH_FRACTION).coerceIn(PaneMin, PaneMax)

private fun LazyGridState.headerScrollFraction(heroHeightPx: Float): Float {
    if (firstVisibleItemIndex > 0) return 1f
    val scrolled = firstVisibleItemScrollOffset / heroHeightPx
    return ((scrolled - HEADER_FADE_START) / HEADER_FADE_LENGTH).coerceIn(0f, 1f)
}

private fun List<CuratedRow>.arranged(
    shown: CuratedFilter,
    sort: CuratedSort,
    descending: Boolean,
): CuratedSections {
    val filtered =
        when (shown) {
            CuratedFilter.ALL -> this
            CuratedFilter.OWNED -> filter { it.item != null }
            CuratedFilter.MISSING -> filter { it.item == null }
        }
    val ascending =
        when (sort) {
            CuratedSort.OWNED_FIRST,
            CuratedSort.LIST_ORDER -> filtered.sortedBy { it.title.position }
            CuratedSort.TITLE -> filtered.sortedBy { it.displayName.lowercase() }
            CuratedSort.RELEASE_DATE -> filtered.sortedBy { it.title.entry.year ?: Int.MAX_VALUE }
        }
    val ordered = if (descending) ascending.reversed() else ascending
    if (sort != CuratedSort.OWNED_FIRST) return CuratedSections(main = ordered)

    val (owned, missing) = ordered.partition { it.item != null }
    return CuratedSections(main = owned, missing = missing, hasHeadings = true)
}

private const val SPOTLIGHT_DELAY_MILLIS = 300L
private const val FALLBACK_COLUMNS = 3
private const val HERO_WIDTH_FRACTION = 1.2f
private const val HERO_HEIGHT_FRACTION = 0.55f
private const val HEADER_FADE_START = 0.55f
private const val HEADER_FADE_LENGTH = 0.25f
private const val PANE_WIDTH_FRACTION = 0.35f
private const val PANE_TITLE_FRACTION = 0.21f
private const val SMALL_TITLE_FRACTION = 0.36f
private const val OWNED_PLACEHOLDER = "%1\$d"
private const val TOTAL_PLACEHOLDER = "%2\$d"
private val CountSize = 36.sp
private val CountLineHeight = 40.sp
private val HeroTitleSize = 72.dp
private val PaneMin = 240.dp
private val PaneMax = 420.dp
