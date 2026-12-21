package com.makd.afinity.ui.tv.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.makd.afinity.R
import com.makd.afinity.ui.components.SettingsGroup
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

    AppearanceSettingsLayout(
        onBackClick = onBackClick,
        modifier = modifier,
        showBackButton = showBackButton,
    ) {
        item { ThemeGroup(settings = settings, viewModel = viewModel) }
        item {
            SettingsGroup(title = stringResource(R.string.settings_group_home_screen)) {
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
