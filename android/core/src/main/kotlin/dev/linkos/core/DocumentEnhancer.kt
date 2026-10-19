package dev.linkos.core

import kotlin.math.floor
import kotlin.math.min

/** Local illumination correction. Keeps gray strokes instead of binarizing financial/table data. */
object DocumentEnhancer {
    const val MAX_PIXELS = 6_000_000

    /** Mutates only the supplied pixels. The caller owns cancellation and bitmap/file lifetimes. */
    fun enhance(pixels: IntArray, width: Int, height: Int, checkCancelled: () -> Unit = {}) {
        require(width > 0 && height > 0 && width.toLong() * height <= MAX_PIXELS)
        require(pixels.size == width * height)
        val tile = (min(width, height) / 24).coerceIn(24, 96)
        val columns = (width + tile - 1) / tile
        val rows = (height + tile - 1) / tile
        val paper = FloatArray(columns * rows)
        val histogram = IntArray(256)
        for (ty in 0 until rows) {
            checkCancelled()
            for (tx in 0 until columns) {
                histogram.fill(0)
                val right = min(width, (tx + 1) * tile)
                val bottom = min(height, (ty + 1) * tile)
                for (y in ty * tile until bottom) for (x in tx * tile until right) {
                    histogram[luma(pixels[y * width + x])]++
                }
                val count = (right - tx * tile) * (bottom - ty * tile)
                val rank = (count * 9 + 9) / 10
                var total = 0
                var value = 0
                while (value < 255) {
                    total += histogram[value]
                    if (total >= rank) break
                    value++
                }
                paper[ty * columns + tx] = value.toFloat()
            }
        }
        // Dark filled headers are ink, not underexposed paper. Do not normalize them to white.
        val minimumPaper = maxOf(32f, (paper.maxOrNull() ?: 255f) * .45f)
        for (y in 0 until height) {
            checkCancelled()
            val gy = (y + .5f) / tile - .5f
            val top = floor(gy).toInt()
            val fy = gy - top
            val y0 = top.coerceIn(0, rows - 1) * columns
            val y1 = (top + 1).coerceIn(0, rows - 1) * columns
            for (x in 0 until width) {
                val gx = (x + .5f) / tile - .5f
                val left = floor(gx).toInt()
                val fx = gx - left
                val x0 = left.coerceIn(0, columns - 1)
                val x1 = (left + 1).coerceIn(0, columns - 1)
                val upper = paper[y0 + x0] * (1 - fx) + paper[y0 + x1] * fx
                val lower = paper[y1 + x0] * (1 - fx) + paper[y1 + x1] * fx
                val background = (upper * (1 - fy) + lower * fy).coerceAtLeast(minimumPaper)
                val normalized = (luma(pixels[y * width + x]) + 2f) * 255 / background
                val gray = (255 - (255 - normalized) * 1.4f).toInt().coerceIn(0, 255)
                pixels[y * width + x] = (0xff shl 24) or (gray shl 16) or (gray shl 8) or gray
            }
        }
    }

    private fun luma(pixel: Int) = ((pixel shr 16 and 255) * 77 + (pixel shr 8 and 255) * 150 + (pixel and 255) * 29) shr 8
}
