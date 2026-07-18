package com.lanflow.printconnector

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer

object PdfPageRenderer {
    const val MAX_PAGE_COUNT = 64
    private const val MAX_PAGE_HEIGHT_DOTS = 20_000
    private const val MAX_PAGE_PIXELS = 12_000_000L

    fun renderPage(
        renderer: PdfRenderer,
        pageIndex: Int,
        widthDots: Int,
        renderMode: Int,
    ): Bitmap {
        require(pageIndex in 0 until renderer.pageCount) { "PDF page is out of range" }
        require(renderer.pageCount in 1..MAX_PAGE_COUNT) { "PDF page count exceeds $MAX_PAGE_COUNT" }

        val page = renderer.openPage(pageIndex)
        try {
            val heightDots = ((page.height.toLong() * widthDots) / page.width.coerceAtLeast(1))
                .coerceAtLeast(1)
                .toInt()
            require(heightDots <= MAX_PAGE_HEIGHT_DOTS) { "Rendered PDF page is too tall" }
            require(widthDots.toLong() * heightDots <= MAX_PAGE_PIXELS) { "Rendered PDF page is too large" }

            return Bitmap.createBitmap(widthDots, heightDots, Bitmap.Config.ARGB_8888).also { bitmap ->
                bitmap.eraseColor(Color.WHITE)
                try {
                    page.render(bitmap, null, null, renderMode)
                } catch (error: Throwable) {
                    bitmap.recycle()
                    throw error
                }
            }
        } finally {
            page.close()
        }
    }
}

