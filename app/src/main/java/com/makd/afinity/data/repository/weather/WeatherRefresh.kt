package com.makd.afinity.data.repository.weather

import com.makd.afinity.data.models.weather.WeatherReading
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

private val REFRESH_AFTER = 30.minutes
private val HIDE_AFTER = 3.hours
internal val LONGEST_RETRY = 15.minutes

internal fun WeatherReading.age(nowMillis: Long): Duration =
    (nowMillis - takenAtMillis).milliseconds

internal fun WeatherReading.isRecent(nowMillis: Long): Boolean =
    age(nowMillis).let { !it.isNegative() && it < HIDE_AFTER }

internal fun waitBeforeLoading(
    reading: WeatherReading?,
    failures: Int,
    nowMillis: Long,
): Duration =
    when {
        failures == 1 -> 2.minutes
        failures == 2 -> 5.minutes
        failures > 2 -> LONGEST_RETRY
        reading == null || !reading.isRecent(nowMillis) -> Duration.ZERO
        else -> (REFRESH_AFTER - reading.age(nowMillis)).coerceAtLeast(Duration.ZERO)
    }
