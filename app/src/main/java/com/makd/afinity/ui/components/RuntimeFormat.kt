package com.makd.afinity.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import java.util.Locale
import kotlin.math.roundToInt

private const val TICKS_PER_MINUTE = 600_000_000.0
private const val SECONDS_PER_MINUTE = 60.0
private const val MINUTES_PER_HOUR = 60

fun ticksToTotalMinutes(ticks: Long): Int =
    if (ticks <= 0L) 0 else (ticks / TICKS_PER_MINUTE).roundToInt()

fun secondsToTotalMinutes(seconds: Double): Int =
    if (seconds <= 0.0) 0 else (seconds / SECONDS_PER_MINUTE).roundToInt()

fun formatRuntime(context: Context, totalMinutes: Int): String =
    hoursMinutesText(
        totalMinutes,
        context.getString(R.string.meta_runtime_hours_minutes),
        context.getString(R.string.meta_runtime_minutes),
    )

fun formatRuntimeTicks(context: Context, ticks: Long): String {
    val minutes = ticksToTotalMinutes(ticks)
    return if (ticks > 0L && minutes == 0) context.getString(R.string.meta_runtime_under_minute)
    else formatRuntime(context, minutes)
}

@Composable
fun formatRuntimeMinutes(minutes: Int): String =
    hoursMinutesText(
        minutes,
        stringResource(R.string.meta_runtime_hours_minutes),
        stringResource(R.string.meta_runtime_minutes),
    )

@Composable
fun formatRuntimeTicks(ticks: Long): String =
    runtimeOrUnderMinute(ticks > 0L, ticksToTotalMinutes(ticks))

@Composable
fun formatRuntimeSeconds(seconds: Double): String =
    runtimeOrUnderMinute(seconds > 0.0, secondsToTotalMinutes(seconds))

@Composable
private fun runtimeOrUnderMinute(positive: Boolean, minutes: Int): String =
    if (positive && minutes == 0) stringResource(R.string.meta_runtime_under_minute)
    else formatRuntimeMinutes(minutes)

fun formatTimeLeftSeconds(context: Context, seconds: Double): String {
    val minutes = secondsToTotalMinutes(seconds)
    return if (seconds > 0.0 && minutes == 0) {
        context.getString(R.string.meta_time_remaining_under_minute)
    } else {
        hoursMinutesText(
            minutes,
            context.getString(R.string.meta_time_remaining_hours_minutes),
            context.getString(R.string.meta_time_remaining_minutes),
        )
    }
}

@Composable
fun formatTimeLeftMinutes(minutes: Int): String =
    hoursMinutesText(
        minutes,
        stringResource(R.string.meta_time_remaining_hours_minutes),
        stringResource(R.string.meta_time_remaining_minutes),
    )

@Composable
fun formatTimeLeftTicks(ticks: Long): String =
    timeLeftOrUnderMinute(ticks > 0L, ticksToTotalMinutes(ticks))

@Composable
fun formatTimeLeftSeconds(seconds: Double): String =
    timeLeftOrUnderMinute(seconds > 0.0, secondsToTotalMinutes(seconds))

@Composable
private fun timeLeftOrUnderMinute(positive: Boolean, minutes: Int): String =
    if (positive && minutes == 0) stringResource(R.string.meta_time_remaining_under_minute)
    else formatTimeLeftMinutes(minutes)

private fun hoursMinutesText(
    totalMinutes: Int,
    hoursPattern: String,
    minutesPattern: String,
): String {
    val minutes = totalMinutes.coerceAtLeast(0)
    val hours = minutes / MINUTES_PER_HOUR
    return if (hours > 0) {
        String.format(Locale.ROOT, hoursPattern, hours, minutes % MINUTES_PER_HOUR)
    } else {
        String.format(Locale.ROOT, minutesPattern, minutes)
    }
}
