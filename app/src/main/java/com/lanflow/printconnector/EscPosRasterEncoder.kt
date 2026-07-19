package com.lanflow.printconnector

/** Transport-neutral ESC/POS commands for application-rendered one-bit raster data. */
object EscPosRasterEncoder {
    enum class GsV0Mode(val commandByte: Int, val displayName: String) {
        NORMAL_BINARY(0, "ปกติ m=0"),
        NORMAL_ASCII(48, "ปกติ m=48 (compatibility)"),
        DOUBLE_WIDTH(1, "กว้าง 2 เท่า m=1"),
        DOUBLE_HEIGHT(2, "สูง 2 เท่า m=2"),
        QUADRUPLE(3, "กว้าง/สูง 2 เท่า m=3");

        companion object {
            fun fromStoredValue(value: String?): GsV0Mode =
                entries.firstOrNull { it.name == value } ?: NORMAL_BINARY
        }
    }

    fun initialize(): ByteArray = byteArrayOf(0x1B, 0x40)

    fun encodeRasterBand(
        widthBytes: Int,
        heightDots: Int,
        monochromeRows: ByteArray,
        mode: GsV0Mode = GsV0Mode.NORMAL_BINARY,
    ): ByteArray {
        require(widthBytes in 1..0xffff && heightDots in 1..0xffff)
        require(monochromeRows.size == widthBytes * heightDots)
        return byteArrayOf(
            0x1D, 0x76, 0x30, mode.commandByte.toByte(),
            (widthBytes and 0xff).toByte(), (widthBytes shr 8).toByte(),
            (heightDots and 0xff).toByte(), (heightDots shr 8).toByte(),
        ) + monochromeRows
    }

    fun finish(feedLines: Int, cut: Boolean): ByteArray {
        val feed = ByteArray(feedLines.coerceIn(0, 20)) { 0x0A }
        return if (cut) feed + byteArrayOf(0x1D, 0x56, 0x00) else feed
    }
}
