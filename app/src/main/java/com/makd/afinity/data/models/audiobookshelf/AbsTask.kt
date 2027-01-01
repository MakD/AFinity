package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class AbsTask(
    @SerialName("id") val id: String,
    @SerialName("action") val action: String = "",
    @SerialName("data") val data: AbsTaskData? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("titleSubs") val titleSubs: List<String>? = null,
    @SerialName("description") val description: String? = null,
    @SerialName("descriptionKey") val descriptionKey: String? = null,
    @SerialName("error") val error: String? = null,
    @SerialName("isFailed") val isFailed: Boolean = false,
    @SerialName("isFinished") val isFinished: Boolean = false,
    @SerialName("startedAt") val startedAt: Long? = null,
    @SerialName("finishedAt") val finishedAt: Long? = null,
    @Transient val progress: Int? = null,
) {
    val isCancelled: Boolean
        get() = isFinished && descriptionKey == CANCELLED_KEY

    val cancellableLibraryId: String?
        get() =
            data?.libraryId?.takeIf {
                !isFinished && (action == ACTION_LIBRARY_SCAN || action == ACTION_LIBRARY_MATCH)
            }

    val usesItemFiles: Boolean
        get() = !isFinished && (action == ACTION_ENCODE_M4B || action == ACTION_EMBED_METADATA)

    fun isReplacedBy(newer: AbsTask): Boolean {
        if (action != newer.action) return false
        val newerItemId = newer.data?.libraryItemId
        val newerLibraryId = newer.data?.libraryId
        return when {
            newerItemId != null -> data?.libraryItemId == newerItemId
            newerLibraryId != null -> data?.libraryId == newerLibraryId
            else -> false
        }
    }

    companion object {
        private const val CANCELLED_KEY = "MessageTaskCanceledByUser"

        const val ACTION_LIBRARY_SCAN = "library-scan"
        const val ACTION_LIBRARY_MATCH = "library-match-all"
        const val ACTION_WATCHER_SCAN = "watcher-scan"
        const val ACTION_EPISODE_DOWNLOAD = "download-podcast-episode"
        const val ACTION_OPML_IMPORT = "opml-import"
        const val ACTION_OPML_FEED = "opml-import-feed"
        const val ACTION_EMBED_METADATA = "embed-metadata"
        const val ACTION_ENCODE_M4B = "encode-m4b"
    }
}

@Serializable
data class AbsTaskData(
    @SerialName("libraryId") val libraryId: String? = null,
    @SerialName("libraryName") val libraryName: String? = null,
    @SerialName("libraryItemId") val libraryItemId: String? = null,
    @SerialName("scanResults") val scanResults: AbsScanResults? = null,
    @SerialName("encodeOptions") val encodeOptions: AbsTaskEncodeOptions? = null,
)

@Serializable
data class AbsTaskEncodeOptions(
    @SerialName("codec") val codec: String? = null,
    @SerialName("bitrate") val bitrate: String? = null,
    @SerialName("channels") val channels: String? = null,
)

@Serializable
data class AbsScanResults(
    @SerialName("added") val added: Int = 0,
    @SerialName("updated") val updated: Int = 0,
    @SerialName("missing") val missing: Int = 0,
)

@Serializable
data class AbsQueuedTasksResponse(
    @SerialName("queuedTaskData") val queued: AbsQueuedTasks = AbsQueuedTasks(),
)

@Serializable
data class AbsQueuedTasks(
    @SerialName("embedMetadata") val embeds: List<AbsTaskData> = emptyList(),
)

@Serializable
data class AbsTasksResponse(@SerialName("tasks") val tasks: List<AbsTask> = emptyList())
