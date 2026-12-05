package com.makd.afinity.data.history

class PlaySessionClock(startElapsedMs: Long, paused: Boolean = false) {

    var playedMs: Long = 0L
        private set

    var paused: Boolean = paused
        private set

    private var lastTickMs: Long = startElapsedMs

    fun tick(elapsedMs: Long, nowPaused: Boolean) {
        val gap = (elapsedMs - lastTickMs).coerceIn(0L, MAX_GAP_MS)
        if (!paused) playedMs += gap
        lastTickMs = maxOf(lastTickMs, elapsedMs)
        paused = nowPaused
    }

    companion object {
        const val MAX_GAP_MS = 25_000L
    }
}
