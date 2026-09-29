package dev.linkos.app.dynamicisland.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import dev.linkos.app.dynamicisland.geometry.IslandEdge

/** Rotate the label inside the actual touch window; never rotate a wide window offscreen. */
class LongEdgeIslandView(context: Context) : View(context) {
    private val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.DEFAULT_BOLD
    }
    var label = ""
        set(value) { field = value; stateDescription = value.removePrefix("L  "); invalidate() }
    var edge = IslandEdge.LEFT
        set(value) { if (field != value) { field = value; invalidate() } }

    init {
        isClickable = true
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        contentDescription = "LinkOS 灵动岛，轻点展开或收起聊天，按住沿长边拖动"
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val vertical = edge == IslandEdge.LEFT
        val length = if (vertical) height else width
        val breadth = if (vertical) width else height
        paint.textSize = minOf(14 * resources.displayMetrics.scaledDensity, breadth * .5f)
        val text = TextUtils.ellipsize(label, paint,
            (length - 24 * resources.displayMetrics.density).coerceAtLeast(0f), TextUtils.TruncateAt.END).toString()
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        if (vertical) canvas.rotate(-90f)
        val metrics = paint.fontMetrics
        canvas.drawText(text, -paint.measureText(text) / 2f, -(metrics.ascent + metrics.descent) / 2f, paint)
        canvas.restore()
    }
}
