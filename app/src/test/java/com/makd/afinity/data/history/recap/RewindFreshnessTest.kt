package com.makd.afinity.data.history.recap

import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RewindFreshnessTest {

    private fun at(text: String) =
        LocalDateTime.parse(text).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun outdated(savedAt: String, now: String) =
        isRewindCopyOutdated(2026, at(savedAt), at(now), ZoneOffset.UTC)

    @Test
    fun copyIsKeptForADay() {
        assertFalse(outdated(savedAt = "2026-12-10T10:00:00", now = "2026-12-11T09:00:00"))
        assertTrue(outdated(savedAt = "2026-12-10T10:00:00", now = "2026-12-11T11:00:00"))
    }

    @Test
    fun copyFromBeforeNewYearIsRefreshedAfterIt() {
        assertTrue(outdated(savedAt = "2026-12-31T22:00:00", now = "2027-01-01T01:00:00"))
    }

    @Test
    fun januaryCopyStillRefreshesDaily() {
        assertFalse(outdated(savedAt = "2027-01-05T10:00:00", now = "2027-01-05T20:00:00"))
        assertTrue(outdated(savedAt = "2027-01-05T10:00:00", now = "2027-03-01T10:00:00"))
    }

    @Test
    fun copySavedAfterJanuaryIsFinal() {
        assertFalse(outdated(savedAt = "2027-02-01T00:00:00", now = "2028-06-01T00:00:00"))
    }
}
