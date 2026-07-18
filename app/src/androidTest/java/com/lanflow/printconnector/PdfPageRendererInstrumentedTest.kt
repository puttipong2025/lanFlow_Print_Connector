package com.lanflow.printconnector

import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.content.Context
import java.io.File
import java.io.FileOutputStream

internal object PdfPageRendererDeviceCheck {
    fun run(context: Context) {
        val fixture = File.createTempFile("sanitized-receipt-", ".pdf", context.cacheDir)
        try {
            createSanitizedFixture(fixture)
            val descriptor = ParcelFileDescriptor.open(fixture, ParcelFileDescriptor.MODE_READ_ONLY)
            PdfRenderer(descriptor).use { renderer ->
                val bitmap = PdfPageRenderer.renderPage(
                    renderer = renderer,
                    pageIndex = 0,
                    widthDots = 384,
                    renderMode = PdfRenderer.Page.RENDER_MODE_FOR_PRINT,
                )
                try {
                    check(bitmap.width == 384) { "Unexpected rendered width: ${bitmap.width}" }
                    check(!bitmap.isRecycled) { "Rendered bitmap was already recycled" }
                } finally {
                    bitmap.recycle()
                }
            }
        } finally {
            fixture.delete()
        }
    }

    private fun createSanitizedFixture(file: File) {
        // Test-only synthetic PDF; production never creates an app-owned PDF copy.
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(200, 400, 1).create())
            page.canvas.drawRect(16f, 16f, 184f, 80f, Paint().apply { color = Color.BLACK })
            document.finishPage(page)
            FileOutputStream(file).use { output -> document.writeTo(output) }
        } finally {
            document.close()
        }
    }
}
