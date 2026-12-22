package com.makd.afinity.data.updater

import com.makd.afinity.data.updater.models.GitHubAsset
import java.security.MessageDigest

private const val MAX_PROFILE_BYTES = 2L * 1024 * 1024
private const val DIGEST_PREFIX = "sha256:"

internal fun findProfileAsset(assets: List<GitHubAsset>, apkName: String): GitHubAsset? {
    val profileName = apkName.removeSuffix(".apk") + ".dm"
    return assets.firstOrNull {
        it.name == profileName && it.size in 1..MAX_PROFILE_BYTES && it.digest != null
    }
}

internal fun isAuthentic(bytes: ByteArray, asset: GitHubAsset): Boolean {
    val expected = asset.digest?.takeIf { it.startsWith(DIGEST_PREFIX) } ?: return false
    val actual =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    return bytes.size.toLong() == asset.size &&
        actual.equals(expected.removePrefix(DIGEST_PREFIX), ignoreCase = true)
}
