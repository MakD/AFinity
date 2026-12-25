package com.makd.afinity.ui.lockdown

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LockdownTimeLeftTest {
    @Test
    fun splitsTheTimeLeftIntoUnits() {
        assertEquals(
            LockdownTimeLeft(days = 6, hours = 15, minutes = 32, seconds = 47),
            lockdownTimeLeft(Instant.parse("2026-12-25T08:27:13Z"), ZoneOffset.UTC),
        )
    }

    @Test
    fun countsToMidnightInTheDeviceTimeZone() {
        assertEquals(
            LockdownTimeLeft(days = 0, hours = 0, minutes = 0, seconds = 1),
            lockdownTimeLeft(Instant.parse("2026-12-31T18:29:59Z"), ZoneId.of("Asia/Kolkata")),
        )
    }

    @Test
    fun endsAtMidnightAndStaysEnded() {
        assertNull(lockdownTimeLeft(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC))
        assertNull(lockdownTimeLeft(Instant.parse("2027-06-01T00:00:00Z"), ZoneOffset.UTC))
    }
}
