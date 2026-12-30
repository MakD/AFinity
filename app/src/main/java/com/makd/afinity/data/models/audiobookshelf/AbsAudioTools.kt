package com.makd.afinity.data.models.audiobookshelf

import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

const val ABS_CODEC_COPY = "copy"
const val ABS_CODEC_AAC = "aac"
const val ABS_CODEC_OPUS = "opus"
const val ABS_DEFAULT_BITRATE = "128k"
const val ABS_DEFAULT_CHANNELS = "2"
private const val BITS_PER_KILOBIT = 1000.0
private const val LEFT_OUT_INDEX = -1
private val PRESET_BITRATES = listOf(32, 64, 128, 192)

val ABS_M4B_CODECS = listOf(ABS_CODEC_COPY, ABS_CODEC_AAC, ABS_CODEC_OPUS)
val ABS_M4B_BITRATES = PRESET_BITRATES.map { "${it}k" }
val ABS_M4B_CHANNELS = listOf("1", "2")

data class AbsTrackFile(val file: AudioFile, val isUsed: Boolean) {
    val ino: String
        get() = file.ino

    val name: String
        get() = file.metadata.filename
}

data class AbsItemAudio(
    val itemId: String,
    val libraryId: String,
    val title: String,
    val files: List<AudioFile>,
    val chapterCount: Int,
) {
    val usedFiles: List<AudioFile>
        get() = files.filter { it.exclude != true }
}

enum class AbsTrackSort {
    CUSTOM,
    CURRENT,
    TRACK_FROM_NAME,
    TRACK_FROM_TAGS,
    DISC_FROM_NAME,
    DISC_FROM_TAGS,
    FILE_NAME,
}

fun List<AudioFile>.toTrackFiles(): List<AbsTrackFile> = map {
    AbsTrackFile(it, isUsed = it.exclude != true)
}
    .sortedByCurrent()

fun List<AbsTrackFile>.availableSorts(): List<AbsTrackSort> =
    AbsTrackSort.entries.filter { sort ->
        when (sort) {
            AbsTrackSort.DISC_FROM_NAME -> any { it.file.discNumFromFilename != null }
            AbsTrackSort.DISC_FROM_TAGS -> any { it.file.discNumFromMeta != null }
            else -> true
        }
    }

fun List<AbsTrackFile>.sortedFor(sort: AbsTrackSort): List<AbsTrackFile> =
    when (sort) {
        AbsTrackSort.CUSTOM -> this
        AbsTrackSort.CURRENT -> sortedByCurrent()
        AbsTrackSort.TRACK_FROM_NAME ->
            sortedByTrack({ it.discNumFromFilename }, { it.trackNumFromFilename })
        AbsTrackSort.TRACK_FROM_TAGS ->
            sortedByTrack({ it.discNumFromMeta }, { it.trackNumFromMeta })
        AbsTrackSort.DISC_FROM_NAME ->
            sortedByNumbers({ it.discNumFromFilename }, { it.trackNumFromFilename })
        AbsTrackSort.DISC_FROM_TAGS ->
            sortedByNumbers({ it.discNumFromMeta }, { it.trackNumFromMeta })
        AbsTrackSort.FILE_NAME -> sortedBy { it.name.lowercase() }
    }

fun List<AbsTrackFile>.hasSameOrder(other: List<AbsTrackFile>): Boolean =
    map { it.ino to it.isUsed } == other.map { it.ino to it.isUsed }

fun List<AbsTrackFile>.toTracksRequest(): JsonObject {
    var position = 0
    return buildJsonObject {
        putJsonArray("orderedFileData") {
            this@toTracksRequest.forEach { track ->
                addJsonObject {
                    put("ino", track.ino)
                    put("exclude", !track.isUsed)
                    put("index", if (track.isUsed) ++position else LEFT_OUT_INDEX)
                    put("filename", track.name)
                }
            }
        }
    }
}

private fun List<AbsTrackFile>.sortedByCurrent(): List<AbsTrackFile> {
    val used = filter { it.isUsed }.sortedWith(compareBy(nullsLast()) { it.file.index }).iterator()
    return map { if (it.isUsed) used.next() else it }
}

private fun List<AbsTrackFile>.sortedByTrack(
    disc: (AudioFile) -> Int?,
    track: (AudioFile) -> Int?,
): List<AbsTrackFile> {
    val discs = mapNotNull { disc(it.file) }.sorted()
    val hasUsableDiscs =
        discs.isNotEmpty() &&
            discs.size == size &&
            discs.zipWithNext().all { (before, after) -> after - before <= 1 }
    return sortedByNumbers({ if (hasUsableDiscs) disc(it) else null }, track)
}

private fun List<AbsTrackFile>.sortedByNumbers(
    first: (AudioFile) -> Int?,
    second: (AudioFile) -> Int?,
): List<AbsTrackFile> =
    sortedWith(
        compareBy<AbsTrackFile, Int?>(nullsLast()) { first(it.file) }
            .thenBy(nullsLast()) { second(it.file) },
    )

data class AbsEncodeOptions(val codec: String, val bitrate: String, val channels: String)

data class AbsCurrentAudio(
    val codec: String,
    val bitrateKbps: Int,
    val channels: Int?,
    val channelLayout: String?,
    val hasSeveralCodecs: Boolean,
) {
    val preset: AbsEncodeOptions
        get() =
            AbsEncodeOptions(
                codec =
                    if (codec == ABS_CODEC_AAC && !hasSeveralCodecs) ABS_CODEC_COPY
                    else ABS_CODEC_AAC,
                bitrate =
                    if (bitrateKbps <= 0) ABS_DEFAULT_BITRATE
                    else
                        "${PRESET_BITRATES.firstOrNull { it >= bitrateKbps } ?: PRESET_BITRATES.last()}k",
                channels = channels?.coerceIn(1, 2)?.toString() ?: ABS_DEFAULT_CHANNELS,
            )
}

fun List<AudioFile>.currentAudio(): AbsCurrentAudio? {
    val first = firstOrNull() ?: return null
    return AbsCurrentAudio(
        codec = first.codec.orEmpty(),
        bitrateKbps =
            (sumOf { (it.bitRate ?: 0).toDouble() } / size / BITS_PER_KILOBIT).roundToInt(),
        channels = mapNotNull { it.channels }.filter { it > 0 }.maxOrNull(),
        channelLayout = first.channelLayout?.ifBlank { null },
        hasSeveralCodecs = any { it.codec != first.codec },
    )
}

fun AbsEncodeOptions.orPreset(preset: AbsEncodeOptions): AbsEncodeOptions =
    AbsEncodeOptions(
        codec = codec.trim().ifEmpty { preset.codec },
        bitrate = bitrate.trim().ifEmpty { preset.bitrate },
        channels = channels.trim().ifEmpty { preset.channels },
    )

data class AbsFileTag(val key: String, val value: String)

fun JsonObject.toFileTags(): List<AbsFileTag> = mapNotNull { (key, value) ->
    val text =
        when (value) {
            is JsonPrimitive -> value.contentOrNull
            is JsonArray ->
                value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.joinToString(", ")
            else -> null
        }
    text?.trim()?.ifEmpty { null }?.let { AbsFileTag(key, it) }
}

data class AbsTrackProgress(val ino: String, val percent: Double)
