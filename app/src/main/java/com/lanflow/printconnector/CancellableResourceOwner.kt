package com.lanflow.printconnector

import java.io.Closeable
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Owns at most one blocking resource and closes it when cancellation is requested. */
internal class CancellableResourceOwner {
    private val cancelled = AtomicBoolean(false)
    private val active = AtomicReference<Closeable?>(null)

    val isCancellationRequested: Boolean
        get() = cancelled.get()

    fun attach(resource: Closeable): Boolean {
        if (cancelled.get()) {
            resource.closeQuietly()
            return false
        }
        check(active.compareAndSet(null, resource)) { "A blocking resource is already active" }
        if (cancelled.get()) {
            if (active.compareAndSet(resource, null)) resource.closeQuietly()
            return false
        }
        return true
    }

    fun release(resource: Closeable) {
        active.compareAndSet(resource, null)
    }

    fun cancel() {
        cancelled.set(true)
        active.getAndSet(null)?.closeQuietly()
    }

    private fun Closeable.closeQuietly() {
        runCatching { close() }
    }
}
