package dev.linkos.app.dynamicisland.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableWrapper
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import dev.linkos.app.dynamicisland.geometry.IslandEdge

/** Upright glyphs on the side edges; normal horizontal reading on top/bottom. */
class LongEdgeIslandView(context: Context) : View(context) {
    private val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.DEFAULT
    }
    private var compactBackground: CompactBackground? = null
    var label = ""
        set(value) {
            if (field == value) return
            field = value; stateDescription = value.removePrefix("L  ")
            compactBackground?.refreshBounds(); invalidate()
            onLabelSizeChanged?.invoke()
        }
    var onLabelSizeChanged: (() -> Unit)? = null
    var onWindowFocus: ((Boolean) -> Unit)? = null
    var edge = IslandEdge.LEFT
        set(value) { if (field != value) { field = value; compactBackground?.refreshBounds(); invalidate() } }

    /** Keep the 44dp gesture window while fitting the visible surface to the text. */
    fun setCompactBackground(drawable: Drawable) {
        compactBackground = CompactBackground(drawable)
        background = compactBackground
    }

    private inner class CompactBackground(drawable: Drawable) : DrawableWrapper(drawable) {
        fun refreshBounds() = onBoundsChange(bounds)

        override fun onBoundsChange(bounds: Rect) {
            val density = resources.displayMetrics.density
            val breadth = if (edge.vertical) bounds.width() else bounds.height()
            paint.textSize = minOf(11 * resources.displayMetrics.scaledDensity, breadth * .42f)
            val metrics = paint.fontMetrics
            val widestGlyph = if (edge.vertical) label.removePrefix("L  ").codePoints().toArray()
                .maxOfOrNull { paint.measureText(String(Character.toChars(it))) } ?: 0f else 0f
            val thickness = kotlin.math.ceil(maxOf(24 * density,
                maxOf(metrics.descent - metrics.ascent, widestGlyph) + 8 * density).toDouble())
                .toInt().coerceAtMost(breadth)
            val inset = ((breadth - thickness) / 2).coerceAtLeast(0)
            if (edge.vertical) drawable?.setBounds(bounds.left + inset, bounds.top, bounds.right - inset, bounds.bottom)
            else drawable?.setBounds(bounds.left, bounds.top + inset, bounds.right, bounds.bottom - inset)
        }
    }

    init {
        isClickable = true
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        contentDescription = "LinkOS 灵动岛，轻点展开聊天，展开后双击打开软件，拖动可移至屏幕四边"
    }

    fun preferredLength(forEdge: IslandEdge): Int {
        val density = resources.displayMetrics.density
        paint.textSize = minOf(11 * resources.displayMetrics.scaledDensity, 44 * density * .42f)
        val compact = label.removePrefix("L  ")
        val metrics = paint.fontMetrics
        val step = maxOf(paint.textSize * 1.25f, metrics.descent - metrics.ascent)
        val desired = if (forEdge.vertical) compact.codePointCount(0, compact.length) * step + 16 * density
                      else paint.measureText(compact) + 24 * density
        return kotlin.math.ceil(desired.coerceIn(64 * density, 128 * density).toDouble()).toInt()
    }

    internal fun verticalGlyphs(length: Int): List<String> {
        val metrics = paint.fontMetrics
        val step = maxOf(paint.textSize * 1.25f, metrics.descent - metrics.ascent)
        val capacity = ((length - 16 * resources.displayMetrics.density) / step).toInt().coerceAtLeast(1)
        val compact = label.removePrefix("L  ")
        val glyphs = compact.codePoints().toArray().map { String(Character.toChars(it)) }
        return if (glyphs.size > capacity) glyphs.take(capacity - 1) + "…" else glyphs
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        onWindowFocus?.invoke(hasWindowFocus)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val vertical = edge.vertical
        val length = if (vertical) height else width
        val breadth = if (vertical) width else height
        paint.textSize = minOf(11 * resources.displayMetrics.scaledDensity, breadth * .42f)
        val compact = label.removePrefix("L  ")
        val metrics = paint.fontMetrics
        if (vertical) {
            val step = maxOf(paint.textSize * 1.25f, metrics.descent - metrics.ascent)
            val visible = verticalGlyphs(length)
            val baseline = height / 2f - (visible.size - 1) * step / 2f - (metrics.ascent + metrics.descent) / 2f
            visible.forEachIndexed { index, glyph ->
                canvas.drawText(glyph, (width - paint.measureText(glyph)) / 2f, baseline + index * step, paint)
            }
            return
        }
        val text = TextUtils.ellipsize(compact, paint,
            (length - 16 * resources.displayMetrics.density).coerceAtLeast(0f), TextUtils.TruncateAt.END).toString()
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.drawText(text, -paint.measureText(text) / 2f, -(metrics.ascent + metrics.descent) / 2f, paint)
        canvas.restore()
    }
}
