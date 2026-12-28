package com.makd.afinity.ui.tv.livetv

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import kotlin.math.abs
import kotlin.math.exp
import kotlinx.coroutines.currentCoroutineContext

private const val PRESS_RATE = 24f
private const val HOLD_RATE = 40f
private const val TYPICAL_ROW_SECONDS = 0.1f
private const val MIN_ROW_SECONDS = 0.06f
private const val MAX_ROW_SECONDS = 0.14f
private const val ROW_SECONDS_SMOOTHING = 0.25f
private const val ROW_SECONDS_SLACK = 1.12f
private const val FIRST_FRAME_SECONDS = 1 / 60f
private const val MAX_FRAME_SECONDS = 0.05f
private const val MINUTE_TOLERANCE = 0.05f
private const val PIXEL_TOLERANCE = 0.5f
private const val FAR_SCREENS = 2

internal class GlideMotion(var position: Float) {
    private var velocity = 0f

    fun step(goal: Float, rate: Float, seconds: Float) {
        val distance = position - goal
        val push = (velocity + rate * distance) * seconds
        val decay = exp(-rate * seconds)
        position = goal + (distance + push) * decay
        velocity = (velocity - rate * push) * decay
    }

    fun settle(goal: Float, tolerance: Float): Boolean {
        val isDone =
            abs(position - goal) < tolerance && abs(velocity) < tolerance * SETTLE_SPEED_FACTOR
        if (isDone) stopAt(goal)
        return isDone
    }

    fun stopAt(position: Float) {
        this.position = position
        velocity = 0f
    }

    private companion object {
        const val SETTLE_SPEED_FACTOR = 20f
    }
}

internal class HeldGoal(var position: Float) {
    private var target = position
    private var speed = 0f
    private var sinceChange = 0f
    private var rowSeconds = 0f

    fun advance(target: Float, isHolding: Boolean, seconds: Float): Float {
        sinceChange += seconds
        if (target != this.target) {
            this.target = target
            val latest = sinceChange.coerceIn(MIN_ROW_SECONDS, MAX_ROW_SECONDS)
            rowSeconds =
                if (rowSeconds == 0f) TYPICAL_ROW_SECONDS
                else rowSeconds + (latest - rowSeconds) * ROW_SECONDS_SMOOTHING
            speed = abs(target - position) / (rowSeconds * ROW_SECONDS_SLACK)
            sinceChange = 0f
        }
        val reach = speed * seconds
        position = if (isHolding) position + (target - position).coerceIn(-reach, reach) else target
        return position
    }
}

internal class TvGuideTimeGlide(initialMinute: Float) {
    private val motion = GlideMotion(initialMinute)

    var minute by mutableFloatStateOf(initialMinute)
        private set

    fun snapTo(target: Float) {
        motion.stopAt(target)
        minute = target
    }

    suspend fun follow(target: () -> Float) {
        val scale = motionScale()
        if (scale == 0f) {
            snapTo(target())
            return
        }
        glideFrames(scale) { seconds ->
            val goal = target()
            motion.step(goal, PRESS_RATE, seconds)
            val isSettled = motion.settle(goal, MINUTE_TOLERANCE)
            minute = motion.position
            !isSettled
        }
    }
}

internal suspend fun LazyListState.glideToRow(
    rowPx: Int,
    visibleRows: () -> Int,
    isHolding: () -> Boolean,
    targetRow: () -> Int,
) {
    val scale = motionScale()
    if (scale == 0f) {
        scrollToItem(targetRow())
        return
    }

    fun position(): Float = (firstVisibleItemIndex * rowPx + firstVisibleItemScrollOffset).toFloat()

    fun isFar(): Boolean =
        abs(targetRow() * rowPx - position()) > visibleRows() * rowPx * FAR_SCREENS

    var isDone = false
    while (!isDone) {
        if (isFar()) {
            val row = targetRow()
            val side = if (row > firstVisibleItemIndex) -visibleRows() else visibleRows()
            scrollToItem((row + side).coerceAtLeast(0))
        }
        val motion = GlideMotion(position())
        val held = HeldGoal(motion.position)
        scroll {
            glideFrames(scale) { seconds ->
                val target = (targetRow() * rowPx).toFloat()
                val goal = held.advance(target, isHolding(), seconds)
                val before = motion.position
                motion.step(goal, if (isHolding()) HOLD_RATE else PRESS_RATE, seconds)
                val isSettled = goal == target && motion.settle(goal, PIXEL_TOLERANCE)
                val delta = motion.position - before
                val isAtEdge = abs(scrollBy(delta) - delta) > PIXEL_TOLERANCE
                isDone = isSettled || isAtEdge
                !isDone && !isFar()
            }
        }
    }
}

private suspend fun motionScale(): Float =
    currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f

private suspend fun glideFrames(scale: Float, onFrame: (Float) -> Boolean) {
    var lastNanos = 0L
    var isMoving = true
    while (isMoving) {
        withFrameNanos { nanos ->
            val seconds =
                if (lastNanos == 0L) FIRST_FRAME_SECONDS
                else ((nanos - lastNanos) / 1e9f).coerceAtMost(MAX_FRAME_SECONDS)
            lastNanos = nanos
            isMoving = onFrame(seconds / scale)
        }
    }
}
