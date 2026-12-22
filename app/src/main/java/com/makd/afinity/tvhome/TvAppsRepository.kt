package com.makd.afinity.tvhome

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.util.LruCache
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.edit
import androidx.core.graphics.drawable.toBitmap
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.util.tryToStart
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import timber.log.Timber

@Singleton
class TvAppsRepository
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    @ApplicationScope scope: CoroutineScope,
) {
    private val prefs = context.getSharedPreferences("tv_apps", Context.MODE_PRIVATE)
    private val chosen =
        MutableStateFlow(
            prefs.getString(KEY_ON_HOME, null)?.split(SEPARATOR)?.filter { it.isNotEmpty() },
        )
    private val pictures = LruCache<TvApp, TvAppPicture>(PICTURES_TO_KEEP)

    val apps: StateFlow<List<TvApp>> =
        packageChanges()
            .conflate()
            .map { findApps() }
            .flowOn(Dispatchers.IO)
            .stateIn(scope, SharingStarted.WhileSubscribed(KEEP_WATCHING_MILLIS), emptyList())

    val homeApps: StateFlow<List<TvApp>?> =
        combine(apps.filter { it.isNotEmpty() }, chosen) { installed, packages ->
                appsOnHome(installed, packages)
            }
            .stateIn(scope, SharingStarted.WhileSubscribed(KEEP_WATCHING_MILLIS), null)

    private fun packageChanges(): Flow<Unit> = callbackFlow {
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val callback =
            object : LauncherApps.Callback() {
                override fun onPackageAdded(packageName: String, user: UserHandle) = changed()

                override fun onPackageRemoved(packageName: String, user: UserHandle) = changed()

                override fun onPackageChanged(packageName: String, user: UserHandle) = changed()

                override fun onPackagesAvailable(
                    packageNames: Array<out String>,
                    user: UserHandle,
                    replacing: Boolean,
                ) = changed()

                override fun onPackagesUnavailable(
                    packageNames: Array<out String>,
                    user: UserHandle,
                    replacing: Boolean,
                ) = changed()

                private fun changed() {
                    trySend(Unit)
                }
            }
        launcherApps?.registerCallback(callback, Handler(Looper.getMainLooper()))
        trySend(Unit)
        awaitClose { launcherApps?.unregisterCallback(callback) }
    }

    private fun findApps(): List<TvApp> {
        val madeForTv = findActivities(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val others = findActivities(Intent.CATEGORY_LAUNCHER)
        val tvPackages = madeForTv.map { it.packageName }.toSet()
        return (madeForTv + others)
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map { it.toTvApp(isMadeForTv = it.packageName in tvPackages) }
            .sortedBy { it.name.lowercase() }
    }

    private fun findActivities(category: String): List<ActivityInfo> =
        context.packageManager
            .queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(category),
                PackageManager.ResolveInfoFlags.of(0L),
            )
            .mapNotNull { it.activityInfo }

    private fun ActivityInfo.toTvApp(isMadeForTv: Boolean): TvApp {
        val packageManager = context.packageManager
        val updatedAt =
            try {
                packageManager
                    .getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
                    .lastUpdateTime
            } catch (_: PackageManager.NameNotFoundException) {
                0L
            }
        return TvApp(
            packageName = packageName,
            activityName = name,
            name = applicationInfo.loadLabel(packageManager).toString().ifBlank { packageName },
            isMadeForTv = isMadeForTv,
            isPartOfTheTv = applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            updatedAt = updatedAt,
        )
    }

    fun loadedPicture(app: TvApp): TvAppPicture? = pictures.get(app)

    suspend fun loadPicture(app: TvApp): TvAppPicture? =
        loadedPicture(app)
            ?: withContext(Dispatchers.IO) { findPicture(app) }?.also { pictures.put(app, it) }

    private fun findPicture(app: TvApp): TvAppPicture? =
        try {
            val packageManager = context.packageManager
            val activity =
                packageManager.getActivityInfo(
                    ComponentName(app.packageName, app.activityName),
                    PackageManager.ComponentInfoFlags.of(0L),
                )
            val banner = activity.loadBanner(packageManager)
            if (banner != null) {
                TvAppPicture(
                    image = banner.toBitmap(BANNER_WIDTH, BANNER_HEIGHT).asImageBitmap(),
                    isBanner = true,
                )
            } else {
                TvAppPicture(
                    image =
                        activity
                            .loadIcon(packageManager)
                            .toBitmap(ICON_SIZE, ICON_SIZE)
                            .asImageBitmap(),
                    isBanner = false,
                )
            }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } catch (e: RuntimeException) {
            Timber.w(e, "Failed to load the picture of ${app.packageName}")
            null
        }

    fun setOnHome(app: TvApp, onHome: Boolean) {
        val current = chosen.value ?: homeApps.value.orEmpty().map { it.packageName }
        val others = current - app.packageName
        choose(if (onHome) others + app.packageName else others)
    }

    fun saveHomeOrder(apps: List<TvApp>) =
        choose(reorderedChoice(apps.map { it.packageName }, chosen.value))

    private fun choose(packages: List<String>) {
        prefs.edit { putString(KEY_ON_HOME, packages.joinToString(SEPARATOR)) }
        chosen.value = packages
    }

    fun open(app: TvApp): Boolean =
        context.tryToStart(
            Intent(Intent.ACTION_MAIN)
                .addCategory(
                    if (app.isMadeForTv) Intent.CATEGORY_LEANBACK_LAUNCHER
                    else Intent.CATEGORY_LAUNCHER,
                )
                .setClassName(app.packageName, app.activityName)
                .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        )

    fun openInfo(app: TvApp): Boolean =
        context.tryToStart(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app.packageUri()),
        )

    fun askToUninstall(app: TvApp): Boolean =
        context.tryToStart(Intent(Intent.ACTION_DELETE, app.packageUri()))

    private fun TvApp.packageUri(): Uri = Uri.fromParts("package", packageName, null)

    private companion object {
        const val KEY_ON_HOME = "on_home"
        const val SEPARATOR = ","
        const val PICTURES_TO_KEEP = 60
        const val BANNER_WIDTH = 352
        const val BANNER_HEIGHT = 198
        const val ICON_SIZE = 128
        const val KEEP_WATCHING_MILLIS = 5_000L
    }
}
