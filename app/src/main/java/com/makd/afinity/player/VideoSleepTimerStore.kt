package com.makd.afinity.player

import com.makd.afinity.data.models.player.SleepTimerMode
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VideoSleepTimerStore @Inject constructor() {
    data class Armed(val mode: SleepTimerMode, val deadlineMs: Long)

    @Volatile
    var armed: Armed? = null
        private set

    fun arm(mode: SleepTimerMode, deadlineMs: Long) {
        armed = Armed(mode, deadlineMs)
    }

    fun clear() {
        armed = null
    }
}
