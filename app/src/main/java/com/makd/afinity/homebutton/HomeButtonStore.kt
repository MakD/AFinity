package com.makd.afinity.homebutton

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HomeButtonStore @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences("home_button", Context.MODE_PRIVATE)

    var isKept: Boolean
        get() = prefs.getBoolean(KEY_KEPT, false)
        set(value) = prefs.edit { putBoolean(KEY_KEPT, value) }

    var stoppedItself: Boolean
        get() = prefs.getBoolean(KEY_STOPPED_ITSELF, false)
        set(value) = prefs.edit { putBoolean(KEY_STOPPED_ITSELF, value) }

    var lastCheckedBoot: Int
        get() = prefs.getInt(KEY_LAST_CHECKED_BOOT, -1)
        set(value) = prefs.edit { putInt(KEY_LAST_CHECKED_BOOT, value) }

    internal var unfinishedStart: HomeButtonStart
        get() =
            HomeButtonStart(
                process = prefs.getString(KEY_START_PROCESS, null).orEmpty(),
                startedAt = prefs.getLong(KEY_START_TIME, 0L),
                failures = prefs.getInt(KEY_START_FAILURES, 0),
            )
        set(value) =
            prefs.edit(commit = true) {
                putString(KEY_START_PROCESS, value.process)
                putLong(KEY_START_TIME, value.startedAt)
                putInt(KEY_START_FAILURES, value.failures)
            }

    private companion object {
        const val KEY_KEPT = "kept"
        const val KEY_STOPPED_ITSELF = "stopped_itself"
        const val KEY_LAST_CHECKED_BOOT = "last_checked_boot"
        const val KEY_START_PROCESS = "start_process"
        const val KEY_START_TIME = "start_time"
        const val KEY_START_FAILURES = "start_failures"
    }
}
