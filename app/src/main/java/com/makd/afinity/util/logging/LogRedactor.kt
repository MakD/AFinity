package com.makd.afinity.util.logging

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object LogRedactor {

    private const val MASK = "[REDACTED]"

    private val jsonCredentialFields =
        Regex(
            "\"(token|accessToken|refreshToken|access_token|refresh_token|apiKey|api_key|password|pw|newPw|currentPw|currentPassword|sessionSecret)\"\\s*:\\s*\"[^\"]*\"",
            RegexOption.IGNORE_CASE,
        )

    private val queryCredentials =
        Regex(
            "([?&](?:api_key|apikey|key|auth|token|access_token|refresh_token|X-Emby-Token)=)[^&\\s\"]+",
            RegexOption.IGNORE_CASE,
        )

    private val apiKeyPath = Regex("(/Auth/Keys/)[^/?#\\s\"]+", RegexOption.IGNORE_CASE)

    private val bearerHeader = Regex("(Bearer\\s+)[A-Za-z0-9._~+/=-]{8,}", RegexOption.IGNORE_CASE)

    private val cookieValues =
        Regex(
            "((?:connect\\.sid|XSRF-TOKEN|jellyfin_session)=)[^;,\\s\"]+",
            RegexOption.IGNORE_CASE,
        )

    private val jsonWebToken = Regex("eyJ[A-Za-z0-9_-]{6,}\\.[A-Za-z0-9_-]+(?:\\.[A-Za-z0-9_-]+)?")

    private const val IPV4 = "(?:\\d{1,3}\\.){3}\\d{1,3}"

    private const val IPV6 = "[0-9a-fA-F]{0,4}(?::[0-9a-fA-F]{0,4}){2,7}(?:%[A-Za-z0-9_.-]+)?"

    private val connectionEndpoints = Regex("(/)(?:$IPV4|$IPV6|\\[$IPV6\\])(?=:\\d| \\(port )")

    private val urlEndpoints = Regex("(://)(?:$IPV4(?![\\d.])|\\[$IPV6\\])")

    fun redactAddresses(input: String, knownAddresses: Collection<String>): String {
        if (input.isEmpty()) return input
        return knownAddresses
            .mapNotNull(::hostOf)
            .distinct()
            .sortedByDescending { it.length }
            .fold(input) { text, host -> text.replace(hostPattern(host), MASK) }
            .replace(connectionEndpoints) { "${it.groupValues[1]}$MASK" }
            .replace(urlEndpoints) { "${it.groupValues[1]}$MASK" }
    }

    private fun hostOf(address: String): String? {
        val trimmed = address.trim()
        val url =
            when {
                "://" in trimmed -> trimmed
                '.' in trimmed || ':' in trimmed -> "http://$trimmed"
                else -> return null
            }
        return url.toHttpUrlOrNull()?.host
    }

    private fun hostPattern(host: String): Regex {
        val name = Regex.escape(host)
        val isDistinctive = '.' in host || ':' in host
        val pattern =
            if (isDistinctive) "(?<![A-Za-z0-9-])$name(?![A-Za-z0-9-])"
            else "(?<=://|host \"|connect to )$name(?![A-Za-z0-9.-])"
        return Regex(pattern, RegexOption.IGNORE_CASE)
    }

    fun redact(input: String): String {
        if (input.isEmpty()) return input
        return input
            .replace(jsonCredentialFields) { "\"${it.groupValues[1]}\":\"$MASK\"" }
            .replace(queryCredentials) { "${it.groupValues[1]}$MASK" }
            .replace(apiKeyPath) { "${it.groupValues[1]}$MASK" }
            .replace(bearerHeader) { "${it.groupValues[1]}$MASK" }
            .replace(cookieValues) { "${it.groupValues[1]}$MASK" }
            .replace(jsonWebToken, MASK)
    }
}
