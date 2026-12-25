package com.makd.afinity.data.manager

import com.makd.afinity.data.models.download.DownloadInfo
import com.makd.afinity.data.models.download.DownloadStatus
import com.makd.afinity.data.models.download.TransferRate
import com.makd.afinity.data.models.download.combinedSecondsLeft
import com.makd.afinity.data.models.download.expectedTotalBytes
import com.makd.afinity.data.models.download.hasEstimatedTotal
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferMeterTest {

    private fun meter(vararg samples: Pair<Long, Long>) =
        TransferMeter().apply { samples.forEach { (atMs, bytes) -> record(bytes, atMs) } }

    private fun rate(bytes: Long, fromMs: Long, toMs: Long, isStalled: Boolean = false) =
        TransferRate(bytes, fromMs, toMs, speedBps = 0L, isStalled = isStalled)

    private fun download(
        status: DownloadStatus,
        downloaded: Long,
        total: Long,
        rate: TransferRate? = null,
        bitrate: Int? = null,
        container: String? = null,
        runtimeTicks: Long? = null,
    ) =
        DownloadInfo(
            id = UUID.randomUUID(),
            itemId = UUID.randomUUID(),
            itemName = "",
            itemType = "Episode",
            sourceId = "",
            sourceName = "",
            status = status,
            progress = 0f,
            bytesDownloaded = downloaded,
            totalBytes = total,
            filePath = null,
            error = null,
            createdAt = 0L,
            updatedAt = 0L,
            serverId = "",
            userId = UUID.randomUUID(),
            runtimeTicks = runtimeTicks,
            transcodeBitrate = bitrate,
            transcodedContainer = container,
            rate = rate,
        )

    @Test
    fun timeLeftNeedsFiveSecondsOfData() {
        val meter = meter(0L to 0L, 2_000L to 2_000L, 4_000L to 4_000L)
        assertNull(meter.rate(4_000L)?.secondsFor(10_000L))
        meter.record(6_000L, 6_000L)
        assertEquals(10.0, meter.rate(6_000L)?.secondsFor(10_000L) ?: 0.0, 0.01)
    }

    @Test
    fun resumedBytesAreNotCountedAsSpeed() {
        val meter = meter(0L to 1_000_000L, 5_000L to 1_005_000L)
        val rate = meter.rate(5_000L)
        assertEquals(5_000L, rate?.bytes)
        assertEquals(1_000L, rate?.speedBps)
    }

    @Test
    fun onlyTheLastThirtySecondsCount() {
        val meter = TransferMeter()
        var bytes = 0L
        for (second in 0L..60L step 2L) {
            meter.record(bytes, second * 1_000L)
            bytes += if (second < 30L) 20_000L else 2_000L
        }
        assertEquals(1_000.0, 1_000_000.0 / meter.rate(60_000L)!!.secondsFor(1_000_000L)!!, 1.0)
    }

    @Test
    fun stalledTransferHasNoTimeLeft() {
        val meter = meter(0L to 0L, 6_000L to 6_000L, 8_000L to 6_000L)
        assertNotNull(meter.rate(8_000L)?.secondsFor(1_000L))
        assertNull(meter.rate(16_000L)?.secondsFor(1_000L))
        assertEquals(0L, meter.rate(16_000L)?.speedBps)
    }

    @Test
    fun measurementRestartsAfterAStall() {
        val meter = meter(0L to 0L, 6_000L to 6_000L, 20_000L to 7_000L)
        assertNull(meter.rate(20_000L))
        meter.record(17_000L, 25_000L)
        assertEquals(1.0, meter.rate(25_000L)?.secondsFor(2_000L) ?: 0.0, 0.01)
    }

    @Test
    fun measurementRestartsWhenTheFileStartsOver() {
        val meter = meter(0L to 50_000L, 2_000L to 52_000L, 4_000L to 0L)
        assertNull(meter.rate(4_000L))
    }

    @Test
    fun groupCountsQueuedAndJustFinishedItems() {
        val group =
            listOf(
                download(DownloadStatus.COMPLETED, 10_000L, 10_000L, rate(10_000L, 0L, 10_000L)),
                download(
                    DownloadStatus.DOWNLOADING,
                    2_000L,
                    10_000L,
                    rate(2_000L, 10_000L, 12_000L),
                ),
                download(DownloadStatus.QUEUED, 0L, 10_000L),
            )
        assertEquals(18.0, group.combinedSecondsLeft() ?: 0.0, 0.01)
        assertEquals(30_000L, group.expectedTotalBytes())
        assertFalse(group.hasEstimatedTotal())
    }

    @Test
    fun groupWithAnUnknownSizeHasNoTimeLeft() {
        val group =
            listOf(
                download(DownloadStatus.DOWNLOADING, 1L, 10_000L, rate(10_000L, 0L, 10_000L)),
                download(DownloadStatus.QUEUED, 0L, 0L),
            )
        assertNull(group.combinedSecondsLeft())
    }

    @Test
    fun queuedConversionUsesItsEstimatedSize() {
        val group =
            listOf(
                download(
                    DownloadStatus.QUEUED,
                    0L,
                    1_000_000_000L,
                    bitrate = 8_000_000,
                    runtimeTicks = 100L * 10_000_000L,
                ),
            )
        assertEquals(110_000_000L, group.expectedTotalBytes())
        assertTrue(group.hasEstimatedTotal())
    }
}
