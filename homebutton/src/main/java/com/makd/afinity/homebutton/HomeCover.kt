package com.makd.afinity.homebutton

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.graphics.PixelFormat
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class HomeCover(service: AccessibilityService, private val scope: CoroutineScope) {
    private val windowManager = service.getSystemService(WindowManager::class.java)

    private val view =
        View(service).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }

    private val params =
        LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.MATCH_PARENT,
                LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                LayoutParams.FLAG_NOT_FOCUSABLE or
                    LayoutParams.FLAG_NOT_TOUCHABLE or
                    LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            )
            .apply {
                alpha = 0f
                fitInsetsTypes = 0
                title = TAG
            }

    private var isAttached = false
    private var isShown = false
    private var limitJob: Job? = null
    private var soonJob: Job? = null
    private var fadeOut: ValueAnimator? = null

    fun setColor(color: Int) = view.setBackgroundColor(color)

    fun attach() {
        if (isAttached) return
        try {
            windowManager.addView(view, params)
            isAttached = true
        } catch (e: WindowManager.BadTokenException) {
            Log.w(TAG, "Can't prepare the cover", e)
        }
    }

    fun detach() {
        if (!isAttached) return
        cancelTimers()
        fadeOut?.cancel()
        isShown = false
        isAttached = false
        params.alpha = 0f
        windowManager.removeViewImmediate(view)
    }

    fun show() {
        if (!isAttached || isShown) return
        isShown = true
        fadeOut?.cancel()
        setWindowAlpha(1f)
        Log.i(TAG, "Cover shown")
        limitJob = hideAfter(MaxTime, "AFinity took too long")
    }

    fun hideSoon() {
        if (!isShown || soonJob?.isActive == true) return
        soonJob = hideAfter(AfinityDrawTime, "AFinity is in front")
    }

    fun hide(reason: String) {
        if (!isShown) return
        isShown = false
        cancelTimers()
        Log.i(TAG, "Cover hidden, $reason")
        fadeOut =
            ValueAnimator.ofFloat(1f, 0f).apply {
                duration = FadeOutTime.inWholeMilliseconds
                addUpdateListener { setWindowAlpha(it.animatedValue as Float) }
                start()
            }
    }

    private fun hideAfter(time: Duration, reason: String): Job = scope.launch {
        delay(time)
        hide(reason)
    }

    private fun cancelTimers() {
        limitJob?.cancel()
        soonJob?.cancel()
    }

    private fun setWindowAlpha(alpha: Float) {
        if (!isAttached || params.alpha == alpha) return
        params.alpha = alpha
        windowManager.updateViewLayout(view, params)
    }

    private companion object {
        val FadeOutTime = 220.milliseconds
        val AfinityDrawTime = 300.milliseconds
        val MaxTime = 2.seconds
    }
}
