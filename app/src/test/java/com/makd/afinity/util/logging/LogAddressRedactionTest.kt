package com.makd.afinity.util.logging

import org.junit.Assert.assertEquals
import org.junit.Test

class LogAddressRedactionTest {

    private val known =
        listOf(
            "https://media.example.org",
            "http://192.168.50.4:8096",
            "http://nas:8096",
            "requests.example.org",
            "secrettoken",
        )

    private fun scrub(line: String) = LogExporter.scrub(line, known)

    @Test
    fun hidesHostAndAddressesInConnectionFailures() {
        assertEquals(
            "failed to connect to [REDACTED]/[REDACTED] (port 443) from " +
                "/[REDACTED] (port 41822) after 6000ms",
            scrub(
                "failed to connect to media.example.org/203.0.113.9 (port 443) from " +
                    "/10.21.7.33 (port 41822) after 6000ms",
            ),
        )
    }

    @Test
    fun hidesIpv6Endpoints() {
        assertEquals(
            "failed to connect to [REDACTED]/[REDACTED] (port 443) from /[REDACTED] (port 5)",
            scrub(
                "failed to connect to media.example.org/2001:db8::9 (port 443) from " +
                    "/fe80::1%wlan0 (port 5)",
            ),
        )
        assertEquals(
            "Failed to connect to /[REDACTED]:443",
            scrub("Failed to connect to /[2001:db8:0:0:0:0:0:9]:443"),
        )
    }

    @Test
    fun hidesLocalAddressWithoutScheme() {
        assertEquals(
            "Failed to connect to /[REDACTED]:8096",
            scrub("Failed to connect to /192.168.50.4:8096"),
        )
        assertEquals("host [REDACTED], other", scrub("host 192.168.50.4, other"))
    }

    @Test
    fun hidesNamesThatCannotBeResolved() {
        assertEquals(
            "Unable to resolve host \"[REDACTED]\": No address associated with hostname",
            scrub(
                "Unable to resolve host \"Media.Example.org\": " +
                    "No address associated with hostname",
            ),
        )
        assertEquals(
            "Unable to resolve host \"[REDACTED]\"",
            scrub("Unable to resolve host \"requests.example.org\""),
        )
    }

    @Test
    fun hidesShortNamesOnlyWhereTheyAreAddresses() {
        assertEquals(
            "Unable to resolve host \"[REDACTED]\" while reading nas settings",
            scrub("Unable to resolve host \"nas\" while reading nas settings"),
        )
        assertEquals("GET http://[REDACTED]/Items", scrub("GET http://nas/Items"))
    }

    @Test
    fun hidesUnknownAddressesInUrls() {
        assertEquals(
            "GET http://[REDACTED]:32400/web",
            scrub("GET http://172.16.4.2:32400/web"),
        )
    }

    @Test
    fun keepsVersionsTimesAndPlainText() {
        val line =
            "17:38:27.664 Jellyfin/10.11.0.0 Chrome/131.0.0.0 okhttp/5.1.0 app 0.12.9.1 " +
                "at com.example.media.Player(Player.kt:12)"
        assertEquals(line, scrub(line))
    }

    @Test
    fun keepsOtherAddressesThatOnlyShareAPrefix() {
        assertEquals("host 192.168.50.41", scrub("host 192.168.50.41"))
        assertEquals("secret [REDACTED]", scrub("secret secrettoken"))
    }
}
