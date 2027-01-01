package com.makd.afinity.ui.admin.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

val AdminCardShape = RoundedCornerShape(16.dp)

private val GroupCorner = 24.dp

fun adminGroupShape(isFirst: Boolean, isLast: Boolean): RoundedCornerShape {
    val top = if (isFirst) GroupCorner else 0.dp
    val bottom = if (isLast) GroupCorner else 0.dp
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomStart = bottom,
        bottomEnd = bottom,
    )
}
