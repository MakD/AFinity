package com.makd.afinity.data.models.download

import com.makd.afinity.data.models.player.MusicQuality

private const val MIN_AVERAGE_MS = 5_000L
private const val TICKS_PER_SECOND = 10_000_000L

data class TransferRate(
    val bytes: Long,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val speedBps: Long,
    val isStalled: Boolean,
) {
    fun secondsFor(remainingBytes: Long): Double? {
        val elapsedMs = endedAtMs - startedAtMs
        if (isStalled || remainingBytes <= 0L || bytes <= 0L || elapsedMs < MIN_AVERAGE_MS) {
            return null
        }
        return remainingBytes.toDouble() * elapsedMs / bytes / 1000.0
    }
}

fun Collection<TransferRate>.combined(): TransferRate? {
    if (isEmpty()) return null
    return TransferRate(
        bytes = sumOf { it.bytes },
        startedAtMs = minOf { it.startedAtMs },
        endedAtMs = maxOf { it.endedAtMs },
        speedBps = sumOf { it.speedBps },
        isStalled = all { it.isStalled },
    )
}

fun estimateTranscodedBytes(bitrate: Int, runtimeTicks: Long?): Long {
    val seconds = (runtimeTicks ?: 0L) / TICKS_PER_SECOND
    if (seconds <= 0L || bitrate <= 0) return -1L
    return bitrate.toLong() * seconds / 8L * 11L / 10L
}

private val DownloadInfo.isPending: Boolean
    get() = status == DownloadStatus.DOWNLOADING || status == DownloadStatus.QUEUED

private val DownloadInfo.willBeTranscoded: Boolean
    get() = status == DownloadStatus.QUEUED && (transcodeBitrate ?: 0) > 0

private val DownloadInfo.expectedBytes: Long
    get() {
        val bitrate = transcodeBitrate
        if (!willBeTranscoded || bitrate == null) return totalBytes
        val target =
            if (itemType == "Audio") MusicQuality.fromBitrate(bitrate).maxBitrate else bitrate
        val estimate = estimateTranscodedBytes(target, runtimeTicks)
        return when {
            estimate <= 0L -> totalBytes
            totalBytes <= 0L -> estimate
            else -> minOf(estimate, totalBytes)
        }
    }

fun List<DownloadInfo>.expectedTotalBytes(): Long = sumOf { it.expectedBytes }

fun List<DownloadInfo>.hasEstimatedTotal(): Boolean = any {
    it.isPending && (it.isTotalEstimated || it.willBeTranscoded)
}

fun List<DownloadInfo>.combinedSecondsLeft(): Double? {
    val pending = filter { it.isPending }
    if (pending.none { it.status == DownloadStatus.DOWNLOADING }) return null
    if (pending.any { it.expectedBytes <= 0L }) return null
    val remaining = pending.sumOf { (it.expectedBytes - it.bytesDownloaded).coerceAtLeast(0L) }
    return mapNotNull { it.rate }.combined()?.secondsFor(remaining)
}
