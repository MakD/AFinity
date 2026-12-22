package com.makd.afinity.ui.tv.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.makd.afinity.R
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.settings.SettingsViewModel
import com.makd.afinity.ui.settings.appearance.AppearanceSettingsLayout
import com.makd.afinity.ui.settings.appearance.ContentLayoutGroup
import com.makd.afinity.ui.settings.appearance.HomeRowItems
import com.makd.afinity.ui.settings.appearance.ThemeGroup
import com.makd.afinity.ui.settings.appearance.ThemeMusicGroup
import com.makd.afinity.ui.settings.appearance.collectAppearanceSettings

@Composable
fun TvAppearanceSettingsScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings = collectAppearanceSettings(viewModel)
    var showsHomeRows by rememberSaveable { mutableStateOf(false) }
    val pages = rememberSaveableStateHolder()

    if (showsHomeRows) {
        pages.SaveableStateProvider(HOME_ROWS_PAGE) {
            TvHomeRowsScreen(onBackClick = { showsHomeRows = false }, modifier = modifier)
        }
        return
    }

    pages.SaveableStateProvider(APPEARANCE_PAGE) {
        AppearanceSettingsLayout(
            onBackClick = onBackClick,
            modifier = modifier,
            showBackButton = showBackButton,
        ) {
            item { ThemeGroup(settings = settings, viewModel = viewModel) }
            item {
                SettingsGroup(title = stringResource(R.string.settings_group_home_screen)) {
                    SettingsItem(
                        icon = painterResource(id = R.drawable.ic_row_custom),
                        title = stringResource(R.string.custom_sections_title),
                        subtitle = stringResource(R.string.custom_sections_settings_summary),
                        onClick = { showsHomeRows = true },
                    )
                    SettingsDivider()
                    HomeRowItems(settings = settings, viewModel = viewModel)
                }
            }
            item {
                ContentLayoutGroup(
                    settings = settings,
                    viewModel = viewModel,
                    showsDetailLayouts = false,
                )
            }
            item { ThemeMusicGroup(settings = settings, viewModel = viewModel) }
        }
    }
}

private const val APPEARANCE_PAGE = "appearance"
private const val HOME_ROWS_PAGE = "home_rows"
