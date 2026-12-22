package com.makd.afinity.player.mpv

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioCapabilities
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

internal enum class MpvIecShape {
    STEREO_48K,
    STEREO_192K,
    SURROUND_192K,
}

private enum class MpvTransportOrder {
    RAW_THEN_CARRIER,
    CARRIER_THEN_RAW,
}

private class MpvSpdifCodec(
    val name: String,
    val encoding: Int,
    val shape: MpvIecShape,
    val order: MpvTransportOrder,
)

private val MPV_SPDIF_CODECS =
    listOf(
        MpvSpdifCodec(
            "ac3",
            C.ENCODING_AC3,
            MpvIecShape.STEREO_48K,
            MpvTransportOrder.RAW_THEN_CARRIER,
        ),
        MpvSpdifCodec(
            "eac3",
            C.ENCODING_E_AC3,
            MpvIecShape.STEREO_192K,
            MpvTransportOrder.RAW_THEN_CARRIER,
        ),
        MpvSpdifCodec(
            "truehd",
            C.ENCODING_DOLBY_TRUEHD,
            MpvIecShape.SURROUND_192K,
            MpvTransportOrder.CARRIER_THEN_RAW,
        ),
        MpvSpdifCodec(
            "dts",
            C.ENCODING_DTS,
            MpvIecShape.STEREO_48K,
            MpvTransportOrder.RAW_THEN_CARRIER,
        ),
        MpvSpdifCodec(
            "dts-hd",
            C.ENCODING_DTS_HD,
            MpvIecShape.SURROUND_192K,
            MpvTransportOrder.CARRIER_THEN_RAW,
        ),
    )

private const val IEC_SAMPLE_RATE = 48_000
private const val IEC_HIGH_SAMPLE_RATE = 192_000
private const val ENCODING_DTS_UHD_P1 = 27
private const val ENCODING_DTS_HD_MA = 29
private const val ENCODING_DTS_UHD_P2 = 30

internal fun mpvSpdifCodecs(
    supportsEncoding: (Int) -> Boolean,
    supportsShape: (MpvIecShape) -> Boolean,
    supportsRawTrack: (Int) -> Boolean = { false },
    sinkDecodes: (Int) -> Boolean = { true },
): String {
    val carried = MPV_SPDIF_CODECS.filter {
        supportsEncoding(it.encoding) &&
            sinkDecodes(it.encoding) &&
            when (it.order) {
                MpvTransportOrder.RAW_THEN_CARRIER ->
                    supportsRawTrack(it.encoding) || supportsShape(it.shape)
                MpvTransportOrder.CARRIER_THEN_RAW ->
                    supportsShape(it.shape) || supportsRawTrack(it.encoding)
            }
    }
    val dtsHd = carried.any { it.name == "dts-hd" }
    return (if (dtsHd) carried.filterNot { it.name == "dts" } else carried).joinToString(",") {
        it.name
    }
}

internal fun isMpvPassthroughFormat(format: String?): Boolean = format?.startsWith("spdif") == true

internal fun mpvRawSampleRate(encoding: Int): Int =
    if (encoding == C.ENCODING_DOLBY_TRUEHD) IEC_HIGH_SAMPLE_RATE else IEC_SAMPLE_RATE

internal fun mpvRawChannelMask(encoding: Int): Int =
    when (encoding) {
        C.ENCODING_DTS_HD,
        C.ENCODING_DOLBY_TRUEHD -> AudioFormat.CHANNEL_OUT_7POINT1_SURROUND
        else -> AudioFormat.CHANNEL_OUT_STEREO
    }

internal fun rawTrackDirectModeUsable(support: Int): Boolean =
    support != AudioManager.DIRECT_PLAYBACK_NOT_SUPPORTED

internal fun iecShapeDirectModeUsable(support: Int): Boolean =
    (support and AudioManager.DIRECT_PLAYBACK_BITSTREAM_SUPPORTED) != 0

internal fun isDtsEncoding(encoding: Int): Boolean =
    encoding == C.ENCODING_DTS || encoding == C.ENCODING_DTS_HD

internal fun isPcmEncoding(encoding: Int): Boolean =
    when (encoding) {
        AudioFormat.ENCODING_PCM_8BIT,
        AudioFormat.ENCODING_PCM_16BIT,
        AudioFormat.ENCODING_PCM_FLOAT,
        AudioFormat.ENCODING_PCM_24BIT_PACKED,
        AudioFormat.ENCODING_PCM_32BIT -> true
        else -> false
    }

private fun isDtsSinkEncoding(encoding: Int): Boolean =
    when (encoding) {
        AudioFormat.ENCODING_DTS,
        AudioFormat.ENCODING_DTS_HD,
        ENCODING_DTS_UHD_P1,
        ENCODING_DTS_HD_MA,
        ENCODING_DTS_UHD_P2 -> true
        else -> false
    }

internal fun sinkAdvertisesDts(hdmiSinkEncodings: List<IntArray>): Boolean {
    val undescribed = { encodings: IntArray ->
        encodings.none { !isPcmEncoding(it) && it != AudioFormat.ENCODING_IEC61937 }
    }
    if (hdmiSinkEncodings.isEmpty() || hdmiSinkEncodings.any(undescribed)) return true
    return hdmiSinkEncodings.any { encodings -> encodings.any(::isDtsSinkEncoding) }
}

internal class AudioOutputRef(
    val type: Int,
    val address: String,
    val encodings: IntArray = IntArray(0),
)

internal fun movieSinkEncodings(
    outputs: List<AudioOutputRef>,
    activeRoute: List<AudioOutputRef>?,
): List<IntArray> {
    val hdmiOutputs = outputs.filter { isHdmiOutputType(it.type) }
    if (activeRoute.isNullOrEmpty()) return hdmiOutputs.map { it.encodings }
    val activeHdmi = activeRoute.filter { isHdmiOutputType(it.type) }
    if (activeHdmi.isEmpty()) return emptyList()
    return hdmiOutputs
        .filter { device ->
            activeHdmi.any { it.type == device.type && it.address == device.address }
        }
        .ifEmpty { hdmiOutputs }
        .map { it.encodings }
}

private fun isHdmiOutputType(type: Int): Boolean =
    type == AudioDeviceInfo.TYPE_HDMI ||
        type == AudioDeviceInfo.TYPE_HDMI_ARC ||
        type == AudioDeviceInfo.TYPE_HDMI_EARC

private val movieAttributes: AudioAttributes by lazy {
    AudioAttributes.Builder()
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .setUsage(C.USAGE_MEDIA)
        .build()
}

@Suppress("DEPRECATION")
@OptIn(UnstableApi::class)
fun supportedMpvSpdifCodecs(context: Context): String {
    val manager = context.getSystemService(AudioManager::class.java) ?: return ""
    val capabilities =
        try {
            AudioCapabilities.getCapabilities(context, movieAttributes, null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Audio route unknown, mpv decodes all audio")
            return ""
        }
    val shapeProbed = HashMap<MpvIecShape, Boolean>(3)
    val rawProbed = HashMap<Int, Boolean>(3)
    val sinkDecodesDts by lazy { hdmiSinkDecodesDts(manager) }
    val codecs =
        mpvSpdifCodecs(
            supportsEncoding = capabilities::supportsEncoding,
            supportsShape = { shape -> shapeProbed.getOrPut(shape) { routeTakesIecShape(shape) } },
            supportsRawTrack = { encoding ->
                rawProbed.getOrPut(encoding) { routeTakesRawTrack(encoding) }
            },
            sinkDecodes = { encoding -> !isDtsEncoding(encoding) || sinkDecodesDts },
        )
    Timber.i("mpv passthrough codecs: ${codecs.ifEmpty { "none" }}")
    return codecs
}

private fun routeTakesIecShape(shape: MpvIecShape): Boolean =
    when (shape) {
        MpvIecShape.STEREO_48K -> iecShapeSupported(IEC_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_STEREO)
        MpvIecShape.STEREO_192K ->
            iecShapeSupported(IEC_HIGH_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_STEREO)
        MpvIecShape.SURROUND_192K ->
            iecShapeSupported(IEC_HIGH_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_7POINT1_SURROUND)
    }

private fun iecShapeSupported(sampleRate: Int, channelMask: Int): Boolean =
    canSizeBuffer(sampleRate, channelMask, AudioFormat.ENCODING_IEC61937) &&
        iecShapeDirectModeUsable(
            directPlaybackSupport(
                probeFormat(AudioFormat.ENCODING_IEC61937, sampleRate, channelMask),
            ),
        )

private fun routeTakesRawTrack(encoding: Int): Boolean {
    val sampleRate = mpvRawSampleRate(encoding)
    val channelMask = mpvRawChannelMask(encoding)
    return canSizeBuffer(sampleRate, channelMask, encoding) &&
        rawTrackDirectModeUsable(
            directPlaybackSupport(probeFormat(encoding, sampleRate, channelMask)),
        )
}

private fun canSizeBuffer(sampleRate: Int, channelMask: Int, encoding: Int): Boolean =
    try {
        AudioTrack.getMinBufferSize(sampleRate, channelMask, encoding) > 0
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

@Suppress("DEPRECATION")
private fun directPlaybackSupport(format: AudioFormat): Int =
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AudioManager.getDirectPlaybackSupport(format, movieAttributes.platformAudioAttributes)
        } else if (
            AudioTrack.isDirectPlaybackSupported(format, movieAttributes.platformAudioAttributes)
        ) {
            AudioManager.DIRECT_PLAYBACK_BITSTREAM_SUPPORTED
        } else {
            AudioManager.DIRECT_PLAYBACK_NOT_SUPPORTED
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.w(e, "Direct playback check failed")
        AudioManager.DIRECT_PLAYBACK_NOT_SUPPORTED
    }

private fun probeFormat(encoding: Int, sampleRate: Int, channelMask: Int): AudioFormat =
    AudioFormat.Builder()
        .setEncoding(encoding)
        .setChannelMask(channelMask)
        .setSampleRate(sampleRate)
        .build()

private fun hdmiSinkDecodesDts(manager: AudioManager): Boolean =
    try {
        val outputs =
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map {
                AudioOutputRef(it.type, it.address, it.encodings)
            }
        val activeRoute =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.getAudioDevicesForAttributes(movieAttributes.platformAudioAttributes).map {
                    AudioOutputRef(it.type, it.address)
                }
            } else {
                null
            }
        sinkAdvertisesDts(movieSinkEncodings(outputs, activeRoute))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.w(e, "HDMI sink check failed, the route checks decide DTS")
        true
    }

class MpvPassthroughRoute(
    context: Context,
    private val scope: CoroutineScope,
    initialCodecs: String,
    private val onCodecsChanged: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(AudioManager::class.java)
    private var codecs = initialCodecs
    private var pending: Job? = null

    private val callback =
        object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                recheck()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                recheck()
            }
        }

    fun start() {
        manager?.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
    }

    fun stop() {
        pending?.cancel()
        manager?.unregisterAudioDeviceCallback(callback)
    }

    private fun recheck() {
        pending?.cancel()
        pending = scope.launch {
            try {
                delay(ROUTE_SETTLE)
                val now = withContext(Dispatchers.Default) { supportedMpvSpdifCodecs(appContext) }
                if (now != codecs) {
                    codecs = now
                    onCodecsChanged(now)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Couldn't recheck the audio route")
            }
        }
    }

    private companion object {
        val ROUTE_SETTLE = 500.milliseconds
    }
}
