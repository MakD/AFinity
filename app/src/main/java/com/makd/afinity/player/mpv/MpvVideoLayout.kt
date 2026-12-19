package com.makd.afinity.player.mpv

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.FrameLayout
import androidx.media3.common.util.UnstableApi
import com.edde746.mpv.VideoRectPolicy

@UnstableApi
@SuppressLint("ViewConstructor")
class MpvVideoLayout(context: Context, private val player: MPVPlayer) :
    FrameLayout(context), MPVPlayer.VideoHost {

    enum class Scale {
        FIT,
        ZOOM,
        STRETCH,
    }

    var scale: Scale = Scale.FIT
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }

    var hdrOutput: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            applyHdrHeadroom()
        }

    private val videoView = SurfaceView(context)
    private val osdView =
        SurfaceView(context).apply {
            holder.setFormat(PixelFormat.TRANSLUCENT)
            setZOrderMediaOverlay(true)
        }

    private var videoWidth = 0
    private var videoHeight = 0
    private var gpuVo = !player.usesVideoPlane

    init {
        setBackgroundColor(Color.BLACK)
        addView(
            videoView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER),
        )
        addView(osdView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        osdView.visibility = if (gpuVo) GONE else VISIBLE
        applyHdrHeadroom()

        videoView.holder.addCallback(
            object : SurfaceHolder.Callback {
                override fun surfaceCreated(holder: SurfaceHolder) =
                    player.attachVideoSurface(holder.surface)

                override fun surfaceChanged(
                    holder: SurfaceHolder,
                    format: Int,
                    width: Int,
                    height: Int,
                ) = player.setVideoSurfaceSize(width, height)

                override fun surfaceDestroyed(holder: SurfaceHolder) = player.detachVideoSurface()
            },
        )
        osdView.holder.addCallback(
            object : SurfaceHolder.Callback {
                override fun surfaceCreated(holder: SurfaceHolder) =
                    player.attachOsdSurface(holder.surface)

                override fun surfaceChanged(
                    holder: SurfaceHolder,
                    format: Int,
                    width: Int,
                    height: Int,
                ) = Unit

                override fun surfaceDestroyed(holder: SurfaceHolder) = player.detachOsdSurface()
            },
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        player.bindHost(this)
    }

    override fun onDetachedFromWindow() {
        player.bindHost(null)
        super.onDetachedFromWindow()
    }

    override fun onVideoSize(width: Int, height: Int) {
        if (width == videoWidth && height == videoHeight) return
        videoWidth = width
        videoHeight = height
        requestLayout()
    }

    override fun onGpuVo(active: Boolean) {
        if (active == gpuVo) return
        gpuVo = active
        osdView.visibility = if (active) GONE else VISIBLE
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val size = planeVideoSize() ?: return
        videoView.measure(
            MeasureSpec.makeMeasureSpec(size.width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(size.height, MeasureSpec.EXACTLY),
        )
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (gpuVo || osdView.visibility != VISIBLE) return
        val rect =
            VideoRectPolicy.rectFor(
                osdView.width,
                osdView.height,
                videoView.left - osdView.left,
                videoView.top - osdView.top,
                videoView.right - osdView.left,
                videoView.bottom - osdView.top,
            ) ?: return
        player.setVideoRect(rect)
    }

    private fun planeVideoSize(): VideoRectPolicy.Size? {
        if (gpuVo || scale == Scale.STRETCH) return null
        return VideoRectPolicy.sizeFor(
            measuredWidth,
            measuredHeight,
            videoWidth,
            videoHeight,
            panscan = if (scale == Scale.ZOOM) 1f else 0f,
        )
    }

    private fun applyHdrHeadroom() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            videoView.setDesiredHdrHeadroom(if (hdrOutput) 0f else 1f)
        }
    }
}
