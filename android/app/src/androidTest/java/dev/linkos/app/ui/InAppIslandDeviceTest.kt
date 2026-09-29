package dev.linkos.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import dev.linkos.app.chat.IslandConnectionPhase
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InAppIslandDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val automation get() = instrumentation.uiAutomation

    @Test fun foregroundIslandShowsMovingBlueTrailAndOpensConnection() {
        val runtime = (instrumentation.targetContext.applicationContext as LinkApplication).runtime
        assertNull("This test requires an unconnected emulator", runtime.controller.state.value.connectedId)
        assertFalse(runtime.controller.state.value.busy)
        instrumentation.targetContext.startActivity(Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("chat", true))
        val island = awaitNode("LinkOS 灵动岛")
        awaitNode("等待连接")
        val bounds = Rect().also(island::getBoundsInScreen)
        val first = bluePixels(bounds)
        assertTrue("Blue border must be visible inside LinkOS", first.size > 20)
        Thread.sleep(250)
        val second = bluePixels(bounds)
        assertTrue("The trail must move", (first - second).size > 10)
        // Compose exposes the descriptive node separately from its clickable parent.
        var target: AccessibilityNodeInfo? = island
        while(target != null && !target.isClickable) target = target.parent
        assertNotNull("Clickable island", target)
        assertTrue(target!!.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        awaitNode("扫码绑定")
        assertNull(runtime.controller.state.value.connectedId)
    }

    @Test fun transferDecorationFitsExpandedBoundsAndClearsOnTerminalFailure() {
        instrumentation.runOnMainSync {
            val view = IslandBorderView(instrumentation.targetContext)
            view.layout(0, 0, 780, 440)
            fun blue(): Int {
                val image = Bitmap.createBitmap(780, 440, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(image))
                val count = (0 until image.width).sumOf { x -> (0 until image.height).count { y ->
                    val pixel = image.getPixel(x, y)
                    Color.blue(pixel) - Color.red(pixel) > 20
                } }
                image.recycle()
                return count
            }
            view.setPhase(IslandConnectionPhase.CONNECTING)
            assertTrue(blue() > 0)
            view.setPhase(null)
            assertEquals(0, blue())
            view.setPhase(IslandConnectionPhase.IDLE)
            assertTrue(blue() > 0)
            view.release()
        }
    }

    private fun bluePixels(bounds: Rect): Set<Int> {
        val screenshot = automation.takeScreenshot() ?: error("Screenshot unavailable")
        val pixels = mutableSetOf<Int>()
        for(x in bounds.left.coerceAtLeast(0) until bounds.right.coerceAtMost(screenshot.width))
            for(y in bounds.top.coerceAtLeast(0) until bounds.bottom.coerceAtMost(screenshot.height)) {
                val color = screenshot.getPixel(x, y)
                if(Color.blue(color) > 100 && Color.blue(color) - Color.red(color) > 60) pixels += y * screenshot.width + x
            }
        screenshot.recycle()
        return pixels
    }

    private fun awaitNode(label: String): AccessibilityNodeInfo {
        fun tree(root: AccessibilityNodeInfo?): List<AccessibilityNodeInfo> = if(root == null) emptyList()
            else listOf(root) + (0 until root.childCount).flatMap { tree(root.getChild(it)) }
        val deadline = System.currentTimeMillis() + 5000
        do {
            automation.waitForIdle(100, 1000)
            tree(automation.rootInActiveWindow).firstOrNull {
                it.text?.toString() == label || it.contentDescription?.toString() == label
            }?.let { return it }
            Thread.sleep(100)
        } while(System.currentTimeMillis() < deadline)
        error("Missing $label")
    }
}
