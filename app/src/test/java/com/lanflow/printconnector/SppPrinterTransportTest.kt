package com.lanflow.printconnector

import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SppPrinterTransportTest {
    @Test
    fun cancellationClosesAttachedBlockingResource() {
        val owner = CancellableResourceOwner()
        val resource = RecordingCloseable()

        assertTrue(owner.attach(resource))
        owner.cancel()

        assertTrue(owner.isCancellationRequested)
        assertTrue(resource.closed)
    }

    @Test
    fun resourceAttachedAfterCancellationIsClosedImmediately() {
        val owner = CancellableResourceOwner()
        val resource = RecordingCloseable()

        owner.cancel()

        assertFalse(owner.attach(resource))
        assertTrue(resource.closed)
    }

    @Test
    fun sessionWritesBoundedChunks() = runBlocking {
        val output = RecordingOutputStream()
        val session = SppPrinterSession(output, chunkSize = 3, interChunkDelayMs = 0)

        session.write(byteArrayOf(1, 2, 3, 4, 5, 6, 7))

        assertEquals(listOf(3, 3, 1), output.writeSizes)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5, 6, 7), output.bytes.toByteArray())
    }

    @Test(expected = CancellationException::class)
    fun sessionChecksCancellationBeforeWriting() = runBlocking {
        val session = SppPrinterSession(
            output = ByteArrayOutputStream(),
            chunkSize = 256,
            interChunkDelayMs = 0,
            connectionCancelled = { true },
        )

        session.write(byteArrayOf(1))
    }

    private class RecordingCloseable : Closeable {
        var closed = false
        override fun close() {
            closed = true
        }
    }

    private class RecordingOutputStream : OutputStream() {
        val bytes = ByteArrayOutputStream()
        val writeSizes = mutableListOf<Int>()

        override fun write(value: Int) {
            bytes.write(value)
        }

        override fun write(buffer: ByteArray, offset: Int, length: Int) {
            writeSizes += length
            bytes.write(buffer, offset, length)
        }
    }
}
