package com.makd.afinity.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Build
import android.os.Bundle
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class AudioWidgetProvider : AppWidgetProvider() {

    @Inject lateinit var updater: AudioWidgetUpdater

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        updater.start()
        updater.refreshAsync { pending.finish() }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return
        val pending = goAsync()
        updater.start()
        updater.refreshAsync { pending.finish() }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val pending = goAsync()
        updater.deleteSettingsAsync(appWidgetIds) { pending.finish() }
    }
}
