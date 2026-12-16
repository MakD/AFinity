package com.makd.afinity.player.dovi

import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.TrackOutput
import java.io.EOFException

@UnstableApi
abstract class BufferedTransformingTrackOutput(
    protected val delegate: TrackOutput,
    initialBufferSize: Int,
) : TrackOutput {

    protected var inputBuffer = ByteArray(initialBufferSize)
        private set

    private var inputLength = 0
    private var buffering = false
    private val readBuffer = ByteArray(initialBufferSize)
    private val outputParsable = ParsableByteArray()

    protected abstract val transformEnabled: Boolean
    protected abstract val transformedBuffer: ByteArray

    protected abstract fun transformSample(inputLength: Int, flags: Int): Int

    override fun format(format: Format) = delegate.format(format)

    override fun durationUs(durationUs: Long) = delegate.durationUs(durationUs)

    override fun sampleData(
        input: DataReader,
        length: Int,
        allowEndOfInput: Boolean,
        sampleDataPart: Int,
    ): Int {
        if (!transformEnabled) {
            return delegate.sampleData(input, length, allowEndOfInput, sampleDataPart)
        }
        buffering = true
        val bytesRead = input.read(readBuffer, 0, minOf(length, readBuffer.size))
        if (bytesRead == C.RESULT_END_OF_INPUT) {
            if (!allowEndOfInput) throw EOFException()
            return bytesRead
        }
        ensureInputCapacity(bytesRead)
        System.arraycopy(readBuffer, 0, inputBuffer, inputLength, bytesRead)
        inputLength += bytesRead
        return bytesRead
    }

    override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
        if (!transformEnabled) {
            delegate.sampleData(data, length, sampleDataPart)
            return
        }
        buffering = true
        ensureInputCapacity(length)
        data.readBytes(inputBuffer, inputLength, length)
        inputLength += length
    }

    override fun sampleMetadata(
        timeUs: Long,
        flags: Int,
        size: Int,
        offset: Int,
        cryptoData: TrackOutput.CryptoData?,
    ) {
        if (!transformEnabled || !buffering) {
            delegate.sampleMetadata(timeUs, flags, size, offset, cryptoData)
            return
        }
        if (size < 0 || offset < 0 || size > inputLength - offset) {
            resetBufferedData()
            return
        }

        val sampleEnd = inputLength - offset
        val sampleStart = sampleEnd - size
        if (sampleStart > 0) System.arraycopy(inputBuffer, sampleStart, inputBuffer, 0, size)

        try {
            val transformedLength = transformSample(size, flags)
            if (transformedLength < 0) return
            outputParsable.reset(transformedBuffer, transformedLength)
            delegate.sampleData(
                outputParsable,
                transformedLength,
                TrackOutput.SAMPLE_DATA_PART_MAIN,
            )
            delegate.sampleMetadata(timeUs, flags, transformedLength, 0, cryptoData)
        } finally {
            if (offset > 0) System.arraycopy(inputBuffer, sampleEnd, inputBuffer, 0, offset)
            inputLength = offset
            buffering = offset > 0
        }
    }

    fun resetBufferedData() {
        inputLength = 0
        buffering = false
    }

    private fun ensureInputCapacity(additionalBytes: Int) {
        val needed = inputLength + additionalBytes
        if (inputBuffer.size < needed) {
            inputBuffer = inputBuffer.copyOf(maxOf(needed, inputBuffer.size * 2))
        }
    }
}
