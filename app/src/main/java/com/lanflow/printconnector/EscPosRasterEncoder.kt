package com.lanflow.printconnector

/** Transport-neutral ESC/POS commands for application-rendered one-bit raster data. */
object EscPosRasterEncoder {
    fun initialize(): ByteArray = byteArrayOf(0x1B, 0x40)

    fun encodeRasterBand(widthBytes: Int, heightDots: Int, monochromeRows: ByteArray): ByteArray {
        require(widthBytes in 1..0xffff && heightDots in 1..0xffff)
        require(monochromeRows.size == widthBytes * heightDots)
        return byteArrayOf(0x1D, 0x76, 0x30, 0x00, (widthBytes and 0xff).toByte(), (widthBytes shr 8).toByte(), (heightDots and 0xff).toByte(), (heightDots shr 8).toByte()) + monochromeRows
    }

    fun finish(feedLines: Int, cut: Boolean): ByteArray {
        val feed = ByteArray(feedLines.coerceIn(0, 20)) { 0x0A }
        return if (cut) feed + byteArrayOf(0x1D, 0x56, 0x00) else feed
    }
}
