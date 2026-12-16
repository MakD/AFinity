package com.makd.afinity.player.dovi

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.TrackOutput
import java.io.ByteArrayOutputStream
import timber.log.Timber

@UnstableApi
class DolbyVisionStripTrackOutput(delegate: TrackOutput) :
    BufferedTransformingTrackOutput(delegate, INITIAL_BUFFER_SIZE) {

    private var active = false
    private var outputBuffer = ByteArray(INITIAL_BUFFER_SIZE)
    private var outputLength = 0
    private var outputIsStripped = false
    private var loggedFailure = false

    override val transformEnabled: Boolean
        get() = active

    override val transformedBuffer: ByteArray
        get() = if (outputIsStripped) outputBuffer else inputBuffer

    override fun format(format: Format) {
        if (!isProfile7(format.codecs)) {
            delegate.format(format)
            return
        }
        if (!active) {
            active = true
            Timber.i("Dolby Vision %s: playing the HDR10 base layer", format.codecs)
        }
        delegate.format(
            format
                .buildUpon()
                .setSampleMimeType(MimeTypes.VIDEO_H265)
                .setCodecs(null)
                .setInitializationData(stripInitializationData(format.initializationData))
                .build(),
        )
    }

    override fun transformSample(inputLength: Int, flags: Int): Int {
        if ((flags and C.BUFFER_FLAG_ENCRYPTED) != 0) {
            outputIsStripped = false
            return if (inputLength == 0) -1 else inputLength
        }
        return try {
            outputIsStripped = true
            if (stripSample(flags, inputLength) && outputLength > 0) outputLength else -1
        } catch (e: RuntimeException) {
            if (!loggedFailure) {
                loggedFailure = true
                Timber.w(e, "Dolby Vision strip failed, passing the sample through")
            }
            outputIsStripped = false
            if (inputLength == 0) -1 else inputLength
        }
    }

    private fun stripSample(flags: Int, length: Int): Boolean {
        if ((flags and C.BUFFER_FLAG_HAS_SUPPLEMENTAL_DATA) == 0) {
            stripNalUnits(0, length)
            return true
        }
        if (length < 4) return false
        val mainLength = readInt(inputBuffer, 0)
        if (mainLength < 0 || mainLength > length - 4) return false
        val supplementalLength = length - 4 - mainLength

        stripNalUnits(4, mainLength)
        val strippedMainLength = outputLength
        if (strippedMainLength == 0) return true

        ensureOutputCapacity(4 + strippedMainLength + supplementalLength)
        System.arraycopy(outputBuffer, 0, outputBuffer, 4, strippedMainLength)
        writeInt(outputBuffer, 0, strippedMainLength)
        System.arraycopy(
            inputBuffer,
            4 + mainLength,
            outputBuffer,
            4 + strippedMainLength,
            supplementalLength,
        )
        outputLength = 4 + strippedMainLength + supplementalLength
        return true
    }

    private fun stripNalUnits(offset: Int, length: Int) {
        outputLength = 0
        val end = offset + length
        if (!startsWithStartCode(inputBuffer, offset, end)) {
            ensureOutputCapacity(length)
            System.arraycopy(inputBuffer, offset, outputBuffer, 0, length)
            outputLength = length
            return
        }
        forEachNalUnit(inputBuffer, offset, end) { nalStart, nalEnd ->
            if (isKept(inputBuffer, nalStart, nalEnd)) {
                val nalLength = nalEnd - nalStart
                ensureOutputCapacity(outputLength + START_CODE.size + nalLength)
                System.arraycopy(START_CODE, 0, outputBuffer, outputLength, START_CODE.size)
                outputLength += START_CODE.size
                System.arraycopy(inputBuffer, nalStart, outputBuffer, outputLength, nalLength)
                outputLength += nalLength
            }
        }
    }

    private fun stripInitializationData(initializationData: List<ByteArray>): List<ByteArray> =
        initializationData.mapNotNull { data ->
            if (!startsWithStartCode(data, 0, data.size)) return@mapNotNull null
            val stripped = ByteArrayOutputStream(data.size)
            forEachNalUnit(data, 0, data.size) { nalStart, nalEnd ->
                if (isKept(data, nalStart, nalEnd)) {
                    stripped.write(START_CODE)
                    stripped.write(data, nalStart, nalEnd - nalStart)
                }
            }
            stripped.toByteArray().takeIf { it.isNotEmpty() }
        }

    private inline fun forEachNalUnit(
        data: ByteArray,
        start: Int,
        end: Int,
        action: (nalStart: Int, nalEnd: Int) -> Unit,
    ) {
        var startCode = findStartCode(data, start, end)
        while (startCode >= 0) {
            val nalStart = startCode + 3
            val next = findStartCode(data, nalStart, end)
            val nalEnd =
                when {
                    next < 0 -> end
                    next > nalStart && data[next - 1] == ZERO -> next - 1
                    else -> next
                }
            if (nalEnd > nalStart) action(nalStart, nalEnd)
            startCode = next
        }
    }

    private fun findStartCode(data: ByteArray, from: Int, end: Int): Int {
        var i = from
        while (i + 2 < end) {
            if (data[i] == ZERO && data[i + 1] == ZERO && data[i + 2] == ONE) return i
            i++
        }
        return -1
    }

    private fun startsWithStartCode(data: ByteArray, start: Int, end: Int): Boolean {
        if (end - start < 3 || data[start] != ZERO || data[start + 1] != ZERO) return false
        if (data[start + 2] == ONE) return true
        return end - start >= 4 && data[start + 2] == ZERO && data[start + 3] == ONE
    }

    private fun isKept(data: ByteArray, nalStart: Int, nalEnd: Int): Boolean {
        if (nalEnd - nalStart < 2) return true
        val nalType = (data[nalStart].toInt() ushr 1) and 0x3F
        return nalType != NAL_TYPE_RPU && nalType != NAL_TYPE_ENHANCEMENT_LAYER
    }

    private fun ensureOutputCapacity(needed: Int) {
        if (outputBuffer.size < needed) {
            outputBuffer = outputBuffer.copyOf(maxOf(needed, outputBuffer.size * 2))
        }
    }

    private fun readInt(buffer: ByteArray, offset: Int): Int =
        ((buffer[offset].toInt() and 0xFF) shl 24) or
            ((buffer[offset + 1].toInt() and 0xFF) shl 16) or
            ((buffer[offset + 2].toInt() and 0xFF) shl 8) or
            (buffer[offset + 3].toInt() and 0xFF)

    private fun writeInt(buffer: ByteArray, offset: Int, value: Int) {
        buffer[offset] = (value ushr 24).toByte()
        buffer[offset + 1] = (value ushr 16).toByte()
        buffer[offset + 2] = (value ushr 8).toByte()
        buffer[offset + 3] = value.toByte()
    }

    companion object {
        private const val INITIAL_BUFFER_SIZE = 256 * 1024
        private const val NAL_TYPE_RPU = 62
        private const val NAL_TYPE_ENHANCEMENT_LAYER = 63
        private const val ZERO: Byte = 0
        private const val ONE: Byte = 1
        private val START_CODE = byteArrayOf(0, 0, 0, 1)

        private fun isProfile7(codecs: String?): Boolean {
            val normalized = codecs?.lowercase() ?: return false
            return normalized.startsWith("dvhe.07") || normalized.startsWith("dvh1.07")
        }
    }
}
