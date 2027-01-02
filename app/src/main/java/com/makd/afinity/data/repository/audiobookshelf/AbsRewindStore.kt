package com.makd.afinity.data.repository.audiobookshelf

import android.content.Context
import androidx.core.content.edit
import com.makd.afinity.data.history.recap.SavedRewind
import com.makd.afinity.data.history.recap.isRewindCopyOutdated
import com.makd.afinity.data.models.audiobookshelf.AbsRewindExtras
import com.makd.afinity.data.models.audiobookshelf.AbsYearStats
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.home.HomeCacheRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.Month
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import timber.log.Timber

@Singleton
class AbsRewindStore
@Inject
constructor(
    @ApplicationContext context: Context,
    private val homeCache: HomeCacheRepository,
    private val repository: AudiobookshelfRepository,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val _dismissed =
        MutableStateFlow(prefs.getStringSet(KEY_DISMISSED, emptySet()).orEmpty())
    val dismissed: StateFlow<Set<String>> = _dismissed.asStateFlow()

    fun seasonYear(today: LocalDate = LocalDate.now()): Int? =
        when (today.month) {
            Month.DECEMBER -> today.year
            Month.JANUARY -> today.year - 1
            else -> null
        }

    fun dismissKey(absUserId: String, year: Int): String = "${absUserId}_$year"

    fun dismissBanner(absUserId: String, year: Int) {
        val key = dismissKey(absUserId, year)
        _dismissed.update { it + key }
        prefs.edit { putStringSet(KEY_DISMISSED, _dismissed.value) }
    }

    fun stats(absUserId: String, year: Int): Flow<Result<AbsYearStats>> = flow {
        val saved = savedStats(absUserId, year)
        if (saved != null) emit(Result.success(saved.value))
        if (saved == null || saved.isOutdated) {
            val fresh = refreshStats(absUserId, year)
            if (saved == null || fresh.isSuccess) emit(fresh)
        }
    }

    suspend fun savedStats(absUserId: String, year: Int): SavedRewind<AbsYearStats>? =
        read(statsKey(absUserId, year), year, AbsYearStats.serializer())

    suspend fun refreshStats(absUserId: String, year: Int): Result<AbsYearStats> =
        repository.getYearStats(year).onSuccess {
            write(statsKey(absUserId, year), it, AbsYearStats.serializer())
        }

    suspend fun savedExtras(absUserId: String, year: Int): SavedRewind<AbsRewindExtras>? =
        read(extrasKey(absUserId, year), year, AbsRewindExtras.serializer())

    suspend fun saveExtras(absUserId: String, year: Int, extras: AbsRewindExtras) =
        write(extrasKey(absUserId, year), extras, AbsRewindExtras.serializer())

    private fun statsKey(absUserId: String, year: Int) =
        "${HomeCacheRepository.REWIND_PREFIX}abs_stats_${absUserId}_$year"

    private fun extrasKey(absUserId: String, year: Int) =
        "${HomeCacheRepository.REWIND_PREFIX}abs_extras_${absUserId}_$year"

    private suspend fun <T> read(
        key: String,
        year: Int,
        serializer: KSerializer<T>,
    ): SavedRewind<T>? =
        try {
            homeCache.getRawStamped(key)?.let { (raw, savedAt) ->
                SavedRewind(
                    value = json.decodeFromString(serializer, raw),
                    isOutdated = isRewindCopyOutdated(year, savedAt),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Ignoring unreadable Rewind cache entry")
            null
        }

    private suspend fun <T> write(key: String, value: T, serializer: KSerializer<T>) {
        try {
            homeCache.putRaw(key, json.encodeToString(serializer, value))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to cache Rewind entry")
        }
    }

    private companion object {
        const val PREFS_NAME = "abs_rewind"
        const val KEY_DISMISSED = "dismissed_banners"
    }
}
