package com.makd.afinity.player

import android.view.Display
import androidx.media3.common.C
import org.jellyfin.sdk.model.api.VideoRangeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HdrOutputTest {

    @Test
    fun theRunningVideoDecidesNotTheFile() {
        assertNull(exoHdrSignal(C.COLOR_TRANSFER_SDR, VideoRangeType.HDR10))
        assertEquals(HdrSignal.PQ, exoHdrSignal(C.COLOR_TRANSFER_ST2084, null))
        assertEquals(HdrSignal.HLG, exoHdrSignal(C.COLOR_TRANSFER_HLG, VideoRangeType.HDR10))
    }

    @Test
    fun theFileHelpsWhenThePlayerDoesNotKnow() {
        assertEquals(HdrSignal.PQ, exoHdrSignal(null, VideoRangeType.DOVI_WITH_HDR10))
        assertEquals(HdrSignal.HLG, exoHdrSignal(-1, VideoRangeType.HLG))
        assertNull(exoHdrSignal(null, VideoRangeType.SDR))
        assertNull(exoHdrSignal(null, null))
    }

    @Test
    fun mpvReportsItsOutput() {
        assertEquals(HdrSignal.PQ, mpvHdrSignal("pq"))
        assertEquals(HdrSignal.HLG, mpvHdrSignal("hlg"))
        assertNull(mpvHdrSignal("bt.1886"))
        assertNull(mpvHdrSignal(null))
    }

    @Test
    fun theScreenHasToSupportTheSignal() {
        val hdr10Only = intArrayOf(Display.HdrCapabilities.HDR_TYPE_HDR10)

        assertTrue(supportsHdr(HdrSignal.PQ, hdr10Only))
        assertFalse(supportsHdr(HdrSignal.HLG, hdr10Only))
        assertFalse(supportsHdr(HdrSignal.PQ, IntArray(0)))
    }
}
