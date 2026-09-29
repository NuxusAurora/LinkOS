package dev.linkos.app.dynamicisland.overlay

import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager

/** Android 12+ overlay policy, shared by collapsed and expanded windows. */
object IslandLayoutParamsFactory {
    fun create(): WindowManager.LayoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        flags(expanded = false),
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        setFitInsetsTypes(0)
        layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        setTitle("LinkOS Dynamic Island")
    }

    fun flags(expanded: Boolean): Int =
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            (if (expanded) 0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
}
