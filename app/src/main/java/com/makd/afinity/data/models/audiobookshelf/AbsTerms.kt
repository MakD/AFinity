package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class AbsTermKind {
    TAG,
    GENRE,
}

data class AbsTermChange(val kind: AbsTermKind, val name: String, val newName: String?)

data class AbsTagAccessImpact(val mayLose: List<String>, val mayGain: List<String>) {
    val isEmpty: Boolean
        get() = mayLose.isEmpty() && mayGain.isEmpty()
}

fun List<AbsUser>.tagAccessImpact(name: String, newName: String?): AbsTagAccessImpact {
    val (mayGain, mayLose) =
        filter { it.permissions.accessAllTags != true }
            .filter { user ->
                val picksOld = name in user.itemTagsSelected
                val picksNew = newName != null && newName in user.itemTagsSelected
                picksOld != picksNew
            }
            .sortedBy { it.username.lowercase() }
            .partition { user ->
                val hidesPicked = user.permissions.selectedTagsNotAccessible == true
                (name in user.itemTagsSelected) == hidesPicked
            }
    return AbsTagAccessImpact(
        mayLose = mayLose.map { it.username },
        mayGain = mayGain.map { it.username },
    )
}

@Serializable
data class AbsGenresResponse(@SerialName("genres") val genres: List<String> = emptyList())

@Serializable
data class AbsRenameTagRequest(
    @SerialName("tag") val tag: String,
    @SerialName("newTag") val newTag: String,
)

@Serializable
data class AbsRenameGenreRequest(
    @SerialName("genre") val genre: String,
    @SerialName("newGenre") val newGenre: String,
)

@Serializable
data class AbsTermChangeResponse(@SerialName("numItemsUpdated") val numItemsUpdated: Int = 0)
