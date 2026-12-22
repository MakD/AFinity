package com.makd.afinity.data.repository.home

import com.makd.afinity.data.models.CustomSectionExport
import com.makd.afinity.data.models.DiscoveryExport
import com.makd.afinity.data.models.HomePayload

internal data class SyncedHomeLayout(val revision: Long, val layout: HomePayload)

internal fun HomePayload.isDefaultLayout(): Boolean =
    customSections.isEmpty() && hiddenRows.isEmpty() && discovery == DiscoveryExport()

internal fun HomePayload.withoutRows(notOnThisDevice: Set<String>): HomePayload =
    copy(hiddenRows = hiddenRows.filterNot { it in notOnThisDevice }.sorted())

internal fun mergeFirstSync(
    server: HomePayload,
    local: HomePayload,
    keepLocalSettings: Boolean,
): HomePayload {
    val serverIds = server.customSections.mapNotNullTo(HashSet()) { it.id }
    val added = local.customSections.filterNot { it.id != null && it.id in serverIds }
    val merged = server.copy(customSections = server.customSections + added)
    if (!keepLocalSettings) return merged
    return merged.copy(
        hiddenRows = local.hiddenRows.ifEmpty { server.hiddenRows },
        discovery = if (local.discovery != DiscoveryExport()) local.discovery else server.discovery,
    )
}

internal fun sectionsForUpload(
    local: List<CustomSectionExport>,
    server: List<CustomSectionExport>,
    readable: (CustomSectionExport) -> Boolean,
): List<CustomSectionExport> {
    val localIds = local.mapNotNullTo(HashSet()) { it.id }
    return local + server.filter { !readable(it) && it.id !in localIds }
}

internal fun hiddenRowsForUpload(
    localHidden: Collection<String>,
    serverHidden: Collection<String>,
    notOnThisDevice: Set<String>,
): List<String> =
    (localHidden.filterNot { it in notOnThisDevice } +
            serverHidden.filter { it in notOnThisDevice })
        .distinct()
        .sorted()
