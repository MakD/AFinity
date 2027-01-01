package com.makd.afinity.util

internal fun extractHost(url: String): String {
    val authority =
        url.trim()
            .lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringAfterLast("@")
    return if (authority.startsWith("[")) {
        authority.substringAfter("[").substringBefore("]")
    } else {
        authority.substringBefore(":")
    }
}

private val localNameSuffixes = listOf(".local", ".lan", ".home.arpa", ".internal", ".localdomain")

internal fun ipv4Octets(host: String): IntArray? {
    val parts = host.split('.')
    if (parts.size != 4) return null
    val octets = IntArray(4)
    for ((i, part) in parts.withIndex()) {
        if (part.isEmpty() || part.length > 3 || !part.all { it in '0'..'9' }) return null
        octets[i] = part.toInt().takeIf { it <= 255 } ?: return null
    }
    return octets
}

private fun isPrivateIpv4(octets: IntArray): Boolean =
    octets[0] == 127 ||
        octets[0] == 10 ||
        (octets[0] == 169 && octets[1] == 254) ||
        (octets[0] == 192 && octets[1] == 168) ||
        (octets[0] == 172 && octets[1] in 16..31)

fun isLocalAddress(url: String): Boolean {
    val host = extractHost(url).removeSuffix(".")
    return host == "localhost" ||
        localNameSuffixes.any { host.endsWith(it) } ||
        (host.isNotEmpty() && '.' !in host && ':' !in host) ||
        ipv4Octets(host)?.let(::isPrivateIpv4) == true ||
        host == "::1" ||
        host.startsWith("fe80:") ||
        host.startsWith("fc") && host.contains(":") ||
        host.startsWith("fd") && host.contains(":")
}

fun isTailscaleAddress(url: String): Boolean {
    val host = extractHost(url)
    if (host.endsWith(".ts.net")) return true
    if (host.startsWith("fd7a:115c:a1e0")) return true
    val octets = ipv4Octets(host) ?: return false
    return octets[0] == 100 && octets[1] in 64..127
}

fun isHttpsAddress(url: String): Boolean = url.trim().startsWith("https://", ignoreCase = true)

fun preferPublicAddress(addresses: List<String>): String? {
    val public = addresses.filterNot { isLocalAddress(it) || isTailscaleAddress(it) }
    return public.firstOrNull(::isHttpsAddress) ?: public.firstOrNull() ?: addresses.firstOrNull()
}

fun isHttpAddress(url: String): Boolean {
    val trimmed = url.trim()
    val hasScheme =
        trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    return hasScheme && trimmed.substringAfter("://").isNotBlank() && trimmed.none { it == ' ' }
}

fun isInsecurePublicUrl(url: String): Boolean {
    val trimmedUrl = url.trim().lowercase()
    if (trimmedUrl.startsWith("https://")) return false
    if (!trimmedUrl.startsWith("http://")) return false
    return !isLocalAddress(trimmedUrl) && !isTailscaleAddress(trimmedUrl)
}
