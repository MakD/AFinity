package com.makd.afinity.util

import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageResult
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class CancelledLoadInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val result = chain.proceed()
        if (result is ErrorResult) currentCoroutineContext().ensureActive()
        return result
    }
}
