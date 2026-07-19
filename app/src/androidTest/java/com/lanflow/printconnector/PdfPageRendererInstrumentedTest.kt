package com.lanflow.printconnector

import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.content.Context
import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream

internal object PdfPageRendererDeviceCheck {
    fun run(context: Context) {
        val fixture = createSanitizedFixture()
        val pipe = ParcelFileDescriptor.createPipe()
        val writer = Thread({
            ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { output -> output.write(fixture) }
        }, "synthetic-pdf-pipe").apply { start() }
        try {
            InMemoryPdfDocument.readFrom(context, pipe[0], fixture.size.toLong()).use { document ->
                PdfRenderer(document.openDescriptor()).use { renderer ->
                    val bitmap = PdfPageRenderer.renderPage(
                        renderer = renderer,
                        pageIndex = 0,
                        widthDots = 384,
                        renderMode = PdfRenderer.Page.RENDER_MODE_FOR_PRINT,
                    )
                    try {
                        check(bitmap.width == 384) { "Unexpected rendered width: ${bitmap.width}" }
                        check(bitmap.height > 768) {
                            "PDF content width increased but its proportional height did not"
                        }
                        check(!bitmap.isRecycled) { "Rendered bitmap was already recycled" }
                        check(Color.red(bitmap.getPixel(350, 80)) < 32) {
                            "PDF page was not scaled to the requested printable width"
                        }
                        check(Color.red(bitmap.getPixel(8, 80)) < 32) {
                            "PDF content was not widened close to the left print-head edge"
                        }
                        check(Color.red(bitmap.getPixel(375, 80)) < 32) {
                            "PDF content was not widened close to the right print-head edge"
                        }
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
        } finally {
            runCatching { pipe[0].close() }
            runCatching { pipe[1].close() }
            writer.join(5_000)
            check(!writer.isAlive) { "Synthetic PDF pipe writer did not finish" }
        }
    }

    private fun createSanitizedFixture(): ByteArray {
        val document = PdfDocument()
        return try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(200, 400, 1).create())
            page.canvas.drawRect(16f, 16f, 184f, 80f, Paint().apply { color = Color.BLACK })
            document.finishPage(page)
            ByteArrayOutputStream().use { output ->
                document.writeTo(output)
                output.toByteArray()
            }
        } finally {
            document.close()
        }
    }
}
