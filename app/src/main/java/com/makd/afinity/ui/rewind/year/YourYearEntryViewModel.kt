package com.makd.afinity.ui.rewind.year

import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.database.dao.PlayHistoryDao
import com.makd.afinity.data.history.YearEstimateRules
import com.makd.afinity.data.manager.DeviceFeatures
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.ui.audiobookshelf.rewind.RewindBannerState
import com.makd.afinity.util.JellyfinImageUrlBuilder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class YourYearEntryViewModel
@Inject
constructor(
    @ApplicationContext context: Context,
    private val sessionManager: SessionManager,
    playHistoryDao: PlayHistoryDao,
    private val mediaRepository: MediaRepository,
    private val imageUrlBuilder: JellyfinImageUrlBuilder,
    private val deviceFeatures: DeviceFeatures,
) : ViewModel() {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val dismissed =
        MutableStateFlow(prefs.getStringSet(KEY_DISMISSED, emptySet()).orEmpty().toSet())

    val banner: StateFlow<RewindBannerState?> =
        sessionManager.currentSession
            .flatMapLatest { session ->
                val year = YearEstimateRules.seasonYear(LocalDate.now())
                if (session == null || year == null || !deviceFeatures.yearInReview) {
                    flowOf(null)
                } else {
                    val key = dismissKey(session.serverId, session.userId.toString(), year)
                    combine(
                        playHistoryDao.estimateFlow(session.serverId, session.userId, year),
                        dismissed,
                    ) { rows, hidden ->
                        if (rows.isEmpty()) {
                            null
                        } else {
                            val imageBase = mediaRepository.getImageBase()
                            RewindBannerState(
                                year = year,
                                hours = (rows.sumOf { it.runtimeTicks } / TICKS_PER_HOUR).toInt(),
                                coverUrls =
                                    rows.take(BANNER_COVERS).map {
                                        imageUrlBuilder.buildPrimaryImageUrl(
                                            imageBase = imageBase,
                                            itemId = it.itemId.toString(),
                                            maxWidth = BANNER_COVER_PX,
                                        )
                                    },
                                dismissed = key in hidden,
                                serverName = session.server?.name,
                            )
                        }
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val menuYear: StateFlow<Int?> =
        sessionManager.currentSession
            .flatMapLatest { session ->
                if (session == null) {
                    flowOf(null)
                } else {
                    playHistoryDao.latestEstimateYearFlow(session.serverId, session.userId).map {
                        latest ->
                        val season = YearEstimateRules.seasonYear(LocalDate.now())
                        when {
                            latest == null -> null
                            season != null && latest >= season -> season
                            latest < LocalDate.now().year -> latest
                            else -> null
                        }
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun dismissBanner(year: Int) {
        val session = sessionManager.currentSession.value ?: return
        val key = dismissKey(session.serverId, session.userId.toString(), year)
        dismissed.update { it + key }
        prefs.edit { putStringSet(KEY_DISMISSED, dismissed.value) }
    }

    private fun dismissKey(serverId: String, userId: String, year: Int) =
        "${serverId}_${userId}_$year"

    private companion object {
        const val PREFS_NAME = "your_year"
        const val KEY_DISMISSED = "dismissed_banners"
        const val TICKS_PER_HOUR = 36_000_000_000L
        const val BANNER_COVERS = 16
        const val BANNER_COVER_PX = 240
    }
}
