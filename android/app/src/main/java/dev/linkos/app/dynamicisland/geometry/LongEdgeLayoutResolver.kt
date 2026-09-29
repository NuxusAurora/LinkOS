package dev.linkos.app.dynamicisland.geometry

import android.graphics.Rect
import kotlin.math.abs
import kotlin.math.roundToInt

enum class IslandEdge {
    LEFT, TOP, RIGHT, BOTTOM;
    val vertical get() = this == LEFT || this == RIGHT
}
data class IslandPlacement(val edge: IslandEdge, val bounds: Rect, val safeBounds: Rect)
data class IslandPosition(val edge: IslandEdge = IslandEdge.LEFT, val fraction: Float = .5f)

/** Pure screen geometry. Edge selection is independent of display orientation. */
class LongEdgeLayoutResolver {
    fun resolve(g: ScreenGeometry, alongEdge: Float = .5f, imeBottom: Int = 0,
                edge: IslandEdge = IslandEdge.LEFT, islandLength: Int = g.dp(128)): IslandPlacement {
        val margin = g.dp(8)
        val left = (g.safeInsets.left + margin).coerceIn(0, g.screenWidth - 1)
        val top = (g.safeInsets.top + margin).coerceIn(0, g.screenHeight - 1)
        val right = (g.screenWidth - g.safeInsets.right - margin).coerceAtLeast(left + 1)
        val bottom = (g.screenHeight - maxOf(g.safeInsets.bottom, imeBottom) - margin).coerceAtLeast(top + 1)
        val safe = Rect(left, top, right, bottom)
        val length = islandLength.coerceIn(g.dp(44), g.dp(128))
        val width = minOf(if (edge.vertical) g.dp(44) else length, safe.width())
        val height = minOf(if (edge.vertical) length else g.dp(44), safe.height())
        val fraction = alongEdge.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: .5f
        val x = when (edge) {
            IslandEdge.LEFT -> left
            IslandEdge.RIGHT -> right - width
            else -> left + ((safe.width() - width) * fraction).roundToInt()
        }
        val y = when (edge) {
            IslandEdge.TOP -> top
            IslandEdge.BOTTOM -> bottom - height
            else -> top + ((safe.height() - height) * fraction).roundToInt()
        }
        return IslandPlacement(edge, Rect(x, y, x + width, y + height), safe)
    }

    /** Project the pointer onto all four edges, allowing one gesture to cross corners. */
    fun positionAt(g: ScreenGeometry, x: Float, y: Float, current: IslandEdge,
                   verticalLength: Int = g.dp(128), horizontalLength: Int = g.dp(128)): IslandPosition {
        val safe = resolve(g, imeBottom = g.imeBottom).safeBounds
        val distances = linkedMapOf(
            IslandEdge.LEFT to abs(x - safe.left), IslandEdge.TOP to abs(y - safe.top),
            IslandEdge.RIGHT to abs(x - safe.right), IslandEdge.BOTTOM to abs(y - safe.bottom))
        val nearest = distances.minBy { it.value }.key
        val edge = if (distances.getValue(current) <= distances.getValue(nearest) + g.dp(6)) current else nearest
        val p = resolve(g, imeBottom = g.imeBottom, edge = edge,
            islandLength = if (edge.vertical) verticalLength else horizontalLength)
        val span = if (edge.vertical) safe.height() - p.bounds.height() else safe.width() - p.bounds.width()
        val offset = if (edge.vertical) y - safe.top - p.bounds.height() / 2f else x - safe.left - p.bounds.width() / 2f
        return IslandPosition(edge, if (span > 0) (offset / span).coerceIn(0f, 1f) else .5f)
    }

    fun contentBounds(g: ScreenGeometry, placement: IslandPlacement, progress: Float,
                      desiredHeight: Int = g.dp(220)): Rect {
        val a = placement.bounds
        val safe = placement.safeBounds
        val gap = g.dp(4)
        val p = progress.coerceIn(0f, 1f)
        val availableWidth = when (placement.edge) {
            IslandEdge.LEFT -> safe.right - a.right - gap
            IslandEdge.RIGHT -> a.left - gap - safe.left
            else -> safe.width()
        }.coerceAtLeast(1)
        val availableHeight = when (placement.edge) {
            IslandEdge.TOP -> safe.bottom - a.bottom - gap
            IslandEdge.BOTTOM -> a.top - gap - safe.top
            else -> safe.height()
        }.coerceAtLeast(1)
        val fullWidth = minOf(g.dp(296), availableWidth)
        val fullHeight = desiredHeight.coerceIn(1, minOf(g.dp(260), availableHeight))
        val width = (if (placement.edge.vertical) fullWidth * p
                     else minOf(a.width(), fullWidth) + (fullWidth - minOf(a.width(), fullWidth)) * p).roundToInt().coerceAtLeast(1)
        val height = (if (!placement.edge.vertical) fullHeight * p
                      else minOf(a.height(), fullHeight) + (fullHeight - minOf(a.height(), fullHeight)) * p).roundToInt().coerceAtLeast(1)
        val left = when (placement.edge) {
            IslandEdge.LEFT -> (a.right + gap).coerceAtMost(safe.right - width)
            IslandEdge.RIGHT -> (a.left - gap - width).coerceAtLeast(safe.left)
            else -> (a.centerX() - width / 2).coerceIn(safe.left, safe.right - width)
        }
        val top = when (placement.edge) {
            IslandEdge.TOP -> (a.bottom + gap).coerceAtMost(safe.bottom - height)
            IslandEdge.BOTTOM -> (a.top - gap - height).coerceAtLeast(safe.top)
            else -> (a.centerY() - height / 2).coerceIn(safe.top, safe.bottom - height)
        }
        return Rect(left, top, left + width, top + height)
    }
}
