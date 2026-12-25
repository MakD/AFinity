package com.makd.afinity.data.manager

import com.makd.afinity.data.models.download.TransferRate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transformLatest

internal class TransferMeter {
    private class Sample(val atMs: Long, val bytes: Long)

    private val samples = ArrayDeque<Sample>()
    private var lastGainAtMs = 0L

    fun record(bytes: Long, nowMs: Long) {
        val last = samples.lastOrNull()
        val restart = last == null || bytes < last.bytes || isStalled(nowMs)
        if (restart) samples.clear()
        if (restart || bytes > last.bytes) lastGainAtMs = nowMs
        samples.addLast(Sample(nowMs, bytes))
        while (nowMs - samples.first().atMs > AVERAGE_WINDOW_MS) samples.removeFirst()
    }

    fun rate(nowMs: Long): TransferRate? {
        val last = samples.lastOrNull() ?: return null
        val first = samples.firstOrNull { nowMs - it.atMs <= AVERAGE_WINDOW_MS } ?: return null
        if (first === last) return null
        val stalled = isStalled(nowMs)
        val recent = samples.first { last.atMs - it.atMs <= SPEED_WINDOW_MS }
        val recentMs = last.atMs - recent.atMs
        return TransferRate(
            bytes = last.bytes - first.bytes,
            startedAtMs = first.atMs,
            endedAtMs = last.atMs,
            speedBps =
                if (stalled || recentMs <= 0L) 0L
                else (last.bytes - recent.bytes) * 1000 / recentMs,
            isStalled = stalled,
        )
    }

    fun isExpired(nowMs: Long): Boolean =
        nowMs - (samples.lastOrNull()?.atMs ?: 0L) > AVERAGE_WINDOW_MS

    private fun isStalled(nowMs: Long): Boolean = nowMs - lastGainAtMs >= STALL_MS

    companion object {
        const val AVERAGE_WINDOW_MS = 30_000L
        const val STALL_MS = 10_000L
        private const val SPEED_WINDOW_MS = 6_000L
    }
}

@Singleton
class DownloadRateTracker @Inject constructor() {
    private val meters = HashMap<UUID, TransferMeter>()

    fun start(downloadId: UUID, bytes: Long) {
        val now = nowMs()
        synchronized(meters) {
            meters.values.removeAll { it.isExpired(now) }
            meters[downloadId] = TransferMeter().apply { record(bytes, now) }
        }
    }

    fun record(downloadId: UUID, bytes: Long) {
        val now = nowMs()
        synchronized(meters) {
            meters.getOrPut(downloadId) { TransferMeter() }.record(bytes, now)
        }
    }

    fun rateOf(downloadId: UUID): TransferRate? {
        val now = nowMs()
        return synchronized(meters) { meters[downloadId]?.rate(now) }
    }

    private fun nowMs(): Long = System.nanoTime() / 1_000_000L
}

@OptIn(ExperimentalCoroutinesApi::class)
fun <T, R> Flow<T>.mapWithRates(isDownloading: (T) -> Boolean, transform: (T) -> R): Flow<R> =
    transformLatest { value ->
        emit(transform(value))
        if (isDownloading(value)) {
            delay(TransferMeter.STALL_MS)
            emit(transform(value))
        }
    }
