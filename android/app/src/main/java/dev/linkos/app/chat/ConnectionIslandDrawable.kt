package dev.linkos.app.chat

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.DashPathEffect
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.animation.LinearInterpolator

internal enum class IslandConnectionPhase { IDLE, CONNECTING, CONNECTED }

/** Presentation only: the service supplies the authenticated connection phase. */
internal class ConnectionIslandDrawable(private val density: Float) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(23, 23, 25) }
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(10, 132, 255)
        style = Paint.Style.STROKE
        strokeWidth = 2 * density
        strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()
    private val path = Path()
    private val intervals = floatArrayOf(8 * density, 6 * density)
    private var phase = IslandConnectionPhase.IDLE
    private var borderOpacity = 0f
    private var dashOffset = 0f
    private var drawableAlpha = 255
    private var animator: ValueAnimator? = null
    private val hideBorder = Runnable { borderOpacity = 0f; invalidateSelf() }

    override fun onBoundsChange(bounds: Rect) {
        rect.set(bounds)
        rect.inset(border.strokeWidth, border.strokeWidth)
        path.reset()
        path.addRoundRect(rect, radius(), radius(), Path.Direction.CW)
    }

    private fun radius() = minOf(26 * density, rect.height() / 2)

    fun setPhase(value: IslandConnectionPhase) {
        // Message/history updates must not restart the connection or success animation.
        if (phase == value) return
        dispose()
        phase = value
        borderOpacity = if (value == IslandConnectionPhase.IDLE) 0f else 1f
        dashOffset = 0f
        when (value) {
            IslandConnectionPhase.CONNECTING -> if (ValueAnimator.areAnimatorsEnabled()) {
                animator = ValueAnimator.ofFloat(0f, intervals.sum()).apply {
                    duration = 1000
                    repeatCount = ValueAnimator.INFINITE
                    interpolator = LinearInterpolator()
                    addUpdateListener { dashOffset = -(it.animatedValue as Float); invalidateSelf() }
                    start()
                }
            }
            IslandConnectionPhase.CONNECTED -> if (ValueAnimator.areAnimatorsEnabled()) {
                animator = ValueAnimator.ofFloat(1f, 0f).apply {
                    startDelay = 900
                    duration = 400
                    addUpdateListener { borderOpacity = it.animatedValue as Float; invalidateSelf() }
                    start()
                }
            } else {
                // Keep a brief solid acknowledgement even with system animations disabled.
                scheduleSelf(hideBorder, SystemClock.uptimeMillis() + 900)
            }
            IslandConnectionPhase.IDLE -> Unit
        }
        invalidateSelf()
    }

    fun dispose() {
        animator?.removeAllUpdateListeners()
        animator?.cancel()
        animator = null
        unscheduleSelf(hideBorder)
    }

    override fun draw(canvas: Canvas) {
        fill.alpha = drawableAlpha
        canvas.drawRoundRect(RectF(bounds), 26 * density, 26 * density, fill)
        if (borderOpacity == 0f) return
        border.alpha = (drawableAlpha * borderOpacity).toInt()
        border.pathEffect = if (phase == IslandConnectionPhase.CONNECTING) DashPathEffect(intervals, dashOffset) else null
        canvas.drawPath(path, border)
    }

    override fun getOutline(outline: Outline) { outline.setRoundRect(bounds, 26 * density) }
    override fun setAlpha(alpha: Int) { drawableAlpha = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { fill.colorFilter = colorFilter; border.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Deprecated in Android Drawable; required by the base class")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
