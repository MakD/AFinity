package com.makd.afinity.ui.tv.audio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle

@Composable
fun rememberTvNowPlaying(
    fromAfinity: TvNowPlaying.FromAfinity?,
    viewModel: TvOtherAppMusicViewModel = hiltViewModel(),
): TvNowPlaying? {
    val music by viewModel.music.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val progress = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.progress.collect { progress.floatValue = it }
        }
    }

    val fromOtherApp =
        remember(music, viewModel) {
            music?.let {
                TvNowPlaying.FromOtherApp(
                    music = it,
                    actions =
                        OtherAppMusicActions(
                            onOpen = viewModel::open,
                            onPlayPause = viewModel::playOrPause,
                            onNext = viewModel::skipToNext,
                            onPrevious = viewModel::skipToPrevious,
                        ),
                    progress = if (it.hasLength) progress::floatValue else null,
                )
            }
        }

    return when {
        fromAfinity == null -> fromOtherApp
        !fromAfinity.isPlaying && fromOtherApp?.isPlaying == true -> fromOtherApp
        else -> fromAfinity
    }
}
