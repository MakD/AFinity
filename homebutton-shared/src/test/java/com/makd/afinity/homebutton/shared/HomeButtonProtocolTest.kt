package com.makd.afinity.homebutton.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeButtonProtocolTest {

    private class FakeControls : HomeButtonControls {
        var state = HelperState(isAllowed = true)
        val calls = mutableListOf<String>()

        override fun state(): HelperState = state

        override fun tryOut(caller: String?) {
            calls += "tryOut:$caller"
            state = state.copy(trialEndsAt = 60_000L)
        }

        override fun keep(caller: String?) {
            calls += "keep:$caller"
            state = state.copy(isKept = true, trialEndsAt = null)
        }

        override fun turnOff() {
            calls += "turnOff"
            state = state.copy(isKept = false, trialEndsAt = null)
        }

        override fun onStopNoticeSeen() {
            calls += "stopNoticeSeen"
        }

        override fun stayOnTvHome() {
            calls += "stayOnTvHome"
        }

        override fun homePressedInAfinity() {
            calls += "homePressedInAfinity"
        }

        override fun useCoverColor(color: Int) {
            calls += "useCoverColor:$color"
        }

        override fun useMusic(isOn: Boolean) {
            calls += "useMusic:$isOn"
            state = state.copy(isMusicOn = isOn)
        }
    }

    @Test
    fun stateSurvivesTheTrip() {
        val state =
            HelperState(
                isAllowed = true,
                isKept = false,
                trialEndsAt = 123L,
                stoppedItself = true,
                isMusicOn = false,
                isMusicAllowed = true,
            )

        val values = state.toValues()

        assertEquals(state, HelperState.fromValues(values::get))
    }

    @Test
    fun noTrialLeavesTheTrialOut() {
        val values = HelperState(isAllowed = true, isKept = true).toValues()

        assertFalse(HelperState.KEY_TRIAL_ENDS_AT in values)
        assertNull(HelperState.fromValues(values::get).trialEndsAt)
    }

    @Test
    fun missingValuesMeanOff() {
        assertEquals(HelperState(), HelperState.fromValues { null })
    }

    @Test
    fun valuesOfTheWrongTypeMeanOff() {
        assertEquals(HelperState(), HelperState.fromValues { "yes" })
    }

    @Test
    fun stateAnswersWithoutChangingAnything() {
        val controls = FakeControls()

        val reply =
            HomeButtonCalls(controls)
                .handle(HomeButtonProtocol.METHOD_STATE, "com.makd.afinity", isSameSigner = true)

        assertEquals(HomeButtonReply.State(HelperState(isAllowed = true)), reply)
        assertTrue(controls.calls.isEmpty())
    }

    @Test
    fun tryOutPassesTheCallerAndAnswersTheNewState() {
        val controls = FakeControls()

        val reply =
            HomeButtonCalls(controls)
                .handle(
                    HomeButtonProtocol.METHOD_TRY_OUT,
                    "com.makd.afinity.nightly",
                    isSameSigner = true,
                )

        assertEquals(listOf("tryOut:com.makd.afinity.nightly"), controls.calls)
        assertEquals(HomeButtonReply.State(controls.state), reply)
    }

    @Test
    fun everyMethodReachesItsControl() {
        val controls = FakeControls()
        val calls = HomeButtonCalls(controls)

        listOf(
                HomeButtonProtocol.METHOD_KEEP,
                HomeButtonProtocol.METHOD_TURN_OFF,
                HomeButtonProtocol.METHOD_STOP_NOTICE_SEEN,
                HomeButtonProtocol.METHOD_STAY_ON_TV_HOME,
            )
            .forEach { calls.handle(it, "com.makd.afinity", isSameSigner = true) }

        assertEquals(
            listOf("keep:com.makd.afinity", "turnOff", "stopNoticeSeen", "stayOnTvHome"),
            controls.calls,
        )
    }

    @Test
    fun aHomePressAnswersWithoutTheState() {
        val controls = FakeControls()

        val reply =
            HomeButtonCalls(controls)
                .handle(
                    HomeButtonProtocol.METHOD_HOME_PRESSED,
                    "com.makd.afinity",
                    isSameSigner = true,
                )

        assertEquals(listOf("homePressedInAfinity"), controls.calls)
        assertEquals(HomeButtonReply.Done, reply)
    }

    @Test
    fun coverColorArrivesAsANumber() {
        val controls = FakeControls()
        val calls = HomeButtonCalls(controls)

        listOf("-16777216", "black", null).forEach { value ->
            calls.handle(
                HomeButtonProtocol.METHOD_COVER_COLOR,
                "com.makd.afinity",
                isSameSigner = true,
                value = value,
            )
        }

        assertEquals(listOf("useCoverColor:-16777216"), controls.calls)
    }

    @Test
    fun aHelperWithoutMusicSaysNothingAboutIt() {
        val values = HelperState(isAllowed = true).toValues()

        assertFalse(HelperState.KEY_MUSIC_ON in values)
        assertNull(HelperState.fromValues(values::get).isMusicOn)
    }

    @Test
    fun musicIsOnlySwitchedByTrueOrFalse() {
        val controls = FakeControls()
        val calls = HomeButtonCalls(controls)

        listOf("true", "false", "yes", null).forEach { value ->
            calls.handle(
                HomeButtonProtocol.METHOD_USE_MUSIC,
                "com.makd.afinity",
                isSameSigner = true,
                value = value,
            )
        }

        assertEquals(listOf("useMusic:true", "useMusic:false"), controls.calls)
    }

    @Test
    fun musicSessionsAreOnlyForAfinity() {
        val calls = HomeButtonCalls(FakeControls())
        val method = HomeButtonProtocol.METHOD_MUSIC_SESSIONS

        assertEquals(
            HomeButtonReply.MusicSessions,
            calls.handle(method, "com.makd.afinity", isSameSigner = true),
        )
        assertEquals(
            HomeButtonReply.Refused,
            calls.handle(method, "com.example.other", isSameSigner = false),
        )
    }

    @Test
    fun unknownMethodChangesNothing() {
        val controls = FakeControls()

        val reply = HomeButtonCalls(controls).handle("deleteEverything", "com.makd.afinity", true)

        assertEquals(HomeButtonReply.UnknownMethod, reply)
        assertTrue(controls.calls.isEmpty())
    }

    @Test
    fun callerWithAnotherSignatureIsRefused() {
        val controls = FakeControls()

        val reply =
            HomeButtonCalls(controls)
                .handle(HomeButtonProtocol.METHOD_TURN_OFF, "com.example.other", false)

        assertEquals(HomeButtonReply.Refused, reply)
        assertTrue(controls.calls.isEmpty())
    }

    @Test
    fun callerWithAnotherSignatureCannotReadTheState() {
        val reply =
            HomeButtonCalls(FakeControls())
                .handle(HomeButtonProtocol.METHOD_STATE, "com.example.other", false)

        assertEquals(HomeButtonReply.Refused, reply)
    }

    @Test
    fun everyAfinityBuildIsKnown() {
        assertEquals(
            setOf("com.makd.afinity", "com.makd.afinity.nightly", "com.makd.afinity.debug"),
            HomeButtonProtocol.AfinityPackages,
        )
    }
}
