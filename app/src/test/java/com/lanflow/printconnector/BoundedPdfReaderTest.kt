package com.lanflow.printconnector

import java.io.ByteArrayInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Test

class BoundedPdfReaderTest {
    @Test
    fun readsUnknownLengthStreamWithinLimit() {
        val pdf = "%PDF-1.4\nsynthetic".toByteArray()

        val result = BoundedPdfReader.read(ByteArrayInputStream(pdf), declaredSize = 0, maxBytes = 1024)

        assertArrayEquals(pdf, result)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDeclaredSizeAboveLimitBeforeAllocation() {
        BoundedPdfReader.read(ByteArrayInputStream(byteArrayOf(1)), declaredSize = 1025, maxBytes = 1024)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsStreamThatGrowsAboveLimit() {
        BoundedPdfReader.read(ByteArrayInputStream(ByteArray(1025)), declaredSize = 0, maxBytes = 1024)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyStream() {
        BoundedPdfReader.read(ByteArrayInputStream(byteArrayOf()), declaredSize = 0, maxBytes = 1024)
    }
}
