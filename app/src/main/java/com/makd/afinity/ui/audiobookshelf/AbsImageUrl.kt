package com.makd.afinity.ui.audiobookshelf

import com.makd.afinity.data.image.ImageRef

internal fun String.withAbsWidth(px: Int): String {
    if (!startsWith("http") && !ImageRef.isRef(this)) return this
    val sep = if ('?' in this) "&" else "?"
    return "${this}${sep}width=$px"
}
