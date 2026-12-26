package com.makd.afinity.ui.favorites.chips

import com.makd.afinity.data.models.media.LibraryFilterOptions
import java.util.UUID

data class MediaTypeChipsView<T>(
    val types: List<MediaTypeChip>,
    val selected: MediaTypeChip,
    val options: MediaTypeOptions,
    val available: LibraryFilterOptions,
    val facts: MediaTypeFactsEntry,
    val ids: Set<UUID>,
    val content: T,
)

internal fun <T> mediaTypeChipsView(
    types: List<MediaTypeChip>,
    saved: SavedMediaTypeChips,
    entries: Map<MediaTypeChip, MediaTypeFactsEntry>,
    itemsFor: (MediaTypeChip) -> List<Any>,
    arrange: (MediaTypeChip, MediaTypeOptions, MediaTypeFacts) -> T,
): MediaTypeChipsView<T>? {
    val selected = saved.selectedIn(types) ?: return null
    val items = itemsFor(selected)
    val entry = entries[selected] ?: MediaTypeFactsEntry()
    val available = items.availableFilters(entry.facts)
    val options = saved.optionsFor(selected, available, entry.facts.loaded)
    return MediaTypeChipsView(
        types = types,
        selected = selected,
        options = options,
        available = available,
        facts = entry,
        ids = items.itemIds(),
        content = arrange(selected, options, entry.facts),
    )
}
