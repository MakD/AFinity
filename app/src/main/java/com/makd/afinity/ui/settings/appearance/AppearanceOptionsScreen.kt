package com.makd.afinity.ui.settings.appearance

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.common.CardSize
import com.makd.afinity.data.models.common.DetailLayout
import com.makd.afinity.data.models.common.DrawerLibrariesMode
import com.makd.afinity.data.models.common.EpisodeLayout
import com.makd.afinity.data.models.common.FavoritesLayout
import com.makd.afinity.data.models.common.HeroStyle
import com.makd.afinity.navigation.LocalPlayerOffset
import com.makd.afinity.ui.components.AfinityBackButton
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinitySlider
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AfinityTopBar
import com.makd.afinity.ui.components.EndAlignedDropdownMenu
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.TvListFocusArea
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.components.rememberTvListFocus
import com.makd.afinity.ui.components.tvListFocus
import com.makd.afinity.ui.settings.SettingsViewModel
import com.makd.afinity.ui.theme.AppFont
import com.makd.afinity.ui.theme.ThemeMode
import com.makd.afinity.ui.utils.TvListScrolling
import kotlin.math.roundToInt

@Composable
fun AppearanceOptionsScreen(
    onBackClick: () -> Unit,
    onCustomSectionsClick: () -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings = collectAppearanceSettings(viewModel)

    AppearanceSettingsLayout(
        onBackClick = onBackClick,
        modifier = modifier,
        showBackButton = showBackButton,
    ) {
        item { ThemeGroup(settings = settings, viewModel = viewModel) }
        item { NavigationGroup(settings = settings, viewModel = viewModel) }
        item {
            SettingsGroup(title = stringResource(R.string.settings_group_home_screen)) {
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_row_custom),
                    title = stringResource(R.string.custom_sections_title),
                    subtitle = stringResource(R.string.custom_sections_settings_summary),
                    onClick = onCustomSectionsClick,
                )
                SettingsDivider()
                HeroStyleSelectorItem(
                    selectedStyle = settings.heroStyle,
                    onStyleSelected = viewModel::setHeroStyle,
                )
                SettingsDivider()
                HomeRowItems(settings = settings, viewModel = viewModel)
            }
        }
        item { ContentLayoutGroup(settings = settings, viewModel = viewModel) }
        item {
            ThemeMusicGroup(settings = settings, viewModel = viewModel) {
                SettingsDivider()
                SettingsSwitchItem(
                    icon = painterResource(id = R.drawable.ic_cellular_data),
                    title = stringResource(R.string.pref_theme_music_mobile_data_title),
                    subtitle = stringResource(R.string.pref_theme_music_mobile_data_summary),
                    checked = settings.themeMusicOnMobileData,
                    onCheckedChange = viewModel::toggleThemeMusicOnMobileData,
                )
            }
        }
    }
}

@Immutable
internal data class AppearanceSettings(
    val themeMode: String,
    val dynamicColors: Boolean,
    val appFont: String,
    val navigationDrawerEnabled: Boolean,
    val drawerLibrariesMode: DrawerLibrariesMode,
    val sideSheetEnabled: Boolean,
    val heroStyle: HeroStyle,
    val combineLibrarySections: Boolean,
    val homeSortByDateAdded: Boolean,
    val latestRowsVisible: Boolean,
    val nextUpRowVisible: Boolean,
    val mergeContinueWatchingNextUp: Boolean,
    val nextUpMaxDays: Int,
    val cardSize: CardSize,
    val detailLayout: DetailLayout,
    val favoritesLayout: FavoritesLayout,
    val episodeLayout: EpisodeLayout,
    val blurUnwatchedEpisodes: Boolean,
    val showEpisodeCounts: Boolean,
    val showChapters: Boolean,
    val showRatings: Boolean,
    val showAwards: Boolean,
    val showCuratedLists: Boolean,
    val originalImages: Boolean,
    val lastFmPopularSort: Boolean,
    val themeMusicEnabled: Boolean,
    val themeMusicVolume: Int,
    val themeMusicOnMobileData: Boolean,
)

@Composable
internal fun collectAppearanceSettings(viewModel: SettingsViewModel): AppearanceSettings {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val combineLibrarySections by viewModel.combineLibrarySections.collectAsStateWithLifecycle()
    val homeSortByDateAdded by viewModel.homeSortByDateAdded.collectAsStateWithLifecycle()
    val latestRowsVisible by viewModel.latestRowsVisible.collectAsStateWithLifecycle()
    val nextUpRowVisible by viewModel.nextUpRowVisible.collectAsStateWithLifecycle()
    val mergeContinueWatchingNextUp by
        viewModel.mergeContinueWatchingNextUp.collectAsStateWithLifecycle()
    val nextUpMaxDays by viewModel.nextUpMaxDays.collectAsStateWithLifecycle()
    val navigationDrawerEnabled by viewModel.navigationDrawerEnabled.collectAsStateWithLifecycle()
    val drawerLibrariesMode by viewModel.drawerLibrariesMode.collectAsStateWithLifecycle()
    val sideSheetEnabled by viewModel.sideSheetEnabled.collectAsStateWithLifecycle()
    val episodeLayout by viewModel.episodeLayout.collectAsStateWithLifecycle()
    val blurUnwatchedEpisodes by viewModel.blurUnwatchedEpisodes.collectAsStateWithLifecycle()
    val detailLayout by viewModel.detailLayout.collectAsStateWithLifecycle()
    val favoritesLayout by viewModel.favoritesLayout.collectAsStateWithLifecycle()
    val cardSize by viewModel.cardSize.collectAsStateWithLifecycle()
    val heroStyle by viewModel.heroStyle.collectAsStateWithLifecycle()
    val showEpisodeCounts by viewModel.showEpisodeCounts.collectAsStateWithLifecycle()
    val showChapters by viewModel.showChapters.collectAsStateWithLifecycle()
    val showRatings by viewModel.showRatings.collectAsStateWithLifecycle()
    val showAwards by viewModel.showAwards.collectAsStateWithLifecycle()
    val showCuratedLists by viewModel.showCuratedLists.collectAsStateWithLifecycle()
    val originalImages by viewModel.originalImages.collectAsStateWithLifecycle()
    val lastFmPopularSort by viewModel.lastFmPopularSort.collectAsStateWithLifecycle()
    val appFont by viewModel.appFont.collectAsStateWithLifecycle()
    val themeMusicEnabled by viewModel.themeMusicEnabled.collectAsStateWithLifecycle()
    val themeMusicVolume by viewModel.themeMusicVolume.collectAsStateWithLifecycle()
    val themeMusicOnMobileData by viewModel.themeMusicOnMobileData.collectAsStateWithLifecycle()

    return AppearanceSettings(
        themeMode = uiState.themeMode,
        dynamicColors = uiState.dynamicColors,
        appFont = appFont,
        navigationDrawerEnabled = navigationDrawerEnabled,
        drawerLibrariesMode = drawerLibrariesMode,
        sideSheetEnabled = sideSheetEnabled,
        heroStyle = heroStyle,
        combineLibrarySections = combineLibrarySections,
        homeSortByDateAdded = homeSortByDateAdded,
        latestRowsVisible = latestRowsVisible,
        nextUpRowVisible = nextUpRowVisible,
        mergeContinueWatchingNextUp = mergeContinueWatchingNextUp,
        nextUpMaxDays = nextUpMaxDays,
        cardSize = cardSize,
        detailLayout = detailLayout,
        favoritesLayout = favoritesLayout,
        episodeLayout = episodeLayout,
        blurUnwatchedEpisodes = blurUnwatchedEpisodes,
        showEpisodeCounts = showEpisodeCounts,
        showChapters = showChapters,
        showRatings = showRatings,
        showAwards = showAwards,
        showCuratedLists = showCuratedLists,
        originalImages = originalImages,
        lastFmPopularSort = lastFmPopularSort,
        themeMusicEnabled = themeMusicEnabled,
        themeMusicVolume = themeMusicVolume,
        themeMusicOnMobileData = themeMusicOnMobileData,
    )
}

@Composable
internal fun AppearanceSettingsLayout(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    title: String = stringResource(R.string.appearance_title),
    content: LazyListScope.() -> Unit,
) {
    val playerOffset = LocalPlayerOffset.current

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopBar(
                title = { AfinityTopAppBarTitle(title) },
                navigationIcon = { if (showBackButton) AfinityBackButton(onClick = onBackClick) },
                backgroundOpacity = backgroundOpacity,
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val customPadding =
            PaddingValues(
                top = innerPadding.calculateTopPadding(),
                start = innerPadding.calculateStartPadding(layoutDirection),
                end = innerPadding.calculateEndPadding(layoutDirection),
                bottom = max(innerPadding.calculateBottomPadding(), playerOffset),
            )
        val listState = rememberLazyListState()
        val listFocus = rememberTvListFocus()
        TvListScrolling(listState) {
            TvListFocusArea(listFocus) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().tvListFocus(listFocus),
                    contentPadding =
                        PaddingValues(
                            top = customPadding.calculateTopPadding() + 16.dp,
                            start = customPadding.calculateStartPadding(layoutDirection),
                            end = customPadding.calculateEndPadding(layoutDirection),
                            bottom = customPadding.calculateBottomPadding() + 16.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
internal fun ThemeGroup(settings: AppearanceSettings, viewModel: SettingsViewModel) {
    SettingsGroup(title = stringResource(R.string.settings_group_theme)) {
        ThemeSelectorItem(
            currentThemeMode = settings.themeMode,
            onThemeModeChange = viewModel::setThemeMode,
        )
        SettingsDivider()
        FontSelectorItem(
            currentFont = settings.appFont,
            onFontChange = viewModel::setAppFont,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SettingsDivider()
            SettingsSwitchItem(
                icon = painterResource(id = R.drawable.ic_colorize),
                title = stringResource(R.string.pref_dynamic_colors_title),
                subtitle = stringResource(R.string.pref_dynamic_colors_summary),
                checked = settings.dynamicColors,
                onCheckedChange = viewModel::toggleDynamicColors,
            )
        }
    }
}

@Composable
private fun NavigationGroup(settings: AppearanceSettings, viewModel: SettingsViewModel) {
    SettingsGroup(title = stringResource(R.string.settings_group_navigation)) {
        SettingsSwitchItem(
            icon = painterResource(id = R.drawable.ic_menu),
            title = stringResource(R.string.pref_navigation_drawer_title),
            subtitle = stringResource(R.string.pref_navigation_drawer_summary),
            checked = settings.navigationDrawerEnabled,
            onCheckedChange = viewModel::toggleNavigationDrawer,
        )
        SettingsDivider()
        DrawerLibrariesModeSelectorItem(
            selectedMode = settings.drawerLibrariesMode,
            onModeSelected = viewModel::setDrawerLibrariesMode,
            enabled = settings.navigationDrawerEnabled,
        )
        SettingsDivider()
        SettingsSwitchItem(
            icon = painterResource(id = R.drawable.ic_sidesheet),
            title = stringResource(R.string.pref_side_sheet_title),
            subtitle = stringResource(R.string.pref_side_sheet_summary),
            checked = settings.sideSheetEnabled,
            onCheckedChange = viewModel::toggleSideSheet,
        )
    }
}

@Composable
internal fun HomeRowItems(settings: AppearanceSettings, viewModel: SettingsViewModel) {
    val latestRowsVisible = settings.latestRowsVisible
    val nextUpRowVisible = settings.nextUpRowVisible

    SettingsSwitchItem(
        icon = painterResource(id = R.drawable.ic_view_module),
        title = stringResource(R.string.pref_combine_library_title),
        subtitle =
            if (latestRowsVisible) {
                stringResource(R.string.pref_combine_library_summary)
            } else {
                stringResource(R.string.pref_requires_latest_rows)
            },
        checked = settings.combineLibrarySections,
        onCheckedChange = viewModel::toggleCombineLibrarySections,
        enabled = latestRowsVisible,
    )
    SettingsDivider()
    SettingsSwitchItem(
        icon = painterResource(id = R.drawable.ic_calendar),
        title = stringResource(R.string.pref_sort_date_added_title),
        subtitle =
            if (latestRowsVisible) {
                stringResource(R.string.pref_sort_date_added_summary)
            } else {
                stringResource(R.string.pref_requires_latest_rows)
            },
        checked = settings.homeSortByDateAdded,
        onCheckedChange = viewModel::toggleHomeSortByDateAdded,
        enabled = latestRowsVisible,
    )
    SettingsDivider()
    SettingsSwitchItem(
        icon = painterResource(id = R.drawable.ic_arrows_join_2),
        title = stringResource(R.string.pref_merge_continue_next_up_title),
        subtitle =
            if (nextUpRowVisible) {
                stringResource(R.string.pref_merge_continue_next_up_summary)
            } else {
                stringResource(R.string.pref_requires_next_up_row)
            },
        checked = settings.mergeContinueWatchingNextUp,
        onCheckedChange = viewModel::toggleMergeContinueWatchingNextUp,
        enabled = nextUpRowVisible,
    )
    SettingsDivider()
    NextUpMaxDaysItem(
        days = settings.nextUpMaxDays,
        enabled = nextUpRowVisible,
        onDaysChange = viewModel::setNextUpMaxDays,
    )
}

@Composable
internal fun ContentLayoutGroup(
    settings: AppearanceSettings,
    viewModel: SettingsViewModel,
    showsDetailLayouts: Boolean = true,
) {
    SettingsGroup(title = stringResource(R.string.settings_group_content_layout)) {
        CardSizeSelectorItem(
            selectedSize = settings.cardSize,
            onSizeSelected = viewModel::setCardSize,
        )
        SettingsDivider()
        if (showsDetailLayouts) {
            DetailLayoutSelectorItem(
                selectedLayout = settings.detailLayout,
                onLayoutSelected = viewModel::setDetailLayout,
            )
            SettingsDivider()
        }
        FavoritesLayoutSelectorItem(
            selectedLayout = settings.favoritesLayout,
            onLayoutSelected = viewModel::setFavoritesLayout,
        )
        SettingsDivider()
        if (showsDetailLayouts && settings.detailLayout == DetailLayout.CLASSIC) {
            EpisodeLayoutSelectorItem(
                selectedLayout = settings.episodeLayout,
                onLayoutSelected = viewModel::setEpisodeLayout,
            )
            SettingsDivider()
        }
        SettingsSwitchItem(
            icon = painterResource(id = R.drawable.ic_visibility_off),
            title = stringResource(R.string.pref_blur_unwatched_episodes_title),
            subtitle = stringResource(R.string.pref_blur_unwatched_episodes_summary),
            checked = settings.blurUnwatchedEpisodes,
            onCheckedChange = viewModel::toggleBlurUnwatchedEpisodes,
        )
        SettingsDivider()
        SettingsSwitchItem(
            icon = painterResource(id = R.drawable.ic_number_123),
            title = stringResource(R.string.pref_show_episode_counts_title),
            subtitle = stringResource(R.string.pref_show_episode_counts_summary),
            checked = settings.showEpisodeCounts,
            onCheckedChange = viewModel::toggleShowEpisodeCounts,
        )
        SettingsDivider()
        SettingsSwitchItem(
            icon = painterResource(id = R.drawable.ic_bookmarks),
            title = stringResource(R.string.pref_show_chapters_title),
            subtitle = stringResource(R.string.pref_show_chapters_summary),
            checked = settings.showChapters,
            onCheckedChange = viewModel::toggleShowChapters,
        )
        SettingsDivider()
        SettingsSwitchItem(
            icon = painterResource(id = R.drawable.ic_visibility),
            title = stringResource(R.string.pref_show_ratings_title),
            subtitle = stringResource(R.string.pref_show_ratings_summary),
            checked = settings.showRatings,
            onCheckedChange = viewModel::toggleShowRatings,
        )
        SettingsDivider()
        SettingsSwitchItem(
            icon = painterResource(id = R.drawable.ic_laurel),
            title = stringResource(R.string.pref_show_awards_title),
            subtitle = stringResource(R.string.pref_show_awards_summary),
            checked = settings.showAwards,
            onCheckedChange = viewModel::toggleShowAwards,
        )
        SettingsDivider()
        SettingsSwitchItem(
            icon = painterResource(id = R.drawable.ic_list_details),
            title = stringResource(R.string.pref_show_curated_lists_title),
            subtitle = stringResource(R.string.pref_show_curated_lists_summary),
            checked = settings.showCuratedLists,
            onCheckedChange = viewModel::toggleShowCuratedLists,
        )
        SettingsDivider()
        SettingsSwitchItem(
            icon = painterResource(id = R.drawable.ic_photo_up),
            title = stringResource(R.string.pref_original_images_title),
            subtitle = stringResource(R.string.pref_original_images_summary),
            checked = settings.originalImages,
            onCheckedChange = viewModel::toggleOriginalImages,
        )
        SettingsDivider()
        SettingsSwitchItem(
            icon = painterResource(id = R.drawable.ic_flame_hot_outline),
            title = stringResource(R.string.pref_lastfm_popular_sort_title),
            subtitle = stringResource(R.string.pref_lastfm_popular_sort_summary),
            checked = settings.lastFmPopularSort,
            onCheckedChange = viewModel::toggleLastFmPopularSort,
        )
    }
}

@Composable
internal fun ThemeMusicGroup(
    settings: AppearanceSettings,
    viewModel: SettingsViewModel,
    extraItems: @Composable ColumnScope.() -> Unit = {},
) {
    SettingsGroup(title = stringResource(R.string.settings_group_theme_music)) {
        SettingsSwitchItem(
            icon = painterResource(id = R.drawable.ic_music),
            title = stringResource(R.string.pref_theme_music_title),
            subtitle = stringResource(R.string.pref_theme_music_summary),
            checked = settings.themeMusicEnabled,
            onCheckedChange = viewModel::toggleThemeMusic,
        )
        AnimatedVisibility(
            visible = settings.themeMusicEnabled,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Column {
                SettingsDivider()
                ThemeMusicVolumeItem(
                    volume = settings.themeMusicVolume,
                    onVolumeChange = viewModel::setThemeMusicVolume,
                )
                extraItems()
            }
        }
    }
}

@Composable
private fun ThemeMusicVolumeItem(volume: Int, onVolumeChange: (Int) -> Unit) {
    var sliderValue by remember(volume) { mutableFloatStateOf(volume.toFloat()) }

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(id = R.drawable.ic_volume_up),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = stringResource(R.string.pref_theme_music_volume_title),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                Text(
                    text = stringResource(R.string.percent_fmt, sliderValue.roundToInt()),
                    style =
                        MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        ),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        AfinitySlider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            onValueChangeFinished = { onVolumeChange(sliderValue.roundToInt()) },
            valueRange = 5f..100f,
            steps = 18,
            modifier = Modifier.padding(start = 40.dp).height(24.dp),
        )
    }
}

@Composable
private fun ThemeSelectorItem(currentThemeMode: String, onThemeModeChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val currentTheme = ThemeMode.fromString(currentThemeMode)

    Box {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_dark_mode),
            title = stringResource(R.string.pref_theme_mode_title),
            subtitle = getThemeModeDisplayName(currentTheme),
            onClick = { expanded = true },
            trailing = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            },
        )

        EndAlignedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            ThemeMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(getThemeModeDisplayName(mode)) },
                    onClick = {
                        onThemeModeChange(mode.name)
                        expanded = false
                    },
                    leadingIcon =
                        if (mode.name == currentThemeMode) {
                            {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                )
            }
        }
    }
}

@Composable
private fun NextUpMaxDaysItem(days: Int, enabled: Boolean, onDaysChange: (Int) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }

    SettingsItem(
        icon = painterResource(id = R.drawable.ic_hourglass_empty),
        title = stringResource(R.string.pref_next_up_max_days_title),
        subtitle =
            when {
                !enabled -> stringResource(R.string.pref_requires_next_up_row)
                days == 0 -> stringResource(R.string.label_unlimited)
                else -> pluralStringResource(R.plurals.pref_next_up_max_days_fmt, days, days)
            },
        onClick = { showDialog = true },
        enabled = enabled,
    )

    if (showDialog) {
        NextUpMaxDaysDialog(
            days = days,
            onDismiss = { showDialog = false },
            onConfirm = {
                onDaysChange(it)
                showDialog = false
            },
        )
    }
}

@Composable
private fun NextUpMaxDaysDialog(days: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by remember { mutableStateOf(days.toString()) }
    val parsed = text.toIntOrNull()

    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = onDismiss,
        title = { AfinityDialogTitle(text = stringResource(R.string.pref_next_up_max_days_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AfinityTextField(
                    value = text,
                    onValueChange = { input -> text = input.filter { it.isDigit() }.take(4) },
                    label = stringResource(R.string.pref_next_up_max_days_label),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.pref_next_up_max_days_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { parsed?.let(onConfirm) }, enabled = parsed != null) {
                Text(text = stringResource(R.string.custom_sections_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun CardSizeSelectorItem(selectedSize: CardSize, onSizeSelected: (CardSize) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_layout_grid),
            title = stringResource(R.string.pref_card_size_title),
            subtitle = getCardSizeDisplayName(selectedSize),
            onClick = { expanded = true },
            trailing = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            },
        )

        EndAlignedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            CardSize.entries.forEach { size ->
                DropdownMenuItem(
                    text = { Text(getCardSizeDisplayName(size)) },
                    onClick = {
                        onSizeSelected(size)
                        expanded = false
                    },
                    leadingIcon =
                        if (size == selectedSize) {
                            {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                )
            }
        }
    }
}

@Composable
private fun getCardSizeDisplayName(size: CardSize): String {
    return when (size) {
        CardSize.EXTRA_SMALL -> stringResource(R.string.card_size_extra_small)
        CardSize.SMALL -> stringResource(R.string.card_size_small)
        CardSize.DEFAULT -> stringResource(R.string.card_size_default)
        CardSize.LARGE -> stringResource(R.string.card_size_large)
    }
}

@Composable
private fun HeroStyleSelectorItem(
    selectedStyle: HeroStyle,
    onStyleSelected: (HeroStyle) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_carousel_horizontal),
            title = stringResource(R.string.pref_hero_style_title),
            subtitle = getHeroStyleDisplayName(selectedStyle),
            onClick = { expanded = true },
            trailing = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            },
        )

        EndAlignedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            HeroStyle.entries.forEach { style ->
                DropdownMenuItem(
                    text = { Text(getHeroStyleDisplayName(style)) },
                    onClick = {
                        onStyleSelected(style)
                        expanded = false
                    },
                    leadingIcon =
                        if (style == selectedStyle) {
                            {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                )
            }
        }
    }
}

@Composable
private fun getHeroStyleDisplayName(style: HeroStyle): String {
    return when (style) {
        HeroStyle.FULL_BLEED -> stringResource(R.string.hero_style_full_bleed)
        HeroStyle.PEEK -> stringResource(R.string.hero_style_peek)
        HeroStyle.INSET_CARD -> stringResource(R.string.hero_style_inset_card)
    }
}

@Composable
private fun DetailLayoutSelectorItem(
    selectedLayout: DetailLayout,
    onLayoutSelected: (DetailLayout) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_article),
            title = stringResource(R.string.pref_detail_layout_title),
            subtitle = getDetailLayoutDisplayName(selectedLayout),
            onClick = { expanded = true },
            trailing = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            },
        )

        EndAlignedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            DetailLayout.entries.forEach { layout ->
                DropdownMenuItem(
                    text = { Text(getDetailLayoutDisplayName(layout)) },
                    onClick = {
                        onLayoutSelected(layout)
                        expanded = false
                    },
                    leadingIcon =
                        if (layout == selectedLayout) {
                            {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                )
            }
        }
    }
}

@Composable
private fun FavoritesLayoutSelectorItem(
    selectedLayout: FavoritesLayout,
    onLayoutSelected: (FavoritesLayout) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_layout_list),
            title = stringResource(R.string.pref_favorites_layout_title),
            subtitle = getFavoritesLayoutDisplayName(selectedLayout),
            onClick = { expanded = true },
            trailing = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            },
        )

        EndAlignedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            FavoritesLayout.entries.forEach { layout ->
                DropdownMenuItem(
                    text = { Text(getFavoritesLayoutDisplayName(layout)) },
                    onClick = {
                        onLayoutSelected(layout)
                        expanded = false
                    },
                    leadingIcon =
                        if (layout == selectedLayout) {
                            {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                )
            }
        }
    }
}

@Composable
private fun getFavoritesLayoutDisplayName(layout: FavoritesLayout): String {
    return when (layout) {
        FavoritesLayout.ROWS -> stringResource(R.string.favorites_layout_rows)
        FavoritesLayout.CHIPS -> stringResource(R.string.favorites_layout_chips)
    }
}

@Composable
private fun DrawerLibrariesModeSelectorItem(
    selectedMode: DrawerLibrariesMode,
    onModeSelected: (DrawerLibrariesMode) -> Unit,
    enabled: Boolean,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_folder),
            title = stringResource(R.string.pref_libraries_in_drawer_title),
            subtitle = getDrawerLibrariesModeDisplayName(selectedMode),
            onClick = { expanded = true },
            enabled = enabled,
            trailing = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    tint =
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(
                            alpha = if (enabled) 1f else 0.38f,
                        ),
                    modifier = Modifier.size(24.dp),
                )
            },
        )

        EndAlignedDropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            DrawerLibrariesMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(getDrawerLibrariesModeDisplayName(mode)) },
                    onClick = {
                        onModeSelected(mode)
                        expanded = false
                    },
                    leadingIcon =
                        if (mode == selectedMode) {
                            {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                )
            }
        }
    }
}

@Composable
private fun getDrawerLibrariesModeDisplayName(mode: DrawerLibrariesMode): String {
    return when (mode) {
        DrawerLibrariesMode.OFF -> stringResource(R.string.drawer_libraries_mode_off)
        DrawerLibrariesMode.SCREEN -> stringResource(R.string.drawer_libraries_mode_screen)
        DrawerLibrariesMode.EACH -> stringResource(R.string.drawer_libraries_mode_each)
    }
}

@Composable
private fun getDetailLayoutDisplayName(layout: DetailLayout): String {
    return when (layout) {
        DetailLayout.CLASSIC -> stringResource(R.string.detail_layout_classic)
        DetailLayout.MODERN -> stringResource(R.string.detail_layout_modern)
    }
}

@Composable
private fun EpisodeLayoutSelectorItem(
    selectedLayout: EpisodeLayout,
    onLayoutSelected: (EpisodeLayout) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val layouts = listOf(EpisodeLayout.HORIZONTAL, EpisodeLayout.VERTICAL)

    Box {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_list_details),
            title = stringResource(R.string.pref_episode_layout_title),
            subtitle = getEpisodeLayoutDisplayName(selectedLayout),
            onClick = { expanded = true },
            trailing = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            },
        )

        EndAlignedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            layouts.forEach { layout ->
                DropdownMenuItem(
                    text = { Text(getEpisodeLayoutDisplayName(layout)) },
                    onClick = {
                        onLayoutSelected(layout)
                        expanded = false
                    },
                    leadingIcon =
                        if (layout == selectedLayout) {
                            {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                )
            }
        }
    }
}

@Composable
private fun getThemeModeDisplayName(mode: ThemeMode): String {
    return when (mode) {
        ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
        ThemeMode.LIGHT -> stringResource(R.string.theme_light)
        ThemeMode.DARK -> stringResource(R.string.theme_dark)
        ThemeMode.AMOLED -> stringResource(R.string.theme_amoled)
    }
}

@Composable
private fun getEpisodeLayoutDisplayName(layout: EpisodeLayout): String {
    return when (layout) {
        EpisodeLayout.HORIZONTAL -> stringResource(R.string.layout_horizontal)
        EpisodeLayout.VERTICAL -> stringResource(R.string.layout_vertical)
    }
}

@Composable
private fun FontSelectorItem(currentFont: String, onFontChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val currentAppFont = AppFont.fromString(currentFont)

    Box {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_font),
            title = stringResource(R.string.pref_app_font_title),
            subtitle = getFontDisplayName(currentAppFont),
            onClick = { expanded = true },
            trailing = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            },
        )

        EndAlignedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            AppFont.entries.forEach { font ->
                DropdownMenuItem(
                    text = { Text(getFontDisplayName(font)) },
                    onClick = {
                        onFontChange(font.name)
                        expanded = false
                    },
                    leadingIcon =
                        if (font.name == currentFont) {
                            {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                )
            }
        }
    }
}

@Composable
private fun getFontDisplayName(font: AppFont): String {
    return when (font) {
        AppFont.DEFAULT -> stringResource(R.string.font_system_default)
        AppFont.GOOGLE_SANS -> "Google Sans Flex"
        AppFont.QUICKSAND -> "Quicksand"
        AppFont.IBM_PLEX_SANS -> "IBM Plex Sans"
        AppFont.IBM_PLEX_SANS_CONDENSED -> "IBM Plex Sans Condensed"
    }
}
