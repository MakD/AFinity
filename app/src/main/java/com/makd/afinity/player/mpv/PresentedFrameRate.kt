package com.makd.afinity.player.mpv

internal object PresentedFrameRate {
    fun rateFactor(containerFps: Double, estimatedFps: Double?, deinterlaceActive: Boolean): Float =
        if (presentsFields(containerFps, estimatedFps, deinterlaceActive)) 2f else 1f

    private fun presentsFields(
        containerFps: Double,
        estimatedFps: Double?,
        deinterlaceActive: Boolean,
    ): Boolean {
        if (deinterlaceActive) return true
        if (containerFps <= 0.0 || estimatedFps == null || estimatedFps <= 0.0) return false
        val ratio = estimatedFps / containerFps
        return ratio > 1.7 && ratio < 2.3
    }
}
