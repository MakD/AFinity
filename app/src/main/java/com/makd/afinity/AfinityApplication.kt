package com.makd.afinity

import android.app.Application
import android.os.SystemClock
import androidx.core.content.edit
import androidx.hilt.work.HiltWorkerFactory
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.gif.AnimatedImageDecoder
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import com.makd.afinity.cast.CastManager
import com.makd.afinity.cast.CastPlaybackBridge
import com.makd.afinity.data.history.PlayedItemResolver
import com.makd.afinity.data.history.YearEstimateCapturer
import com.makd.afinity.data.history.sync.PlayHistorySync
import com.makd.afinity.data.image.ImageRefFetcher
import com.makd.afinity.data.image.ImageUrlResolver
import com.makd.afinity.data.manager.DeviceFeatures
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.manager.ShownSeriesRefresher
import com.makd.afinity.data.repository.CacheMaintenance
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.calendar.CalendarWarmUp
import com.makd.afinity.data.repository.download.DownloadShowKeyBackfill
import com.makd.afinity.data.repository.livetv.LiveTvWarmUp
import com.makd.afinity.data.repository.search.SearchWarmUp
import com.makd.afinity.data.repository.server.ServerRepository
import com.makd.afinity.data.sync.PendingJellyfinSync
import com.makd.afinity.data.updater.UpdateScheduler
import com.makd.afinity.data.updater.models.UpdateCheckFrequency
import com.makd.afinity.di.ImageClient
import com.makd.afinity.homebutton.HomeButtonManager
import com.makd.afinity.homebutton.HomePressReporter
import com.makd.afinity.player.mpv.SubtitleFonts
import com.makd.afinity.ui.components.IMAGE_CROSSFADE_MILLIS
import com.makd.afinity.util.CancelledLoadInterceptor
import com.makd.afinity.util.logging.CrashFileExporter
import com.makd.afinity.util.logging.RingBufferTree
import com.makd.afinity.util.logging.SdkLogBridge
import dagger.hilt.android.HiltAndroidApp
import io.github.oshai.kotlinlogging.Level
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import timber.log.Timber

@HiltAndroidApp
class AfinityApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {

    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var updateScheduler: UpdateScheduler

    @Inject lateinit var preferencesRepository: PreferencesRepository

    @Inject lateinit var deviceFeatures: DeviceFeatures

    @Inject lateinit var castManager: CastManager

    @Inject lateinit var castPlaybackBridge: CastPlaybackBridge

    @Inject @ImageClient lateinit var imageOkHttpClient: OkHttpClient

    @Inject lateinit var imageUrlResolver: dagger.Lazy<ImageUrlResolver>

    @Inject lateinit var cacheMaintenance: dagger.Lazy<CacheMaintenance>

    @Inject lateinit var pendingJellyfinSync: dagger.Lazy<PendingJellyfinSync>

    @Inject lateinit var sessionManager: SessionManager

    @Inject lateinit var serverRepository: dagger.Lazy<ServerRepository>

    @Inject lateinit var playedItemResolver: dagger.Lazy<PlayedItemResolver>

    @Inject lateinit var yearEstimateCapturer: dagger.Lazy<YearEstimateCapturer>

    @Inject lateinit var playHistorySync: dagger.Lazy<PlayHistorySync>

    @Inject lateinit var shownSeriesRefresher: dagger.Lazy<ShownSeriesRefresher>

    @Inject lateinit var calendarWarmUp: dagger.Lazy<CalendarWarmUp>

    @Inject lateinit var searchWarmUp: dagger.Lazy<SearchWarmUp>

    @Inject lateinit var liveTvWarmUp: dagger.Lazy<LiveTvWarmUp>

    @Inject lateinit var downloadShowKeyBackfill: dagger.Lazy<DownloadShowKeyBackfill>

    @Inject lateinit var homeButtonManager: dagger.Lazy<HomeButtonManager>

    @Inject lateinit var homePressReporter: dagger.Lazy<HomePressReporter>

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    var ringBufferTree: RingBufferTree? = null
        private set

    private var imageCacheEnabled: Boolean = true
    private var imageCacheSizeMb: Int = 512

    override fun onCreate() {
        super.onCreate()

        val tree = RingBufferTree()
        ringBufferTree = tree
        Timber.plant(tree)
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
            Timber.d("Afinity Application started")
        }
        SdkLogBridge.install(if (BuildConfig.DEBUG) Level.DEBUG else Level.WARN)

        Thread.setDefaultUncaughtExceptionHandler(
            CrashFileExporter(this, ringBufferTree, Thread.getDefaultUncaughtExceptionHandler()),
        )

        try {
            runBlocking {
                imageCacheEnabled = preferencesRepository.getImageCacheEnabled()
                imageCacheSizeMb = preferencesRepository.getImageCacheSizeMb()
            }
            Timber.d(
                "ImageLoader prefs: cacheEnabled=$imageCacheEnabled, cacheSizeMb=$imageCacheSizeMb",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to read ImageLoader prefs, using defaults")
        }

        if (deviceFeatures.casting) {
            castManager.initialize(this)
            castPlaybackBridge.start()
        }

        applicationScope.launch(Dispatchers.IO) {
            runCatching { pendingJellyfinSync.get().initMonitoring() }
                .onFailure { Timber.w(it, "Failed to start pending user data sync observer") }
        }

        applicationScope.launch(Dispatchers.IO) {
            runCatching { shownSeriesRefresher.get().start() }
                .onFailure { Timber.w(it, "Failed to start shown series refresher") }
            runCatching { calendarWarmUp.get().start() }
                .onFailure { Timber.w(it, "Failed to start the calendar warm-up") }
            runCatching { searchWarmUp.get().start() }
                .onFailure { Timber.w(it, "Failed to start the search warm-up") }
            runCatching { liveTvWarmUp.get().start() }
                .onFailure { Timber.w(it, "Failed to start the Live TV warm-up") }
            if (deviceFeatures.downloads) {
                runCatching { downloadShowKeyBackfill.get().start() }
                    .onFailure { Timber.w(it, "Failed to start download show key backfill") }
            }
            if (deviceFeatures.homeButton) {
                runCatching { homeButtonManager.get().prepareOnTv() }
                    .onFailure { Timber.w(it, "Failed to prepare the Home button service") }
                runCatching { homePressReporter.get().start() }
                    .onFailure { Timber.w(it, "Failed to start listening for Home presses") }
            }
        }

        applicationScope.launch {
            val frequency = preferencesRepository.getUpdateCheckFrequency()
            val checkFrequency = UpdateCheckFrequency.fromHours(frequency)
            updateScheduler.scheduleUpdateChecks(checkFrequency)
            Timber.d("Update scheduler initialized with frequency: ${checkFrequency.displayName}")
        }

        applicationScope.launch(Dispatchers.IO) {
            val prefs = getSharedPreferences("bg_maintenance", MODE_PRIVATE)
            val now = System.currentTimeMillis()
            if (now - prefs.getLong("last_prune", 0L) < PRUNE_INTERVAL_MS) return@launch
            delay(PRUNE_START_DELAY_MS)
            runCatching { cacheMaintenance.get().pruneExpiredData() }
                .onSuccess { prefs.edit { putLong("last_prune", now) } }
                .onFailure { Timber.w(it, "Cache pruning failed") }
        }

        applicationScope.launch(Dispatchers.IO) {
            SubtitleFonts.removeSystemFontList(this@AfinityApplication)
            if (preferencesRepository.useExoPlayer.first()) return@launch
            delay(SUBTITLE_FONTS_DELAY_MS)
            SubtitleFonts.prepare(this@AfinityApplication)
        }

        observeForegroundReconnect()
        observeForegroundPlayHistory()
    }

    private fun observeForegroundPlayHistory() {
        ProcessLifecycleOwner.get()
            .lifecycle
            .addObserver(
                object : DefaultLifecycleObserver {
                    override fun onStart(owner: LifecycleOwner) {
                        playedItemResolver.get().requestSoon()
                        yearEstimateCapturer.get().requestSoon()
                    }

                    override fun onStop(owner: LifecycleOwner) {
                        playHistorySync.get().requestUpload()
                    }
                },
            )
    }

    private fun observeForegroundReconnect() {
        ProcessLifecycleOwner.get()
            .lifecycle
            .addObserver(
                object : DefaultLifecycleObserver {
                    private var backgroundedAt: Long? = null

                    override fun onStart(owner: LifecycleOwner) {
                        val awayMs = backgroundedAt?.let { SystemClock.elapsedRealtime() - it }
                        backgroundedAt = null
                        if (sessionManager.currentSession.value == null) return
                        if (
                            sessionManager.isServerReachable.value &&
                                (awayMs == null || awayMs < FOREGROUND_VERIFY_MIN_AWAY_MS)
                        ) {
                            return
                        }
                        applicationScope.launch(Dispatchers.IO) {
                            Timber.d("App foregrounded, verifying server reachability")
                            runCatching { serverRepository.get().verifyReachability() }
                                .onFailure { Timber.w(it, "Foreground reachability check failed") }
                        }
                    }

                    override fun onStop(owner: LifecycleOwner) {
                        backgroundedAt = SystemClock.elapsedRealtime()
                    }
                },
            )
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    @OptIn(ExperimentalCoilApi::class)
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val isCacheEnabled = imageCacheEnabled
        val cacheSizeMb = imageCacheSizeMb
        Timber.d(
            "ImageLoader: creating singleton (cacheEnabled=$isCacheEnabled, cacheSizeMb=$cacheSizeMb)",
        )

        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { imageOkHttpClient }))
                add(
                    ImageRefFetcher.Factory(
                        resolve = { imageUrlResolver.get().resolve(it) },
                        awaitSettledAddress = { serverRepository.get().awaitSettledAddress() },
                    ),
                )
                add(SvgDecoder.Factory())
                add(AnimatedImageDecoder.Factory())
                add(CancelledLoadInterceptor())
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context)
                    .strongReferencesEnabled(true)
                    .weakReferencesEnabled(true)
                    .build()
            }
            .diskCachePolicy(if (isCacheEnabled) CachePolicy.ENABLED else CachePolicy.DISABLED)
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(cacheSizeMb * 1024L * 1024L)
                    .build()
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .crossfade(IMAGE_CROSSFADE_MILLIS)
            .build()
    }

    private companion object {
        const val PRUNE_INTERVAL_MS = 24L * 60 * 60 * 1000
        const val PRUNE_START_DELAY_MS = 30_000L
        const val SUBTITLE_FONTS_DELAY_MS = 5_000L
        const val FOREGROUND_VERIFY_MIN_AWAY_MS = 30_000L
    }
}
