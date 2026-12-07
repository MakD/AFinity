package com.makd.afinity.util

import java.io.File

object SafePath {

    private val UNSAFE_CHARS = Regex("[^A-Za-z0-9._-]")

    fun segment(raw: String): String {
        val cleaned = raw.replace(UNSAFE_CHARS, "_")
        return if (cleaned.isEmpty() || cleaned.all { it == '.' }) {
            "_".repeat(cleaned.length.coerceAtLeast(1))
        } else {
            cleaned
        }
    }

    fun isStrictlyInside(file: File, root: File): Boolean =
        try {
            val rootPath = root.canonicalFile.path
            val filePath = file.canonicalFile.path
            filePath != rootPath && filePath.startsWith(rootPath + File.separator)
        } catch (_: Exception) {
            false
        }
}
