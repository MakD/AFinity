package com.makd.afinity.data.manager

import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.exception.TimeoutException

@Singleton
class ConnectionFailureSignal @Inject constructor() {
    private val _events =
        MutableSharedFlow<Unit>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    fun report(error: Throwable) {
        if (error.isConnectionFailure()) _events.tryEmit(Unit)
    }
}

internal fun Throwable.isConnectionFailure(): Boolean {
    if (this is InvalidStatusException) return false
    if (this is TimeoutException) return true
    return generateSequence(this) { it.cause }.take(MAX_CAUSE_DEPTH).any { it is IOException }
}

private const val MAX_CAUSE_DEPTH = 8
