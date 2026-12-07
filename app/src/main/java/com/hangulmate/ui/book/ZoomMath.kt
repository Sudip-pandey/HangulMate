package com.hangulmate.ui.book

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs

/**
 * Pure zoom arithmetic for book pages, kept separate from the
 * composables so the clamping rules are unit-testable.
 *
 * Scale is clamped to [MIN_SCALE, MAX_SCALE]. Pan offset is clamped so
 * a zoomed page can never be dragged completely off its frame: at
 * scale s the page overflows its frame by (s - 1) / 2 of the frame
 * size on each side (scaling is about the centre), so that is the
 * largest useful offset in each axis.
 */
internal object ZoomMath {
    const val MIN_SCALE = 1f
    const val MAX_SCALE = 5f
    const val DOUBLE_TAP_SCALE = 2.5f
    const val BUTTON_STEP = 1.5f

    fun clampScale(scale: Float): Float = scale.coerceIn(MIN_SCALE, MAX_SCALE)

    /** Double-tap toggles between fit-to-frame and [DOUBLE_TAP_SCALE]. */
    fun doubleTapTarget(currentScale: Float): Float =
        if (currentScale > MIN_SCALE + 0.01f) MIN_SCALE else DOUBLE_TAP_SCALE

    fun clampOffset(
        offset: Offset,
        scale: Float,
        frameWidth: Float,
        frameHeight: Float,
    ): Offset {
        if (scale <= MIN_SCALE || frameWidth <= 0f || frameHeight <= 0f) {
            return Offset.Zero
        }
        val maxX = frameWidth * (scale - 1f) / 2f
        val maxY = frameHeight * (scale - 1f) / 2f
        return Offset(
            x = offset.x.coerceIn(-maxX, maxX),
            y = offset.y.coerceIn(-maxY, maxY),
        )
    }

    /** True when the page is zoomed enough that list scrolling must yield to pan. */
    fun isZoomed(scale: Float): Boolean = abs(scale - MIN_SCALE) > 0.01f
}
