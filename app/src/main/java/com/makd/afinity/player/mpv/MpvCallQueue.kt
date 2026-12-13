package com.makd.afinity.player.mpv

import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import timber.log.Timber

internal class MpvCallQueue(name: String = "mpv-calls") {
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, name).apply { isDaemon = true }
    }

    @Volatile private var closed = false

    @Volatile private var stuck = false

    fun post(label: String, block: () -> Unit) {
        if (closed) return
        try {
            executor.execute { runLogged(label, block) }
        } catch (_: RejectedExecutionException) {}
    }

    fun <T> read(label: String, timeoutMs: Long = READ_TIMEOUT_MS, block: () -> T?): T? {
        if (closed) return null
        val wasStuck = stuck
        val future =
            try {
                executor.submit<T?> { runLogged(label, block) }
            } catch (_: RejectedExecutionException) {
                return null
            }
        return try {
            future.get(if (wasStuck) 0L else timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            if (!wasStuck) Timber.w("mpv did not answer $label within $timeoutMs ms")
            stuck = true
            null
        } catch (e: ExecutionException) {
            Timber.w(e.cause, "mpv $label failed")
            null
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        }
    }

    fun awaitIdle(timeoutMs: Long): Boolean {
        if (!closed) return read("drain", timeoutMs) { true } == true
        return try {
            executor.awaitTermination(if (stuck) 0L else timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }
    }

    fun close(label: String, last: () -> Unit) {
        if (closed) return
        closed = true
        try {
            executor.execute { runLogged(label, last) }
        } catch (_: RejectedExecutionException) {}
        executor.shutdown()
    }

    private fun <T> runLogged(label: String, block: () -> T?): T? =
        try {
            block()
        } catch (e: RuntimeException) {
            Timber.w(e, "mpv $label failed")
            null
        } finally {
            stuck = false
        }

    companion object {
        const val READ_TIMEOUT_MS = 1_000L
    }
}
