package com.makd.afinity.player.mpv

import android.media.AudioDeviceInfo
import android.media.AudioFormat
import androidx.media3.common.C
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MpvPassthroughTest {

    private val everyCodec =
        setOf(
            C.ENCODING_AC3,
            C.ENCODING_E_AC3,
            C.ENCODING_DOLBY_TRUEHD,
            C.ENCODING_DTS,
            C.ENCODING_DTS_HD,
        )

    @Test
    fun aRouteThatTakesNothingDecodesEverything() {
        assertEquals("", mpvSpdifCodecs(supportsEncoding = { true }, supportsShape = { false }))
        assertEquals("", mpvSpdifCodecs(supportsEncoding = { false }, supportsShape = { true }))
    }

    @Test
    fun dtsHdCoversPlainDts() {
        val codecs =
            mpvSpdifCodecs(supportsEncoding = { it in everyCodec }, supportsShape = { true })

        assertEquals("ac3,eac3,truehd,dts-hd", codecs)
    }

    @Test
    fun plainDtsStaysWithoutTheSurroundCarrier() {
        val codecs =
            mpvSpdifCodecs(
                supportsEncoding = { it in everyCodec },
                supportsShape = { it != MpvIecShape.SURROUND_192K },
            )

        assertEquals("ac3,eac3,dts", codecs)
    }

    @Test
    fun aRawTrackIsEnoughWithoutTheCarrier() {
        val codecs =
            mpvSpdifCodecs(
                supportsEncoding = { it == C.ENCODING_AC3 || it == C.ENCODING_DOLBY_TRUEHD },
                supportsShape = { false },
                supportsRawTrack = { it == C.ENCODING_AC3 || it == C.ENCODING_DOLBY_TRUEHD },
            )

        assertEquals("ac3,truehd", codecs)
    }

    @Test
    fun aSinkWithoutDtsGetsDtsDecoded() {
        val codecs =
            mpvSpdifCodecs(
                supportsEncoding = { it in everyCodec },
                supportsShape = { true },
                sinkDecodes = { !isDtsEncoding(it) },
            )

        assertEquals("ac3,eac3,truehd", codecs)
    }

    @Test
    fun onlyACompressedListDescribesASink() {
        val pcmOnly = intArrayOf(AudioFormat.ENCODING_PCM_16BIT, AudioFormat.ENCODING_IEC61937)
        val dolbyOnly = intArrayOf(AudioFormat.ENCODING_PCM_16BIT, AudioFormat.ENCODING_AC3)
        val withDts = intArrayOf(AudioFormat.ENCODING_AC3, AudioFormat.ENCODING_DTS)

        assertTrue(sinkAdvertisesDts(emptyList()))
        assertTrue(sinkAdvertisesDts(listOf(pcmOnly)))
        assertFalse(sinkAdvertisesDts(listOf(dolbyOnly)))
        assertTrue(sinkAdvertisesDts(listOf(withDts)))
    }

    @Test
    fun theActiveHdmiOutputIsTheOneJudged() {
        val tv =
            AudioOutputRef(AudioDeviceInfo.TYPE_HDMI, "tv", intArrayOf(AudioFormat.ENCODING_AC3))
        val arc =
            AudioOutputRef(
                AudioDeviceInfo.TYPE_HDMI_ARC,
                "arc",
                intArrayOf(AudioFormat.ENCODING_DTS),
            )
        val speaker = AudioOutputRef(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "")

        assertEquals(2, movieSinkEncodings(listOf(tv, arc), null).size)
        assertEquals(
            listOf(AudioFormat.ENCODING_DTS),
            movieSinkEncodings(listOf(tv, arc), listOf(AudioOutputRef(arc.type, "arc")))
                .single()
                .toList(),
        )
        assertTrue(movieSinkEncodings(listOf(tv, arc), listOf(speaker)).isEmpty())
    }

    @Test
    fun mpvReportsPassthroughAsSpdifFormats() {
        assertTrue(isMpvPassthroughFormat("spdif-ac3"))
        assertTrue(isMpvPassthroughFormat("spdif-truehd"))
        assertFalse(isMpvPassthroughFormat("floatp"))
        assertFalse(isMpvPassthroughFormat(null))
    }

    @Test
    fun rawTracksOpenAtTheirOwnShape() {
        assertEquals(192_000, mpvRawSampleRate(C.ENCODING_DOLBY_TRUEHD))
        assertEquals(48_000, mpvRawSampleRate(C.ENCODING_AC3))
        assertEquals(
            AudioFormat.CHANNEL_OUT_7POINT1_SURROUND,
            mpvRawChannelMask(C.ENCODING_DTS_HD),
        )
        assertEquals(AudioFormat.CHANNEL_OUT_STEREO, mpvRawChannelMask(C.ENCODING_E_AC3))
    }
}
