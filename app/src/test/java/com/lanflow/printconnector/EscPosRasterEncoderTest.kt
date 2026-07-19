package com.lanflow.printconnector

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class EscPosRasterEncoderTest {
    @Test fun `initializes printer at document start`() {
        assertArrayEquals(byteArrayOf(0x1B, 0x40), EscPosRasterEncoder.initialize())
    }

    @Test fun `wraps monochrome rows in GS v 0 command`() {
        val encoded = EscPosRasterEncoder.encodeRasterBand(2, 1, byteArrayOf(0x55, 0xAA.toByte()))
        assertEquals(10, encoded.size)
        assertArrayEquals(byteArrayOf(0x1D, 0x76, 0x30, 0x00, 0x02, 0x00, 0x01, 0x00, 0x55, 0xAA.toByte()), encoded)
    }

    @Test fun `writes selected GS v 0 mode byte`() {
        val encoded = EscPosRasterEncoder.encodeRasterBand(
            widthBytes = 1,
            heightDots = 1,
            monochromeRows = byteArrayOf(0xff.toByte()),
            mode = EscPosRasterEncoder.GsV0Mode.NORMAL_ASCII,
        )

        assertEquals(48.toByte(), encoded[3])
    }
}
