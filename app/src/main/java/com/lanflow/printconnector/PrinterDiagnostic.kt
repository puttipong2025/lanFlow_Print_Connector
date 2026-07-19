package com.lanflow.printconnector

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

/** Short payload-free output that separates SPP/text behavior from GS v 0 raster behavior. */
object PrinterDiagnostic {
    private const val WIDTH_BYTES = 24
    private const val HEIGHT_DOTS = 40

    fun shortTest(mode: EscPosRasterEncoder.GsV0Mode, cut: Boolean = true): ByteArray {
        val raster = ByteArray(WIDTH_BYTES * HEIGHT_DOTS)
        for (y in 0 until HEIGHT_DOTS) {
            for (xByte in 0 until WIDTH_BYTES) {
                val border = y < 4 || y >= HEIGHT_DOTS - 4 || xByte == 0 || xByte == WIDTH_BYTES - 1
                val stripes = y in 12 until 28 && xByte % 4 < 2
                raster[y * WIDTH_BYTES + xByte] = if (border || stripes) 0xff.toByte() else 0x00
            }
        }

        return ByteArrayOutputStream().use { output ->
            output.write(EscPosRasterEncoder.initialize())
            output.write("LANFLOW SPP TEST\nTEXT OK\n".toByteArray(StandardCharsets.US_ASCII))
            output.write("GS V 0 ${mode.commandByte}\n".toByteArray(StandardCharsets.US_ASCII))
            output.write(EscPosRasterEncoder.encodeRasterBand(WIDTH_BYTES, HEIGHT_DOTS, raster, mode))
            output.write("\nEND\n".toByteArray(StandardCharsets.US_ASCII))
            output.write(EscPosRasterEncoder.finish(feedLines = 2, cut = cut))
            output.toByteArray()
        }
    }
}
