package com.makd.afinity.util

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import timber.log.Timber

private val HOME_ADDRESS_RETRY_DELAYS = listOf(5.seconds, 20.seconds, 60.seconds)

suspend fun retryHomeAddress(logTag: String, moveToHomeAddress: suspend () -> Boolean) {
    for (wait in HOME_ADDRESS_RETRY_DELAYS) {
        delay(wait)
        try {
            if (moveToHomeAddress()) {
                Timber.d("$logTag: Moved back to the home address")
                return
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "$logTag: Could not check the home address")
        }
    }
}
