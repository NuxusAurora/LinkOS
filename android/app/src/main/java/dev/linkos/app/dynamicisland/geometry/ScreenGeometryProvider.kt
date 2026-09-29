package dev.linkos.app.dynamicisland.geometry

import android.content.Context
import android.graphics.Rect
import android.view.WindowInsets
import android.view.WindowManager

class ScreenGeometryProvider(private val context: Context, private val windows: WindowManager) {
    fun getGeometry(): ScreenGeometry {
        val metrics = windows.currentWindowMetrics
        val bounds = metrics.bounds
        val insets = metrics.windowInsets
        val status = insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
        // DisplayCutout rects are already relative to the window, not absolute display
        // coordinates. Do not subtract bounds.left/top a second time in multi-window.
        val rects = insets.displayCutout?.boundingRects.orEmpty().map(::Rect)
        val density = context.resources.displayMetrics.density
        return ScreenGeometry(bounds.width(), bounds.height(), status,
            rects, insets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()), density,
            insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or
                WindowInsets.Type.displayCutout() or WindowInsets.Type.systemGestures()),
            insets.getInsets(WindowInsets.Type.ime()).bottom)
    }
}
