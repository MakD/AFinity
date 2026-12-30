package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val SCHEDULE_OFF = "false"
private const val DEFAULT_BACKUPS_TO_KEEP = 2
private const val DEFAULT_MAX_BACKUP_SIZE_GB = 1

@Serializable
data class AbsBackup(
    @SerialName("id") val id: String,
    @SerialName("key") val key: String? = null,
    @SerialName("filename") val fileName: String = "",
    @SerialName("fileSize") val sizeBytes: Long? = null,
    @SerialName("createdAt") val createdAt: Long? = null,
    @SerialName("serverVersion") val serverVersion: String? = null,
) {
    val isRestorable: Boolean
        get() = !key.isNullOrEmpty() && !serverVersion.isNullOrEmpty()
}

@Serializable
data class AbsBackupsResponse(
    @SerialName("backups") val backups: List<AbsBackup> = emptyList(),
    @SerialName("backupLocation") val folder: String? = null,
    @SerialName("backupPathEnvSet") val isFolderFixed: Boolean = false,
)

data class AbsBackupSetup(
    val backups: List<AbsBackup>,
    val folder: String,
    val isFolderFixed: Boolean,
    val schedule: String,
    val backupsToKeep: Int,
    val maxSizeGb: Int,
    val timeZone: String?,
)

internal fun AbsBackupsResponse.toSetup(settings: ServerSettings): AbsBackupSetup =
    AbsBackupSetup(
        backups = backups.sortedByDescending { it.createdAt ?: 0L },
        folder = folder.orEmpty(),
        isFolderFixed = isFolderFixed,
        schedule = settings.backupSchedule.orEmpty().takeUnless { it == SCHEDULE_OFF }.orEmpty(),
        backupsToKeep = settings.backupsToKeep ?: DEFAULT_BACKUPS_TO_KEEP,
        maxSizeGb = settings.maxBackupSize ?: DEFAULT_MAX_BACKUP_SIZE_GB,
        timeZone = settings.timeZone,
    )

sealed interface AbsBackupJob {
    data object Creating : AbsBackupJob

    data object Restoring : AbsBackupJob

    data class Uploading(val fileName: String, val percent: Int? = null) : AbsBackupJob

    data class Downloading(val fileName: String, val percent: Int? = null) : AbsBackupJob
}
