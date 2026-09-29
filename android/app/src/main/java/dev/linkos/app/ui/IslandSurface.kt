package dev.linkos.app.ui

import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import dev.linkos.app.chat.ConnectionIslandDrawable
import dev.linkos.app.chat.IslandConnectionPhase

/** A decorative layer only; content above it owns input and accessibility. */
internal class IslandBorderView(context: Context) : View(context) {
    private val decoration = ConnectionIslandDrawable(resources.displayMetrics.density,
        cornerRadiusDp = 28f, fillColor = 0xff171719.toInt())
    private var phase: IslandConnectionPhase? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        background = decoration
        decoration.setVisible(false, false)
    }

    fun setPhase(value: IslandConnectionPhase?) {
        phase = value
        if (value == null) { release(); setBackgroundColor(0xff171719.toInt()) }
        else {
            if (background !== decoration) background = decoration
            decoration.setPhase(value)
            syncVisibility()
        }
    }
    fun release() { decoration.setVisible(false, false) }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); syncVisibility() }
    override fun onDetachedFromWindow() { release(); super.onDetachedFromWindow() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); syncVisibility() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); syncVisibility() }
    private fun syncVisibility() { decoration.setVisible(phase != null && isAttachedToWindow && isShown && windowVisibility == VISIBLE, false) }
}

@Composable
internal fun IslandSurface(phase: IslandConnectionPhase?, modifier: Modifier = Modifier,
                           content: @Composable BoxScope.() -> Unit) {
    Box(modifier) {
        AndroidView(factory = { IslandBorderView(it) }, modifier = Modifier.matchParentSize(),
            onRelease = { it.release() }, update = { it.setPhase(phase) })
        content()
    }
}
