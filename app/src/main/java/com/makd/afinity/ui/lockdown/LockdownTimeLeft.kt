package com.makd.afinity.ui.lockdown

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.makd.afinity.util.DateSkeleton
import com.makd.afinity.util.localizedDateFormatter
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

const val KEEP_ANDROID_OPEN_URL = "https://keepandroidopen.org/"
const val KEEP_ANDROID_OPEN_ADDRESS = "keepandroidopen.org"

private val LOCKDOWN_DATE: LocalDate = LocalDate.of(2027, 1, 1)
private const val MILLIS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L
private const val MINUTES_PER_HOUR = 60L
private const val HOURS_PER_DAY = 24L

@Immutable
data class LockdownTimeLeft(val days: Int, val hours: Int, val minutes: Int, val seconds: Int)

fun lockdownTimeLeft(
    now: Instant = Instant.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): LockdownTimeLeft? {
    val left = Duration.between(now, LOCKDOWN_DATE.atStartOfDay(zone).toInstant())
    if (left.isNegative || left.isZero) return null
    val seconds = left.seconds
    val minutes = seconds / SECONDS_PER_MINUTE
    val hours = minutes / MINUTES_PER_HOUR
    return LockdownTimeLeft(
        days = (hours / HOURS_PER_DAY).toInt(),
        hours = (hours % HOURS_PER_DAY).toInt(),
        minutes = (minutes % MINUTES_PER_HOUR).toInt(),
        seconds = (seconds % SECONDS_PER_MINUTE).toInt(),
    )
}

@Composable
fun rememberLockdownTimeLeft(): State<LockdownTimeLeft?> {
    val lifecycleOwner = LocalLifecycleOwner.current
    return produceState(initialValue = lockdownTimeLeft(), lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            value = lockdownTimeLeft()
            while (value != null) {
                val untilNextSecond =
                    MILLIS_PER_SECOND - System.currentTimeMillis() % MILLIS_PER_SECOND
                delay(untilNextSecond.milliseconds)
                value = lockdownTimeLeft()
            }
        }
    }
}

@Composable
fun lockdownDateText(): String {
    val locale = LocalLocale.current.platformLocale
    return remember(locale) {
        LOCKDOWN_DATE.format(localizedDateFormatter(locale, DateSkeleton.MONTH_DAY_YEAR_LONG))
    }
}
