package com.makd.afinity.data.repository.settings

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MpvOutputPrefsMigrationTest {
    private val oldHwDec = stringPreferencesKey("mpv_hw_dec")
    private val oldVo = stringPreferencesKey("mpv_video_output")
    private val oldApi = stringPreferencesKey("mpv_gpu_api")
    private val newVo = stringPreferencesKey("mpv_video_output_v2")

    @Test
    fun carriesOverDisabledHardwareDecoding() = runBlocking {
        val prefs = mutablePreferencesOf(oldHwDec to "no", oldVo to "gpu", oldApi to "vulkan")
        assertTrue(MpvOutputPrefsMigration.shouldMigrate(prefs))
        val out = MpvOutputPrefsMigration.migrate(prefs)
        assertEquals("no", out[MpvOutputPrefsMigration.HW_DEC])
        assertNull(out[newVo])
        assertNull(out[oldHwDec])
        assertNull(out[oldVo])
        assertNull(out[oldApi])
        assertFalse(MpvOutputPrefsMigration.shouldMigrate(out))
    }

    @Test
    fun otherOldValuesLeaveTheNewDefaults() = runBlocking {
        val prefs = mutablePreferencesOf(oldHwDec to "mediacodec-copy", oldVo to "gpu-next")
        val out = MpvOutputPrefsMigration.migrate(prefs)
        assertNull(out[MpvOutputPrefsMigration.HW_DEC])
        assertNull(out[newVo])
        assertNull(out[oldHwDec])
        assertNull(out[oldVo])
    }

    @Test
    fun newValueWins() = runBlocking {
        val prefs =
            mutablePreferencesOf(oldHwDec to "no", MpvOutputPrefsMigration.HW_DEC to "mediacodec")
        val out = MpvOutputPrefsMigration.migrate(prefs)
        assertEquals("mediacodec", out[MpvOutputPrefsMigration.HW_DEC])
        assertNull(out[oldHwDec])
    }
}
