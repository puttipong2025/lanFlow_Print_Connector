package com.lanflow.printconnector

import java.io.ByteArrayOutputStream
import java.io.InputStream

internal object BoundedPdfReader {
    fun read(input: InputStream, declaredSize: Long, maxBytes: Int): ByteArray {
        require(maxBytes > 0)
        require(declaredSize <= maxBytes || declaredSize <= 0L) {
            "PDF exceeds the ${maxBytes / (1024 * 1024)} MB in-memory limit"
        }

        val initialCapacity = declaredSize
            .takeIf { it in 1..maxBytes.toLong() }
            ?.toInt()
            ?: minOf(32 * 1024, maxBytes)
        val output = ByteArrayOutputStream(initialCapacity)
        val buffer = ByteArray(32 * 1024)
        var total = 0

        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            require(total <= maxBytes - count) {
                "PDF exceeds the ${maxBytes / (1024 * 1024)} MB in-memory limit"
            }
            output.write(buffer, 0, count)
            total += count
        }

        require(total > 0) { "PDF data is empty" }
        return output.toByteArray()
    }
}
