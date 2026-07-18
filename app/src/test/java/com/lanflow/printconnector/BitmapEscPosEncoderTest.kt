package com.lanflow.printconnector

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class BitmapEscPosEncoderTest {
    @Test
    fun packsBlackPixelsMostSignificantBitFirst() {
        val pixels = intArrayOf(
            0xff000000.toInt(),
            0xffffffff.toInt(),
            0xff000000.toInt(),
            0xffffffff.toInt(),
            0xff000000.toInt(),
            0xffffffff.toInt(),
            0xff000000.toInt(),
            0xffffffff.toInt(),
        )

        val result = BitmapEscPosEncoder.encodeRows(8, 1) { _, destination ->
            pixels.copyInto(destination)
        }

        assertArrayEquals(
            byteArrayOf(0x1d, 0x76, 0x30, 0x00, 0x01, 0x00, 0x01, 0x00),
            result.copyOfRange(0, 8),
        )
        assertEquals(0xaa.toByte(), result[8])
    }

    @Test
    fun transparentPixelsRemainWhite() {
        val result = BitmapEscPosEncoder.encodeRows(1, 1) { _, destination ->
            destination[0] = 0x00000000
        }

        assertEquals(0x00.toByte(), result[8])
    }

    @Test
    fun trimsTrailingWhiteRowsAndKeepsBottomGuard() {
        val rows = MutableList(20) { IntArray(8) { 0xffffffff.toInt() } }
        rows[3][2] = 0xff000000.toInt()

        val height = BitmapEscPosEncoder.printableHeightRows(
            widthDots = 8,
            heightDots = rows.size,
            bottomGuardDots = 4,
        ) { y, destination -> rows[y].copyInto(destination) }

        assertEquals(8, height)
    }

    @Test
    fun blankPageUsesOnlyBottomGuardInsteadOfFullMediaHeight() {
        val height = BitmapEscPosEncoder.printableHeightRows(
            widthDots = 8,
            heightDots = 1_600,
            bottomGuardDots = 32,
        ) { _, destination -> destination.fill(0xffffffff.toInt()) }

        assertEquals(32, height)
    }

    @Test
    fun contentNearBottomPreservesFullPageHeight() {
        val height = BitmapEscPosEncoder.printableHeightRows(
            widthDots = 1,
            heightDots = 20,
            bottomGuardDots = 4,
        ) { y, destination ->
            destination[0] = if (y == 19) 0xff000000.toInt() else 0xffffffff.toInt()
        }

        assertEquals(20, height)
    }

    @Test
    fun splitsPrintableHeightIntoBoundedBands() {
        assertEquals(
            listOf(
                BitmapEscPosEncoder.RasterBand(0, 256),
                BitmapEscPosEncoder.RasterBand(256, 256),
                BitmapEscPosEncoder.RasterBand(512, 88),
            ),
            BitmapEscPosEncoder.bands(heightDots = 600, maxBandHeightDots = 256),
        )
    }
}
