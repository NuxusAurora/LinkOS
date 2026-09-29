package dev.linkos.app.dynamicisland.geometry

import android.graphics.Rect
import kotlin.math.roundToInt

enum class IslandEdge { LEFT, TOP }
data class IslandPlacement(val edge: IslandEdge, val bounds: Rect, val safeBounds: Rect)

/** Positions in screen coordinates. Insets protect system controls and all cutouts. */
class LongEdgeLayoutResolver {
    fun resolve(g: ScreenGeometry, alongEdge: Float = .5f, imeBottom: Int = 0): IslandPlacement {
        val margin = g.dp(8)
        val left = (g.safeInsets.left + margin).coerceIn(0, g.screenWidth - 1)
        val top = (g.safeInsets.top + margin).coerceIn(0, g.screenHeight - 1)
        val right = (g.screenWidth - g.safeInsets.right - margin).coerceAtLeast(left + 1)
        val bottom = (g.screenHeight - maxOf(g.safeInsets.bottom, imeBottom) - margin).coerceAtLeast(top + 1)
        val safe = Rect(left, top, right, bottom)
        val portrait = g.screenHeight >= g.screenWidth
        val width = minOf(g.dp(if (portrait) 48 else 190), safe.width())
        val height = minOf(g.dp(if (portrait) 190 else 48), safe.height())
        val fraction = alongEdge.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: .5f
        val x = if (portrait) left else left + ((safe.width() - width) * fraction).roundToInt()
        val y = if (portrait) top + ((safe.height() - height) * fraction).roundToInt() else top
        return IslandPlacement(if (portrait) IslandEdge.LEFT else IslandEdge.TOP,
            Rect(x, y, x + width, y + height), safe)
    }

    fun contentBounds(g: ScreenGeometry, placement: IslandPlacement, progress: Float): Rect {
        val anchor = placement.bounds
        val safe = placement.safeBounds
        // Leave a small gap: neither window overlaps or creates transparent space
        // between the island and its content, so outside touches stay with the app.
        val gap = g.dp(4)
        val p = progress.coerceIn(0f, 1f)
        if (placement.edge == IslandEdge.LEFT) {
            val left = minOf(anchor.right + gap, safe.right - 1)
            val width = (minOf(g.dp(320), safe.right - left) * p).roundToInt().coerceAtLeast(1)
            val fullHeight = minOf(g.dp(340), safe.height())
            val height = (minOf(anchor.height(), fullHeight) + (fullHeight - minOf(anchor.height(), fullHeight)) * p).roundToInt().coerceAtLeast(1)
            val top = (anchor.centerY() - height / 2).coerceIn(safe.top, safe.bottom - height)
            return Rect(left, top, left + width, top + height)
        }
        val top = minOf(anchor.bottom + gap, safe.bottom - 1)
        val fullWidth = minOf(g.dp(320), safe.width())
        val width = (minOf(anchor.width(), fullWidth) + (fullWidth - minOf(anchor.width(), fullWidth)) * p).roundToInt().coerceAtLeast(1)
        val height = (minOf(g.dp(340), safe.bottom - top) * p).roundToInt().coerceAtLeast(1)
        val left = (anchor.centerX() - width / 2).coerceIn(safe.left, safe.right - width)
        return Rect(left, top, left + width, top + height)
    }
}
