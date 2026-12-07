package com.makd.afinity.data.workers

import java.io.File
import java.io.IOException
import java.io.InputStream

internal fun writeAtomically(
    input: InputStream,
    target: File,
    bufferSize: Int = DEFAULT_BUFFER_SIZE,
): Long {
    val temp = File.createTempFile(target.name, ".part", target.parentFile)
    try {
        val written = temp.outputStream().use { output -> input.copyTo(output, bufferSize) }
        if (!temp.renameTo(target)) {
            throw IOException("Could not move ${temp.name} to ${target.name}")
        }
        return written
    } catch (t: Throwable) {
        temp.delete()
        throw t
    }
}
