package com.makd.afinity.ui.tv.livetv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.makd.afinity.data.models.livetv.AfinityChannel
import java.time.LocalDateTime

internal const val GUIDE_VIEW_MINUTES = 150
private const val MIN_VISIBLE_MINUTES = 60

@Stable
internal class TvGuideState(
    channelIndex: Int,
    cursorTime: LocalDateTime,
    leftTime: LocalDateTime,
    isOnChannel: Boolean,
    firstRow: Int,
    private var channelId: String?,
) {
    var channelIndex by mutableIntStateOf(channelIndex)
        private set

    var cursorTime by mutableStateOf(cursorTime)
        private set

    var leftTime by mutableStateOf(leftTime)
        private set

    var isOnChannel by mutableStateOf(isOnChannel)
        private set

    var firstRow by mutableIntStateOf(firstRow)
        private set

    var visibleRows by mutableIntStateOf(DEFAULT_VISIBLE_ROWS)

    fun slot(data: GuideData): GuideSlot? = data.slotAt(channelIndex, data.minuteOf(cursorTime))

    fun syncChannels(channels: List<AfinityChannel>) {
        if (channels.isEmpty()) return
        val known = channelId?.let { id -> channels.indexOfFirst { it.id.toString() == id } } ?: -1
        moveToChannel(if (known >= 0) known else 0, channels)
    }

    fun moveVertical(
        delta: Int,
        channels: List<AfinityChannel>,
        isHolding: Boolean = false,
    ): Boolean {
        if (channelIndex + delta < 0) return false
        moveToChannel(
            index = (channelIndex + delta).coerceAtMost(channels.lastIndex),
            channels = channels,
            margin = if (isHolding) HELD_ROW_MARGIN else ROW_MARGIN,
        )
        return true
    }

    fun page(direction: Int, channels: List<AfinityChannel>) {
        val step = (visibleRows - 1).coerceAtLeast(1)
        moveToChannel((channelIndex + direction * step).coerceIn(channels.indices), channels)
    }

    fun moveRight(data: GuideData, now: LocalDateTime): LocalDateTime? {
        if (isOnChannel) {
            isOnChannel = false
            slot(data)?.let { reveal(it, data, now) }
            return null
        }
        val current = slot(data) ?: return null
        if (current.endMinute >= GUIDE_WINDOW_MINUTES) return data.timeOf(GUIDE_WINDOW_MINUTES)
        data.slotAt(channelIndex, current.endMinute)?.let { moveToSlot(it, data, now) }
        return null
    }

    fun moveLeft(data: GuideData, now: LocalDateTime): LocalDateTime? {
        if (isOnChannel) return null
        val current = slot(data) ?: return null
        val nowMinute = data.minuteOf(now)
        val startsToday = nowMinute in 0 until GUIDE_WINDOW_MINUTES
        if (startsToday && current.startMinute <= nowMinute) {
            isOnChannel = true
            return null
        }
        if (current.startMinute <= 0) return data.timeOf(-1)
        data.slotAt(channelIndex, current.startMinute - 1)?.let { moveToSlot(it, data, now) }
        return null
    }

    fun goTo(target: LocalDateTime, data: GuideData, now: LocalDateTime) {
        val targetMinute = data.minuteOf(target)
        val nowMinute = data.minuteOf(now)
        val isNow = targetMinute.floorToHalfHour() == nowMinute.floorToHalfHour()
        cursorTime = if (isNow) now else target
        leftTime = data.timeOf(clampLeft(targetMinute.floorToHalfHour(), firstMinute(nowMinute)))
    }

    fun goToFirstChannelNow(data: GuideData, now: LocalDateTime) {
        isOnChannel = false
        moveToChannel(0, data.channels)
        goTo(now, data, now)
    }

    fun followTime(data: GuideData, now: LocalDateTime) {
        val nowMinute = data.minuteOf(now)
        if (nowMinute !in 0 until GUIDE_WINDOW_MINUTES) return
        val first = firstMinute(nowMinute)
        if (data.minuteOf(leftTime) < first) leftTime = data.timeOf(first)
        val current = slot(data) ?: return
        if (current.endMinute <= nowMinute) cursorTime = now
    }

    fun isAtStart(data: GuideData, now: LocalDateTime): Boolean {
        val nowMinute = data.minuteOf(now)
        return channelIndex == 0 && slot(data)?.contains(nowMinute) == true
    }

    private fun moveToChannel(
        index: Int,
        channels: List<AfinityChannel>,
        margin: Int = ROW_MARGIN,
    ) {
        channelIndex = index
        channelId = channels.getOrNull(index)?.id?.toString()
        val lastFirstRow = (channels.size - visibleRows).coerceAtLeast(0)
        val shownMargin = margin.coerceAtMost((visibleRows - 1) / 2)
        firstRow =
            when {
                index - shownMargin < firstRow -> index - shownMargin
                index + shownMargin >= firstRow + visibleRows ->
                    index + shownMargin - visibleRows + 1
                else -> firstRow
            }.coerceIn(0, lastFirstRow)
    }

    private fun moveToSlot(slot: GuideSlot, data: GuideData, now: LocalDateTime) {
        val nowMinute = data.minuteOf(now)
        cursorTime = if (nowMinute in slot) now else data.timeOf(slot.startMinute)
        reveal(slot, data, now)
    }

    private fun reveal(slot: GuideSlot, data: GuideData, now: LocalDateTime) {
        val first = firstMinute(data.minuteOf(now))
        val start = slot.startMinute.coerceAtLeast(first)
        val left = data.minuteOf(leftTime)
        val target =
            when {
                start < left -> start.floorToHalfHour()
                start > left + GUIDE_VIEW_MINUTES - MIN_VISIBLE_MINUTES ->
                    start.floorToHalfHour() - GUIDE_HALF_HOUR
                else -> left
            }
        leftTime = data.timeOf(clampLeft(target, first))
    }

    private fun firstMinute(nowMinute: Int): Int =
        if (nowMinute in 0 until GUIDE_WINDOW_MINUTES) nowMinute.floorToHalfHour() else 0

    private fun clampLeft(minute: Int, first: Int): Int =
        minute.coerceIn(first, maxOf(first, GUIDE_WINDOW_MINUTES - GUIDE_VIEW_MINUTES))

    companion object {
        private const val DEFAULT_VISIBLE_ROWS = 6
        private const val ROW_MARGIN = 1
        private const val HELD_ROW_MARGIN = 2

        val Saver: Saver<TvGuideState, Any> =
            listSaver(
                save = {
                    listOf(
                        it.channelIndex.toString(),
                        it.cursorTime.toString(),
                        it.leftTime.toString(),
                        it.isOnChannel.toString(),
                        it.firstRow.toString(),
                        it.channelId.orEmpty(),
                    )
                },
                restore = { saved ->
                    TvGuideState(
                        channelIndex = saved[0].toInt(),
                        cursorTime = LocalDateTime.parse(saved[1]),
                        leftTime = LocalDateTime.parse(saved[2]),
                        isOnChannel = saved[3].toBoolean(),
                        firstRow = saved[4].toInt(),
                        channelId = saved[5].ifEmpty { null },
                    )
                },
            )
    }
}

@Composable
internal fun rememberTvGuideState(): TvGuideState =
    rememberSaveable(saver = TvGuideState.Saver) {
        val now = LocalDateTime.now()
        TvGuideState(
            channelIndex = 0,
            cursorTime = now,
            leftTime = now,
            isOnChannel = false,
            firstRow = 0,
            channelId = null,
        )
    }
