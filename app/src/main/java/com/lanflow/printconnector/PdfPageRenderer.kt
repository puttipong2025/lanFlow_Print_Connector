package com.lanflow.printconnector

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import kotlin.math.ceil

object PdfPageRenderer {
    const val MAX_PAGE_COUNT = 64
    private const val MAX_PAGE_HEIGHT_DOTS = 20_000
    private const val MAX_PAGE_PIXELS = 12_000_000L
    private const val CONTENT_ANALYSIS_WIDTH_DOTS = 96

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
            val pageWidth = page.width.coerceAtLeast(1)
            val mediaScale = widthDots.toFloat() / pageWidth
            val contentTransform = analyzeHorizontalContent(page, renderMode, widthDots)
            // Use the width-derived factor on both axes so glyphs and tables grow without becoming
            // unnaturally wide. The taller bitmap prevents the enlarged page bottom from clipping.
            val renderScale = mediaScale * contentTransform.contentScale
            val heightDots = ceil(page.height * renderScale.toDouble()).coerceAtLeast(1.0).toInt()
            require(heightDots <= MAX_PAGE_HEIGHT_DOTS) { "Rendered PDF page is too tall" }
            require(widthDots.toLong() * heightDots <= MAX_PAGE_PIXELS) { "Rendered PDF page is too large" }

            return Bitmap.createBitmap(widthDots, heightDots, Bitmap.Config.ARGB_8888).also { bitmap ->
                bitmap.eraseColor(Color.WHITE)
                try {
                    // Fit the complete PDF media to the thermal head first. If the browser PDF has
                    // large embedded side margins, enlarge both axes proportionally (bounded to
                    // 1.4x) and keep a four-dot guard so content approaches the edge without clipping.
                    val matrix = Matrix().apply {
                        setScale(renderScale, renderScale)
                        postTranslate(contentTransform.translateXDots, 0f)
                    }
                    page.render(bitmap, null, matrix, renderMode)
                } catch (error: Throwable) {
                    bitmap.recycle()
                    throw error
                }
            }
        } finally {
            page.close()
        }
    }

    private fun analyzeHorizontalContent(
        page: PdfRenderer.Page,
        renderMode: Int,
        outputWidthDots: Int,
    ): HorizontalContentFitPolicy.Transform {
        val analysisScale = CONTENT_ANALYSIS_WIDTH_DOTS.toFloat() / page.width.coerceAtLeast(1)
        val analysisHeight = ceil(page.height * analysisScale.toDouble()).coerceAtLeast(1.0).toInt()
        val analysis = Bitmap.createBitmap(
            CONTENT_ANALYSIS_WIDTH_DOTS,
            analysisHeight,
            Bitmap.Config.ARGB_8888,
        )
        return try {
            analysis.eraseColor(Color.WHITE)
            page.render(
                analysis,
                null,
                Matrix().apply { setScale(analysisScale, analysisScale) },
                renderMode,
            )
            val bounds = HorizontalContentFitPolicy.findInkBoundsRows(
                widthDots = analysis.width,
                heightDots = analysis.height,
            ) { y, row ->
                analysis.getPixels(row, 0, analysis.width, 0, y, analysis.width, 1)
            }
            HorizontalContentFitPolicy.calculateTransform(
                analysisWidthDots = analysis.width,
                bounds = bounds,
                outputWidthDots = outputWidthDots,
            )
        } finally {
            analysis.recycle()
        }
    }
}
