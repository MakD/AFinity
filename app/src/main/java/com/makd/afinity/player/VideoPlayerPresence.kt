package com.makd.afinity.player

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

@Singleton
class VideoPlayerPresence @Inject constructor() {
    private val openPlayers = MutableStateFlow(0)

    val isOpen: Boolean
        get() = openPlayers.value > 0

    fun opened() = openPlayers.update { it + 1 }

    fun closed() = openPlayers.update { (it - 1).coerceAtLeast(0) }

    suspend fun awaitClosed() {
        openPlayers.first { it == 0 }
    }
}
