package com.makd.afinity.data.repository.audiobookshelf

import android.content.Context
import androidx.core.content.edit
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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

    suspend fun stats(absUserId: String, year: Int): Result<AbsYearStats> {
        val finishedYear = year < LocalDate.now().year
        val key = "abs_rewind_v2_${absUserId}_$year" + if (finishedYear) "_final" else ""
        homeCache.getRaw(key, if (finishedYear) null else CURRENT_YEAR_TTL_MS)?.let { raw ->
            decode(raw)?.let {
                return Result.success(it)
            }
        }
        return repository.getYearStats(year).onSuccess { stats ->
            try {
                homeCache.putRaw(key, json.encodeToString(AbsYearStats.serializer(), stats))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to cache Rewind stats")
            }
        }
    }

    suspend fun extras(
        absUserId: String,
        year: Int,
        coverIds: List<String>,
        load: suspend () -> AbsRewindExtras,
    ): AbsRewindExtras {
        val finishedYear = year < LocalDate.now().year
        val key = "abs_rewind_extras_v1_${absUserId}_$year" + if (finishedYear) "_final" else ""
        homeCache.getRaw(key, if (finishedYear) null else CURRENT_YEAR_TTL_MS)?.let { raw ->
            decodeExtras(raw)
                ?.takeIf { it.coverIds == coverIds }
                ?.let {
                    return it
                }
        }
        val fresh = load()
        if (fresh.days != null) {
            try {
                homeCache.putRaw(key, json.encodeToString(AbsRewindExtras.serializer(), fresh))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to cache Rewind extras")
            }
        }
        return fresh
    }

    private fun decodeExtras(raw: String): AbsRewindExtras? =
        try {
            json.decodeFromString(AbsRewindExtras.serializer(), raw)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Ignoring unreadable Rewind extras entry")
            null
        }

    private fun decode(raw: String): AbsYearStats? =
        try {
            json.decodeFromString(AbsYearStats.serializer(), raw)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Ignoring unreadable Rewind cache entry")
            null
        }

    private companion object {
        const val PREFS_NAME = "abs_rewind"
        const val KEY_DISMISSED = "dismissed_banners"
        const val CURRENT_YEAR_TTL_MS = 24 * 60 * 60 * 1000L
    }
}
