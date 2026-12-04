package com.makd.afinity.player.audiobookshelf

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.makd.afinity.data.models.player.SeekStep
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BedtimeTimerSettings(
    val enabled: Boolean = false,
    val startMinutes: Int = 22 * 60,
    val endMinutes: Int = 6 * 60,
    val lengthMinutes: Int = 15,
    val rewind: Boolean = true,
) {
    fun isInWindow(minuteOfDay: Int): Boolean =
        when {
            startMinutes == endMinutes -> true
            startMinutes < endMinutes -> minuteOfDay in startMinutes until endMinutes
            else -> minuteOfDay >= startMinutes || minuteOfDay < endMinutes
        }

    companion object {
        val LENGTH_OPTIONS = listOf(5, 10, 15, 20, 30, 45, 60)
    }
}

@Singleton
class AudiobookPlayerSettings @Inject constructor(@param:ApplicationContext context: Context) {
    private val prefs = preferences(context)

    private val _seekBack = MutableStateFlow(readStep(prefs, KEY_SEEK_BACK))
    val seekBack: StateFlow<SeekStep> = _seekBack.asStateFlow()

    private val _seekForward = MutableStateFlow(readStep(prefs, KEY_SEEK_FORWARD))
    val seekForward: StateFlow<SeekStep> = _seekForward.asStateFlow()

    private val _smartRewind = MutableStateFlow(prefs.getBoolean(KEY_SMART_REWIND, true))
    val smartRewind: StateFlow<Boolean> = _smartRewind.asStateFlow()

    private val _shakeToExtend = MutableStateFlow(prefs.getBoolean(KEY_SHAKE, true))
    val shakeToExtend: StateFlow<Boolean> = _shakeToExtend.asStateFlow()

    private val _bedtime = MutableStateFlow(readBedtime())
    val bedtime: StateFlow<BedtimeTimerSettings> = _bedtime.asStateFlow()

    fun setSeekBack(step: SeekStep) {
        _seekBack.value = step
        prefs.edit { putInt(KEY_SEEK_BACK, step.seconds) }
    }

    fun setSeekForward(step: SeekStep) {
        _seekForward.value = step
        prefs.edit { putInt(KEY_SEEK_FORWARD, step.seconds) }
    }

    fun setSmartRewind(enabled: Boolean) {
        _smartRewind.value = enabled
        prefs.edit { putBoolean(KEY_SMART_REWIND, enabled) }
    }

    fun setShakeToExtend(enabled: Boolean) {
        _shakeToExtend.value = enabled
        prefs.edit { putBoolean(KEY_SHAKE, enabled) }
    }

    fun updateBedtime(transform: (BedtimeTimerSettings) -> BedtimeTimerSettings) {
        val updated = transform(_bedtime.value)
        _bedtime.value = updated
        prefs.edit {
            putBoolean(KEY_BEDTIME_ENABLED, updated.enabled)
            putInt(KEY_BEDTIME_START, updated.startMinutes)
            putInt(KEY_BEDTIME_END, updated.endMinutes)
            putInt(KEY_BEDTIME_LENGTH, updated.lengthMinutes)
            putBoolean(KEY_BEDTIME_REWIND, updated.rewind)
        }
    }

    private fun readBedtime(): BedtimeTimerSettings {
        val defaults = BedtimeTimerSettings()
        return BedtimeTimerSettings(
            enabled = prefs.getBoolean(KEY_BEDTIME_ENABLED, defaults.enabled),
            startMinutes = prefs.getInt(KEY_BEDTIME_START, defaults.startMinutes),
            endMinutes = prefs.getInt(KEY_BEDTIME_END, defaults.endMinutes),
            lengthMinutes = prefs.getInt(KEY_BEDTIME_LENGTH, defaults.lengthMinutes),
            rewind = prefs.getBoolean(KEY_BEDTIME_REWIND, defaults.rewind),
        )
    }

    companion object {
        private const val PREFS_NAME = "audiobook_player_settings"
        private const val KEY_SEEK_BACK = "seek_back_seconds"
        private const val KEY_SEEK_FORWARD = "seek_forward_seconds"
        private const val KEY_SMART_REWIND = "smart_rewind"
        private const val KEY_SHAKE = "shake_to_extend"
        private const val KEY_BEDTIME_ENABLED = "bedtime_enabled"
        private const val KEY_BEDTIME_START = "bedtime_start_minutes"
        private const val KEY_BEDTIME_END = "bedtime_end_minutes"
        private const val KEY_BEDTIME_LENGTH = "bedtime_length_minutes"
        private const val KEY_BEDTIME_REWIND = "bedtime_rewind"

        val DEFAULT_SEEK_STEP = SeekStep.THIRTY

        fun seekSteps(context: Context): Pair<SeekStep, SeekStep> {
            val prefs = preferences(context)
            return readStep(prefs, KEY_SEEK_BACK) to readStep(prefs, KEY_SEEK_FORWARD)
        }

        private fun preferences(context: Context): SharedPreferences =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        private fun readStep(prefs: SharedPreferences, key: String): SeekStep =
            SeekStep.fromSeconds(prefs.getInt(key, DEFAULT_SEEK_STEP.seconds), DEFAULT_SEEK_STEP)
    }
}
