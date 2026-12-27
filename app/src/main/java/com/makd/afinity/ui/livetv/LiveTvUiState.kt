package com.makd.afinity.ui.livetv

import com.makd.afinity.data.repository.livetv.LiveTvRows

data class LiveTvUiState(
    val isLoading: Boolean = true,
    val hasLiveTvAccess: Boolean = false,
    val accessCheckFailed: Boolean = false,
    val rows: LiveTvRows = LiveTvRows(),
)
