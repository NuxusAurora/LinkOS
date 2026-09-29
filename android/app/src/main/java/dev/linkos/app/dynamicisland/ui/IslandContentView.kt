package dev.linkos.app.dynamicisland.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.ScrollView

/** A small scrollable window keeps all chat actions reachable above a short IME. */
class IslandContentView(context: Context) : ScrollView(context) {
    init {
        isFillViewport = false
        background = GradientDrawable().apply {
            setColor(Color.BLACK)
            cornerRadius = 24 * resources.displayMetrics.density
        }
        clipToOutline = true
    }
}
