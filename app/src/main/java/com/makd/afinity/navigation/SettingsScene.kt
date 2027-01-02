package com.makd.afinity.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.makd.afinity.R
import com.makd.afinity.ui.components.EmptyState
import com.makd.afinity.ui.components.listDetailPaneDirective
import com.makd.afinity.ui.theme.LocalExtraScreenInset
import com.makd.afinity.ui.utils.LocalIsTelevision

val LocalSettingsTwoPane = compositionLocalOf { false }

val LocalSettingsListReturns = compositionLocalOf { 0 }

private const val SETTINGS_LIST_PANE = "com.makd.afinity.settings.listPane"
private const val SETTINGS_DETAIL_PANE = "com.makd.afinity.settings.detailPane"

fun settingsListPane(): Map<String, Any> = mapOf(SETTINGS_LIST_PANE to true)

fun settingsDetailPane(): Map<String, Any> = mapOf(SETTINGS_DETAIL_PANE to true)

@Composable
fun Modifier.settingsDetailInsets(): Modifier =
    windowInsetsPadding(
        WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
    )

class SettingsListFocus {
    var hasFocus = false
}

class SettingsSceneStrategy(val twoPane: Boolean, private val listWidth: Dp) :
    SceneStrategy<NavKey> {

    val listFocus = SettingsListFocus()

    override fun SceneStrategyScope<NavKey>.calculateScene(
        entries: List<NavEntry<NavKey>>,
    ): Scene<NavKey>? {
        if (!twoPane) return null
        val listIndex = entries.indexOfLast { it.metadata.containsKey(SETTINGS_LIST_PANE) }
        if (listIndex < 0) return null
        val details = entries.subList(listIndex + 1, entries.size)
        if (details.any { !it.metadata.containsKey(SETTINGS_DETAIL_PANE) }) return null
        val listEntry = entries[listIndex]
        return SettingsTwoPaneScene(
            key = listEntry.contentKey,
            previousEntries =
                if (details.isNotEmpty()) entries.dropLast(1) else entries.subList(0, listIndex),
            listEntry = listEntry,
            detailEntry = details.lastOrNull(),
            listWidth = listWidth,
            listFocus = listFocus,
        )
    }
}

@Composable
fun rememberSettingsSceneStrategy(): SettingsSceneStrategy {
    val directive = listDetailPaneDirective()
    val twoPane = directive.maxHorizontalPartitions >= 2
    val listWidth = directive.defaultPanePreferredWidth
    return remember(twoPane, listWidth) { SettingsSceneStrategy(twoPane, listWidth) }
}

private data class SettingsTwoPaneScene(
    override val key: Any,
    override val previousEntries: List<NavEntry<NavKey>>,
    val listEntry: NavEntry<NavKey>,
    val detailEntry: NavEntry<NavKey>?,
    val listWidth: Dp,
    val listFocus: SettingsListFocus,
) : Scene<NavKey> {

    override val entries: List<NavEntry<NavKey>> = listOfNotNull(listEntry, detailEntry)

    override val content: @Composable () -> Unit = {
        val isTelevision = LocalIsTelevision.current
        val returnsToList = remember { mutableIntStateOf(0) }
        if (detailEntry != null) {
            DisposableEffect(Unit) { onDispose { returnsToList.intValue++ } }
        }
        val extraInset = LocalExtraScreenInset.current
        CompositionLocalProvider(
            LocalSettingsTwoPane provides true,
            LocalSettingsListReturns provides returnsToList.intValue,
            LocalExtraScreenInset provides 0.dp,
        ) {
            Row(
                modifier =
                    Modifier.fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = extraInset),
            ) {
                Box(
                    modifier =
                        Modifier.width(listWidth).fillMaxHeight().onFocusChanged {
                            listFocus.hasFocus = it.hasFocus
                        },
                ) {
                    listEntry.Content()
                }
                AnimatedContent(
                    targetState = detailEntry,
                    contentKey = { entry -> entry?.contentKey },
                    transitionSpec = { navigationFade(isTelevision) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    label = "settingsDetail",
                ) { entry ->
                    if (entry == null) SettingsDetailPlaceholder() else entry.Content()
                }
            }
        }
    }
}

@Composable
private fun SettingsDetailPlaceholder() {
    EmptyState(
        icon = painterResource(id = R.drawable.ic_settings),
        title = stringResource(R.string.settings_pick_section_title),
        message = stringResource(R.string.settings_pick_section_message),
        modifier = Modifier.fillMaxSize().settingsDetailInsets(),
    )
}
