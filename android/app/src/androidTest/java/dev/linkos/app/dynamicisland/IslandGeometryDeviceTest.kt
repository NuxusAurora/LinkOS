package dev.linkos.app.dynamicisland

import android.graphics.Insets
import android.graphics.Rect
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
        assertEquals(48, p.bounds.width())
        assertEquals(190, p.bounds.height())
        assertTrue(p.safeBounds.contains(p.bounds))
        assertTrue(p.bounds.top >= 88)
    }

    @Test fun bothLandscapeRotationsAvoidASideCutoutAndKeepTopEdge() {
        for (insets in listOf(Insets.of(80, 24, 64, 24), Insets.of(64, 24, 80, 24))) {
            val g = geometry(2400, 1080, insets)
            val p = resolver.resolve(g)
            assertEquals(IslandEdge.TOP, p.edge)
            assertEquals(32, p.bounds.top)
            assertEquals(190, p.bounds.width())
            assertEquals(48, p.bounds.height())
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

    private fun geometry(width: Int, height: Int, insets: Insets = Insets.of(0, 80, 0, 64)) =
        ScreenGeometry(width, height, insets.top, emptyList(), Insets.of(0, 0, 0, insets.bottom), 1f, insets)
}
