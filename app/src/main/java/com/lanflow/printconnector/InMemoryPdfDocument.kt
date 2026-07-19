package com.lanflow.printconnector

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.ProxyFileDescriptorCallback
import android.os.storage.StorageManager
import android.system.ErrnoException
import android.system.OsConstants
import java.io.Closeable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * RAM-only PDF backing store that turns a possibly non-seekable spooler pipe into seekable
 * descriptors for PdfRenderer. No app-owned PDF file is created.
 */
internal class InMemoryPdfDocument private constructor(
    context: Context,
    private val bytes: ByteArray,
) : Closeable {
    val sizeBytes: Int
        get() = bytes.size

    companion object {
        const val MAX_PDF_BYTES = 16 * 1024 * 1024

        fun readFrom(
            context: Context,
            source: ParcelFileDescriptor,
            declaredSize: Long,
        ): InMemoryPdfDocument {
            val bytes = ParcelFileDescriptor.AutoCloseInputStream(source).use { input ->
                BoundedPdfReader.read(input, declaredSize, MAX_PDF_BYTES)
            }
            return try {
                InMemoryPdfDocument(context.applicationContext, bytes)
            } catch (error: Throwable) {
                bytes.fill(0)
                throw error
            }
        }
    }

    private val storageManager = requireNotNull(context.getSystemService(StorageManager::class.java)) {
        "Android StorageManager is unavailable"
    }
    private val callbackThread = HandlerThread("lanflow-pdf-proxy").apply { start() }
    private val callbackHandler = Handler(callbackThread.looper)
    private val closed = AtomicBoolean(false)
    private val openDescriptors = ConcurrentHashMap.newKeySet<ParcelFileDescriptor>()

    fun openDescriptor(): ParcelFileDescriptor {
        check(!closed.get()) { "In-memory PDF is closed" }
        val descriptorRef = AtomicReference<ParcelFileDescriptor?>()
        val callback = object : ProxyFileDescriptorCallback() {
            override fun onGetSize(): Long = synchronized(bytes) {
                ensureOpen("getSize")
                bytes.size.toLong()
            }

            override fun onRead(offset: Long, size: Int, data: ByteArray): Int = synchronized(bytes) {
                ensureOpen("read")
                if (offset < 0 || offset > Int.MAX_VALUE) {
                    throw ErrnoException("read", OsConstants.EINVAL)
                }
                val start = offset.toInt()
                if (start >= bytes.size) return@synchronized 0
                val count = minOf(size, data.size, bytes.size - start)
                bytes.copyInto(data, destinationOffset = 0, startIndex = start, endIndex = start + count)
                count
            }

            override fun onWrite(offset: Long, size: Int, data: ByteArray): Int {
                throw ErrnoException("write", OsConstants.EBADF)
            }

            override fun onFsync() = Unit

            override fun onRelease() {
                descriptorRef.get()?.let(openDescriptors::remove)
            }

            private fun ensureOpen(operation: String) {
                if (closed.get()) throw ErrnoException(operation, OsConstants.EBADF)
            }
        }

        val descriptor = storageManager.openProxyFileDescriptor(
            ParcelFileDescriptor.MODE_READ_ONLY,
            callback,
            callbackHandler,
        )
        descriptorRef.set(descriptor)
        openDescriptors += descriptor
        if (closed.get()) {
            openDescriptors.remove(descriptor)
            descriptor.close()
            error("In-memory PDF was closed while opening a descriptor")
        }
        return descriptor
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        openDescriptors.toList().forEach { descriptor -> runCatching { descriptor.close() } }
        openDescriptors.clear()
        synchronized(bytes) { bytes.fill(0) }
        callbackThread.quitSafely()
    }
}
