package com.makd.afinity.homebutton.shared

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

private val HomeCategories =
    listOf(
        Intent.CATEGORY_HOME,
        "android.intent.category.HOME.CC",
        "android.intent.category.HOME.CC_MAIN",
    )

val NotARealHome =
    setOf(
        "android",
        "com.android.settings",
        "com.android.tv.settings",
        "com.google.android.tungsten.setupwraith",
    )

class TvHomeApp(private val activities: List<ComponentName>) {
    private val packages = activities.map { it.packageName }.toSet()

    fun isHomeScreen(packageName: String, className: String): Boolean = activities.any {
        it.packageName == packageName && it.className == className
    }

    fun isFrom(packageName: String): Boolean = packageName in packages

    fun launchIntent(): Intent =
        Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .setComponent(activities.first())
}

fun currentHomePackage(context: Context): String? =
    context.packageManager
        .resolveActivity(
            homeIntent(Intent.CATEGORY_HOME),
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
        )
        ?.activityInfo
        ?.packageName

fun findTvHomeApp(
    context: Context,
    ignoredPackages: Set<String> = setOf(context.packageName),
): TvHomeApp? {
    val packageManager = context.packageManager
    val flags = PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
    val currentHome = currentHomePackage(context)
    val activities =
        HomeCategories.flatMap { packageManager.queryIntentActivities(homeIntent(it), flags) }
            .mapNotNull { it.activityInfo }
            .filter { it.packageName !in ignoredPackages && it.packageName !in NotARealHome }
            .filter { it.packageName == currentHome || it.isPartOfTheTv() }
            .sortedByDescending { it.packageName == currentHome }
            .map { ComponentName(it.packageName, it.name) }
            .distinct()
    return if (activities.isEmpty()) null else TvHomeApp(activities)
}

private fun homeIntent(category: String): Intent = Intent(Intent.ACTION_MAIN).addCategory(category)

private fun ActivityInfo.isPartOfTheTv(): Boolean =
    applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
