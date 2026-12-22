package com.makd.afinity.ui.tv.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.tvhome.TvApp
import com.makd.afinity.tvhome.TvInput
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.TvGridCard
import com.makd.afinity.ui.components.rememberTvGridFocus
import com.makd.afinity.ui.components.tvGridFocus
import com.makd.afinity.ui.home.components.HomeSectionHeader
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.tv.weather.TvWeather

private const val COLUMNS = 5

@Composable
fun TvAllAppsScreen(
    onBackClick: () -> Unit,
    onHomeClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: TvAppsViewModel = hiltViewModel(),
) {
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val homeApps by viewModel.homeApps.collectAsStateWithLifecycle()
    val inputs by viewModel.inputs.collectAsStateWithLifecycle()

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopAppBar(
                title = { AfinityTopAppBarTitle(stringResource(R.string.tv_apps_all)) },
                onBackClick = onBackClick,
                onHomeClick = onHomeClick,
                backgroundOpacity = backgroundOpacity,
                actions = {
                    TvWeather(modifier = Modifier.padding(end = 12.dp))
                    TvClock(modifier = Modifier.padding(end = CardDimensions.RowGutter))
                },
            )
        },
        modifier = modifier,
    ) {
        TvAppsGrid(
            inputs = inputs,
            apps = apps,
            homeApps = homeApps.orEmpty(),
            viewModel = viewModel,
        )
    }
}

@Composable
private fun TvAppsGrid(
    inputs: List<TvInput>,
    apps: List<TvApp>,
    homeApps: List<TvApp>,
    viewModel: TvAppsViewModel,
) {
    val gridState = rememberLazyGridState()
    val focus = rememberTvGridFocus(gridState)
    val open = rememberOpenOnTv()
    val onHome = remember(homeApps) { homeApps.map { it.packageName }.toSet() }

    RefocusWhenTileIsGone(inputs.size + apps.size)

    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        state = gridState,
        modifier = Modifier.fillMaxSize().tvGridFocus(focus),
        contentPadding =
            PaddingValues(
                start = CardDimensions.RowGutter,
                end = CardDimensions.RowGutter,
                top = 16.dp,
                bottom = 24.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.RowGap),
    ) {
        if (inputs.isNotEmpty()) {
            item(key = "inputs_title", span = { GridItemSpan(maxLineSpan) }) {
                HomeSectionHeader(
                    title = stringResource(R.string.tv_apps_inputs),
                    bottomPadding = 0.dp,
                )
            }
            itemsIndexed(
                items = inputs,
                key = { _, input -> "input_${input.id}" },
            ) { index, input ->
                TvGridCard(focus, index) {
                    TvInputTile(input = input, onClick = { open { viewModel.open(input) } })
                }
            }
        }
        item(key = "apps_title", span = { GridItemSpan(maxLineSpan) }) {
            HomeSectionHeader(
                title = stringResource(R.string.tv_apps_title),
                modifier = Modifier.padding(top = if (inputs.isEmpty()) 0.dp else 12.dp),
                bottomPadding = 0.dp,
            )
        }
        itemsIndexed(items = apps, key = { _, app -> app.packageName }) { index, app ->
            TvGridCard(focus, inputs.size + index) {
                TvAppTile(
                    app = app,
                    isOnHome = app.packageName in onHome,
                    viewModel = viewModel,
                    showsPin = true,
                )
            }
        }
    }
}
