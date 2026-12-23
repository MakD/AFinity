package com.makd.afinity.player

import android.os.Build
import android.view.Display
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import org.jellyfin.sdk.model.api.VideoRangeType

internal enum class HdrSignal {
    PQ,
    HLG,
}

@OptIn(UnstableApi::class)
internal fun exoHdrSignal(colorTransfer: Int?, fallbackRange: VideoRangeType?): HdrSignal? =
    when (colorTransfer) {
        C.COLOR_TRANSFER_ST2084 -> HdrSignal.PQ
        C.COLOR_TRANSFER_HLG -> HdrSignal.HLG
        null,
        -1 -> fallbackRange?.hdrSignal()
        else -> null
    }

internal fun mpvHdrSignal(gamma: String?): HdrSignal? =
    when (gamma) {
        "pq" -> HdrSignal.PQ
        "hlg" -> HdrSignal.HLG
        else -> null
    }

private fun VideoRangeType.hdrSignal(): HdrSignal? =
    when (this) {
        VideoRangeType.HDR10,
        VideoRangeType.HDR10_PLUS,
        VideoRangeType.DOVI,
        VideoRangeType.DOVI_WITH_HDR10,
        VideoRangeType.DOVI_WITH_HDR10_PLUS,
        VideoRangeType.DOVI_WITH_EL,
        VideoRangeType.DOVI_WITH_ELHDR10_PLUS -> HdrSignal.PQ
        VideoRangeType.HLG,
        VideoRangeType.DOVI_WITH_HLG -> HdrSignal.HLG
        else -> null
    }

internal fun supportsHdr(signal: HdrSignal, displayHdrTypes: IntArray): Boolean =
    when (signal) {
        HdrSignal.PQ -> displayHdrTypes.any { it in PqDisplayTypes }
        HdrSignal.HLG -> Display.HdrCapabilities.HDR_TYPE_HLG in displayHdrTypes
    }

private val PqDisplayTypes =
    setOf(
        Display.HdrCapabilities.HDR_TYPE_HDR10,
        Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS,
        Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION,
    )

internal fun Display.hdrTypes(): IntArray =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        mode.supportedHdrTypes
    } else {
        @Suppress("DEPRECATION") hdrCapabilities?.supportedHdrTypes ?: IntArray(0)
    }

internal fun Display.isShowingHdr(signal: HdrSignal): Boolean {
    if (!isHdr || !supportsHdr(signal, hdrTypes())) return false
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
    return !isHdrSdrRatioAvailable || hdrSdrRatio > 1f
}
