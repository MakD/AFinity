package com.makd.afinity.ui.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkipHelperAccessibilityWorkTest {

    private val helper = "com.makd.afinity.homebutton/.HomeButtonService"
    private val talkBack = "com.google.android.marvin.talkback/.TalkBackService"

    @Test
    fun skipsWhenOnlyTheHelperRuns() {
        assertTrue(isOnlyOurHelper(listOf(helper)))
    }

    @Test
    fun neverSkipsWhenAnotherServiceRuns() {
        assertFalse(isOnlyOurHelper(listOf(helper, talkBack)))
        assertFalse(isOnlyOurHelper(listOf(talkBack)))
        assertFalse(isOnlyOurHelper(listOf(helper, null)))
        assertFalse(isOnlyOurHelper(listOf("com.makd.afinity.homebutton.other/.Service")))
    }

    @Test
    fun doesNothingWithoutServices() {
        assertFalse(isOnlyOurHelper(emptyList()))
    }
}
