package com.makd.afinity.player.mpv

import android.view.Surface
import timber.log.Timber

internal class SurfaceFrameRateVote(
    private val setFrameRate: (Surface, Float, Boolean) -> Unit = ::setSurfaceFrameRate,
) {
    private var surface: Surface? = null
    private var mediaFrameRate = 0f
    private var rateFactor = 1f
    private var playbackSpeed = 1f
    private var started = false
    private var votedFrameRate = 0f

    fun onSurfaceChanged(surface: Surface?) {
        if (this.surface === surface) return
        clear()
        this.surface = surface
        update(force = true)
    }

    fun onMediaFrameRate(fps: Float) {
        val next = if (fps.isFinite() && fps > 0f) fps else 0f
        if (mediaFrameRate == next) return
        mediaFrameRate = next
        update(force = false)
    }

    fun onPresentedRateFactor(factor: Float) {
        val next = if (factor.isFinite() && factor > 0f) factor else 1f
        if (rateFactor == next) return
        rateFactor = next
        update(force = false)
    }

    fun onPlaybackSpeed(speed: Float) {
        val next = if (speed.isFinite() && speed > 0f) speed else 1f
        if (playbackSpeed == next) return
        playbackSpeed = next
        update(force = false)
    }

    fun onStarted() {
        if (started) return
        started = true
        update(force = false)
    }

    fun onStopped() {
        if (!started) return
        started = false
        clear()
    }

    private fun update(force: Boolean) {
        val target = surface ?: return
        val presented = mediaFrameRate * rateFactor
        val rate = if (started && presented > 0f) presented * playbackSpeed else 0f
        if (!force && rate == votedFrameRate) return
        votedFrameRate = rate
        setFrameRate(target, rate, playbackSpeed == 1f)
    }

    private fun clear() {
        val target = surface ?: return
        if (votedFrameRate == 0f) return
        votedFrameRate = 0f
        setFrameRate(target, 0f, false)
    }

    companion object {
        private fun setSurfaceFrameRate(surface: Surface, frameRate: Float, switchMode: Boolean) {
            if (!surface.isValid) return
            val compatibility =
                if (frameRate == 0f) Surface.FRAME_RATE_COMPATIBILITY_DEFAULT
                else Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE
            val strategy =
                if (switchMode && frameRate > 0f) Surface.CHANGE_FRAME_RATE_ALWAYS
                else Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS
            try {
                surface.setFrameRate(frameRate, compatibility, strategy)
            } catch (e: IllegalStateException) {
                Timber.w(e, "Surface.setFrameRate($frameRate) failed")
            }
        }
    }
}
