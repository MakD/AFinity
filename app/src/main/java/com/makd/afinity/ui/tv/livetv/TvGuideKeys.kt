package com.makd.afinity.ui.tv.livetv

import androidx.compose.runtime.Stable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.makd.afinity.data.models.livetv.AfinityChannel
import java.time.LocalDateTime

private val OkKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)
private const val MIN_REPEAT_MILLIS = 70L

@Stable
internal class TvGuideKeys(private val state: TvGuideState) {
    var data: GuideData? = null
    var onOpenSlot: (AfinityChannel, GuideSlot) -> Unit = { _, _ -> }
    var onOpenChannel: (AfinityChannel) -> Unit = {}
    var onWatch: (AfinityChannel) -> Unit = {}
    var onLeaveWindow: (LocalDateTime) -> Unit = {}

    var isHolding = false
        private set

    private var isOkDown = false
    private var lastMoveMillis = 0L

    fun onKeyEvent(event: KeyEvent): Boolean {
        val guide = data?.takeIf { it.channels.isNotEmpty() } ?: return false
        val isDown = event.type == KeyEventType.KeyDown
        if (event.key in OkKeys) {
            onOk(guide, isDown, isRepeat = event.nativeKeyEvent.repeatCount > 0)
            return true
        }
        if (!isDown) return isGuideKey(event.key)

        isHolding = event.nativeKeyEvent.repeatCount > 0
        if (isHolding && event.nativeKeyEvent.eventTime - lastMoveMillis < MIN_REPEAT_MILLIS) {
            return isGuideKey(event.key)
        }
        lastMoveMillis = event.nativeKeyEvent.eventTime
        return move(event.key, guide)
    }

    private fun onOk(guide: GuideData, isDown: Boolean, isRepeat: Boolean) {
        if (isDown) {
            if (!isRepeat) isOkDown = true
            return
        }
        if (!isOkDown) return
        isOkDown = false
        val channel = guide.channels.getOrNull(state.channelIndex) ?: return
        if (state.isOnChannel) {
            onOpenChannel(channel)
        } else {
            state.slot(guide)?.let { onOpenSlot(channel, it) }
        }
    }

    private fun move(key: Key, guide: GuideData): Boolean {
        val now = LocalDateTime.now()
        when (key) {
            Key.DirectionUp -> return state.moveVertical(-1, guide.channels, isHolding) || isHolding
            Key.DirectionDown -> state.moveVertical(1, guide.channels, isHolding)
            Key.DirectionLeft -> state.moveLeft(guide, now)?.let(onLeaveWindow)
            Key.DirectionRight -> state.moveRight(guide, now)?.let(onLeaveWindow)
            Key.ChannelUp,
            Key.PageUp -> state.page(-1, guide.channels)
            Key.ChannelDown,
            Key.PageDown -> state.page(1, guide.channels)
            Key.MediaPlay,
            Key.MediaPlayPause -> guide.channels.getOrNull(state.channelIndex)?.let(onWatch)
            else -> return false
        }
        return true
    }

    private fun isGuideKey(key: Key): Boolean =
        when (key) {
            Key.DirectionUp -> state.channelIndex > 0
            Key.DirectionDown,
            Key.DirectionLeft,
            Key.DirectionRight,
            Key.ChannelUp,
            Key.ChannelDown,
            Key.PageUp,
            Key.PageDown,
            Key.MediaPlay,
            Key.MediaPlayPause -> true
            else -> false
        }
}
