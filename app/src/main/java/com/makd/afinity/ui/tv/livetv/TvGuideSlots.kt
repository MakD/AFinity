package com.makd.afinity.ui.tv.livetv

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.livetv.AfinityProgram
import com.makd.afinity.ui.livetv.guide.GUIDE_HOURS
import java.time.Duration
import java.time.LocalDateTime
import java.util.UUID

internal const val GUIDE_WINDOW_MINUTES = GUIDE_HOURS * 60
internal const val GUIDE_HALF_HOUR = 30
private const val GAP_MINUTES = 60

@Immutable
internal data class GuideSlot(
    val startMinute: Int,
    val endMinute: Int,
    val program: AfinityProgram?,
) {
    operator fun contains(minute: Int): Boolean = minute in startMinute until endMinute
}

internal fun LocalDateTime.minutesAfter(start: LocalDateTime): Int =
    Duration.between(start, this).toMinutes().toInt()

internal fun Int.floorToHalfHour(): Int = Math.floorDiv(this, GUIDE_HALF_HOUR) * GUIDE_HALF_HOUR

internal fun guideSlots(
    programs: List<AfinityProgram>?,
    windowStart: LocalDateTime,
): List<GuideSlot> = buildList {
    var cursor = 0

    fun fillGap(until: Int) {
        while (cursor < until) {
            val end = minOf(until, (cursor / GAP_MINUTES + 1) * GAP_MINUTES)
            add(GuideSlot(cursor, end, null))
            cursor = end
        }
    }

    programs.orEmpty().forEach { program ->
        val start = program.startDate?.minutesAfter(windowStart) ?: return@forEach
        val end = program.endDate?.minutesAfter(windowStart) ?: return@forEach
        val shownEnd = end.coerceAtMost(GUIDE_WINDOW_MINUTES)
        if (shownEnd <= maxOf(start, cursor)) return@forEach
        fillGap(start)
        add(GuideSlot(cursor, shownEnd, program))
        cursor = shownEnd
    }
    fillGap(GUIDE_WINDOW_MINUTES)
}

@Stable
internal class GuideData(
    val channels: List<AfinityChannel>,
    private val programs: Map<UUID, List<AfinityProgram>>,
    val start: LocalDateTime,
    private val cache: GuideSlotCache,
) {
    fun isPending(channel: AfinityChannel): Boolean = channel.id !in programs

    fun slots(channel: AfinityChannel): List<GuideSlot> =
        cache.slots(channel.id, programs[channel.id], start)

    fun slotAt(channelIndex: Int, minute: Int): GuideSlot? {
        val channel = channels.getOrNull(channelIndex) ?: return null
        val slots = slots(channel)
        return slots.firstOrNull { minute in it } ?: slots.lastOrNull()
    }

    fun minuteOf(time: LocalDateTime): Int = time.minutesAfter(start)

    fun timeOf(minute: Int): LocalDateTime = start.plusMinutes(minute.toLong())
}

internal class GuideSlotCache {
    private class Entry(
        val programs: List<AfinityProgram>?,
        val start: LocalDateTime,
        val slots: List<GuideSlot>,
    )

    private val entries = mutableMapOf<UUID, Entry>()

    fun slots(
        channelId: UUID,
        programs: List<AfinityProgram>?,
        start: LocalDateTime,
    ): List<GuideSlot> {
        val known = entries[channelId]
        if (known != null && known.programs === programs && known.start == start) {
            return known.slots
        }
        return guideSlots(programs, start).also { entries[channelId] = Entry(programs, start, it) }
    }
}
