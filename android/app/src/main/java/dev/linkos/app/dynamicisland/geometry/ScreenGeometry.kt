package dev.linkos.app.dynamicisland.geometry

import android.graphics.Insets
import android.graphics.Rect

/** All cutout coordinates are local to the current WindowMetrics bounds. */
data class ScreenGeometry(
    val screenWidth: Int,
    val screenHeight: Int,
    val statusBarHeight: Int,
    val cutoutRects: List<Rect>,
    val navigationBars: Insets,
    val density: Float,
    val safeInsets: Insets,
    val imeBottom: Int = 0,
) {
    fun dp(value: Int): Int = (value * density).toInt().coerceAtLeast(1)
}
