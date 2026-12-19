package com.makd.afinity.player.mpv

import org.junit.Assert.assertEquals
import org.junit.Test

class FrameRateVoteTargetTest {

    private val tablet = floatArrayOf(60f, 120.00001f, 30.000002f)
    private val phone = floatArrayOf(24f, 30f, 48f, 60f, 96f, 120f)

    private fun assertVote(expected: Float, content: Float, modes: FloatArray) =
        assertEquals(expected, FrameRateVoteTarget.choose(content, modes), 0.001f)

    @Test
    fun keepsContentRateWhenAModeMatches() {
        assertVote(23.976f, 23.976f, phone)
        assertVote(24f, 24f, phone)
        assertVote(29.97f, 29.97f, tablet)
        assertVote(59.94f, 59.94f, tablet)
        assertVote(30f, 30f, tablet)
    }

    @Test
    fun votesLowestIntegerMultipleWithoutAMatchingMode() {
        assertVote(120.00001f, 23.976f, tablet)
        assertVote(120.00001f, 24f, tablet)
        assertVote(60f, 15f, floatArrayOf(60f, 120f))
        assertVote(48f, 23.976f, floatArrayOf(48f, 60f, 96f, 120f))
    }

    @Test
    fun votesHighestModeWhenNothingFits() {
        assertVote(120.00001f, 50f, tablet)
        assertVote(120.00001f, 25f, tablet)
        assertVote(120f, 25f, phone)
    }

    @Test
    fun keepsContentRateWithoutModesOrAboveAllModes() {
        assertVote(23.976f, 23.976f, FloatArray(0))
        assertVote(240f, 240f, tablet)
        assertVote(0f, 0f, tablet)
    }
}
