package com.makd.afinity.homebutton.shared

import kotlin.math.min

enum class FrontWindow {
    TV_HOME,
    TV_HOME_PAGE,
    VOICE_SEARCH,
    OTHER_APP,
    AFINITY,
    PANEL,
}

enum class WindowReaction {
    OPEN_AFINITY,
    LEAVE_IT,
    NOTHING,
}

class HomeButtonWindows {
    private val recentOpens = ArrayDeque<Long>()
    private var openedOnPurposeUntil = 0L
    private var hasLeftTvHome = true
    private var lastPressToStay: Long? = null
    private var lastOpenWasPress = false
    private var countedByWindowAt: Long? = null
    private var inFront: FrontWindow? = null

    var staysOnTvHome = false
        private set

    fun onWindow(window: FrontWindow, now: Long): WindowReaction {
        if (window != FrontWindow.PANEL) inFront = window
        return reactionTo(window, now)
    }

    fun onAfinityUpdated(): WindowReaction {
        recentOpens.clear()
        staysOnTvHome = false
        return if (inFront == FrontWindow.TV_HOME) WindowReaction.OPEN_AFINITY
        else WindowReaction.NOTHING
    }

    private fun reactionTo(window: FrontWindow, now: Long): WindowReaction =
        when (window) {
            FrontWindow.TV_HOME -> onTvHome(now)
            FrontWindow.TV_HOME_PAGE,
            FrontWindow.VOICE_SEARCH -> {
                openedOnPurposeUntil = now + ON_PURPOSE_MILLIS
                WindowReaction.LEAVE_IT
            }
            FrontWindow.OTHER_APP -> {
                onTvHomeLeft()
                WindowReaction.LEAVE_IT
            }
            FrontWindow.AFINITY -> {
                if (!isFromAnEarlierPress(now)) onTvHomeLeft()
                WindowReaction.NOTHING
            }
            FrontWindow.PANEL -> WindowReaction.NOTHING
        }

    private fun onTvHome(now: Long): WindowReaction {
        if (staysOnTvHome) return WindowReaction.NOTHING
        if (now >= openedOnPurposeUntil) return WindowReaction.OPEN_AFINITY
        openedOnPurposeUntil = min(openedOnPurposeUntil, now + REPEATED_WINDOW_MILLIS)
        return WindowReaction.LEAVE_IT
    }

    private fun onTvHomeLeft() {
        staysOnTvHome = false
        hasLeftTvHome = true
    }

    fun isCrashOfAfinity(nextWindow: FrontWindow, now: Long, lastHomePress: Long): Boolean =
        nextWindow == FrontWindow.TV_HOME &&
            !staysOnTvHome &&
            now - lastHomePress > HOME_PRESS_MILLIS

    fun mayOpen(now: Long): Boolean {
        if (isSamePress(now)) return true
        val mayOpen = countOpen(now)
        lastOpenWasPress = false
        countedByWindowAt = now
        return mayOpen
    }

    fun isAlreadyCounted(now: Long): Boolean {
        val countedAt = countedByWindowAt ?: return false
        countedByWindowAt = null
        return now - countedAt <= LATE_PRESS_MILLIS
    }

    fun willOpen(now: Long): Boolean =
        !staysOnTvHome &&
            (isSamePress(now) ||
                recentOpens.count { now - it <= QUICK_PRESSES_MILLIS } < PRESSES_TO_STAY - 1)

    fun mayOpenOnPress(now: Long): Boolean {
        openedOnPurposeUntil = 0L
        lastOpenWasPress = true
        countedByWindowAt = null
        return !staysOnTvHome && countOpen(now)
    }

    private fun countOpen(now: Long): Boolean {
        while (recentOpens.isNotEmpty() && now - recentOpens.first() > QUICK_PRESSES_MILLIS) {
            recentOpens.removeFirst()
        }
        if (recentOpens.size >= PRESSES_TO_STAY - 1) {
            stayOnTvHome()
            lastPressToStay = now
            return false
        }
        recentOpens.addLast(now)
        hasLeftTvHome = false
        return true
    }

    private fun isSamePress(now: Long): Boolean {
        val lastOpen = recentOpens.lastOrNull() ?: return false
        return (lastOpenWasPress || !hasLeftTvHome) && now - lastOpen <= REPEATED_WINDOW_MILLIS
    }

    fun stayOnTvHome() {
        recentOpens.clear()
        staysOnTvHome = true
        lastPressToStay = null
    }

    private fun isFromAnEarlierPress(now: Long): Boolean {
        val pressToStay = lastPressToStay ?: return false
        return staysOnTvHome && now - pressToStay <= EARLIER_WINDOW_MILLIS
    }

    companion object {
        const val PRESSES_TO_STAY = 3
        const val QUICK_PRESSES_MILLIS = 5_000L
        const val ON_PURPOSE_MILLIS = 5_000L
        const val REPEATED_WINDOW_MILLIS = 1_500L
        const val HOME_PRESS_MILLIS = 1_500L
        const val EARLIER_WINDOW_MILLIS = 1_000L
        const val LATE_PRESS_MILLIS = 500L
    }
}

enum class HomePressSource {
    AFINITY,
    ANDROID,
}

class HomePressSignals {
    private var lastFromAfinity: Long? = null
    private var lastFromAndroid: Long? = null

    fun isNewPress(source: HomePressSource, now: Long): Boolean =
        when (source) {
            HomePressSource.AFINITY -> {
                val isNew = !isWithin(lastFromAndroid, now, AFINITY_LATE_MILLIS)
                if (isNew) lastFromAfinity = now
                isNew
            }
            HomePressSource.ANDROID -> {
                val isNew = !isWithin(lastFromAfinity, now, ANDROID_LATE_MILLIS)
                if (isNew) lastFromAndroid = now
                isNew
            }
        }

    fun wasPressedInAfinity(now: Long): Boolean =
        isWithin(lastFromAfinity, now, ANDROID_LATE_MILLIS)

    private fun isWithin(last: Long?, now: Long, millis: Long): Boolean =
        last != null && now - last <= millis

    companion object {
        const val AFINITY_LATE_MILLIS = 500L
        const val ANDROID_LATE_MILLIS = 1_500L
    }
}

data class HomeButtonStart(
    val process: String = "",
    val startedAt: Long = 0L,
    val failures: Int = 0,
) {
    private val isUnfinished: Boolean
        get() = process.isNotEmpty()

    val hasFailedTooOften: Boolean
        get() = failures >= MAX_FAILURES

    fun next(currentProcess: String, now: Long): HomeButtonStart {
        if (!isUnfinished) return HomeButtonStart(currentProcess, now, failures)
        val hasFailed = process != currentProcess || now - startedAt > MAX_START_MILLIS
        return if (hasFailed) HomeButtonStart(currentProcess, now, failures + 1) else this
    }

    fun afterCrash(): HomeButtonStart =
        if (isUnfinished) HomeButtonStart(failures = failures + 1) else this

    companion object {
        const val MAX_FAILURES = 2
        const val MAX_START_MILLIS = 15_000L
    }
}

class HomeButtonCrashes {
    private var lastCrash: Long? = null

    fun isSecondInAMinute(now: Long): Boolean {
        val previous = lastCrash
        lastCrash = now
        return previous != null && now - previous <= MINUTE_MILLIS
    }

    fun forget() {
        lastCrash = null
    }

    companion object {
        const val MINUTE_MILLIS = 60_000L
    }
}
