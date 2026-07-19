package com.lanflow.printconnector

import android.graphics.Bitmap

object BitmapEscPosEncoder {
    const val DEFAULT_THRESHOLD = 180
    const val DEFAULT_BOTTOM_GUARD_DOTS = 32
    const val DEFAULT_BAND_HEIGHT_DOTS = 256

    data class RasterBand(val startY: Int, val heightDots: Int)

    fun printableHeight(
        bitmap: Bitmap,
        threshold: Int = DEFAULT_THRESHOLD,
        bottomGuardDots: Int = DEFAULT_BOTTOM_GUARD_DOTS,
    ): Int = printableHeightRows(bitmap.width, bitmap.height, threshold, bottomGuardDots) { y, row ->
        bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
    }

    /**
     * Finds the last row containing printable ink and preserves a small white guard after it.
     * Leading whitespace is intentionally retained because it may be part of the browser layout.
     */
    fun printableHeightRows(
        widthDots: Int,
        heightDots: Int,
        threshold: Int = DEFAULT_THRESHOLD,
        bottomGuardDots: Int = DEFAULT_BOTTOM_GUARD_DOTS,
        readRow: (y: Int, destination: IntArray) -> Unit,
    ): Int {
        require(widthDots > 0 && heightDots > 0)
        require(threshold in 0..255)
        require(bottomGuardDots >= 0)
        val pixels = IntArray(widthDots)

        for (y in heightDots - 1 downTo 0) {
            readRow(y, pixels)
            if (pixels.any { isPrintableInk(it, threshold) }) {
                return (y + 1 + bottomGuardDots).coerceAtMost(heightDots)
            }
        }

        // A blank PDF page should not feed the complete 200 mm media height.
        return bottomGuardDots.coerceIn(1, heightDots)
    }

    fun bands(heightDots: Int, maxBandHeightDots: Int = DEFAULT_BAND_HEIGHT_DOTS): List<RasterBand> {
        require(heightDots > 0)
        require(maxBandHeightDots > 0)
        return buildList {
            var startY = 0
            while (startY < heightDots) {
                val bandHeight = minOf(maxBandHeightDots, heightDots - startY)
                add(RasterBand(startY, bandHeight))
                startY += bandHeight
            }
        }
    }

    fun encodeBand(
        bitmap: Bitmap,
        band: RasterBand,
        threshold: Int = DEFAULT_THRESHOLD,
        mode: EscPosRasterEncoder.GsV0Mode = EscPosRasterEncoder.GsV0Mode.NORMAL_BINARY,
    ): ByteArray {
        require(band.startY >= 0 && band.heightDots > 0)
        require(band.startY + band.heightDots <= bitmap.height)
        return encodeRows(bitmap.width, band.heightDots, threshold, mode) { relativeY, row ->
            bitmap.getPixels(
                row,
                0,
                bitmap.width,
                0,
                band.startY + relativeY,
                bitmap.width,
                1,
            )
        }
    }

    /** Pure row-based core so raster packing can be unit-tested without Android Bitmap stubs. */
    fun encodeRows(
        widthDots: Int,
        heightDots: Int,
        threshold: Int = DEFAULT_THRESHOLD,
        mode: EscPosRasterEncoder.GsV0Mode = EscPosRasterEncoder.GsV0Mode.NORMAL_BINARY,
        readRow: (y: Int, destination: IntArray) -> Unit,
    ): ByteArray {
        require(widthDots > 0 && heightDots > 0)
        require(threshold in 0..255)
        val widthBytes = (widthDots + 7) / 8
        val oneBitRows = ByteArray(widthBytes * heightDots)
        val pixels = IntArray(widthDots)

        for (y in 0 until heightDots) {
            readRow(y, pixels)
            for (x in 0 until widthDots) {
                if (isPrintableInk(pixels[x], threshold)) {
                    val index = y * widthBytes + (x / 8)
                    oneBitRows[index] = (oneBitRows[index].toInt() or (0x80 ushr (x % 8))).toByte()
                }
            }
        }

        return EscPosRasterEncoder.encodeRasterBand(widthBytes, heightDots, oneBitRows, mode)
    }

    private fun isPrintableInk(color: Int, threshold: Int): Boolean {
        val alpha = (color ushr 24) and 0xff
        val red = (color ushr 16) and 0xff
        val green = (color ushr 8) and 0xff
        val blue = color and 0xff
        val luminance = (red * 299 + green * 587 + blue * 114) / 1000
        return alpha > 0 && luminance < threshold
    }
}
