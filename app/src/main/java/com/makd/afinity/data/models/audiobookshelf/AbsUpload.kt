package com.makd.afinity.data.models.audiobookshelf

import java.text.Normalizer

private const val MAX_NAME_BYTES = 255
private const val BYTES_PER_CHAR = 2
private const val COLON_REPLACEMENT = " - "
private val NOT_ALLOWED_IN_NAME = Regex("[/?<>\\\\:*|\"\\u0000-\\u001f\\u0080-\\u009f]")
private val ONLY_DOTS = Regex("\\.+")
private val RESERVED_NAME =
    Regex("(con|prn|aux|nul|com[0-9]|lpt[0-9])(\\..*)?", RegexOption.IGNORE_CASE)
private val WHITESPACE_RUN =
    Regex("[\\s\\u00a0\\u1680\\u2000-\\u200a\\u2028\\u2029\\u202f\\u205f\\u3000\\ufeff]+")

private val AUDIO_ENDINGS =
    setOf(
        "m4b",
        "mp3",
        "m4a",
        "flac",
        "opus",
        "ogg",
        "oga",
        "mp4",
        "aac",
        "wma",
        "aiff",
        "aif",
        "wav",
        "webm",
        "webma",
        "mka",
        "awb",
        "caf",
        "mpeg",
        "mpg",
    )
private val EBOOK_ENDINGS = setOf("epub", "pdf", "mobi", "azw3", "cbr", "cbz")
private val EXTRA_ENDINGS =
    setOf("png", "jpg", "jpeg", "webp", "nfo", "txt", "opf", "abs", "xml", "json")

fun String.toServerFileName(): String {
    val cleaned =
        Normalizer.normalize(this, Normalizer.Form.NFC)
            .replaceFirst(":", COLON_REPLACEMENT)
            .replace(NOT_ALLOWED_IN_NAME, "")
            .let { if (ONLY_DOTS.matches(it)) "" else it }
            .let { if (RESERVED_NAME.matches(it)) "" else it }
            .trimEnd('.', ' ')
            .replace(WHITESPACE_RUN, " ")
    if (cleaned.length * BYTES_PER_CHAR <= MAX_NAME_BYTES) return cleaned
    val dot = cleaned.lastIndexOf('.')
    val ending = if (dot > 0) cleaned.substring(dot) else ""
    val roomForName =
        ((MAX_NAME_BYTES - ending.length * BYTES_PER_CHAR) / BYTES_PER_CHAR).coerceAtLeast(0)
    val shortened = cleaned.removeSuffix(ending).take(roomForName)
    val wholeCharacters =
        if (shortened.lastOrNull()?.isHighSurrogate() == true) shortened.dropLast(1) else shortened
    return wholeCharacters.trim() + ending
}

data class AbsUploadFile(
    val address: String,
    val name: String,
    val relativePath: String,
    val sizeBytes: Long?,
) {
    val folder: String
        get() = relativePath.substringBeforeLast('/', missingDelimiterValue = "")

    val isAudio: Boolean
        get() = ending in AUDIO_ENDINGS

    val isEbook: Boolean
        get() = ending in EBOOK_ENDINGS

    val isSupported: Boolean
        get() = isAudio || isEbook || ending in EXTRA_ENDINGS

    val nameWithoutEnding: String
        get() {
            val dot = name.lastIndexOf('.')
            return if (dot > 0) name.substring(0, dot) else name
        }

    private val ending: String
        get() {
            val dot = name.lastIndexOf('.')
            return if (dot > 0) name.substring(dot + 1).lowercase() else ""
        }
}

data class AbsUploadItem(
    val title: String,
    val author: String = "",
    val series: String = "",
    val files: List<AbsUploadFile>,
) {
    val sizeBytes: Long
        get() = files.sumOf { it.sizeBytes ?: 0L }

    fun directory(isPodcast: Boolean): String {
        val name = title.toServerFileName()
        if (name.isEmpty()) return ""
        val parents = if (isPodcast) emptyList() else listOf(author, series)
        return (parents.map { it.toServerFileName() } + name)
            .filter { it.isNotEmpty() }
            .joinToString("/")
    }
}

data class AbsUploadSelection(val items: List<AbsUploadItem>, val ignored: List<AbsUploadFile>)

fun groupUploadFiles(files: List<AbsUploadFile>, isPodcast: Boolean): AbsUploadSelection {
    val (supported, unsupported) = files.partition { it.isSupported }
    val (main, others) = supported.partition { it.isAudio || (it.isEbook && !isPodcast) }
    val mainByFolder = main.groupBy { it.folder }
    val loose = mainByFolder[""]
    if (loose != null && others.isEmpty() && !isPodcast && loose.all { it.isAudio }) {
        return AbsUploadSelection(
            items = loose.map { listOf(it).toUploadItem(emptyList(), isPodcast) },
            ignored = unsupported + main.filter { it.folder.isNotEmpty() },
        )
    }
    val othersByFolder = others.groupBy { file ->
        mainByFolder.keys.firstOrNull { file.folder.startsWith(it) }
    }
    return AbsUploadSelection(
        items =
            mainByFolder.map { (folder, mainFiles) ->
                mainFiles.toUploadItem(othersByFolder[folder].orEmpty(), isPodcast)
            },
        ignored = unsupported + othersByFolder[null].orEmpty(),
    )
}

private fun List<AbsUploadFile>.toUploadItem(
    others: List<AbsUploadFile>,
    isPodcast: Boolean,
): AbsUploadItem {
    val folders = first().folder.split('/').filter { it.isNotEmpty() && it != "." }
    val files = this + others
    return when {
        folders.isEmpty() -> AbsUploadItem(title = first().nameWithoutEnding, files = files)
        isPodcast -> AbsUploadItem(title = folders.getOrElse(1) { folders.first() }, files = files)
        else -> {
            val parents = folders.dropLast(1)
            val hasSeries = parents.size > 1
            AbsUploadItem(
                title = folders.last(),
                author = (if (hasSeries) parents.dropLast(1) else parents).lastOrNull().orEmpty(),
                series = if (hasSeries) parents.last() else "",
                files = files,
            )
        }
    }
}
