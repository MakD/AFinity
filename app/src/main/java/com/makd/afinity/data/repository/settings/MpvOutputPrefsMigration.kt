package com.makd.afinity.data.repository.settings

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey

object MpvOutputPrefsMigration : DataMigration<Preferences> {
    private val OLD_HW_DEC = stringPreferencesKey("mpv_hw_dec")
    private val OLD_KEYS =
        listOf(
            OLD_HW_DEC,
            stringPreferencesKey("mpv_video_output"),
            stringPreferencesKey("mpv_gpu_api"),
            stringPreferencesKey("mpv_device_check_signature"),
        )
    internal val HW_DEC = stringPreferencesKey("mpv_hw_dec_v2")

    override suspend fun shouldMigrate(currentData: Preferences): Boolean = OLD_KEYS.any {
        it in currentData
    }

    override suspend fun migrate(currentData: Preferences): Preferences {
        val prefs = currentData.toMutablePreferences()
        if (currentData[OLD_HW_DEC] == "no" && prefs[HW_DEC] == null) prefs[HW_DEC] = "no"
        OLD_KEYS.forEach { prefs.remove(it) }
        return prefs.toPreferences()
    }

    override suspend fun cleanUp() {}
}
