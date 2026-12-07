package com.hangulmate.ui.book

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoomMathTest {

    @Test
    fun clampScale_bounds() {
        assertEquals(1f, ZoomMath.clampScale(0.5f), 0f)
        assertEquals(2f, ZoomMath.clampScale(2f), 0f)
        assertEquals(5f, ZoomMath.clampScale(9f), 0f)
    }

    @Test
    fun doubleTap_togglesFitAndZoom() {
        assertEquals(2.5f, ZoomMath.doubleTapTarget(1f), 0f)
        assertEquals(1f, ZoomMath.doubleTapTarget(2.5f), 0f)
        assertEquals(1f, ZoomMath.doubleTapTarget(5f), 0f)
    }

    @Test
    fun clampOffset_zeroAtFitScale() {
        assertEquals(
            Offset.Zero,
            ZoomMath.clampOffset(Offset(500f, 500f), 1f, 1000f, 1400f),
        )
    }

    @Test
    fun clampOffset_limitsToOverflow() {
        // Scale 2 on a 1000x1400 frame overflows 500 / 700 per side.
        assertEquals(
            Offset(500f, -700f),
            ZoomMath.clampOffset(Offset(900f, -900f), 2f, 1000f, 1400f),
        )
        assertEquals(
            Offset(120f, -80f),
            ZoomMath.clampOffset(Offset(120f, -80f), 2f, 1000f, 1400f),
        )
    }

    @Test
    fun clampOffset_unknownFrameIsZero() {
        assertEquals(
            Offset.Zero,
            ZoomMath.clampOffset(Offset(10f, 10f), 3f, 0f, 0f),
        )
    }

    @Test
    fun isZoomed_threshold() {
        assertFalse(ZoomMath.isZoomed(1f))
        assertTrue(ZoomMath.isZoomed(1.5f))
    }
}
