package dev.linkos.app.dynamicisland.overlay

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.graphics.Rect
import dev.linkos.app.dynamicisland.geometry.IslandEdge
import dev.linkos.app.dynamicisland.geometry.LongEdgeLayoutResolver
import dev.linkos.app.dynamicisland.geometry.ScreenGeometryProvider
import dev.linkos.app.dynamicisland.animation.IslandAnimator
import dev.linkos.app.dynamicisland.ui.LongEdgeIslandView

/** Owns window resources; chat/service state never enters geometry calculations. */
class IslandWindowManager(
    context: Context,
    private val windows: WindowManager,
    private val provider: ScreenGeometryProvider,
    private val onFailure: () -> Unit,
) : DisplayManager.DisplayListener {
    private val displays = context.getSystemService(DisplayManager::class.java)
    private val resolver = LongEdgeLayoutResolver()
    private val animator = IslandAnimator()
    private var island: LongEdgeIslandView? = null
    private var content: View? = null
    private var expanded = false
    // addView registers synchronously, but isAttachedToWindow becomes true only
    // on the first traversal. Track ownership rather than using attachment as a proxy.
    private val registered = mutableSetOf<View>()
    // Preserve the relative position along the edge across rotation/resizing.
    private var alongEdge = .5f
    private val islandParams = IslandLayoutParamsFactory.create()
    private val contentParams = IslandLayoutParamsFactory.create().apply {
        flags = IslandLayoutParamsFactory.flags(expanded = true)
        setTitle("LinkOS Island Content")
    }

    fun attach(islandView: LongEdgeIslandView, contentView: View) {
        island = islandView
        content = contentView
        refresh()
        if (island == null) return
        displays.registerDisplayListener(this, Handler(Looper.getMainLooper()))
        for (view in listOf(islandView, contentView)) {
            view.setOnApplyWindowInsetsListener { _, insets ->
                view.post { if (island != null) refresh() }
                insets
            }
        }
    }

    fun setExpanded(value: Boolean) {
        if (expanded == value) { refresh(); return }
        expanded = value
        animator.animateTo(value) { refresh() }
    }

    fun moveBy(dx: Int, dy: Int) {
        val g = provider.getGeometry()
        val placement = resolver.resolve(g, alongEdge, g.imeBottom)
        val span = if (placement.edge == IslandEdge.LEFT)
            placement.safeBounds.height() - placement.bounds.height()
        else placement.safeBounds.width() - placement.bounds.width()
        val delta = if (placement.edge == IslandEdge.LEFT) dy else dx
        if (span > 0) alongEdge = (alongEdge + delta.toFloat() / span).coerceIn(0f, 1f)
        refresh()
    }

    fun refresh() {
        val islandView = island ?: return
        val contentView = content ?: return
        try {
            val g = provider.getGeometry()
            // Root insets belong to the small overlay frame. Only full-window
            // metrics provide a keyboard height in the same coordinate space as g.
            val placement = resolver.resolve(g, alongEdge, g.imeBottom)
            islandView.edge = placement.edge
            applyWindow(islandView, islandParams, placement.bounds, g.screenWidth, false)

            if (expanded || animator.progress > 0f) {
                applyWindow(contentView, contentParams, resolver.contentBounds(g, placement, animator.progress), g.screenWidth, expanded)
            } else if (contentView in registered) {
                windows.removeView(contentView)
                registered.remove(contentView)
            }
            islandView.post {
                if (island === islandView) {
                    IslandWindowDiagnostics.log(windows, islandView, islandParams, placement.edge)
                    if (contentView.isAttachedToWindow) IslandWindowDiagnostics.log(windows, contentView, contentParams, placement.edge)
                }
            }
        } catch (_: Exception) {
            dispose()
            onFailure()
        }
    }

    private fun applyWindow(view: View, params: WindowManager.LayoutParams, bounds: Rect, screenWidth: Int, focusable: Boolean) {
        val x = startOffset(view, bounds.left, bounds.width(), screenWidth)
        val flags = IslandLayoutParamsFactory.flags(focusable)
        val changed = params.x != x || params.y != bounds.top || params.width != bounds.width() || params.height != bounds.height() || params.flags != flags
        params.x = x; params.y = bounds.top; params.width = bounds.width(); params.height = bounds.height(); params.flags = flags
        if (view !in registered) {
            windows.addView(view, params)
            registered.add(view)
        }
        else if (changed) windows.updateViewLayout(view, params)
    }

    private fun startOffset(view: View, left: Int, width: Int, screenWidth: Int) =
        if (view.layoutDirection == View.LAYOUT_DIRECTION_RTL) screenWidth - left - width else left

    override fun onDisplayChanged(displayId: Int) { if (island?.display?.displayId == displayId) refresh() }
    override fun onDisplayAdded(displayId: Int) = Unit
    override fun onDisplayRemoved(displayId: Int) { if (island?.display?.displayId == displayId) { dispose(); onFailure() } }

    fun dispose() {
        animator.cancel()
        displays.unregisterDisplayListener(this)
        for (view in listOfNotNull(content, island)) {
            view.setOnApplyWindowInsetsListener(null)
            if (view in registered) runCatching { windows.removeView(view) }
        }
        registered.clear()
        island = null
        content = null
    }
}
