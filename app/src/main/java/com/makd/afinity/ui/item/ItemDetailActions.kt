package com.makd.afinity.ui.item

import com.makd.afinity.data.models.curated.CuratedList
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.music.AfinityArtist
import com.makd.afinity.ui.item.components.shared.PlaybackSelection

class ItemDetailActions(
    val onPlayClick: (AfinityItem, PlaybackSelection?) -> Unit,
    val onItemClick: (AfinityItem) -> Unit,
    val onSeriesClick: (String) -> Unit,
    val onSeasonClick: (AfinitySeason) -> Unit,
    val onPersonClick: (AfinityPerson) -> Unit,
    val onNavigateToSeerrMedia: (SearchResultItem) -> Unit,
    val onCuratedListClick: (CuratedList) -> Unit,
    val onMusicArtistClick: (AfinityArtist) -> Unit,
    val onMusicAlbumClick: (String) -> Unit,
    val onEditMetadataClick: (String) -> Unit,
    val onEditImagesClick: (itemId: String, seriesId: String?) -> Unit,
    val onIdentifyClick: (itemId: String, itemType: String) -> Unit,
    val onItemDeleted: () -> Unit,
    val onShowSnackbar: (String) -> Unit,
    val onCollectionCreated: (collectionId: String, message: String) -> Unit,
)
