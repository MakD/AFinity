package com.makd.afinity.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadStatus
import com.makd.afinity.data.models.download.DownloadStatus

enum class DownloadFace {
    START,
    QUEUED,
    RUNNING,
    PAUSED,
    DONE,
    UNAVAILABLE,
}

val DownloadStatus?.face: DownloadFace
    get() =
        when (this) {
            null,
            DownloadStatus.FAILED,
            DownloadStatus.CANCELLED -> DownloadFace.START
            DownloadStatus.QUEUED -> DownloadFace.QUEUED
            DownloadStatus.DOWNLOADING -> DownloadFace.RUNNING
            DownloadStatus.PAUSED -> DownloadFace.PAUSED
            DownloadStatus.COMPLETED -> DownloadFace.DONE
        }

val AbsDownloadStatus?.face: DownloadFace
    get() =
        when (this) {
            null,
            AbsDownloadStatus.FAILED,
            AbsDownloadStatus.CANCELLED -> DownloadFace.START
            AbsDownloadStatus.QUEUED -> DownloadFace.QUEUED
            AbsDownloadStatus.DOWNLOADING -> DownloadFace.RUNNING
            AbsDownloadStatus.COMPLETED -> DownloadFace.DONE
        }

private val UnderwayFaces = setOf(DownloadFace.QUEUED, DownloadFace.RUNNING, DownloadFace.PAUSED)

@Composable
fun DownloadFaceSwap(
    face: DownloadFace,
    iconSize: Dp,
    doneColor: Color,
    content: @Composable (DownloadFace) -> Unit,
) {
    val pop =
        rememberArrivalPop(
            isUnderway = face in UnderwayFaces,
            hasArrived = face == DownloadFace.DONE,
        )
    IconSwap(
        target = face,
        modifier = pop.ring(doneColor, iconSize),
        popsIn = { it == DownloadFace.DONE },
    ) { shown ->
        Box(modifier = if (shown == DownloadFace.DONE) pop.icon() else Modifier) { content(shown) }
    }
}
