package com.makd.afinity.ui.admin.abs

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.ui.admin.tasks.formatTaskProgress

@Composable
fun absTaskTitle(task: AbsTask): String {
    val libraryName = task.data?.libraryName ?: task.titleSubs?.firstOrNull()
    return when (task.action) {
        AbsTask.ACTION_LIBRARY_SCAN ->
            libraryName?.let { stringResource(R.string.abs_task_scan_fmt, it) }
        AbsTask.ACTION_LIBRARY_MATCH ->
            libraryName?.let { stringResource(R.string.abs_task_match_fmt, it) }
        AbsTask.ACTION_WATCHER_SCAN ->
            libraryName?.let { stringResource(R.string.abs_task_watcher_fmt, it) }
        AbsTask.ACTION_EPISODE_DOWNLOAD -> stringResource(R.string.abs_task_episode_download)
        AbsTask.ACTION_OPML_IMPORT -> stringResource(R.string.abs_task_opml_import)
        AbsTask.ACTION_OPML_FEED -> stringResource(R.string.abs_task_opml_feed)
        AbsTask.ACTION_EMBED_METADATA -> stringResource(R.string.abs_task_embed_metadata)
        AbsTask.ACTION_ENCODE_M4B -> stringResource(R.string.abs_task_encode_m4b)
        else -> null
    } ?: task.title?.takeIf { it.isNotBlank() } ?: task.action
}

@Composable
internal fun absTaskStatus(task: AbsTask, isStopping: Boolean): String =
    when {
        !task.isFinished && isStopping -> stringResource(R.string.task_stopping)
        !task.isFinished ->
            task.progress?.let { formatTaskProgress(it.toDouble()) }
                ?: stringResource(R.string.category_running)
        task.isFailed ->
            task.error?.takeIf { it.isNotBlank() } ?: stringResource(R.string.task_status_failed)
        task.isCancelled ->
            (listOf(stringResource(R.string.task_status_cancelled)) + scanChanges(task))
                .joinToString(" · ")
        task.data?.scanResults != null ->
            scanChanges(task).joinToString(" · ").ifEmpty {
                stringResource(R.string.abs_task_no_changes)
            }
        else -> stringResource(R.string.task_status_completed)
    }

@Composable
private fun scanChanges(task: AbsTask): List<String> {
    val results = task.data?.scanResults ?: return emptyList()
    return listOf(
            R.string.abs_task_added_fmt to results.added,
            R.string.abs_task_updated_fmt to results.updated,
            R.string.abs_task_missing_fmt to results.missing,
        )
        .filter { (_, count) -> count > 0 }
        .map { (labelRes, count) -> stringResource(labelRes, count) }
}

@DrawableRes
internal fun absTaskIconRes(task: AbsTask): Int =
    when (task.action) {
        AbsTask.ACTION_LIBRARY_SCAN,
        AbsTask.ACTION_WATCHER_SCAN -> R.drawable.ic_refresh
        AbsTask.ACTION_LIBRARY_MATCH -> R.drawable.ic_search
        AbsTask.ACTION_EPISODE_DOWNLOAD -> R.drawable.ic_download_arrow
        AbsTask.ACTION_OPML_IMPORT,
        AbsTask.ACTION_OPML_FEED -> R.drawable.ic_apple_podcast
        AbsTask.ACTION_EMBED_METADATA -> R.drawable.ic_edit
        AbsTask.ACTION_ENCODE_M4B -> R.drawable.ic_book_audio
        else -> R.drawable.ic_schedule
    }
