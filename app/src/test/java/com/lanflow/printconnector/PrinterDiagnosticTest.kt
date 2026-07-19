package com.lanflow.printconnector

import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrinterDiagnosticTest {
    @Test
    fun shortTestContainsTextSelectedRasterModeAndCut() {
        val bytes = PrinterDiagnostic.shortTest(EscPosRasterEncoder.GsV0Mode.NORMAL_ASCII)
        val text = String(bytes, StandardCharsets.ISO_8859_1)

        assertTrue(text.contains("LANFLOW SPP TEST\nTEXT OK\nGS V 0 48\n"))
        assertTrue(bytes.indexOfSubsequence(byteArrayOf(0x1d, 0x76, 0x30, 48, 24, 0, 40, 0)) >= 0)
        assertEquals(0x1d, bytes[bytes.lastIndex - 2].toInt())
        assertEquals(0x56, bytes[bytes.lastIndex - 1].toInt())
        assertEquals(0x00, bytes.last().toInt())
    }

    private fun ByteArray.indexOfSubsequence(needle: ByteArray): Int {
        if (needle.isEmpty() || needle.size > size) return -1
        for (start in 0..size - needle.size) {
            if (needle.indices.all { index -> this[start + index] == needle[index] }) return start
        }
        return -1
    }
}
