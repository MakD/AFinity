package com.makd.afinity.ui.person

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.manager.AdminChangeBroadcaster
import com.makd.afinity.data.manager.MediaChangeManager
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.manager.putFrom
import com.makd.afinity.data.manager.resolveChangedItems
import com.makd.afinity.data.models.external.ExternalTitles
import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinityPersonDetail
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.groupedIntoBooks
import com.makd.afinity.data.models.media.toPersonDetail
import com.makd.afinity.data.models.wikidata.WikidataAwards
import com.makd.afinity.data.models.wikidata.WikidataSubjectType
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.ExternalTitlesRepository
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.userdata.UserDataRepository
import com.makd.afinity.data.repository.wikidata.WikidataAwardsRepository
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.navigation.PersonKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.ItemFields
import timber.log.Timber

@HiltViewModel(assistedFactory = PersonViewModel.Factory::class)
class PersonViewModel
@AssistedInject
constructor(
    @param:ApplicationContext private val context: Context,
    private val mediaRepository: MediaRepository,
    private val appDataRepository: AppDataRepository,
    private val userDataRepository: UserDataRepository,
    private val adminChangeBroadcaster: AdminChangeBroadcaster,
    private val mediaChangeManager: MediaChangeManager,
    private val itemStore: ItemStore,
    private val wikidataAwardsRepository: WikidataAwardsRepository,
    private val preferencesRepository: PreferencesRepository,
    private val externalTitlesRepository: ExternalTitlesRepository,
    private val sessionManager: SessionManager,
    @param:Assisted private val navKey: PersonKey,
    @Assisted openedPerson: AfinityPerson?,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: PersonKey, openedPerson: AfinityPerson?): PersonViewModel
    }

    val isAdmin: StateFlow<Boolean> =
        sessionManager.currentSession
            .map { it?.isAdmin == true }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val personIdStr = navKey.personId
    private val personId: UUID? =
        try {
            personIdStr?.let { UUID.fromString(it) }
        } catch (e: Exception) {
            Timber.e(e, "Invalid or missing personId: $personIdStr")
            null
        }

    private val _uiState = MutableStateFlow(PersonUiState(preview = openedPerson?.toPersonDetail()))
    val uiState: StateFlow<PersonUiState> =
        itemStore.project(viewModelScope, _uiState) { state ->
            val movies = live(state.movies)
            val shows = live(state.shows)
            val books = live(state.books)
            val audiobooks = live(state.audiobooks)
            val musicVideos = live(state.musicVideos)
            if (
                movies === state.movies &&
                    shows === state.shows &&
                    books === state.books &&
                    audiobooks === state.audiobooks &&
                    musicVideos === state.musicVideos
            ) {
                state
            } else {
                state.copy(
                    movies = movies,
                    shows = shows,
                    books = books,
                    audiobooks = audiobooks,
                    musicVideos = musicVideos,
                )
            }
        }

    private var lastLoadedAt = System.currentTimeMillis()

    private var awardsTmdbId: String? = null

    private var creditsTmdbId: Int? = null

    init {
        viewModelScope.launch {
            adminChangeBroadcaster.itemChanged
                .filter { changedId -> changedId.equals(personIdStr, ignoreCase = true) }
                .collect { loadPersonDetails() }
        }

        viewModelScope.launch {
            appDataRepository.isInitialDataLoaded.collect { isLoaded ->
                if (isLoaded) {
                    loadPersonDetails()
                } else {
                    _uiState.update { PersonUiState(preview = it.preview) }
                }
            }
        }
        viewModelScope.launch {
            appDataRepository.lastResyncAt.collect { at ->
                if (at <= lastLoadedAt) return@collect
                lastLoadedAt = System.currentTimeMillis()
                loadPersonDetails()
            }
        }

        viewModelScope.launch {
            mediaChangeManager.mediaChanges.collect { event ->
                val displayedIds = buildSet {
                    uiState.value.movies.forEach { add(it.id) }
                    uiState.value.shows.forEach { add(it.id) }
                    uiState.value.books.forEach { add(it.id) }
                    uiState.value.musicVideos.forEach { add(it.id) }
                }

                val resolved =
                    event.resolveChangedItems(
                        mediaRepository = mediaRepository,
                        displayedIds = displayedIds,
                        heldItem = { id ->
                            uiState.value.movies.firstOrNull { it.id == id }
                                ?: uiState.value.shows.firstOrNull { it.id == id }
                                ?: uiState.value.books.firstOrNull { it.id == id }
                                ?: itemStore.get(id) as? AfinityItem
                        },
                    )
                if (resolved.isNotEmpty()) {
                    itemStore.putFrom(event, resolved)
                }
            }
        }
    }

    fun onScreenResumed() {
        if (appDataRepository.lastUserDataChangedAt.value > lastLoadedAt) {
            lastLoadedAt = System.currentTimeMillis()
        }
    }

    private fun loadPersonDetails() {
        val personId = personId
        if (personId == null) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    error = context.getString(R.string.error_invalid_person_id),
                )
            }
            return
        }

        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoading = it.person == null, error = null) }

                coroutineScope {
                    val storedDeferred = async { mediaRepository.getPersonWithoutRefresh(personId) }
                    val itemsDeferred = async {
                        mediaRepository.getPersonItems(
                            personId = personId,
                            includeItemTypes =
                                listOf("Movie", "Series", "Book", "Audio_Book", "Music_Video"),
                            fields =
                                FieldSets.MEDIA_ITEM_CARDS +
                                    ItemFields.PROVIDER_IDS +
                                    ItemFields.PATH,
                        )
                    }
                    val refreshedDeferred = async { mediaRepository.getPersonResult(personId) }

                    storedDeferred.await()?.let { stored ->
                        _uiState.update { currentState ->
                            currentState.copy(
                                person = currentState.person ?: stored,
                                isLoading = false,
                            )
                        }
                        loadExternalCreditsFor(stored)
                    }

                    val personItems = itemsDeferred.await()
                    _uiState.update { currentState ->
                        currentState.copy(
                            movies = personItems.filterIsInstance<AfinityMovie>(),
                            shows = personItems.filterIsInstance<AfinityShow>(),
                            books =
                                personItems
                                    .filterIsInstance<AfinityBook>()
                                    .sortedWith(
                                        compareBy<AfinityBook>(
                                            { it.seriesName?.lowercase() ?: it.name.lowercase() },
                                            { it.seriesIndex ?: Int.MAX_VALUE },
                                            { it.premiereDate },
                                        ),
                                    ),
                            audiobooks =
                                personItems
                                    .filterIsInstance<AfinityAudiobook>()
                                    .groupedIntoBooks()
                                    .sortedBy { it.name.lowercase() },
                            musicVideos =
                                personItems.filterIsInstance<AfinityMusicVideo>().sortedBy {
                                    it.name.lowercase()
                                },
                        )
                    }

                    val refreshed =
                        refreshedDeferred.await().getOrElse { e ->
                            if (e is CancellationException) throw e
                            Timber.e(e, "Failed to refresh person details: $personId")
                            val known = _uiState.value.person
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    error =
                                        if (known != null) null
                                        else
                                            context.getString(
                                                R.string.error_failed_load_person_fmt,
                                                e.message ?: "",
                                            ),
                                )
                            }
                            return@coroutineScope
                        }

                    val person = refreshed ?: _uiState.value.person
                    if (person == null) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = context.getString(R.string.error_person_not_found),
                            )
                        }
                        return@coroutineScope
                    }

                    _uiState.update { it.copy(person = person, isLoading = false) }
                    lastLoadedAt = System.currentTimeMillis()
                    loadAwardsFor(person)
                    loadExternalCreditsFor(person)

                    if (person.hasIncompleteMetadata()) {
                        val rechecked = mediaRepository.getPersonWithoutRefresh(personId)
                        if (rechecked != null && rechecked.isRicherThan(person)) {
                            _uiState.update { it.copy(person = rechecked) }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load person details: $personId")
                _uiState.update { currentState ->
                    currentState.copy(
                        isLoading = false,
                        error =
                            if (currentState.person != null) {
                                null
                            } else {
                                context.getString(
                                    R.string.error_failed_load_person_fmt,
                                    e.message ?: "",
                                )
                            },
                    )
                }
            }
        }
    }

    private fun loadAwardsFor(person: AfinityPersonDetail) {
        val tmdbId = person.providerIds?.get("Tmdb")
        if (tmdbId.isNullOrBlank()) {
            awardsTmdbId = null
            _uiState.update { it.copy(awards = null, isLoadingAwards = false) }
            return
        }
        if (tmdbId == awardsTmdbId && _uiState.value.awards != null) return
        awardsTmdbId = tmdbId

        viewModelScope.launch {
            val session = sessionManager.currentSession.value
            if (
                session == null ||
                    !preferencesRepository.getShowAwards() ||
                    !preferencesRepository.getWikidataEnabled(
                        session.serverId,
                        session.userId.toString(),
                    )
            ) {
                _uiState.update { it.copy(awards = null, isLoadingAwards = false) }
                return@launch
            }
            _uiState.update { it.copy(isLoadingAwards = true) }
            val awards = wikidataAwardsRepository.getAwards(WikidataSubjectType.PERSON, tmdbId)
            if (awardsTmdbId != tmdbId) return@launch
            _uiState.update {
                it.copy(awards = awards.takeIf { loaded -> loaded.found }, isLoadingAwards = false)
            }
        }
    }

    private fun loadExternalCreditsFor(person: AfinityPersonDetail) {
        val tmdbId = person.providerIds?.get("Tmdb")?.toIntOrNull() ?: return
        if (tmdbId == creditsTmdbId) return
        creditsTmdbId = tmdbId

        viewModelScope.launch {
            val credits = externalTitlesRepository.getPersonCredits(tmdbId)
            if (creditsTmdbId != tmdbId) return@launch
            if (credits == null) {
                creditsTmdbId = null
                return@launch
            }
            _uiState.update { it.copy(externalCredits = credits) }
        }
    }

    fun toggleFavorite() {
        val currentPerson = _uiState.value.person ?: return
        val targetStatus = !currentPerson.favorite
        _uiState.update { currentState ->
            currentState.copy(person = currentState.person?.copy(favorite = targetStatus))
        }

        viewModelScope.launch {
            try {
                val success =
                    if (targetStatus) {
                        userDataRepository.addToFavorites(currentPerson.id)
                    } else {
                        userDataRepository.removeFromFavorites(currentPerson.id)
                    }

                if (!success) {
                    _uiState.update { currentState ->
                        currentState.copy(
                            person = currentState.person?.copy(favorite = !targetStatus),
                        )
                    }
                    Timber.e("Failed to toggle favorite for person: ${currentPerson.name}")
                } else {
                    appDataRepository.onFavoritesChanged()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error toggling favorite")
                _uiState.update { currentState ->
                    currentState.copy(person = currentState.person?.copy(favorite = !targetStatus))
                }
            }
        }
    }

    fun retry() {
        loadPersonDetails()
    }
}

private fun AfinityPersonDetail.hasIncompleteMetadata(): Boolean =
    overview.isBlank() || images.primary == null

private fun AfinityPersonDetail.isRicherThan(other: AfinityPersonDetail): Boolean =
    overview.length > other.overview.length ||
        (images.primary != null && other.images.primary == null) ||
        (premiereDate != null && other.premiereDate == null) ||
        (externalUrls?.size ?: 0) > (other.externalUrls?.size ?: 0)

data class PersonUiState(
    val person: AfinityPersonDetail? = null,
    val preview: AfinityPersonDetail? = null,
    val movies: List<AfinityMovie> = emptyList(),
    val shows: List<AfinityShow> = emptyList(),
    val books: List<AfinityBook> = emptyList(),
    val audiobooks: List<AfinityAudiobook> = emptyList(),
    val musicVideos: List<AfinityMusicVideo> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val awards: WikidataAwards? = null,
    val isLoadingAwards: Boolean = false,
    val externalCredits: ExternalTitles? = null,
)
