package dev.linkos.core

import kotlin.math.*

/** Conservative bright-paper component estimate. Failure retains the entire photo, never a guessed crop. */
object PaperOutline {
    data class Estimate(val geometry: DocumentGeometry, val found: Boolean)
    fun estimate(pixels: IntArray, width: Int, height: Int, checkpoint: () -> Unit = {}): Estimate {
        require(width > 1 && height > 1 && width.toLong() * height <= DocumentEnhancer.MAX_PIXELS && pixels.size == width * height)
        val scale = min(1.0, 320.0 / max(width, height))
        val w = max(2, (width * scale).roundToInt()); val h = max(2, (height * scale).roundToInt())
        val gray = IntArray(w * h); val histogram = IntArray(256)
        for (y in 0 until h) {
            checkpoint()
            for (x in 0 until w) {
                val c = pixels[(y.toDouble() * (height - 1) / (h - 1)).roundToInt() * width + (x.toDouble() * (width - 1) / (w - 1)).roundToInt()]
                val l = (((c ushr 16) and 255) * 77 + ((c ushr 8) and 255) * 150 + (c and 255) * 29) shr 8
                gray[y * w + x] = l; histogram[l]++
            }
        }
        val totalSum = histogram.indices.sumOf { it.toDouble() * histogram[it] }
        var leftCount = 0; var leftSum = 0.0; var best = 0.0; var threshold = 0
        for (t in 0..254) {
            leftCount += histogram[t]; leftSum += t.toDouble() * histogram[t]
            val rightCount = gray.size - leftCount
            if (leftCount == 0 || rightCount == 0) continue
            val delta = leftSum / leftCount - (totalSum - leftSum) / rightCount
            val variance = leftCount.toDouble() * rightCount * delta * delta
            if (variance > best) { best = variance; threshold = t }
        }
        val fallback = Estimate(DocumentGeometry.full(), false)
        val contrast = gray.maxOrNull()!! - gray.minOrNull()!!
        if (contrast < 35 || best == 0.0) return fallback
        threshold = threshold.coerceIn(60, 235)
        val visited = BooleanArray(gray.size); val queue = IntArray(gray.size)
        var largest = IntArray(0)
        for (start in gray.indices) {
            if (visited[start] || gray[start] <= threshold) continue
            checkpoint()
            var tail = 1; var head = 0; queue[0] = start; visited[start] = true
            while (head < tail) {
                val i = queue[head++]; val x = i % w; val y = i / w
                fun add(n: Int) { if (!visited[n] && gray[n] > threshold) { visited[n] = true; queue[tail++] = n } }
                if (x > 0) add(i - 1); if (x < w - 1) add(i + 1)
                if (y > 0) add(i - w); if (y < h - 1) add(i + w)
            }
            if (tail > largest.size) largest = queue.copyOf(tail)
        }
        if (largest.size < gray.size * .09 || largest.size > gray.size * .97) return fallback
        // A complete page needs a visible surrounding background. A component reaching
        // the photo edge may be illumination on full-frame paper: never crop that guess.
        if (largest.any { it % w <= 1 || it % w >= w - 2 || it / w <= 1 || it / w >= h - 2 }) return fallback
        fun normalized(i: Int) = PaperPoint((i % w).toDouble() / (w - 1), (i / w).toDouble() / (h - 1))
        val corners = listOf(largest.minBy { it % w + it / w }, largest.maxBy { it % w - it / w },
            largest.maxBy { it % w + it / w }, largest.minBy { it % w - it / w }).map(::normalized)
        val straight = runCatching { DocumentGeometry.corners(corners).also { DocumentWarp(it) } }.getOrNull() ?: return fallback
        val points = straight.points.toMutableList()
        for (edge in 0..3) {
            val middle = points[4 + edge]
            val candidates = largest.filter { i ->
                if (edge % 2 == 0) abs(i % w - middle.x * (w - 1)) <= 2 else abs(i / w - middle.y * (h - 1)) <= 2
            }
            if (candidates.isEmpty()) continue
            val boundary = normalized(when (edge) {
                0 -> candidates.minBy { it / w }; 1 -> candidates.maxBy { it % w }
                2 -> candidates.maxBy { it / w }; else -> candidates.minBy { it % w }
            })
            points[4 + edge] = if (edge % 2 == 0) PaperPoint(middle.x, boundary.y) else PaperPoint(boundary.x, middle.y)
        }
        val curved = DocumentGeometry(points)
        return Estimate(runCatching { DocumentWarp(curved); curved }.getOrDefault(straight), true)
    }
}
