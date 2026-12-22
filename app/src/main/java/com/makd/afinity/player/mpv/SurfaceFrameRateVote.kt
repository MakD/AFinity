package com.makd.afinity.player.mpv

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Surface
import timber.log.Timber

internal fun displayRefreshRates(context: Context): FloatArray {
    val display =
        context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
            ?: return FloatArray(0)
    if (Build.VERSION.SDK_INT >= 36 && display.hasArrSupport()) return FloatArray(0)
    val current = display.mode
    return display.supportedModes
        .filter {
            it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
        }
        .map { it.refreshRate }
        .toFloatArray()
}

internal class SurfaceFrameRateVote(
    private val displayRefreshRates: () -> FloatArray = { FloatArray(0) },
    private val setFrameRate: (Surface, Float, Boolean) -> Unit = ::setSurfaceFrameRate,
) {
    private var surface: Surface? = null
    private var osdSurface: Surface? = null
    private var mediaFrameRate = 0f
    private var rateFactor = 1f
    private var playbackSpeed = 1f
    private var started = false
    private var votedFrameRate = 0f

    fun onSurfaceChanged(surface: Surface?, osd: Surface? = null) {
        val nextOsd = osd.takeIf { surface != null }
        if (this.surface === surface && osdSurface === nextOsd) return
        clear()
        this.surface = surface
        osdSurface = nextOsd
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
        val content = if (started && presented > 0f) presented * playbackSpeed else 0f
        val rate =
            if (content > 0f) FrameRateVoteTarget.choose(content, displayRefreshRates()) else 0f
        if (!force && rate == votedFrameRate) return
        votedFrameRate = rate
        if (rate > 0f) Timber.d("frame rate vote: content %.3f fps -> %.3f", content, rate)
        setFrameRate(target, rate, playbackSpeed == 1f)
        osdSurface?.let { setFrameRate(it, rate, playbackSpeed == 1f) }
    }

    private fun clear() {
        val target = surface ?: return
        if (votedFrameRate == 0f) return
        votedFrameRate = 0f
        setFrameRate(target, 0f, false)
        osdSurface?.let { setFrameRate(it, 0f, false) }
    }

    companion object {
        private fun setSurfaceFrameRate(surface: Surface, frameRate: Float, switchMode: Boolean) {
            if (!surface.isValid) return
            val compatibility =
                if (frameRate == 0f) Surface.FRAME_RATE_COMPATIBILITY_DEFAULT
                else Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val strategy =
                        if (switchMode && frameRate > 0f) Surface.CHANGE_FRAME_RATE_ALWAYS
                        else Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS
                    surface.setFrameRate(frameRate, compatibility, strategy)
                } else {
                    surface.setFrameRate(frameRate, compatibility)
                }
            } catch (e: IllegalStateException) {
                Timber.w(e, "Surface.setFrameRate($frameRate) failed")
            }
        }
    }
}

internal object FrameRateVoteTarget {
    private const val TOLERANCE = 0.005f

    fun choose(contentRate: Float, modeRates: FloatArray): Float {
        if (!(contentRate > 0f) || !contentRate.isFinite()) return contentRate
        val modes = modeRates.filter { it.isFinite() && it > 0f }.sorted()
        if (modes.isEmpty()) return contentRate
        var multiple: Float? = null
        for (mode in modes) {
            val ratio = mode / contentRate
            val k = Math.round(ratio)
            if (k < 1 || kotlin.math.abs(ratio - k) > TOLERANCE * k) continue
            if (k == 1) return contentRate
            if (multiple == null) multiple = mode
        }
        return multiple ?: modes.last().coerceAtLeast(contentRate)
    }
}
