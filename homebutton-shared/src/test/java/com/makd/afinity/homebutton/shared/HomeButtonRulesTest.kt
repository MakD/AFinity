package com.makd.afinity.homebutton.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeButtonRulesTest {

    @Test
    fun tvHomeOpensAfinity() {
        val windows = HomeButtonWindows()

        assertEquals(
            WindowReaction.OPEN_AFINITY,
            windows.onWindow(FrontWindow.TV_HOME, now = 100_000),
        )
    }

    @Test
    fun voiceSearchResultsStayOpen() {
        val windows = HomeButtonWindows()
        windows.onWindow(FrontWindow.VOICE_SEARCH, now = 100_000)

        assertEquals(
            WindowReaction.LEAVE_IT,
            windows.onWindow(FrontWindow.TV_HOME, now = 101_000),
        )
        assertEquals(
            WindowReaction.LEAVE_IT,
            windows.onWindow(FrontWindow.TV_HOME, now = 102_000),
        )
        assertEquals(
            WindowReaction.OPEN_AFINITY,
            windows.onWindow(FrontWindow.TV_HOME, now = 103_000),
        )
    }

    @Test
    fun pressingHomeThreeTimesQuicklyStaysOnTvHome() {
        val windows = HomeButtonWindows()

        assertTrue(windows.mayOpen(now = 100_000))
        windows.onWindow(FrontWindow.AFINITY, now = 100_500)
        assertTrue(windows.mayOpen(now = 101_000))
        windows.onWindow(FrontWindow.AFINITY, now = 101_500)
        assertFalse(windows.mayOpen(now = 102_000))
        assertEquals(
            WindowReaction.NOTHING,
            windows.onWindow(FrontWindow.TV_HOME, now = 103_000),
        )
    }

    @Test
    fun repeatedWindowsOfOnePressCountOnce() {
        val windows = HomeButtonWindows()

        repeat(4) { repeated -> assertTrue(windows.mayOpen(now = 100_000L + repeated * 300L)) }
        windows.onWindow(FrontWindow.AFINITY, now = 101_500)

        assertTrue(windows.mayOpen(now = 102_000))
    }

    @Test
    fun realPressesAlwaysCountEvenWithoutAfinityInBetween() {
        val windows = HomeButtonWindows()

        assertTrue(windows.mayOpenOnPress(now = 100_000))
        assertTrue(windows.mayOpen(now = 100_200))
        assertTrue(windows.mayOpenOnPress(now = 100_600))
        assertFalse(windows.mayOpenOnPress(now = 101_200))
        assertFalse(windows.mayOpenOnPress(now = 110_000))
    }

    @Test
    fun aRealPressEndsWaitingForVoiceSearch() {
        val windows = HomeButtonWindows()
        windows.onWindow(FrontWindow.VOICE_SEARCH, now = 100_000)

        assertTrue(windows.mayOpenOnPress(now = 101_000))
        assertEquals(
            WindowReaction.OPEN_AFINITY,
            windows.onWindow(FrontWindow.TV_HOME, now = 101_200),
        )
    }

    @Test
    fun slowPressesKeepOpeningAfinity() {
        val windows = HomeButtonWindows()

        repeat(5) { press -> assertTrue(windows.mayOpen(now = 100_000L + press * 4_000L)) }
    }

    @Test
    fun openingAnotherAppEndsStayingOnTvHome() {
        val windows = HomeButtonWindows()
        windows.stayOnTvHome()
        windows.onWindow(FrontWindow.OTHER_APP, now = 100_000)

        assertEquals(
            WindowReaction.OPEN_AFINITY,
            windows.onWindow(FrontWindow.TV_HOME, now = 101_000),
        )
    }

    @Test
    fun twoCrashesInARowCountAsTooOften() {
        val first = HomeButtonStart().next(currentProcess = "a", now = 1_000)
        val afterCrash = first.next(currentProcess = "b", now = 3_000)
        val afterSecondCrash = afterCrash.next(currentProcess = "c", now = 5_000)

        assertFalse(first.hasFailedTooOften)
        assertFalse(afterCrash.hasFailedTooOften)
        assertTrue(afterSecondCrash.hasFailedTooOften)
    }

    @Test
    fun quickRepeatsWhileStartingAreNoFailures() {
        val first = HomeButtonStart().next(currentProcess = "a", now = 1_000)

        assertEquals(first, first.next(currentProcess = "a", now = 3_000))
    }

    @Test
    fun hangingTwiceCountsAsTooOften() {
        val start =
            HomeButtonStart()
                .next(currentProcess = "a", now = 1_000)
                .next(currentProcess = "a", now = 20_000)
                .next(currentProcess = "a", now = 40_000)

        assertTrue(start.hasFailedTooOften)
    }
}
