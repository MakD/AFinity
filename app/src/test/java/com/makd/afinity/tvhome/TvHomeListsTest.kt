package com.makd.afinity.tvhome

import org.junit.Assert.assertEquals
import org.junit.Test

class TvHomeListsTest {

    private fun app(name: String, isPartOfTheTv: Boolean = false, isMadeForTv: Boolean = true) =
        TvApp(
            packageName = name,
            activityName = "Main",
            name = name,
            isMadeForTv = isMadeForTv,
            isPartOfTheTv = isPartOfTheTv,
            updatedAt = 0L,
        )

    @Test
    fun startsWithInstalledTvApps() {
        val installed =
            listOf(
                app("a", isPartOfTheTv = true),
                app("b", isMadeForTv = false),
                app("c"),
                app("d"),
                app("e"),
                app("f"),
            )

        assertEquals(
            listOf("c", "d", "e", "f"),
            appsOnHome(installed, chosen = null).map { it.packageName },
        )
    }

    @Test
    fun chosenAppsKeepTheirOrderAndMissingOnesAreLeftOut() {
        val installed = listOf(app("a"), app("b"), app("c"))

        assertEquals(
            listOf("c", "a"),
            appsOnHome(installed, chosen = listOf("c", "gone", "a")).map { it.packageName },
        )
    }

    @Test
    fun removingEverythingLeavesTheRowEmpty() {
        assertEquals(emptyList<TvApp>(), appsOnHome(listOf(app("a")), chosen = emptyList()))
    }

    @Test
    fun reorderingKeepsAppsThatAreMissingRightNow() {
        assertEquals(
            listOf("b", "a", "gone"),
            reorderedChoice(listOf("b", "a"), chosen = listOf("a", "gone", "b")),
        )
    }

    @Test
    fun aConnectedDeviceTakesThePlaceOfItsPort() {
        val inputs =
            shownInputs(
                listOf(
                    FoundInput(id = "hw2", name = "HDMI 2", isHdmi = true),
                    FoundInput(id = "hw1", name = "HDMI 1", isHdmi = true),
                    FoundInput(id = "cec", name = "Console", parentId = "hw1", isHdmi = true),
                    FoundInput(id = "av", name = "AV"),
                ),
            )

        assertEquals(
            listOf(
                TvInput("cec", "HDMI 1", "Console", TvInputKind.HDMI),
                TvInput("hw2", "HDMI 2", null, TvInputKind.HDMI),
                TvInput("av", "AV", null, TvInputKind.OTHER),
            ),
            inputs,
        )
    }

    @Test
    fun onlyOneTunerIsShownAndHardwareComesFirst() {
        val inputs =
            shownInputs(
                listOf(
                    tuner("com.tv/.AnalogInputService/HW0"),
                    tuner("com.tv/.AirPlay"),
                    tuner("com.tv/.TunerInputService/HW1"),
                ),
            )

        assertEquals(listOf("com.tv/.TunerInputService/HW1"), inputs.map { it.id })
    }

    private fun tuner(id: String) =
        FoundInput(id = id, name = "Antenna", isPassthrough = false, isBuiltInTuner = true)
}
