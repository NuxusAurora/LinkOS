package dev.linkos.app.dynamicisland

import android.graphics.Insets
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.content.res.Configuration
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.dynamicisland.geometry.IslandEdge
import dev.linkos.app.dynamicisland.geometry.LongEdgeLayoutResolver
import dev.linkos.app.dynamicisland.geometry.ScreenGeometry
import dev.linkos.app.dynamicisland.geometry.ScreenGeometryProvider
import dev.linkos.app.dynamicisland.overlay.IslandWindowManager
import dev.linkos.app.dynamicisland.ui.IslandContentView
import dev.linkos.app.dynamicisland.ui.LongEdgeIslandView
import dev.linkos.app.chat.ConnectionIslandDrawable
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IslandGeometryDeviceTest {
    private val resolver = LongEdgeLayoutResolver()

    @Test fun portraitUsesLeftEdgeAndRespectsStatusBarAndGestures() {
        val g = geometry(1080, 2400, Insets.of(24, 80, 24, 64))
        val p = resolver.resolve(g)
        assertEquals(IslandEdge.LEFT, p.edge)
        assertEquals(32, p.bounds.left)
        assertEquals(44, p.bounds.width())
        assertEquals(128, p.bounds.height())
        assertTrue(p.safeBounds.contains(p.bounds))
        assertTrue(p.bounds.top >= 88)
    }

    @Test fun explicitTopEdgeInBothLandscapeRotationsAvoidsSideCutouts() {
        for (insets in listOf(Insets.of(80, 24, 64, 24), Insets.of(64, 24, 80, 24))) {
            val g = geometry(2400, 1080, insets)
            val p = resolver.resolve(g, edge = IslandEdge.TOP)
            assertEquals(IslandEdge.TOP, p.edge)
            assertEquals(32, p.bounds.top)
            assertEquals(128, p.bounds.width())
            assertEquals(44, p.bounds.height())
            assertTrue(p.safeBounds.contains(p.bounds))
            assertTrue(p.safeBounds.contains(resolver.contentBounds(g, p, 1f)))
        }
    }

    @Test fun openingAndClosingGrowIntoTheScreenWithoutMovingTheIsland() {
        for (g in listOf(geometry(1080, 2400), geometry(2400, 1080))) {
            val p = resolver.resolve(g, .3f)
            val fixed = Rect(p.bounds)
            var previousArea = 0
            for (progress in listOf(0f, .25f, .5f, .75f, 1f)) {
                val body = resolver.contentBounds(g, p, progress)
                assertEquals(fixed, p.bounds)
                assertTrue(p.safeBounds.contains(body))
                assertFalse(Rect.intersects(p.bounds, body))
                assertTrue(body.width() * body.height() >= previousArea)
                previousArea = body.width() * body.height()
            }
        }
    }

    @Test fun keyboardConstrainsBothWindowsAndKeepsContentScrollable() {
        val g = geometry(1080, 2400)
        val p = resolver.resolve(g, 1f, imeBottom = 1000)
        assertEquals(1392, p.safeBounds.bottom)
        assertTrue(p.safeBounds.contains(p.bounds))
        assertTrue(p.safeBounds.contains(resolver.contentBounds(g, p, 1f)))
    }

    @Test fun alongEdgeFractionSurvivesRotationAndResolutionChange() {
        for (g in listOf(geometry(1080, 2400), geometry(2400, 1080), geometry(720, 1600))) {
            val p = resolver.resolve(g, .25f)
            val actual = if (p.edge == IslandEdge.LEFT)
                (p.bounds.top - p.safeBounds.top).toFloat() / (p.safeBounds.height() - p.bounds.height())
            else (p.bounds.left - p.safeBounds.left).toFloat() / (p.safeBounds.width() - p.bounds.width())
            assertEquals(.25f, actual, .001f)
        }
    }

    @Test fun draggingIsClampedAndInvalidPositionUsesCenter() {
        val g = geometry(1080, 2400)
        assertEquals(resolver.resolve(g, 0f), resolver.resolve(g, -5f))
        assertEquals(resolver.resolve(g, 1f), resolver.resolve(g, 5f))
        assertEquals(resolver.resolve(g, .5f), resolver.resolve(g, Float.NaN))
        for (fraction in listOf(0f, 1f)) {
            val p = resolver.resolve(g, fraction)
            assertTrue(p.safeBounds.contains(resolver.contentBounds(g, p, 1f)))
        }
    }

    @Test fun narrowViewportAndLargeDensityStayWithinUsableBounds() {
        val g = geometry(720, 1080, Insets.of(30, 100, 30, 80)).copy(density = 3f)
        val p = resolver.resolve(g)
        assertTrue(p.safeBounds.contains(p.bounds))
        val body = resolver.contentBounds(g, p, 1f)
        assertTrue(p.safeBounds.contains(body))
        assertFalse(Rect.intersects(p.bounds, body))
    }

    @Test fun dragCanCrossEveryCornerWithoutLiftingThePointer() {
        val g = geometry(1080, 2400)
        var edge = IslandEdge.LEFT
        val safe = resolver.resolve(g).safeBounds
        val route = listOf(
            Triple(safe.left + 22f, safe.top.toFloat(), IslandEdge.TOP),
            Triple(safe.right.toFloat(), safe.top + 22f, IslandEdge.RIGHT),
            Triple(safe.right - 22f, safe.bottom.toFloat(), IslandEdge.BOTTOM),
            Triple(safe.left.toFloat(), safe.bottom - 22f, IslandEdge.LEFT))
        for ((x, y, expected) in route) {
            val position = resolver.positionAt(g, x, y, edge)
            assertEquals(expected, position.edge)
            edge = position.edge
            assertTrue(safe.contains(resolver.resolve(g, position.fraction, edge = edge).bounds))
        }
    }

    @Test fun allFourEdgesOpenInwardAndKeepPositionAcrossRotationAndIme() {
        for (g in listOf(geometry(1080, 2400), geometry(2400, 1080), geometry(720, 1600).copy(imeBottom = 500))) {
            for (edge in IslandEdge.entries) {
                val p = resolver.resolve(g, .25f, g.imeBottom, edge)
                assertEquals(edge, p.edge)
                assertTrue(p.safeBounds.contains(p.bounds))
                for (progress in listOf(.1f, .5f, 1f)) {
                    val body = resolver.contentBounds(g, p, progress, g.dp(144))
                    assertTrue(p.safeBounds.contains(body))
                    assertFalse(Rect.intersects(p.bounds, body))
                }
                assertTrue(resolver.contentBounds(g, p, 1f, g.dp(144)).height() <= g.dp(144))
            }
        }
    }

    @Test fun compactLabelUsesContentLengthAndLongLabelsStayBounded() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val view = LongEdgeIslandView(instrumentation.targetContext)
            view.label = "L  等待连接"
            val density = view.resources.displayMetrics.density
            val side = view.preferredLength(IslandEdge.LEFT)
            assertEquals(listOf("等", "待", "连", "接"), view.verticalGlyphs(side))
            val top = view.preferredLength(IslandEdge.TOP)
            assertTrue(side < 100 * density)
            assertTrue(top < 100 * density)
            view.label = "L  " + "这是长消息".repeat(20)
            assertEquals("…", view.verticalGlyphs(view.preferredLength(IslandEdge.LEFT)).last())
            assertTrue(view.preferredLength(IslandEdge.LEFT) <= 128 * density)
            assertTrue(view.preferredLength(IslandEdge.TOP) <= 128 * density)
            val g = geometry(1080, 2400)
            assertEquals(72, resolver.resolve(g, islandLength = 72).bounds.height())
            assertEquals(64, resolver.resolve(g, edge = IslandEdge.TOP, islandLength = 64).bounds.width())
        }
    }

    @Test fun refreshAndDisposeBeforeFirstTraversalDoNotDuplicateOrOrphanWindows() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        lateinit var island: LongEdgeIslandView
        lateinit var content: IslandContentView
        var failures = 0
        instrumentation.runOnMainSync {
            val windows = context.getSystemService(WindowManager::class.java)
            island = LongEdgeIslandView(context)
            content = IslandContentView(context)
            val manager = IslandWindowManager(context, windows, ScreenGeometryProvider(context, windows)) { failures++ }
            try {
                manager.attach(island, content)
                manager.setExpanded(false)
                manager.refresh()
                manager.setExpanded(true)
                manager.setExpanded(false)
                assertEquals(0, failures)
            } finally { manager.dispose() }
        }
        instrumentation.waitForIdleSync()
        instrumentation.runOnMainSync {
            assertFalse(island.isAttachedToWindow)
            assertFalse(content.isAttachedToWindow)
            assertEquals(0, failures)
        }
    }

    @Test fun slimSurfaceFitsTextAndPreservesGestureAreaOnEveryEdgeAndFontScale() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            for (scale in listOf(1f, 1.5f, 2f)) {
                val context = instrumentation.targetContext.createConfigurationContext(
                    Configuration(instrumentation.targetContext.resources.configuration).apply { fontScale = scale })
                val density = context.resources.displayMetrics.density
                val tapBreadth = kotlin.math.round(44 * density).toInt()
                for (edge in IslandEdge.entries) {
                    val surface = ConnectionIslandDrawable(density)
                    val view = LongEdgeIslandView(context).apply {
                        setCompactBackground(surface); label = "L  等待连接"; this.edge = edge
                    }
                    val length = view.preferredLength(edge)
                    val width = if (edge.vertical) tapBreadth else length
                    val height = if (edge.vertical) length else tapBreadth
                    view.layout(0, 0, width, height)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    try {
                        view.draw(Canvas(bitmap))
                        val visibleBreadth = if (edge.vertical) surface.bounds.width() else surface.bounds.height()
                        assertEquals(tapBreadth, if (edge.vertical) view.width else view.height)
                        assertTrue(visibleBreadth < tapBreadth)
                        if (scale == 1f) assertEquals(24 * density, visibleBreadth.toFloat(), 2f)
                        var textPixels = 0
                        for (y in 0 until height) for (x in 0 until width) {
                            val pixel = bitmap.getPixel(x, y)
                            if (Color.alpha(pixel) > 0 && Color.red(pixel) > 220 && Color.green(pixel) > 220 && Color.blue(pixel) > 220) {
                                textPixels++
                                assertTrue(surface.bounds.contains(x, y))
                                if (edge.vertical) assertTrue(x > surface.bounds.left + density && x < surface.bounds.right - density)
                                else assertTrue(y > surface.bounds.top + density && y < surface.bounds.bottom - density)
                            }
                        }
                        assertTrue("No readable text for $edge at scale $scale", textPixels > 0)
                        val directory = java.io.File(instrumentation.targetContext.getExternalFilesDir(null), "island-slim-review").apply { mkdirs() }
                        java.io.File(directory, "${edge.name}-$scale.png").outputStream().use {
                            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                        }
                    } finally { surface.dispose(); bitmap.recycle() }
                }
            }
        }
    }

    private fun geometry(width: Int, height: Int, insets: Insets = Insets.of(0, 80, 0, 64)) =
        ScreenGeometry(width, height, insets.top, emptyList(), Insets.of(0, 0, 0, insets.bottom), 1f, insets)
}
