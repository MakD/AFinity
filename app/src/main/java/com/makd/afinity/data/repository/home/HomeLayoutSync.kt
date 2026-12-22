package com.makd.afinity.data.repository.home

import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import com.makd.afinity.data.manager.DeviceFeatures
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.CustomSectionExport
import com.makd.afinity.data.models.DiscoverySection
import com.makd.afinity.data.models.HomePayload
import com.makd.afinity.data.models.HomeRow
import com.makd.afinity.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.operations.DisplayPreferenceApi
import org.jellyfin.sdk.model.api.DisplayPreferencesDto
import org.jellyfin.sdk.model.api.ScrollDirection
import org.jellyfin.sdk.model.api.SortOrder
import timber.log.Timber

@Singleton
class HomeLayoutSync
@Inject
constructor(
    @param:ApplicationContext context: Context,
    private val sessionManager: SessionManager,
    private val customSections: CustomHomeSectionsRepository,
    private val layoutPreferences: HomeLayoutPreferencesRepository,
    private val offlineModeManager: OfflineModeManager,
    private val deviceFeatures: DeviceFeatures,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val seenRevisions =
        context.getSharedPreferences("home_layout_sync", Context.MODE_PRIVATE)
    private val lock = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private var syncedLayout: HomePayload? = null
    private var lastCheckAt = 0L

    private val rowsNotOnThisDevice: Set<String>
        get() = layoutPreferences.rowsNotOnThisDevice.mapTo(HashSet()) { it.key }

    init {
        watchSessions()
    }

    @OptIn(FlowPreview::class)
    private fun watchSessions() {
        scope.launch {
            sessionManager.currentSession
                .map { session ->
                    session
                        ?.takeIf { it.serverId.isNotBlank() }
                        ?.let { "${it.serverId}_${it.userId}" }
                }
                .distinctUntilChanged()
                .collectLatest { account ->
                    lock.withLock { syncedLayout = null }
                    if (account == null) return@collectLatest
                    check(force = true)
                    combine(
                            customSections.sections,
                            layoutPreferences.hiddenRows,
                            layoutPreferences.discoveryConfig,
                        ) { _, _, _ ->
                            Unit
                        }
                        .drop(1)
                        .debounce(LOCAL_CHANGE_SETTLE)
                        .collect { uploadLocalChanges() }
                }
        }
    }

    suspend fun check(force: Boolean = false) {
        lock.withLock {
            val now = SystemClock.elapsedRealtime()
            if (!force && now - lastCheckAt < MIN_CHECK_GAP_MILLIS) return
            lastCheckAt = now
            val target = currentTarget() ?: return
            try {
                val remote = read(target)
                val local = localLayout()
                val seen = seenRevisions.getLong(target.key, NEVER)
                when {
                    remote == null -> {
                        if (local.isDefaultLayout()) remember(target, NEVER, local)
                        else write(target, 1, local, server = null)
                    }
                    seen == NEVER -> {
                        val merged =
                            if (local.isDefaultLayout()) remote.layout
                            else
                                mergeFirstSync(
                                    remote.layout,
                                    local,
                                    deviceFeatures.keepsHomeSettingsOnFirstSync,
                                )
                        apply(merged)
                        if (merged == remote.layout) remember(target, remote.revision, merged)
                        else write(target, remote.revision + 1, merged, remote.layout)
                    }
                    remote.revision != seen -> {
                        apply(remote.layout)
                        remember(target, remote.revision, remote.layout)
                    }
                    local == onThisDevice(remote.layout) ->
                        remember(target, remote.revision, remote.layout)
                    else -> write(target, remote.revision + 1, local, remote.layout)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Couldn't sync the Home layout with the server")
            }
        }
    }

    private suspend fun uploadLocalChanges() {
        lock.withLock {
            val synced = syncedLayout ?: return
            val local = localLayout()
            if (local == synced) return
            val target = currentTarget() ?: return
            try {
                val remote = read(target)
                write(target, (remote?.revision ?: 0L) + 1, local, remote?.layout)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Couldn't save the Home layout on the server")
            }
        }
    }

    private suspend fun currentTarget(): Target? {
        val session = sessionManager.currentSession.value ?: return null
        if (session.serverId.isBlank() || offlineModeManager.isOffline.first()) return null
        val api = sessionManager.getCurrentApiClient() ?: return null
        return Target(api, session.userId, "${session.serverId}_${session.userId}")
    }

    private suspend fun localLayout(): HomePayload =
        HomePayload(
                hiddenRows = layoutPreferences.getHiddenRows().map { it.key },
                discovery = layoutPreferences.getDiscoveryConfig().toExport(),
                customSections = customSections.getAll().map { it.toExport(withId = true) },
            )
            .withoutRows(rowsNotOnThisDevice)

    private fun readable(entry: CustomSectionExport): Boolean =
        entry.toDomain(0, keepId = true) != null

    private fun onThisDevice(layout: HomePayload): HomePayload =
        layout
            .withoutRows(rowsNotOnThisDevice)
            .copy(customSections = layout.customSections.filter(::readable))

    private fun remember(target: Target, revision: Long, layout: HomePayload) {
        seenRevisions.edit { putLong(target.key, revision) }
        syncedLayout = onThisDevice(layout)
    }

    private suspend fun apply(layout: HomePayload) {
        val wanted = onThisDevice(layout)
        val current = localLayout()
        if (wanted.customSections != current.customSections) {
            customSections.replaceAll(
                wanted.customSections.mapIndexedNotNull { index, entry ->
                    entry.toDomain(index, keepId = true)
                },
            )
        }
        if (wanted.hiddenRows != current.hiddenRows) {
            HomeRow.configurable
                .filterNot { it.key in rowsNotOnThisDevice }
                .forEach { row ->
                    val hidden = row.key in wanted.hiddenRows
                    if (hidden != (row.key in current.hiddenRows)) {
                        layoutPreferences.setRowVisible(row, !hidden)
                    }
                }
        }
        if (wanted.discovery != current.discovery) {
            val discovery = wanted.discovery.toDomain()
            layoutPreferences.setDiscoveryDensity(discovery.density)
            DiscoverySection.entries.forEach { section ->
                layoutPreferences.setDiscoverySection(
                    section = section,
                    enabled = section !in discovery.disabled,
                    maxCount = discovery.overrides[section],
                )
            }
            layoutPreferences.setDecades(discovery.pickedDecades)
        }
    }

    private suspend fun read(target: Target): SyncedHomeLayout? =
        withContext(Dispatchers.IO) {
            val prefs =
                DisplayPreferenceApi(target.api)
                    .getDisplayPreferences(
                        displayPreferencesId = PREFERENCES_ID,
                        userId = target.userId,
                        client = CLIENT,
                    )
                    .content
                    .customPrefs
            val layout = prefs[KEY_LAYOUT] ?: return@withContext null
            val revision = prefs[KEY_REVISION]?.toLongOrNull() ?: return@withContext null
            SyncedHomeLayout(revision, json.decodeFromString(HomePayload.serializer(), layout))
        }

    private suspend fun write(
        target: Target,
        revision: Long,
        layout: HomePayload,
        server: HomePayload?,
    ) {
        val upload =
            layout.copy(
                hiddenRows =
                    hiddenRowsForUpload(
                        layout.hiddenRows,
                        server?.hiddenRows.orEmpty(),
                        rowsNotOnThisDevice,
                    ),
                customSections =
                    sectionsForUpload(
                        layout.customSections,
                        server?.customSections.orEmpty(),
                        ::readable,
                    ),
            )
        withContext(Dispatchers.IO) {
            DisplayPreferenceApi(target.api)
                .updateDisplayPreferences(
                    displayPreferencesId = PREFERENCES_ID,
                    userId = target.userId,
                    client = CLIENT,
                    data =
                        DisplayPreferencesDto(
                            id = PREFERENCES_ID,
                            rememberIndexing = false,
                            primaryImageHeight = 0,
                            primaryImageWidth = 0,
                            customPrefs =
                                mapOf(
                                    KEY_LAYOUT to
                                        json.encodeToString(HomePayload.serializer(), upload),
                                    KEY_REVISION to revision.toString(),
                                ),
                            scrollDirection = ScrollDirection.HORIZONTAL,
                            showBackdrop = false,
                            rememberSorting = false,
                            sortOrder = SortOrder.ASCENDING,
                            showSidebar = false,
                            client = CLIENT,
                        ),
                )
        }
        remember(target, revision, upload)
    }

    private class Target(val api: ApiClient, val userId: UUID, val key: String)

    private companion object {
        const val PREFERENCES_ID = "afinity-home-layout"
        const val CLIENT = "afinity"
        const val KEY_LAYOUT = "layout"
        const val KEY_REVISION = "revision"
        const val NEVER = -1L
        const val MIN_CHECK_GAP_MILLIS = 60_000L
        val LOCAL_CHANGE_SETTLE = 1_500.milliseconds
    }
}
