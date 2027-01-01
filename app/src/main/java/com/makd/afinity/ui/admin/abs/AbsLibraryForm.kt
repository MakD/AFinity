package com.makd.afinity.ui.admin.abs

import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_TYPE_PODCAST
import com.makd.afinity.data.models.audiobookshelf.AbsLibraryFormOptions
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.audiobookshelf.LibrarySettings
import com.makd.afinity.ui.admin.config.ChoiceField
import com.makd.afinity.ui.admin.config.ChoiceOption
import com.makd.afinity.ui.admin.config.ConfigFormSpec
import com.makd.afinity.ui.admin.config.ConfigFormUiState
import com.makd.afinity.ui.admin.config.ConfigSection
import com.makd.afinity.ui.admin.config.FieldCondition
import com.makd.afinity.ui.admin.config.NumberField
import com.makd.afinity.ui.admin.config.ProviderListField
import com.makd.afinity.ui.admin.config.ProviderSelection
import com.makd.afinity.ui.admin.config.ReadOnlyField
import com.makd.afinity.ui.admin.config.SwitchField
import com.makd.afinity.ui.admin.config.TextInputField
import java.util.Locale
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

internal const val LIBRARY_NAME = "name"
internal const val LIBRARY_PROVIDER = "provider"
internal const val LIBRARY_ICON = "icon"
internal const val LIBRARY_SCHEDULE = "scanSchedule"
internal const val LIBRARY_DETAIL_SECTIONS = 1

private const val WATCH_FOLDERS = "watchFolders"
private const val WATCHER_OFF = "watcherOff"
private const val SQUARE_COVERS = "squareCovers"
private const val AUDIOBOOKS_ONLY = "audiobooksOnly"
private const val HIDE_SINGLE_BOOK_SERIES = "hideSingleBookSeries"
private const val LATER_BOOKS_ONLY = "onlyShowLaterBooksInContinueSeries"
private const val SKIP_ASIN = "skipMatchingMediaWithAsin"
private const val SKIP_ISBN = "skipMatchingMediaWithIsbn"
private const val EBOOK_SCRIPTS = "ebookScripts"
private const val SEARCH_REGION = "podcastSearchRegion"
private const val DETAIL_SOURCES = "detailSources"
private const val FINISHED_BY = "finishedBy"
private const val FINISHED_SECONDS = "finishedSeconds"
private const val FINISHED_PERCENT = "finishedPercent"
private const val BY_TIME = "time"
private const val BY_PERCENT = "percent"

private const val DEFAULT_ICON = "database"
private const val DEFAULT_REGION = "us"
private const val DEFAULT_BOOK_PROVIDER = "google"
private const val DEFAULT_PODCAST_PROVIDER = "itunes"
private const val DEFAULT_FINISHED_SECONDS = 30.0
private const val DEFAULT_FINISHED_PERCENT = 95.0
private const val SQUARE_RATIO = 1.0
private const val MAX_PERCENT = 100L

private val FINISHED_KEYS = setOf(FINISHED_BY, FINISHED_SECONDS, FINISHED_PERCENT)

private val BOOK_FLAGS =
    listOf(AUDIOBOOKS_ONLY, HIDE_SINGLE_BOOK_SERIES, LATER_BOOKS_ONLY, SKIP_ASIN, SKIP_ISBN)

private val SOURCE_LABELS =
    linkedMapOf(
        "absMetadata" to R.string.abs_source_abs_file,
        "opfFile" to R.string.abs_source_opf,
        "txtFiles" to R.string.abs_source_txt,
        "nfoFile" to R.string.abs_source_nfo,
        "audioMetatags" to R.string.abs_source_tags,
        "folderStructure" to R.string.abs_source_folders,
    )

private val SOURCES_HIGHEST_FIRST = SOURCE_LABELS.keys.toList()

private val SEARCH_REGIONS =
    listOf(
        "au",
        "br",
        "be",
        "by",
        "cz",
        "dk",
        "de",
        "ee",
        "es",
        "fr",
        "hr",
        "il",
        "it",
        "lu",
        "hu",
        "nl",
        "no",
        "nz",
        "at",
        "pl",
        "pt",
        "ru",
        "ch",
        "sk",
        "se",
        "vn",
        "ua",
        "gb",
        "us",
        "cn",
    )

internal fun absLibraryForm(mediaType: String, options: AbsLibraryFormOptions): ConfigFormSpec {
    val isPodcast = mediaType == ABS_MEDIA_TYPE_PODCAST
    val providers = if (isPodcast) options.providers.podcasts else options.providers.books
    val details =
        ConfigSection(
            title = R.string.library_options_title,
            fields =
                listOf(
                    TextInputField(
                        key = LIBRARY_NAME,
                        label = R.string.library_name_label,
                        required = true,
                    ),
                    ChoiceField(
                        key = LIBRARY_PROVIDER,
                        label = R.string.abs_library_provider,
                        options = providers.map { ChoiceOption(value = it.value, text = it.text) },
                    ),
                ),
        )
    val general =
        ConfigSection(
            title = R.string.library_options_title,
            fields =
                buildList {
                    add(
                        if (options.isWatcherDisabled) {
                            ReadOnlyField(
                                key = WATCHER_OFF,
                                label = R.string.abs_library_watch,
                                summary = R.string.abs_library_watch_off,
                            )
                        } else {
                            SwitchField(key = WATCH_FOLDERS, label = R.string.abs_library_watch)
                        },
                    )
                    add(SwitchField(key = SQUARE_COVERS, label = R.string.abs_library_square))
                    if (isPodcast) {
                        add(
                            ChoiceField(
                                key = SEARCH_REGION,
                                label = R.string.abs_library_region,
                                options = searchRegionOptions(),
                            ),
                        )
                    } else {
                        add(
                            SwitchField(
                                key = AUDIOBOOKS_ONLY,
                                label = R.string.abs_library_audiobooks_only,
                                summary = R.string.abs_library_audiobooks_only_help,
                            ),
                        )
                        add(
                            SwitchField(
                                key = HIDE_SINGLE_BOOK_SERIES,
                                label = R.string.abs_library_hide_single,
                                summary = R.string.abs_library_hide_single_help,
                            ),
                        )
                        add(
                            SwitchField(
                                key = LATER_BOOKS_ONLY,
                                label = R.string.abs_library_later_books,
                                summary = R.string.abs_library_later_books_help,
                            ),
                        )
                    }
                    add(
                        ChoiceField(
                            key = FINISHED_BY,
                            label = R.string.abs_library_finished_by,
                            options =
                                listOf(
                                    ChoiceOption(BY_TIME, R.string.abs_library_finished_time),
                                    ChoiceOption(
                                        BY_PERCENT,
                                        R.string.abs_library_finished_percent,
                                    ),
                                ),
                        ),
                    )
                    add(
                        NumberField(
                            key = FINISHED_SECONDS,
                            label = R.string.abs_library_finished_seconds_label,
                            summary = R.string.abs_library_finished_seconds_help,
                            visibleWhen = FieldCondition(FINISHED_BY, setOf(BY_TIME)),
                        ),
                    )
                    add(
                        NumberField(
                            key = FINISHED_PERCENT,
                            label = R.string.abs_library_finished_percent_label,
                            max = MAX_PERCENT,
                            visibleWhen = FieldCondition(FINISHED_BY, setOf(BY_PERCENT)),
                        ),
                    )
                    if (!isPodcast) {
                        add(
                            ReadOnlyField(
                                key = EBOOK_SCRIPTS,
                                label = R.string.abs_library_scripts,
                                summary = R.string.abs_library_scripts_help,
                            ),
                        )
                    }
                },
        )
    val bookSections =
        listOf(
            ConfigSection(
                title = R.string.abs_library_matching_title,
                fields =
                    listOf(
                        SwitchField(key = SKIP_ASIN, label = R.string.abs_library_skip_asin),
                        SwitchField(key = SKIP_ISBN, label = R.string.abs_library_skip_isbn),
                    ),
            ),
            ConfigSection(
                title = R.string.abs_library_sources,
                fields =
                    listOf(
                        ProviderListField(
                            key = DETAIL_SOURCES,
                            label = R.string.abs_library_sources,
                            providers = SOURCES_HIGHEST_FIRST,
                            selection = ProviderSelection.ENABLED_LIST,
                            selectionKey = DETAIL_SOURCES,
                            orderKey = DETAIL_SOURCES,
                            summary = R.string.abs_library_sources_help,
                            showLabel = false,
                            providerLabels = SOURCE_LABELS,
                            defaultOrder = SOURCES_HIGHEST_FIRST,
                        ),
                    ),
            ),
        )
    return ConfigFormSpec(
        id = "abs_library",
        title = R.string.libraries_title,
        sections = listOf(details, general) + if (isPodcast) emptyList() else bookSections,
    )
}

private fun searchRegionOptions(): List<ChoiceOption> =
    SEARCH_REGIONS.map { ChoiceOption(value = it, text = absRegionName(it)) }.sortedBy { it.text }

internal fun absRegionName(code: String): String {
    val country = code.uppercase(Locale.ROOT)
    val region = if (country == "UK") "GB" else country
    return Locale.Builder().setRegion(region).build().displayCountry
}

internal fun absLibraryDocument(library: Library): JsonObject =
    formDocument(
        name = library.name,
        provider = library.provider.orEmpty(),
        icon = library.icon ?: DEFAULT_ICON,
        settings = library.settings ?: LibrarySettings(),
    )

internal fun newAbsLibraryDocument(
    mediaType: String,
    options: AbsLibraryFormOptions,
): JsonObject {
    val isPodcast = mediaType == ABS_MEDIA_TYPE_PODCAST
    val providers = if (isPodcast) options.providers.podcasts else options.providers.books
    val fallback = if (isPodcast) DEFAULT_PODCAST_PROVIDER else DEFAULT_BOOK_PROVIDER
    return formDocument(
        name = "",
        provider = providers.firstOrNull()?.value ?: fallback,
        icon = DEFAULT_ICON,
        settings = LibrarySettings(),
    )
}

private fun formDocument(
    name: String,
    provider: String,
    icon: String,
    settings: LibrarySettings,
): JsonObject = buildJsonObject {
    val finishedPercent = settings.markAsFinishedPercentComplete
    val finishedSeconds = settings.markAsFinishedTimeRemaining
    val ratio = settings.coverAspectRatio ?: SQUARE_RATIO
    put(LIBRARY_NAME, name)
    put(LIBRARY_PROVIDER, provider)
    put(LIBRARY_ICON, icon)
    put(LIBRARY_SCHEDULE, settings.autoScanCronExpression.orEmpty())
    put(WATCH_FOLDERS, settings.disableWatcher != true)
    put(WATCHER_OFF, false)
    put(SQUARE_COVERS, ratio == SQUARE_RATIO)
    put(AUDIOBOOKS_ONLY, settings.audiobooksOnly == true)
    put(HIDE_SINGLE_BOOK_SERIES, settings.hideSingleBookSeries == true)
    put(LATER_BOOKS_ONLY, settings.onlyShowLaterBooksInContinueSeries == true)
    put(SKIP_ASIN, settings.skipMatchingMediaWithAsin == true)
    put(SKIP_ISBN, settings.skipMatchingMediaWithIsbn == true)
    put(EBOOK_SCRIPTS, settings.epubsAllowScriptedContent == true)
    put(SEARCH_REGION, settings.podcastSearchRegion ?: DEFAULT_REGION)
    put(FINISHED_BY, if (finishedPercent != null) BY_PERCENT else BY_TIME)
    put(FINISHED_SECONDS, numberJson(finishedSeconds ?: DEFAULT_FINISHED_SECONDS))
    put(FINISHED_PERCENT, numberJson(finishedPercent ?: DEFAULT_FINISHED_PERCENT))
    putJsonArray(DETAIL_SOURCES) {
        val sources = settings.metadataPrecedence?.reversed() ?: SOURCES_HIGHEST_FIRST
        sources.forEach { add(it) }
    }
}

private fun numberJson(value: Double): JsonPrimitive {
    val whole = value.toLong()
    return if (whole.toDouble() == value) JsonPrimitive(whole) else JsonPrimitive(value)
}

internal fun absLibraryChanges(
    document: JsonObject,
    changes: Map<String, JsonElement>,
    mediaType: String,
): JsonObject {
    val settings = buildJsonObject {
        changes.flag(WATCH_FOLDERS)?.let { put("disableWatcher", !it) }
        changes.flag(SQUARE_COVERS)?.let { put("coverAspectRatio", if (it) 1 else 0) }
        changes.text(LIBRARY_SCHEDULE)?.let { schedule ->
            put(
                "autoScanCronExpression",
                if (schedule.isBlank()) JsonNull else JsonPrimitive(schedule),
            )
        }
        if (changes.keys.any { it in FINISHED_KEYS }) {
            val values = document + changes
            val byPercent = values.text(FINISHED_BY) == BY_PERCENT
            put(
                "markAsFinishedPercentComplete",
                if (byPercent) values.getValue(FINISHED_PERCENT) else JsonNull,
            )
            put(
                "markAsFinishedTimeRemaining",
                if (byPercent) JsonNull else values.getValue(FINISHED_SECONDS),
            )
        }
        if (mediaType == ABS_MEDIA_TYPE_PODCAST) {
            changes[SEARCH_REGION]?.let { put("podcastSearchRegion", it) }
        } else {
            BOOK_FLAGS.forEach { key -> changes[key]?.let { put(key, it) } }
            (changes[DETAIL_SOURCES] as? JsonArray)?.let { sources ->
                put("metadataPrecedence", JsonArray(sources.reversed()))
            }
        }
    }
    return buildJsonObject {
        listOf(LIBRARY_NAME, LIBRARY_PROVIDER, LIBRARY_ICON).forEach { key ->
            changes[key]?.let { put(key, it) }
        }
        if (settings.isNotEmpty()) put("settings", settings)
    }
}

internal fun newAbsLibraryRequest(
    document: JsonObject,
    changes: Map<String, JsonElement>,
    mediaType: String,
    paths: List<String>,
): JsonObject {
    val values = document + changes - LIBRARY_SCHEDULE
    return JsonObject(
        absLibraryChanges(document, values, mediaType) +
            mapOf(
                "mediaType" to JsonPrimitive(mediaType),
                "folders" to
                    buildJsonArray {
                        paths.forEach { path -> addJsonObject { put("fullPath", path) } }
                    },
            ),
    )
}

internal fun ConfigFormUiState.carriedLibraryValues(): Map<String, JsonElement> =
    document.orEmpty() + changes - LIBRARY_PROVIDER

private fun Map<String, JsonElement>.flag(key: String): Boolean? =
    (this[key] as? JsonPrimitive)?.booleanOrNull

private fun Map<String, JsonElement>.text(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull

internal fun folderConflictRes(path: String, folders: List<String>): Int? {
    val picked = path.comparablePath()
    val used = folders.map { it.comparablePath() }
    return when {
        picked in used -> R.string.library_folder_duplicate
        used.any { it.startsWith("$picked/") } -> R.string.abs_library_folder_parent
        used.any { picked.startsWith("$it/") } -> R.string.abs_library_folder_inside
        else -> null
    }
}

internal fun isFolderInUse(path: String, folders: List<String>): Boolean {
    val picked = path.comparablePath()
    return folders.any { it.comparablePath() == picked }
}

private fun String.comparablePath(): String {
    val path = trim().replace('\\', '/').trimEnd('/')
    val isWindowsPath = path.getOrNull(1) == ':'
    return if (isWindowsPath) path.lowercase(Locale.ROOT) else path
}
