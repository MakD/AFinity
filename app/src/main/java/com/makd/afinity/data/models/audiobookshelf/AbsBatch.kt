package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

const val ABS_MAX_EDITED_ITEMS = 200

@Serializable data class AbsItemIdsRequest(@SerialName("libraryItemIds") val itemIds: List<String>)

@Serializable
data class AbsItemsResponse(
    @SerialName("libraryItems") val items: List<ItemResponse> = emptyList(),
)

@Serializable
data class AbsBatchMatchOptions(
    @SerialName("provider") val provider: String?,
    @SerialName("overrideCover") val replacesCovers: Boolean,
    @SerialName("overrideDetails") val replacesDetails: Boolean,
)

@Serializable
data class AbsBatchMatchRequest(
    @SerialName("libraryItemIds") val itemIds: List<String>,
    @SerialName("options") val options: AbsBatchMatchOptions,
)

@Serializable data class AbsBatchUpdateResponse(@SerialName("updates") val updates: Int = 0)

@Serializable
data class AbsBatchMatchResult(
    @SerialName("success") val success: Boolean = false,
    @SerialName("updates") val updates: Int = 0,
    @SerialName("unmatched") val unmatched: Int = 0,
)

val ABS_BOOK_BATCH_FIELDS =
    listOf(
        AbsDetailField.AUTHORS,
        AbsDetailField.NARRATORS,
        AbsDetailField.SERIES,
        AbsDetailField.GENRES,
        AbsDetailField.TAGS,
        AbsDetailField.SUBTITLE,
        AbsDetailField.YEAR,
        AbsDetailField.PUBLISHER,
        AbsDetailField.LANGUAGE,
        AbsDetailField.EXPLICIT,
        AbsDetailField.ABRIDGED,
    )

val ABS_PODCAST_BATCH_FIELDS =
    listOf(
        AbsDetailField.GENRES,
        AbsDetailField.TAGS,
        AbsDetailField.PODCAST_AUTHOR,
        AbsDetailField.LANGUAGE,
        AbsDetailField.EXPLICIT,
    )

val AbsDetailField.canBeAddedTo: Boolean
    get() =
        when (this) {
            AbsDetailField.AUTHORS,
            AbsDetailField.NARRATORS,
            AbsDetailField.SERIES,
            AbsDetailField.GENRES,
            AbsDetailField.TAGS -> true
            else -> false
        }

fun AbsItemDetails.withBatchEdit(
    edit: AbsItemDetails,
    fields: Collection<AbsDetailField>,
    addsToExisting: Boolean,
): AbsItemDetails {
    if (!addsToExisting) return withFieldsFrom(edit, fields)
    val merged =
        fields
            .filter { it.canBeAddedTo }
            .fold(edit) { details, field ->
                val names = edit.names(field)
                when {
                    names != null -> {
                        details.withNames(field, names(field).orEmpty().plusMissing(names) { it })
                    }
                    field == AbsDetailField.SERIES -> {
                        details.copy(series = series.plusMissing(edit.series) { it.name })
                    }
                    else -> details
                }
            }
    return withFieldsFrom(merged, fields)
}

fun batchUpdateRequest(
    originals: List<AbsEditableItem>,
    edit: AbsItemDetails,
    fields: Collection<AbsDetailField>,
    addsToExisting: Boolean,
): JsonArray =
    JsonArray(
        originals.mapNotNull { item ->
            val changes =
                item.details
                    .withBatchEdit(edit, fields, addsToExisting)
                    .changesFrom(item.details, newDescription = null)
            if (changes.isEmpty()) null else changes.toBatchEntry(item.id)
        },
    )

private fun JsonObject.toBatchEntry(itemId: String): JsonObject = buildJsonObject {
    put("id", itemId)
    put("mediaPayload", this@toBatchEntry)
}

private fun <T> List<T>.plusMissing(others: List<T>, name: (T) -> String): List<T> {
    val known = mapTo(HashSet()) { name(it).trim().lowercase() }
    return this + others.filter { known.add(name(it).trim().lowercase()) }
}
