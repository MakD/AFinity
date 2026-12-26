package com.makd.afinity.ui.home

import com.makd.afinity.data.models.media.AfinityCollection
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.ui.downloads.DownloadedCategory

class HomeActions(
    val onItemClick: (AfinityItem) -> Unit,
    val onPlayClick: (AfinityItem) -> Unit,
    val onProfileClick: () -> Unit,
    val onSearchClick: () -> Unit,
    val onCalendarClick: () -> Unit,
    val onServerManagementClick: () -> Unit,
    val onLibraryClick: (AfinityCollection) -> Unit,
    val onDownloadedCategoryClick: (DownloadedCategory) -> Unit,
    val onMusicAlbumClick: (String) -> Unit,
    val onOpenMusicPlayer: () -> Unit,
    val onStudioClick: (String) -> Unit,
    val onFranchiseClick: (String) -> Unit,
    val onWatchPathClick: (String) -> Unit,
    val onCustomSectionClick: (String) -> Unit,
    val onSeriesClick: (String) -> Unit,
    val onPersonClick: (AfinityPerson) -> Unit,
    val onAbsItemClick: (String) -> Unit,
    val onOpenYourYear: (Int) -> Unit,
)
