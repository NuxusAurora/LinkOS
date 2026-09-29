package dev.linkos.app.dynamicisland.animation

import android.animation.ValueAnimator
import android.view.animation.DecelerateInterpolator

/** Reverses from the current frame. Cancellation cannot deliver an old final frame. */
class IslandAnimator {
    var progress: Float = 0f
        private set
    private var animator: ValueAnimator? = null

    fun animateTo(expanded: Boolean, onFrame: () -> Unit) {
        cancel()
        val target = if (expanded) 1f else 0f
        if (!ValueAnimator.areAnimatorsEnabled()) {
            progress = target
            onFrame()
            return
        }
        animator = ValueAnimator.ofFloat(progress, target).apply {
            duration = 240
            interpolator = DecelerateInterpolator(1.5f)
            addUpdateListener {
                progress = it.animatedValue as Float
                onFrame()
            }
            start()
        }
    }

    fun cancel() {
        animator?.removeAllUpdateListeners()
        animator?.cancel()
        animator = null
    }
}
