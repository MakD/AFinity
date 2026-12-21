package com.makd.afinity.tvhome

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

private const val APPS_ON_HOME_AT_FIRST = 4

@Immutable
data class TvApp(
    val packageName: String,
    val activityName: String,
    val name: String,
    val isMadeForTv: Boolean,
    val isPartOfTheTv: Boolean,
    val updatedAt: Long,
)

@Immutable data class TvAppPicture(val image: ImageBitmap, val isBanner: Boolean)

internal fun appsOnHome(installed: List<TvApp>, chosen: List<String>?): List<TvApp> {
    if (chosen == null) {
        return installed
            .filter { it.isMadeForTv }
            .sortedBy { it.isPartOfTheTv }
            .take(APPS_ON_HOME_AT_FIRST)
    }
    val byPackage = installed.associateBy { it.packageName }
    return chosen.mapNotNull { byPackage[it] }
}

internal fun reorderedChoice(shownOrder: List<String>, chosen: List<String>?): List<String> =
    shownOrder + (chosen.orEmpty() - shownOrder.toSet())
