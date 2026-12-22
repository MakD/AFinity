package com.makd.afinity.homebutton

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.runtime.Immutable
import com.makd.afinity.homebutton.shared.NotARealHome

private const val SETUP_PACKAGE = "com.google.android.tungsten.setupwraith"

private val KnownTvLaunchers =
    setOf(
        "com.google.android.apps.tv.launcherx",
        "com.google.android.tvlauncher",
        "com.google.android.leanbacklauncher",
        SETUP_PACKAGE,
    )

@Immutable
data class TvLauncher(
    val packageName: String,
    val isOn: Boolean = true,
    val wasTurnedOff: Boolean = false,
)

@Immutable
data class HomeReplacement(
    val isPrepared: Boolean = false,
    val isRealHome: Boolean = false,
    val hasOtherHome: Boolean = true,
    val launchers: List<TvLauncher> = emptyList(),
) {
    val turnOffCommands: List<String>
        get() = launchers.map { "adb shell pm disable-user --user 0 ${it.packageName}" }

    val wayBackCommands: List<String>
        get() = launchers.map { "adb shell pm enable --user 0 ${it.packageName}" }
}

internal fun launchersToReplace(
    found: List<TvLauncher>,
    currentHome: String?,
): List<TvLauncher> =
    found
        .distinctBy { it.packageName }
        .filter {
            it.wasTurnedOff ||
                it.isOn && (it.packageName in KnownTvLaunchers || it.packageName == currentHome)
        }
        .sortedBy { it.packageName == SETUP_PACKAGE }

internal fun homeScreenComponent(context: Context) =
    ComponentName(context, HomeScreenActivity::class.java)

internal fun findHomeReplacement(context: Context): HomeReplacement {
    val packageManager = context.packageManager
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val currentHome =
        packageManager
            .resolveActivity(
                home,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
            ?.activityInfo
            ?.packageName
    val others =
        packageManager
            .queryIntentActivities(
                home,
                PackageManager.ResolveInfoFlags.of(
                    (PackageManager.MATCH_DEFAULT_ONLY or PackageManager.MATCH_DISABLED_COMPONENTS)
                        .toLong(),
                ),
            )
            .mapNotNull { it.activityInfo?.applicationInfo }
            .filter { it.packageName != context.packageName }
    val launchers =
        others
            .filter { it.packageName == SETUP_PACKAGE || it.packageName !in NotARealHome }
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM != 0 }
            .map {
                TvLauncher(
                    packageName = it.packageName,
                    isOn = it.enabled,
                    wasTurnedOff =
                        packageManager.getApplicationEnabledSetting(it.packageName) ==
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
                )
            }
    return HomeReplacement(
        isPrepared =
            packageManager.getComponentEnabledSetting(homeScreenComponent(context)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
        isRealHome = currentHome == context.packageName,
        hasOtherHome = others.any { it.enabled && it.packageName !in NotARealHome },
        launchers = launchersToReplace(launchers, currentHome),
    )
}
