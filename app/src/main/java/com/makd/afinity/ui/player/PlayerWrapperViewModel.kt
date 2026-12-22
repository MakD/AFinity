package com.makd.afinity.ui.player

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.livetv.ChannelType
import com.makd.afinity.data.models.livetv.LiveTvPlaybackInfo
import com.makd.afinity.data.models.media.AfinityImages
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.livetv.LiveTvRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.util.redactUrl
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

@HiltViewModel
class PlayerWrapperViewModel
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val mediaRepository: MediaRepository,
    private val databaseRepository: DatabaseRepository,
    private val sessionManager: SessionManager,
    private val liveTvRepository: LiveTvRepository,
) : ViewModel() {

    private val _item = MutableStateFlow<AfinityItem?>(null)
    val item: StateFlow<AfinityItem?> = _item.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _liveStreamUrl = MutableStateFlow<String?>(null)
    val liveStreamUrl: StateFlow<String?> = _liveStreamUrl.asStateFlow()

    private val _livePlaybackInfo = MutableStateFlow<LiveTvPlaybackInfo?>(null)
    val livePlaybackInfo: StateFlow<LiveTvPlaybackInfo?> = _livePlaybackInfo.asStateFlow()

    private val _streamError = MutableStateFlow<String?>(null)
    val streamError: StateFlow<String?> = _streamError.asStateFlow()

    private var liveChannelRequest: Pair<UUID, String>? = null
    private var liveDirectPlayFailed = false
    private var liveChannelJob: Job? = null

    fun retryLiveChannelWithoutDirectPlay() {
        val (channelId, channelName) = liveChannelRequest ?: return
        if (liveDirectPlayFailed) return
        liveDirectPlayFailed = true
        Timber.w("Live direct play failed for $channelId, retrying without it")
        loadLiveChannel(channelId, channelName)
    }

    fun retuneLiveChannel() {
        val (channelId, channelName) = liveChannelRequest ?: return
        if (_isLoading.value) return
        Timber.d("Re-tuning live channel $channelId")
        loadLiveChannel(channelId, channelName)
    }

    fun loadLiveChannel(channelId: UUID, channelName: String) {
        val previousJob = liveChannelJob
        liveChannelJob = viewModelScope.launch {
            previousJob?.cancelAndJoin()
            val isSameChannel = liveChannelRequest?.first == channelId
            if (!isSameChannel) {
                liveDirectPlayFailed = false
            }
            val staleLiveStreamId = _livePlaybackInfo.value?.liveStreamId.takeIf { isSameChannel }
            liveChannelRequest = channelId to channelName
            _isLoading.value = true
            _streamError.value = null
            Timber.d("PlayerWrapperViewModel: Loading live channel $channelId ($channelName)")

            val placeholderChannel =
                AfinityChannel(
                    id = channelId,
                    name = channelName,
                    images = AfinityImages(),
                    channelNumber = null,
                    channelType = ChannelType.TV,
                    serviceName = null,
                )
            _item.value = placeholderChannel

            try {
                if (staleLiveStreamId != null) {
                    _livePlaybackInfo.value = null
                    liveTvRepository.closeLiveStream(staleLiveStreamId)
                }

                val playbackInfo = coroutineScope {
                    val channelDeferred = async {
                        try {
                            liveTvRepository.getChannel(channelId)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.w(e, "Failed to load channel details, using placeholder")
                            null
                        }
                    }

                    val playbackInfoDeferred = async {
                        liveTvRepository.getChannelPlaybackInfo(
                            channelId = channelId,
                            allowDirectPlay = !liveDirectPlayFailed,
                        )
                    }

                    val channel = channelDeferred.await()
                    if (channel != null) {
                        Timber.d(
                            "PlayerWrapperViewModel: Loaded live channel from API: ${channel.name}",
                        )
                        _item.value = channel
                    }

                    playbackInfoDeferred.await()
                }
                if (playbackInfo != null) {
                    Timber.d(
                        "PlayerWrapperViewModel: Got stream URL: ${redactUrl(playbackInfo.streamUrl)}",
                    )
                    _livePlaybackInfo.value = playbackInfo
                    _liveStreamUrl.value = playbackInfo.streamUrl
                } else {
                    Timber.e("PlayerWrapperViewModel: Failed to get stream URL")
                    _streamError.value = context.getString(R.string.error_get_stream_url)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "PlayerWrapperViewModel: Failed to load live channel")
                _streamError.value = context.getString(R.string.error_load_channel_fmt, e.message)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun loadItem(itemId: UUID) {
        viewModelScope.launch {
            _isLoading.value = true
            Timber.d("PlayerWrapperViewModel: Loading item $itemId")
            try {
                var loadedItem: AfinityItem? = null

                val userId =
                    sessionManager.currentSession.value?.userId
                        ?: run {
                            Timber.w(
                                "No active session found in PlayerWrapperViewModel, trying DB fallback",
                            )
                            databaseRepository.getAllUsers().firstOrNull()?.id
                        }

                if (userId != null) {
                    Timber.d("PlayerWrapperViewModel: Using userId: $userId")

                    try {
                        loadedItem =
                            databaseRepository.getMovie(itemId, userId)
                                ?: databaseRepository.getEpisode(itemId, userId)
                                ?: databaseRepository.getVideo(itemId, userId)
                                ?: databaseRepository.getMusicVideo(itemId, userId)

                        if (loadedItem != null) {
                            Timber.d(
                                "PlayerWrapperViewModel: Loaded item from database: ${loadedItem.name}",
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "PlayerWrapperViewModel: Database lookup failed")
                    }
                } else {
                    Timber.e("PlayerWrapperViewModel: Could not determine userId")
                }

                if (loadedItem == null || loadedItem.sources.isEmpty()) {
                    if (loadedItem != null) {
                        Timber.d(
                            "PlayerWrapperViewModel: DB item has no sources, refetching from API",
                        )
                    } else {
                        Timber.d("PlayerWrapperViewModel: Trying to load from API")
                    }
                    try {
                        val apiItem = mediaRepository.getItemById(itemId)
                        if (apiItem != null) {
                            Timber.d(
                                "PlayerWrapperViewModel: Loaded item from API: ${apiItem.name}",
                            )
                            loadedItem = apiItem
                        } else {
                            Timber.w("PlayerWrapperViewModel: Item not found via API")
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "PlayerWrapperViewModel: API load failed (Check offline mode)")
                    }
                }

                if (loadedItem == null) {
                    Timber.e(
                        "PlayerWrapperViewModel: Failed to load item from both database and API",
                    )
                }

                _item.value = loadedItem
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "PlayerWrapperViewModel: Critical failure loading item $itemId")
                _item.value = null
            } finally {
                _isLoading.value = false
            }
        }
    }
}
