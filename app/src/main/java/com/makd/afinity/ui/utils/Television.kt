package com.makd.afinity.ui.utils

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.runtime.staticCompositionLocalOf

val LocalIsTelevision = staticCompositionLocalOf { false }

val LocalLinksEnabled = staticCompositionLocalOf { true }

val LocalFullEditingEnabled = staticCompositionLocalOf { true }

fun Context.isTelevision(): Boolean {
    val uiModeType = resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
    return packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
        uiModeType == Configuration.UI_MODE_TYPE_TELEVISION
}
