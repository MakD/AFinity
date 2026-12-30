package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val AUDIO_FILE_TYPE = "audio"
private const val EBOOK_FILE_TYPE = "ebook"
private const val SCAN_UPDATED = "UPDATED"
private const val SCAN_UP_TO_DATE = "UPTODATE"

@Serializable data class AbsItemScanResponse(@SerialName("result") val result: String? = null)

@Serializable
data class AbsPathExistsResponse(
    @SerialName("exists") val exists: Boolean = false,
    @SerialName("libraryItemTitle") val libraryItemTitle: String? = null,
)

enum class AbsItemScanResult {
    UPDATED,
    UP_TO_DATE,
    FAILED,
}

enum class AbsDeleteResult {
    DELETED,
    LEFT_ON_DISK,
}

fun AbsItemScanResponse.toScanResult(): AbsItemScanResult =
    when (result) {
        SCAN_UPDATED -> AbsItemScanResult.UPDATED
        SCAN_UP_TO_DATE -> AbsItemScanResult.UP_TO_DATE
        else -> AbsItemScanResult.FAILED
    }

enum class AbsFileType {
    AUDIO,
    EBOOK,
    IMAGE,
    OTHER,
}

data class AbsItemFile(
    val ino: String,
    val name: String,
    val path: String?,
    val extension: String,
    val sizeBytes: Long,
    val type: AbsFileType,
    val audio: AudioFile? = null,
    val isMainEbook: Boolean = false,
)

data class AbsItemFiles(
    val item: AbsEditableItem,
    val fullPath: String?,
    val audioFiles: List<AbsItemFile>,
    val ebooks: List<AbsItemFile>,
    val otherFiles: List<AbsItemFile>,
    val isAudiobooksOnly: Boolean,
    private val playableInos: Set<String>,
    private val mainEbookIno: String?,
) {
    val hasAudio: Boolean
        get() = playableInos.isNotEmpty()

    fun find(ino: String): AbsItemFile? =
        (audioFiles + ebooks + otherFiles).firstOrNull { it.ino == ino }

    fun isLastMediaFile(file: AbsItemFile): Boolean {
        if (file.ino !in playableInos && file.ino != mainEbookIno) return false
        val audioLeft = playableInos - file.ino
        return audioLeft.isEmpty() && (mainEbookIno == null || mainEbookIno == file.ino)
    }
}

fun ItemResponse.hasEbooks(): Boolean =
    libraryFiles.orEmpty().any { it.fileType == EBOOK_FILE_TYPE }

fun ItemResponse.toItemFiles(isAudiobooksOnly: Boolean): AbsItemFiles? {
    val item = toEditableItem() ?: return null
    val audioByIno = media?.audioFiles.orEmpty().associateBy { it.ino }
    val files =
        libraryFiles.orEmpty().map { file ->
            val type =
                when (file.fileType) {
                    AUDIO_FILE_TYPE -> AbsFileType.AUDIO
                    EBOOK_FILE_TYPE -> AbsFileType.EBOOK
                    IMAGE_FILE_TYPE -> AbsFileType.IMAGE
                    else -> AbsFileType.OTHER
                }
            AbsItemFile(
                ino = file.ino,
                name = file.metadata.relPath?.ifBlank { null } ?: file.metadata.filename,
                path = file.metadata.path,
                extension = file.metadata.ext.orEmpty().removePrefix("."),
                sizeBytes = file.metadata.size ?: 0,
                type = type,
                audio = audioByIno[file.ino],
                isMainEbook = type == AbsFileType.EBOOK && file.isSupplementary != true,
            )
        }
    return AbsItemFiles(
        item = item,
        fullPath = path,
        audioFiles =
            files
                .filter { it.type == AbsFileType.AUDIO }
                .sortedBy { it.audio?.index ?: Int.MAX_VALUE },
        ebooks =
            files.filter { it.type == AbsFileType.EBOOK }.sortedByDescending { it.isMainEbook },
        otherFiles = files.filter { it.type == AbsFileType.IMAGE || it.type == AbsFileType.OTHER },
        isAudiobooksOnly = isAudiobooksOnly,
        playableInos =
            audioByIno.values.filter { it.exclude != true }.mapTo(mutableSetOf()) { it.ino },
        mainEbookIno = media?.ebookFile?.ino,
    )
}
