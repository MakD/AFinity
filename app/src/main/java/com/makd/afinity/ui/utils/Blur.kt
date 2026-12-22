package com.makd.afinity.ui.utils

import android.os.Build
import androidx.compose.ui.unit.Dp

val blurSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

fun softwareBlurFraction(radius: Dp, imageWidth: Dp): Float? =
    if (blurSupported) null else radius / imageWidth
