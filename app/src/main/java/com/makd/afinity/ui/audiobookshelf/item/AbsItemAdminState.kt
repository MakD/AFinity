package com.makd.afinity.ui.audiobookshelf.item

import androidx.annotation.StringRes

data class AbsItemRights(
    val canUpdate: Boolean = false,
    val canDelete: Boolean = false,
    val canScan: Boolean = false,
    val canSeeFiles: Boolean = false,
    val canUseAudioTools: Boolean = false,
    val canShare: Boolean = false,
)

data class AbsItemMessage(
    @param:StringRes val textRes: Int,
    val itemTitle: String? = null,
    val serverText: String? = null,
)

data class AbsItemAdminState(
    val isScanning: Boolean = false,
    val isDeleteOpen: Boolean = false,
    val isDeleting: Boolean = false,
    @param:StringRes val deleteErrorRes: Int? = null,
    val isRemoved: Boolean = false,
    val message: AbsItemMessage? = null,
)
