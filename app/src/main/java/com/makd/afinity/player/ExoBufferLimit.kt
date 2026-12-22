package com.makd.afinity.player

import android.app.ActivityManager
import android.content.Context
import com.makd.afinity.ui.utils.isTelevision

internal const val EXO_MAX_BUFFER_MB = 128
private const val SMALL_TV_MAX_BUFFER_MB = 64
private const val SMALL_TV_HEAP_MB = 256

fun Context.exoMaxBufferMb(): Int {
    if (!isTelevision()) return EXO_MAX_BUFFER_MB
    val heapMb = getSystemService(ActivityManager::class.java).largeMemoryClass
    return if (heapMb < SMALL_TV_HEAP_MB) SMALL_TV_MAX_BUFFER_MB else EXO_MAX_BUFFER_MB
}
