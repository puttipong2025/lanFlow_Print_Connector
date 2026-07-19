package com.lanflow.printconnector

import kotlin.math.roundToInt

/**
 * Pure policy for widening a PDF's visible receipt content without allocating another full page.
 * The renderer uses a small analysis bitmap, then applies this horizontal transform while it
 * renders the final 384/576-dot page.
 */
object HorizontalContentFitPolicy {
    const val DEFAULT_EDGE_GUARD_DOTS = 4
    const val DEFAULT_MAX_CONTENT_SCALE = 1.4f
    const val DEFAULT_INK_THRESHOLD = 245

    data class InkBounds(
        val leftInclusive: Int,
        val rightExclusive: Int,
    ) {
        val width: Int get() = rightExclusive - leftInclusive
    }

    data class Transform(
        val contentScale: Float,
        val translateXDots: Float,
    )

    fun findInkBoundsRows(
        widthDots: Int,
        heightDots: Int,
        threshold: Int = DEFAULT_INK_THRESHOLD,
        readRow: (y: Int, destination: IntArray) -> Unit,
    ): InkBounds? {
        require(widthDots > 0 && heightDots > 0)
        require(threshold in 0..255)

        val row = IntArray(widthDots)
        var left = widthDots
        var right = -1
        for (y in 0 until heightDots) {
            readRow(y, row)
            for (x in 0 until widthDots) {
                if (isInk(row[x], threshold)) {
                    if (x < left) left = x
                    if (x > right) right = x
                }
            }
        }
        return if (right >= left) InkBounds(left, right + 1) else null
    }

    fun calculateTransform(
        analysisWidthDots: Int,
        bounds: InkBounds?,
        outputWidthDots: Int,
        edgeGuardDots: Int = DEFAULT_EDGE_GUARD_DOTS,
        maxContentScale: Float = DEFAULT_MAX_CONTENT_SCALE,
    ): Transform {
        require(analysisWidthDots > 0 && outputWidthDots > 0)
        require(edgeGuardDots >= 0 && edgeGuardDots * 2 < outputWidthDots)
        require(maxContentScale >= 1f)
        if (bounds == null) return Transform(contentScale = 1f, translateXDots = 0f)
        require(bounds.leftInclusive >= 0 && bounds.rightExclusive <= analysisWidthDots && bounds.width > 0)

        val outputPerAnalysisDot = outputWidthDots.toFloat() / analysisWidthDots
        val naturalContentWidth = bounds.width * outputPerAnalysisDot
        val availableWidth = outputWidthDots - (edgeGuardDots * 2f)
        val contentScale = (availableWidth / naturalContentWidth).coerceIn(1f, maxContentScale)
        if (contentScale == 1f) return Transform(contentScale = 1f, translateXDots = 0f)

        val fittedContentWidth = naturalContentWidth * contentScale
        val fittedLeft = (outputWidthDots - fittedContentWidth) / 2f
        val naturalLeft = bounds.leftInclusive * outputPerAnalysisDot
        return Transform(
            contentScale = contentScale,
            translateXDots = fittedLeft - (naturalLeft * contentScale),
        )
    }

    internal fun mappedBounds(
        analysisWidthDots: Int,
        bounds: InkBounds,
        outputWidthDots: Int,
        transform: Transform,
    ): IntRange {
        val outputPerAnalysisDot = outputWidthDots.toFloat() / analysisWidthDots
        val left = (bounds.leftInclusive * outputPerAnalysisDot * transform.contentScale +
            transform.translateXDots).roundToInt()
        val right = (bounds.rightExclusive * outputPerAnalysisDot * transform.contentScale +
            transform.translateXDots).roundToInt()
        return left until right
    }

    private fun isInk(color: Int, threshold: Int): Boolean {
        val alpha = (color ushr 24) and 0xff
        val red = (color ushr 16) and 0xff
        val green = (color ushr 8) and 0xff
        val blue = color and 0xff
        val luminance = (red * 299 + green * 587 + blue * 114) / 1000
        return alpha > 0 && luminance < threshold
    }
}
