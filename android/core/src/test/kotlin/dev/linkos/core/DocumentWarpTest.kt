package dev.linkos.core

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CancellationException
import kotlin.math.*

class DocumentWarpTest {
    private fun gray(x: Int) = 0xff000000.toInt() or (x shl 16) or (x shl 8) or x
    @Test fun identityKeepsEveryPixelAndCorners() {
        val source = IntArray(96 * 128) { gray(it % 251) }
        val result = DocumentWarp(DocumentGeometry.full()).render(source, 96, 128)
        assertEquals(96, result.width); assertEquals(128, result.height); assertArrayEquals(source, result.pixels)
    }
    @Test fun perspectiveKeepsStraightLinesAndTrueProjectiveSpacing() {
        val corners = listOf(PaperPoint(.2, .1), PaperPoint(.8, .2), PaperPoint(.95, .9), PaperPoint(.05, .9))
        val geometry = DocumentGeometry.corners(corners); val warp = DocumentWarp(geometry)
        assertEquals(corners[0], warp.point(0.0, 0.0)); assertEquals(corners[2].x, warp.point(1.0, 1.0).x, 1e-9)
        for (i in 0..10) {
            val q = warp.point(i / 10.0, 0.0); val a = corners[0]; val b = corners[1]
            assertEquals(0.0, (q.x - a.x) * (b.y - a.y) - (q.y - a.y) * (b.x - a.x), 1e-9)
        }
        assertEquals(geometry.points[4].x, warp.point(.5, 0.0).x, 1e-9)
        assertNotEquals(.5, warp.point(.5, .5).y, .001)
    }
    @Test fun curvedRasterBecomesRectangularGridWithoutLosingLines() {
        val p = DocumentGeometry.corners(listOf(PaperPoint(.1,.1),PaperPoint(.9,.1),PaperPoint(.9,.8),PaperPoint(.1,.8))).points.toMutableList()
        p[4] = p[4] + PaperPoint(0.0,.1); p[6] = p[6] + PaperPoint(0.0,.1)
        val warp = DocumentWarp(DocumentGeometry(p)); val w = 301; val h = 301
        val input = IntArray(w*h) { i ->
            val x = i % w / (w - 1.0); val y = i / w / (h - 1.0); val u = (x - .1) / .8
            val v = (y - .1 - .1 * 4 * u * (1-u)) / .7
            gray(if (u in 0.0..1.0 && v in 0.0..1.0 && abs(v - .5) < .008) 20 else 240)
        }
        val result = warp.render(input,w,h)
        for (x in 10 until result.width-10) assertTrue(result.pixels[(result.height/2)*result.width+x] and 255 < 130)
        assertEquals(p[4].y,warp.point(.5,0.0).y,1e-9)
    }
    @Test fun invalidAndFoldedBoundariesFailBeforeSampling() {
        val reversed = DocumentGeometry.full().points.toMutableList().apply { this[1]=this[3].also { this[3]=this[1] } }
        assertThrows(IllegalArgumentException::class.java) { DocumentWarp(DocumentGeometry(reversed)) }
        val folded = DocumentGeometry.full().points.toMutableList().apply { this[4]=PaperPoint(.5,.95);this[6]=PaperPoint(.5,.05) }
        assertThrows(IllegalArgumentException::class.java) { DocumentWarp(DocumentGeometry(folded)) }
        assertThrows(IllegalArgumentException::class.java) { DocumentWarp(DocumentGeometry.full()).render(IntArray(2),Int.MAX_VALUE,2) }
    }
    @Test fun cancellationStopsAndGeometryRoundTrips() {
        val geometry=DocumentGeometry.full(); assertEquals(geometry,DocumentGeometry.unpack(geometry.packed()))
        var checks=0
        assertThrows(CancellationException::class.java) { DocumentWarp(geometry).render(IntArray(10000),100,100) { if(++checks==10)throw CancellationException() } }
    }
    @Test fun automaticPaperOutlineAndUncertainFallback() {
        val w=240;val h=300;val source=IntArray(w*h){gray(35)}
        for(y in 30..265)for(x in 20..215)source[y*w+x]=gray(235)
        val result=PaperOutline.estimate(source,w,h);assertTrue(result.found)
        assertEquals(20.0/(w-1),result.geometry.points[0].x,.01)
        assertFalse(PaperOutline.estimate(IntArray(w*h){gray(235)},w,h).found)
        assertEquals(DocumentGeometry.full(),PaperOutline.estimate(IntArray(w*h){gray(0)},w,h).geometry)
    }
    @Test fun fullFrameShadowAndTableMustNotBecomeACropOfBrightCells() {
        val w=300;val h=400
        val photo=IntArray(w*h) { i -> gray(120 + (i%w)*125/w) }
        for(x in 25..275 step 63)for(y in 65..360)photo[y*w+x]=gray(40)
        for(y in 65..360 step 27)for(x in 25..275)photo[y*w+x]=gray(40)
        val result=PaperOutline.estimate(photo,w,h)
        assertFalse(result.found);assertEquals(DocumentGeometry.full(),result.geometry)
        assertArrayEquals(photo,DocumentWarp(result.geometry).render(photo,w,h).pixels)
    }
}
