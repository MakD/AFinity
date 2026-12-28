package com.makd.afinity.tvhome

import android.graphics.Bitmap
import android.media.session.MediaController
import android.os.SystemClock
import androidx.compose.runtime.Immutable

@Immutable
data class OtherAppMusic(
    val packageName: String,
    val title: String,
    val artist: String?,
    val appName: String?,
    val cover: Bitmap?,
    val coverUrl: String?,
    val appIcon: Bitmap?,
    val isPlaying: Boolean,
    val hasLength: Boolean,
    val canSkipToNext: Boolean,
    val canSkipToPrevious: Boolean,
)

data class OtherAppPosition(
    val positionMillis: Long,
    val lengthMillis: Long,
    val measuredAtMillis: Long,
    val speed: Float,
    val isPlaying: Boolean,
) {
    fun progress(nowMillis: Long = SystemClock.elapsedRealtime()): Float {
        if (lengthMillis <= 0L) return 0f
        val playedSince = if (isPlaying) (nowMillis - measuredAtMillis) * speed else 0f
        return ((positionMillis + playedSince) / lengthMillis).coerceIn(0f, 1f)
    }
}

class OtherAppPlayback(
    val music: OtherAppMusic,
    val position: OtherAppPosition,
    val controller: MediaController,
)
