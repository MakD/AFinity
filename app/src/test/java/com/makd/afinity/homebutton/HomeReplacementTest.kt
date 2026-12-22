package com.makd.afinity.homebutton

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeReplacementTest {

    private val googleHome = TvLauncher("com.google.android.apps.tv.launcherx")
    private val setup = TvLauncher("com.google.android.tungsten.setupwraith")

    @Test
    fun googleHomeComesBeforeItsSetup() {
        assertEquals(
            listOf(googleHome, setup),
            launchersToReplace(listOf(setup, googleHome, googleHome), googleHome.packageName),
        )
    }

    @Test
    fun unknownLauncherCountsOnlyWhenItIsTheCurrentHome() {
        val brandHome = TvLauncher("com.brand.home")

        assertEquals(listOf(brandHome), launchersToReplace(listOf(brandHome), "com.brand.home"))
        assertEquals(emptyList<TvLauncher>(), launchersToReplace(listOf(brandHome), "com.other"))
    }

    @Test
    fun launcherTurnedOffByTheUserCanBeTurnedOnAgain() {
        val brandHome = TvLauncher("com.brand.home", isOn = false, wasTurnedOff = true)

        assertEquals(
            listOf(brandHome),
            launchersToReplace(listOf(brandHome), "com.makd.afinity"),
        )
    }

    @Test
    fun launcherTheMakerLeftOffStaysOff() {
        val unused = TvLauncher("com.google.android.tvlauncher", isOn = false)

        assertEquals(emptyList<TvLauncher>(), launchersToReplace(listOf(unused), "com.brand.home"))
    }

    @Test
    fun wayBackTurnsOnWhatWasTurnedOff() {
        val replacement = HomeReplacement(launchers = listOf(googleHome, setup))

        assertEquals(
            listOf(
                "adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx",
                "adb shell pm disable-user --user 0 com.google.android.tungsten.setupwraith",
            ),
            replacement.turnOffCommands,
        )
        assertEquals(
            listOf(
                "adb shell pm enable --user 0 com.google.android.apps.tv.launcherx",
                "adb shell pm enable --user 0 com.google.android.tungsten.setupwraith",
            ),
            replacement.wayBackCommands,
        )
    }
}
