package com.makd.afinity.data.models.jellyseerr

data class RequestCounts(
    val total: Int,
    val pending: Int,
    val approved: Int,
    val completed: Int,
    val failed: Int,
) {
    val declined: Int
        get() = (total - pending - approved - completed - failed).coerceAtLeast(0)
}
