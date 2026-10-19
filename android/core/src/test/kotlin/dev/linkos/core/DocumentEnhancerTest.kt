package dev.linkos.core

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CancellationException

class DocumentEnhancerTest {
    private fun gray(value: Int) = (0xff shl 24) or (value shl 16) or (value shl 8) or value

    @Test fun shadowedPaperIsWhitenedWhileFaintGridAndSmallDigitsSurvive() {
        val w = 480; val h = 640
        val pixels = IntArray(w * h) { i -> gray(110 + (i % w) * 125 / w) }
        // Single-pixel table lines and a tiny "1" across differently lit areas.
        for (y in 20 until h - 20) for (x in listOf(60, 240, 420)) {
            pixels[y * w + x] = gray(((pixels[y * w + x] and 255) * .82).toInt())
        }
        for (x in 20 until w - 20) pixels[300 * w + x] = gray(65)
        for (y in 90..101) pixels[y * w + 110] = gray(35)
        DocumentEnhancer.enhance(pixels, w, h)
        for (x in listOf(35, 190, 390)) assertTrue(pixels[200 * w + x] and 255 >= 242)
        for (x in listOf(60, 240, 420)) assertTrue(pixels[200 * w + x] and 255 < 215)
        assertTrue(pixels[95 * w + 110] and 255 < 100)
        assertTrue(pixels[300 * w + 250] and 255 < 150)
    }

    @Test fun coloredPaperBecomesNeutralAndGrayLevelsAreNotThresholded() {
        val pixels = IntArray(120 * 120) { 0xffd2bd9c.toInt() }
        for (x in 10..100) pixels[60 * 120 + x] = gray(100 + x / 2)
        DocumentEnhancer.enhance(pixels, 120, 120)
        assertEquals(255, pixels[0] and 255)
        val levels = (10..100).map { pixels[60 * 120 + it] and 255 }.toSet()
        assertTrue(levels.size > 20)
        assertTrue(pixels.all { (it and 255) == (it shr 8 and 255) && (it and 255) == (it shr 16 and 255) })
    }

    @Test fun tinyAndUniformDarkInputsAreSafe() {
        for (size in listOf(1, 2, 25)) {
            val pixels = IntArray(size * size) { gray(0) }
            DocumentEnhancer.enhance(pixels, size, size)
            assertTrue(pixels.all { it and 255 < 30 })
        }
    }

    @Test fun darkFilledTableHeadersKeepWhiteTextContrast() {
        val w = 480; val h = 640
        val pixels = IntArray(w * h) { gray(230) }
        for (y in 40..180) for (x in 40..440) pixels[y * w + x] = gray(40)
        for (y in 90..102) pixels[y * w + 110] = gray(250)
        DocumentEnhancer.enhance(pixels, w, h)
        assertTrue(pixels[95 * w + 100] and 255 < 80)
        assertEquals(255, pixels[95 * w + 110] and 255)
        assertEquals(255, pixels[300 * w + 100] and 255)
    }

    @Test fun rejectsInvalidOrUnboundedDimensions() {
        for ((w, h) in listOf(0 to 1, -1 to 2, Int.MAX_VALUE to 2, 3000 to 3000)) {
            assertThrows(IllegalArgumentException::class.java) { DocumentEnhancer.enhance(IntArray(1), w, h) }
        }
        assertThrows(IllegalArgumentException::class.java) { DocumentEnhancer.enhance(IntArray(3), 2, 2) }
    }

    @Test fun cancellationStopsBeforePublishingAnImage() {
        var checks = 0
        assertThrows(CancellationException::class.java) {
            DocumentEnhancer.enhance(IntArray(480 * 640) { gray(190) }, 480, 640) {
                if (++checks == 4) throw CancellationException()
            }
        }
    }
}
