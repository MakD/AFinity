package com.makd.afinity.data.models.audiobookshelf

const val ABS_PROVIDER_AUDIOBOOK_COVERS = "audiobookcovers"
internal const val IMAGE_FILE_TYPE = "image"

data class AbsImageFile(
    val ino: String,
    val name: String,
    val path: String,
    val sizeBytes: Long,
)

data class AbsCoverQuery(
    val isPodcast: Boolean,
    val provider: String,
    val title: String,
    val author: String,
)

sealed interface AbsCoverSearchEvent {
    val provider: String

    data class Found(override val provider: String, val urls: List<String>) : AbsCoverSearchEvent

    data class ProviderFailed(override val provider: String) : AbsCoverSearchEvent
}

fun coverFileExtension(mimeType: String?): String? =
    when (mimeType) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        else -> null
    }

internal fun List<LibraryFile>.imageFiles(): List<AbsImageFile> = filter {
    it.fileType == IMAGE_FILE_TYPE
}
    .mapNotNull { file ->
        AbsImageFile(
            ino = file.ino,
            name = file.metadata.filename,
            path = file.metadata.path ?: return@mapNotNull null,
            sizeBytes = file.metadata.size ?: 0,
        )
    }

fun AbsEditableItem.originalCoverUrl(imageBase: String): String? =
    if (hasCover && imageBase.isNotEmpty()) {
        "$imageBase/api/items/$id/cover?raw=1&ts=${updatedAt ?: 0}"
    } else {
        null
    }

fun AbsEditableItem.fileUrl(imageBase: String, file: AbsImageFile): String =
    "$imageBase/api/items/$id/file/${file.ino}?ts=${updatedAt ?: 0}"
