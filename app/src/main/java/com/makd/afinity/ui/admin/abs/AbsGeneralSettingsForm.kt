package com.makd.afinity.ui.admin.abs

import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsSearchProvider
import com.makd.afinity.data.models.audiobookshelf.ServerSettings
import com.makd.afinity.ui.admin.config.ChoiceField
import com.makd.afinity.ui.admin.config.ChoiceOption
import com.makd.afinity.ui.admin.config.ConfigFormSpec
import com.makd.afinity.ui.admin.config.ConfigSection
import com.makd.afinity.ui.admin.config.FieldCondition
import com.makd.afinity.ui.admin.config.ReadOnlyField
import com.makd.afinity.ui.admin.config.SwitchField
import com.makd.afinity.ui.admin.config.TextListField
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

private const val STORE_COVERS = "storeCoverWithItem"
private const val STORE_METADATA = "storeMetadataWithItem"
private const val PARSE_SUBTITLES = "scannerParseSubtitle"
private const val FIND_COVERS = "scannerFindCovers"
private const val COVER_PROVIDER = "scannerCoverProvider"
private const val PREFER_MATCHED = "scannerPreferMatchedMetadata"
private const val WATCH_LIBRARIES = "watchLibraries"
private const val IGNORE_PREFIXES = "sortingIgnorePrefix"
private const val SORTING_PREFIXES = "sortingPrefixes"
private const val ALLOWED_ORIGINS = "allowedOrigins"
private const val CHROMECAST = "chromecastEnabled"
private const val IFRAME = "allowIframe"
private const val HOME_SHELVES = "homeShelves"
private const val LIBRARY_SHELVES = "libraryShelves"
private const val DATE_FORMAT = "dateFormat"
private const val TIME_FORMAT = "timeFormat"
private const val LANGUAGE = "language"

private const val DEFAULT_COVER_PROVIDER = "google"
private const val STANDARD_SHELF_VIEW = 0
private const val MONTH_NAME = "MMM"

private val TIME_FORMAT_LABELS =
    mapOf(
        "h:mma" to R.string.abs_general_time_12,
        "HH:mm" to R.string.abs_general_time_24,
    )

private val WHEN_ON = setOf(true.toString())

internal fun absGeneralSettingsForm(coverProviders: List<AbsSearchProvider>): ConfigFormSpec =
    ConfigFormSpec(
        id = "abs_general",
        title = R.string.config_general_title,
        sections =
            listOf(
                ConfigSection(
                    title = R.string.abs_general_storage,
                    fields =
                        listOf(
                            SwitchField(
                                key = STORE_COVERS,
                                label = R.string.abs_general_store_covers,
                                summary = R.string.abs_general_store_covers_help,
                            ),
                            SwitchField(
                                key = STORE_METADATA,
                                label = R.string.abs_general_store_metadata,
                                summary = R.string.abs_general_store_metadata_help,
                            ),
                        ),
                ),
                scannerSection(coverProviders),
                ConfigSection(
                    title = R.string.abs_general_sorting,
                    fields =
                        listOf(
                            SwitchField(
                                key = IGNORE_PREFIXES,
                                label = R.string.abs_general_ignore_prefixes,
                                summary = R.string.abs_general_ignore_prefixes_help,
                            ),
                            TextListField(
                                key = SORTING_PREFIXES,
                                label = R.string.abs_general_prefixes,
                                normalize = ::normalizedPrefix,
                                summary = R.string.abs_general_prefixes_help,
                                requiredText = R.string.abs_general_prefixes_required,
                                visibleWhen = FieldCondition(IGNORE_PREFIXES, WHEN_ON),
                            ),
                        ),
                ),
                ConfigSection(
                    title = R.string.abs_general_security,
                    fields =
                        listOf(
                            TextListField(
                                key = ALLOWED_ORIGINS,
                                label = R.string.abs_general_origins,
                                normalize = ::normalizedOrigin,
                                summary = R.string.abs_general_origins_help,
                                invalidText = R.string.abs_general_origin_invalid,
                                isAddress = true,
                            ),
                        ),
                ),
                websiteSection(),
            ),
    )

private fun scannerSection(coverProviders: List<AbsSearchProvider>): ConfigSection =
    ConfigSection(
        title = R.string.abs_general_scanner,
        fields =
            listOf(
                SwitchField(
                    key = PARSE_SUBTITLES,
                    label = R.string.abs_general_parse_subtitles,
                    summary = R.string.abs_general_parse_subtitles_help,
                ),
                SwitchField(
                    key = FIND_COVERS,
                    label = R.string.abs_general_find_covers,
                    summary = R.string.abs_general_find_covers_help,
                ),
                ChoiceField(
                    key = COVER_PROVIDER,
                    label = R.string.abs_general_cover_provider,
                    options =
                        coverProviders.map { provider ->
                            ChoiceOption(
                                value = provider.value,
                                text = provider.text.replaceFirstChar { it.titlecase() },
                            )
                        },
                    visibleWhen = FieldCondition(FIND_COVERS, WHEN_ON),
                ),
                SwitchField(
                    key = PREFER_MATCHED,
                    label = R.string.abs_general_prefer_matched,
                    summary = R.string.abs_general_prefer_matched_help,
                ),
                SwitchField(
                    key = WATCH_LIBRARIES,
                    label = R.string.abs_general_watch,
                    summary = R.string.abs_general_watch_help,
                ),
            ),
    )

private fun websiteSection(): ConfigSection =
    ConfigSection(
        title = R.string.abs_general_website,
        note = R.string.abs_general_website_note,
        fields =
            listOf(
                ReadOnlyField(key = CHROMECAST, label = R.string.abs_general_chromecast),
                ReadOnlyField(key = IFRAME, label = R.string.abs_general_iframe),
                ReadOnlyField(key = HOME_SHELVES, label = R.string.abs_general_home_shelves),
                ReadOnlyField(key = LIBRARY_SHELVES, label = R.string.abs_general_library_shelves),
                ReadOnlyField(key = DATE_FORMAT, label = R.string.abs_general_date_format),
                ReadOnlyField(
                    key = TIME_FORMAT,
                    label = R.string.abs_general_time_format,
                    valueLabels = TIME_FORMAT_LABELS,
                ),
                ReadOnlyField(key = LANGUAGE, label = R.string.config_metadata_language),
            ),
    )

internal fun absGeneralSettingsDocument(settings: ServerSettings): JsonObject = buildJsonObject {
    put(STORE_COVERS, settings.storeCoverWithItem == true)
    put(STORE_METADATA, settings.storeMetadataWithItem == true)
    put(PARSE_SUBTITLES, settings.scannerParseSubtitle == true)
    put(FIND_COVERS, settings.scannerFindCovers == true)
    put(COVER_PROVIDER, settings.scannerCoverProvider ?: DEFAULT_COVER_PROVIDER)
    put(PREFER_MATCHED, settings.scannerPreferMatchedMetadata == true)
    put(WATCH_LIBRARIES, settings.scannerDisableWatcher != true)
    put(IGNORE_PREFIXES, settings.sortingIgnorePrefix == true)
    putJsonArray(SORTING_PREFIXES) { settings.sortingPrefixes.orEmpty().forEach { add(it) } }
    putJsonArray(ALLOWED_ORIGINS) { settings.allowedOrigins.orEmpty().forEach { add(it) } }
    put(CHROMECAST, settings.chromecastEnabled == true)
    put(IFRAME, settings.allowIframe == true)
    put(HOME_SHELVES, settings.homeBookshelfView == STANDARD_SHELF_VIEW)
    put(LIBRARY_SHELVES, settings.bookshelfView == STANDARD_SHELF_VIEW)
    put(DATE_FORMAT, settings.dateFormat.orEmpty().shownDateFormat())
    put(TIME_FORMAT, settings.timeFormat.orEmpty())
    put(LANGUAGE, settings.language.orEmpty().languageName())
}

internal fun absGeneralSettingsChanges(changes: Map<String, JsonElement>): JsonObject =
    buildJsonObject {
        changes.forEach { (key, value) ->
            when (key) {
                SORTING_PREFIXES -> Unit
                WATCH_LIBRARIES ->
                    (value as? JsonPrimitive)?.booleanOrNull?.let { isWatching ->
                        put("scannerDisableWatcher", !isWatching)
                    }
                else -> put(key, value)
            }
        }
    }

internal fun absSortingPrefixChange(
    document: JsonObject,
    changes: Map<String, JsonElement>,
): List<String>? {
    val isIgnoring = (changes[IGNORE_PREFIXES] ?: document[IGNORE_PREFIXES]) as? JsonPrimitive
    if (isIgnoring?.booleanOrNull != true) return null
    return (changes[SORTING_PREFIXES] as? JsonArray)?.mapNotNull {
        (it as? JsonPrimitive)?.contentOrNull
    }
}

private fun normalizedPrefix(text: String): String? =
    text.trim().lowercase(Locale.ROOT).ifEmpty { null }

private fun normalizedOrigin(text: String): String? {
    val origin = text.trim().lowercase(Locale.ROOT)
    val address =
        try {
            URI(origin)
        } catch (_: URISyntaxException) {
            return null
        }
    return origin.takeIf { address.scheme != null && !address.rawAuthority.isNullOrEmpty() }
}

private fun String.shownDateFormat(): String =
    if (MONTH_NAME in this) this else uppercase(Locale.ROOT)

private fun String.languageName(): String =
    if (isEmpty()) this else Locale.forLanguageTag(this).displayName.ifEmpty { this }
