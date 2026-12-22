package com.makd.afinity.data.updater

import com.makd.afinity.data.updater.models.GitHubAsset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateProfileTest {
    private val abcDigest =
        "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"

    private fun asset(name: String, size: Long = 3, digest: String? = abcDigest) =
        GitHubAsset(name, "https://example.com/$name", size, "application/octet-stream", digest)

    @Test
    fun `picks the profile with the same name as the apk`() {
        val assets = listOf(asset("a-arm64-v8a.dm"), asset("a-armeabi-v7a.dm"))
        assertEquals("a-armeabi-v7a.dm", findProfileAsset(assets, "a-armeabi-v7a.apk")?.name)
    }

    @Test
    fun `ignores missing, unsigned and oversized profiles`() {
        assertNull(findProfileAsset(listOf(asset("b.dm")), "a.apk"))
        assertNull(findProfileAsset(listOf(asset("a.dm", digest = null)), "a.apk"))
        assertNull(findProfileAsset(listOf(asset("a.dm", size = 9_000_000)), "a.apk"))
    }

    @Test
    fun `accepts only the exact file`() {
        assertTrue(isAuthentic("abc".toByteArray(), asset("a.dm")))
        assertFalse(isAuthentic("abd".toByteArray(), asset("a.dm")))
        assertFalse(isAuthentic("abc".toByteArray(), asset("a.dm", size = 4)))
        assertFalse(isAuthentic("abc".toByteArray(), asset("a.dm", digest = null)))
    }
}
