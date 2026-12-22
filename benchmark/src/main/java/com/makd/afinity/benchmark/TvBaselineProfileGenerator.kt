package com.makd.afinity.benchmark

import android.content.pm.PackageManager
import android.graphics.Rect
import android.util.Log
import android.view.KeyEvent
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import java.util.regex.Pattern
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class TvBaselineProfileGenerator {

    @get:Rule val rule = BaselineProfileRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val packageManager = instrumentation.context.packageManager

    @Before
    fun setUp() {
        assumeTrue(
            "Only for Android TV",
            packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK),
        )
        Configurator.getInstance().waitForIdleTimeout = 0L
    }

    @Test
    fun record() =
        rule.collect(
            packageName = TARGET_PACKAGE,
            maxIterations = 2,
            stableIterations = 2,
            outputFilePrefix = "tv",
        ) {
            browseLibrary()
            browseTab("favorites_title")
            browseTab("watchlist_title")
            browseTab("requests_title")
            browseGuideAndWatch()
            browseHome()
        }

    @Test
    fun recordDetails() =
        rule.collect(
            packageName = TARGET_PACKAGE,
            maxIterations = 2,
            stableIterations = 2,
            outputFilePrefix = "tv",
        ) {
            browseLibrary()
        }

    private fun MacrobenchmarkScope.browseHome() {
        openApp()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 3)
        repeat(16) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 4)
        }
        press(KeyEvent.KEYCODE_DPAD_LEFT, times = 4)
        press(KeyEvent.KEYCODE_BACK, pause = LOAD_MILLIS)
        done("Home")
    }

    private fun MacrobenchmarkScope.browseLibrary() {
        openApp()
        val header = appText("libraries_title")
        press(KeyEvent.KEYCODE_DPAD_DOWN, pause = SEARCH_PAUSE_MILLIS)
        if (!pressUntil(KeyEvent.KEYCODE_DPAD_DOWN, MAX_HOME_PRESSES) { isCurrentRow(header) }) {
            skipped("Library and details: no $header row on Home")
            return
        }
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER, pause = LOAD_MILLIS)
        press(KeyEvent.KEYCODE_DPAD_LEFT, pause = SEARCH_PAUSE_MILLIS)
        browseDetails()
        press(KeyEvent.KEYCODE_DPAD_DOWN, times = 6)
        press(KeyEvent.KEYCODE_DPAD_LEFT, times = 3)
        press(KeyEvent.KEYCODE_DPAD_UP, times = 2)
        done("Library")
    }

    private fun MacrobenchmarkScope.browseDetails() {
        val libraryTexts = textsOnScreen().map { it.first }.toSet()
        val focused = focusedItem()?.texts
        press(KeyEvent.KEYCODE_DPAD_CENTER, pause = LOAD_MILLIS)
        val stillShown = textsOnScreen().count { it.first in libraryTexts }
        if (stillShown > libraryTexts.size / 2) {
            skipped("Details: the page did not open. In focus: $focused")
            return
        }
        repeat(6) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 3)
        }
        press(KeyEvent.KEYCODE_DPAD_UP, times = 6)
        press(KeyEvent.KEYCODE_BACK, pause = LOAD_MILLIS)
        done("Details")
    }

    private fun MacrobenchmarkScope.browseTab(titleName: String) {
        if (!openTab(titleName)) return
        repeat(4) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 4)
        }
        press(KeyEvent.KEYCODE_DPAD_UP, times = 4)
        done(titleName)
    }

    private fun MacrobenchmarkScope.browseGuideAndWatch() {
        if (!openTab("livetv_title")) return
        val guide = appText("livetv_tab_guide")
        if (!waitUntil(TAB_TIMEOUT_MILLIS) { boundsOf(guide) != null }) {
            skipped("Guide and player: no $guide on the page")
            return
        }
        press(KeyEvent.KEYCODE_DPAD_DOWN, pause = SEARCH_PAUSE_MILLIS)
        press(KeyEvent.KEYCODE_DPAD_CENTER, pause = GUIDE_LOAD_MILLIS)
        press(KeyEvent.KEYCODE_DPAD_DOWN, times = 10)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 8)
        press(KeyEvent.KEYCODE_CHANNEL_DOWN, times = 3)
        press(KeyEvent.KEYCODE_CHANNEL_UP, times = 3)
        press(KeyEvent.KEYCODE_DPAD_CENTER, pause = LOAD_MILLIS)
        press(KeyEvent.KEYCODE_BACK)
        press(KeyEvent.KEYCODE_MEDIA_PLAY, pause = PLAYER_LOAD_MILLIS)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 2)
        press(KeyEvent.KEYCODE_DPAD_DOWN, times = 2)
        press(KeyEvent.KEYCODE_BACK, times = 3, pause = LOAD_MILLIS)
        done("Guide and player")
    }

    private fun MacrobenchmarkScope.openApp() {
        startActivityAndWait()
        val home = appText("nav_home")
        val opened = waitUntil(START_TIMEOUT_MILLIS) { boundsOf(home) != null }
        check(opened) {
            "The Home tab did not appear. Sign in to AFinity on this TV first, " +
                "and use the same language in AFinity as on the TV."
        }
        Thread.sleep(HOME_LOAD_MILLIS)
        val onTabs = pressUntil(KeyEvent.KEYCODE_DPAD_UP, MAX_UP_PRESSES) { isFocused(home) }
        check(onTabs) { "The Home tab did not get focus. In focus: ${focusedItem()?.texts}" }
    }

    private fun MacrobenchmarkScope.openTab(titleName: String): Boolean {
        openApp()
        val title = appText(titleName)
        waitUntil(TAB_TIMEOUT_MILLIS) { tabPosition(title) != null }
        val position = tabPosition(title)
        if (position == null) {
            skipped("$title: no such tab")
            return false
        }
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = position)
        press(KeyEvent.KEYCODE_DPAD_CENTER, pause = LOAD_MILLIS)
        return true
    }

    private fun MacrobenchmarkScope.tabPosition(title: String): Int? {
        val home = boundsOf(appText("nav_home")) ?: return null
        val sameLine = textsOnScreen().filter { it.second.top == home.top }
        val tab = sameLine.firstOrNull { it.first == title }?.second ?: return null
        return sameLine.map { it.second.left }.distinct().count { it > home.left && it <= tab.left }
    }

    private fun MacrobenchmarkScope.press(
        keyCode: Int,
        times: Int = 1,
        pause: Long = KEY_PAUSE_MILLIS,
    ) {
        repeat(times) {
            check(device.currentPackageName == TARGET_PACKAGE) {
                "AFinity is no longer in front, so no more keys are sent"
            }
            device.pressKeyCode(keyCode)
            Thread.sleep(pause)
        }
    }

    private fun MacrobenchmarkScope.pressUntil(
        keyCode: Int,
        maxPresses: Int,
        isReached: MacrobenchmarkScope.() -> Boolean,
    ): Boolean {
        repeat(maxPresses) {
            if (isReached()) return true
            press(keyCode, pause = SEARCH_PAUSE_MILLIS)
        }
        return isReached()
    }

    private fun waitUntil(timeoutMillis: Long, isReached: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < end) {
            if (isReached()) return true
            Thread.sleep(POLL_MILLIS)
        }
        return false
    }

    private fun MacrobenchmarkScope.find(selector: BySelector): List<UiObject2> {
        instrumentation.getUiAutomation(Configurator.getInstance().uiAutomationFlags).clearCache()
        return device.findObjects(selector.pkg(TARGET_PACKAGE))
    }

    private fun MacrobenchmarkScope.textsOnScreen(): List<Pair<String, Rect>> =
        find(By.text(ANY_TEXT)).mapNotNull { node ->
            readOrNull { node.text to node.visibleBounds }
        }

    private fun MacrobenchmarkScope.boundsOf(text: String): Rect? =
        find(By.text(text)).firstNotNullOfOrNull { node -> readOrNull { node.visibleBounds } }

    private fun MacrobenchmarkScope.focusedItem(): FocusedItem? {
        val halfScreen = device.displayWidth * device.displayHeight / 2
        return find(By.focused(true))
            .mapNotNull { node -> readOrNull { node.toFocusedItem() } }
            .filter { it.area < halfScreen }
            .minByOrNull { it.area }
    }

    private fun UiObject2.toFocusedItem() =
        FocusedItem(
            area = visibleBounds.width() * visibleBounds.height(),
            texts = listOfNotNull(text) + findObjects(By.text(ANY_TEXT)).mapNotNull { it.text },
        )

    private fun <T> readOrNull(read: () -> T): T? =
        try {
            read()
        } catch (_: StaleObjectException) {
            null
        }

    private fun MacrobenchmarkScope.isFocused(text: String): Boolean =
        focusedItem()?.texts.orEmpty().contains(text)

    private fun MacrobenchmarkScope.isCurrentRow(header: String): Boolean {
        val top = boundsOf(header)?.top ?: return false
        return top < device.displayHeight / 3
    }

    private fun appText(name: String): String {
        val resources = packageManager.getResourcesForApplication(TARGET_PACKAGE)
        val id = resources.getIdentifier(name, "string", TARGET_PACKAGE)
        check(id != 0) { "AFinity has no text called $name" }
        return resources.getString(id)
    }

    private fun done(part: String) {
        Log.i(TAG, "Recorded: $part")
    }

    private fun skipped(reason: String) {
        Log.w(TAG, "Skipped: $reason")
    }

    private class FocusedItem(val area: Int, val texts: List<String>)

    private companion object {
        const val TAG = "AfinityTvProfile"
        const val TARGET_PACKAGE = "com.makd.afinity"
        const val KEY_PAUSE_MILLIS = 350L
        const val SEARCH_PAUSE_MILLIS = 800L
        const val POLL_MILLIS = 500L
        const val LOAD_MILLIS = 3_000L
        const val HOME_LOAD_MILLIS = 4_000L
        const val GUIDE_LOAD_MILLIS = 6_000L
        const val PLAYER_LOAD_MILLIS = 15_000L
        const val TAB_TIMEOUT_MILLIS = 8_000L
        const val START_TIMEOUT_MILLIS = 45_000L
        const val MAX_UP_PRESSES = 4
        const val MAX_HOME_PRESSES = 45
        val ANY_TEXT: Pattern = Pattern.compile(".+", Pattern.DOTALL)
    }
}
