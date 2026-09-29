package dev.linkos.app.chat

import android.animation.ValueAnimator
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.animation.LinearInterpolator

/** One short head with a fading tail; success retains the trace until it joins. */
internal class ConnectionIslandDrawable(private val density: Float,
                                        private val motion: IslandBorderMotion = IslandBorderMotion(),
                                        private val cornerRadiusDp: Float? = null,
                                        fillColor: Int = Color.BLACK) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(10, 132, 255)
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()
    private val path = Path()
    private val segment = Path()
    private val measure = PathMeasure()
    private var initialized = false
    private var drawableAlpha = 255
    private var animator: ValueAnimator? = null
    private var lastFrame = 0L
    private var reducedSuccess = false
    private var reducedFinished = false
    private val hideBorder = Runnable { reducedFinished = true; invalidateSelf() }

    override fun onBoundsChange(bounds: Rect) {
        rect.set(bounds)
        rect.inset(border.strokeWidth, border.strokeWidth)
        path.reset()
        path.addRoundRect(rect, radius(), radius(), Path.Direction.CW)
        measure.setPath(path, true)
    }
    private fun radius() = minOf(minOf(rect.width(), rect.height()) / 2f,
        cornerRadiusDp?.times(density) ?: Float.MAX_VALUE)

    fun setPhase(value: IslandConnectionPhase) {
        if (initialized && motion.phase == value) return
        if (animator != null) motion.advance((SystemClock.uptimeMillis() - lastFrame).toFloat())
        dispose()
        initialized = true
        motion.setPhase(value)
        reducedSuccess = !ValueAnimator.areAnimatorsEnabled() && value == IslandConnectionPhase.CONNECTED
        reducedFinished = false
        startAnimation()
        invalidateSelf()
    }

    private fun startAnimation() {
        if (!isVisible || motion.finished || reducedFinished) return
        if (ValueAnimator.areAnimatorsEnabled()) {
            lastFrame = SystemClock.uptimeMillis()
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 1000
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    val now = SystemClock.uptimeMillis()
                    motion.advance((now - lastFrame).toFloat())
                    lastFrame = now
                    invalidateSelf()
                    if (motion.finished) dispose()
                }
                start()
            }
        } else if (reducedSuccess) scheduleSelf(hideBorder, SystemClock.uptimeMillis() + 900)
    }

    override fun setVisible(visible: Boolean, restart: Boolean): Boolean {
        val changed = super.setVisible(visible, restart)
        if (!visible) dispose()
        else if (changed && initialized && animator == null) startAnimation()
        return changed
    }

    fun dispose() {
        animator?.removeAllUpdateListeners()
        animator?.cancel()
        animator = null
        unscheduleSelf(hideBorder)
    }

    override fun draw(canvas: Canvas) {
        fill.alpha = drawableAlpha
        val radius = minOf(minOf(bounds.width(), bounds.height()) / 2f,
            cornerRadiusDp?.times(density) ?: Float.MAX_VALUE)
        canvas.drawRoundRect(RectF(bounds), radius, radius, fill)
        if (motion.finished || reducedFinished || measure.length <= 0f) return
        if (reducedSuccess || motion.length >= 1f) {
            border.alpha = (drawableAlpha * motion.opacity).toInt()
            canvas.drawPath(path, border)
            return
        }
        if (motion.phase == IslandConnectionPhase.CONNECTED) {
            border.alpha = drawableAlpha
            drawSegment(canvas, motion.head - motion.length, motion.length)
        } else {
            val count = 48
            for (i in 0 until count) {
                val fraction = (i + 1f) / count
                border.alpha = (drawableAlpha * fraction * fraction).toInt()
                drawSegment(canvas, motion.head - motion.length + motion.length * i / count,
                    motion.length / count + .001f)
            }
        }
    }

    private fun drawSegment(canvas: Canvas, start: Float, length: Float) {
        val normalized = ((start % 1f) + 1f) % 1f
        val end = normalized + length
        segment.reset()
        measure.getSegment(normalized * measure.length, minOf(end, 1f) * measure.length, segment, true)
        if (end > 1f) measure.getSegment(0f, (end - 1f) * measure.length, segment, true)
        canvas.drawPath(segment, border)
    }
    override fun getOutline(outline: Outline) { outline.setRoundRect(bounds,
        minOf(minOf(bounds.width(), bounds.height()) / 2f, cornerRadiusDp?.times(density) ?: Float.MAX_VALUE)) }
    override fun setAlpha(alpha: Int) { drawableAlpha = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { fill.colorFilter = colorFilter; border.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Deprecated in Android Drawable; required by the base class")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
