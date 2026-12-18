package com.makd.afinity.player.mpv

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

internal object DecoderOperatingRate {
    const val OPTION = "hwdec-mediacodec-operating-rate"
    private const val FLOOR_FPS = 60.0
    private const val HEADROOM = 2.0
    private const val CEILING_FPS = 240

    fun rate(containerFps: Double, playbackSpeed: Double, codecMaxFps: Int?): Int {
        val fps = if (containerFps > 0.0) containerFps else 0.0
        val speed = if (playbackSpeed.isFinite() && playbackSpeed > 0.0) playbackSpeed else 1.0
        val upper = min(codecMaxFps?.takeIf { it > 0 } ?: CEILING_FPS, CEILING_FPS)
        return min(ceil(max(HEADROOM * fps, FLOOR_FPS) * speed).toInt(), upper)
    }
}
