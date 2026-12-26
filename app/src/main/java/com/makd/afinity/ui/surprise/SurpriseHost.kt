package com.makd.afinity.ui.surprise

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.ui.tv.surprise.TvSurpriseWindow
import com.makd.afinity.ui.utils.LocalIsTelevision

@Immutable class SurpriseOpener(val isAvailable: Boolean, val open: (SurpriseScope) -> Unit)

@Composable
fun surpriseSheet(
    onItemClick: (AfinityItem) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
    onAudiobookshelfItemClick: (String) -> Unit = {},
    viewModel: SurpriseViewModel = hiltViewModel(),
): SurpriseOpener {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val onPickClick: (SurprisePick) -> Unit = { pick ->
        viewModel.close()
        when (val target = pick.target) {
            is SurpriseTarget.Item -> onItemClick(target.item)
            is SurpriseTarget.Album -> onAlbumClick(target.id)
            is SurpriseTarget.AudiobookshelfItem -> onAudiobookshelfItemClick(target.id)
        }
    }

    if (uiState.scope != null) {
        if (LocalIsTelevision.current) {
            TvSurpriseWindow(
                uiState = uiState,
                onTypeClick = viewModel::select,
                onShuffleClick = viewModel::shuffle,
                onPickClick = onPickClick,
                onDismiss = viewModel::close,
            )
        } else {
            SurpriseSheet(
                uiState = uiState,
                onTypeClick = viewModel::select,
                onShuffleClick = viewModel::shuffle,
                onPickClick = onPickClick,
                onDismiss = viewModel::close,
            )
        }
    }

    return SurpriseOpener(isAvailable = !isOffline, open = viewModel::open)
}
