package com.makd.afinity.player.tv

import android.content.Context
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.makd.afinity.player.mpv.SurfaceFrameRateVote
import com.makd.afinity.player.mpv.displayRefreshRates

@OptIn(UnstableApi::class)
internal class TvFrameRateMatcher(context: Context, private val player: ExoPlayer) :
    SurfaceHolder.Callback {

    private val vote = SurfaceFrameRateVote(displayRefreshRates = { displayRefreshRates(context) })
    private var holder: SurfaceHolder? = null

    init {
        vote.onStarted()
    }

    fun attach(surfaceView: SurfaceView) {
        detach()
        val next = surfaceView.holder
        holder = next
        next.addCallback(this)
        vote.onSurfaceChanged(next.surface?.takeIf { it.isValid })
    }

    fun detach() {
        holder?.removeCallback(this)
        holder = null
        vote.onSurfaceChanged(null)
    }

    fun onFrameRate(framesPerSecond: Float) {
        if (framesPerSecond > 0f) {
            player.videoChangeFrameRateStrategy = C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF
            vote.onMediaFrameRate(framesPerSecond)
        } else {
            vote.onMediaFrameRate(0f)
            player.videoChangeFrameRateStrategy =
                C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS
        }
    }

    fun onPlaybackSpeed(speed: Float) {
        vote.onPlaybackSpeed(speed)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        vote.onSurfaceChanged(holder.surface)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        vote.onSurfaceChanged(null)
    }
}
