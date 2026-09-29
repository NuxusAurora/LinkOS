package dev.linkos.app.dynamicisland.overlay

import android.content.pm.ApplicationInfo
import android.util.Log
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import dev.linkos.app.dynamicisland.geometry.IslandEdge

/** Geometry only: never logs messages, device identities or authentication data. */
object IslandWindowDiagnostics {
    fun log(windows: WindowManager, view: View, params: WindowManager.LayoutParams, edge: IslandEdge) {
        if (view.context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0 ||
            !view.isAttachedToWindow || view.width == 0 || view.height == 0) return

        val metrics = windows.currentWindowMetrics
        val insets = metrics.windowInsets
        val statusBar = insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars())
        val cutouts = insets.displayCutout?.boundingRects.orEmpty()
        val actual = IntArray(2)
        view.getLocationOnScreen(actual)
        Log.i("DynamicIslandGeometry", buildString {
            appendLine("Mode: LONG_EDGE; edge=$edge; window=${params.title}")
            appendLine("Screen: bounds=${metrics.bounds}, width=${metrics.bounds.width()}, height=${metrics.bounds.height()}")
            appendLine("StatusBar: height=${statusBar.top}")
            appendLine("IME: bottom=${insets.getInsets(WindowInsets.Type.ime()).bottom}")
            appendLine("DisplayCutout: count=${cutouts.size}")
            cutouts.forEachIndexed { index, rect -> appendLine("Cutout[$index]: $rect") }
            appendLine("Island requested: x=${params.x}, y=${params.y}, width=${params.width}, height=${params.height}")
            appendLine("Island actual: x=${actual[0]}, y=${actual[1]}, width=${view.width}, height=${view.height}")
            append("Window: fitInsetsTypes=${params.fitInsetsTypes}, cutoutMode=${params.layoutInDisplayCutoutMode}, flags=${params.flags}, layoutDirection=${view.layoutDirection}")
        })
    }
}
