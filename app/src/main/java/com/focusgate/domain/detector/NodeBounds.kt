package com.focusgate.domain.detector

/**
 * Screen bounds of a node.
 *
 * The domain layer deliberately does not use `android.graphics.Rect`: that keeps the
 * detectors free of the Android framework, which means they can be unit tested on the
 * JVM without Robolectric.
 */
data class NodeBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top

    val isEmpty: Boolean get() = width <= 0 || height <= 0

    companion object {
        val Empty = NodeBounds(0, 0, 0, 0)
    }
}
