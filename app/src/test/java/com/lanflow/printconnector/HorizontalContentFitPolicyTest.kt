package com.lanflow.printconnector

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HorizontalContentFitPolicyTest {
    @Test
    fun findsTheOutermostInkAcrossAllRows() {
        val rows = MutableList(4) { IntArray(10) { 0xffffffff.toInt() } }
        rows[1][2] = 0xff000000.toInt()
        rows[3][7] = 0xff777777.toInt()

        val bounds = HorizontalContentFitPolicy.findInkBoundsRows(10, rows.size) { y, destination ->
            rows[y].copyInto(destination)
        }

        assertEquals(HorizontalContentFitPolicy.InkBounds(2, 8), bounds)
    }

    @Test
    fun blankPageKeepsTheIdentityTransform() {
        val bounds = HorizontalContentFitPolicy.findInkBoundsRows(8, 2) { _, destination ->
            destination.fill(0xffffffff.toInt())
        }
        assertNull(bounds)

        assertEquals(
            HorizontalContentFitPolicy.Transform(1f, 0f),
            HorizontalContentFitPolicy.calculateTransform(8, bounds, 384),
        )
    }

    @Test
    fun narrowContentWidensToTheScaleLimitAndStaysCentered() {
        val bounds = HorizontalContentFitPolicy.InkBounds(15, 85)
        val transform = HorizontalContentFitPolicy.calculateTransform(
            analysisWidthDots = 100,
            bounds = bounds,
            outputWidthDots = 576,
        )

        assertEquals(1.4f, transform.contentScale, 0.0001f)
        assertEquals(
            6 until 570,
            HorizontalContentFitPolicy.mappedBounds(100, bounds, 576, transform),
        )
    }

    @Test
    fun nearlyFullWidthContentUsesOnlyTheScaleNeededForFourDotGuards() {
        val bounds = HorizontalContentFitPolicy.InkBounds(2, 98)
        val transform = HorizontalContentFitPolicy.calculateTransform(
            analysisWidthDots = 100,
            bounds = bounds,
            outputWidthDots = 576,
        )

        assertEquals(4 until 572, HorizontalContentFitPolicy.mappedBounds(100, bounds, 576, transform))
    }

    @Test
    fun fullWidthContentIsNeverShrunkOrShifted() {
        assertEquals(
            HorizontalContentFitPolicy.Transform(1f, 0f),
            HorizontalContentFitPolicy.calculateTransform(
                analysisWidthDots = 100,
                bounds = HorizontalContentFitPolicy.InkBounds(0, 100),
                outputWidthDots = 576,
            ),
        )
    }
}
