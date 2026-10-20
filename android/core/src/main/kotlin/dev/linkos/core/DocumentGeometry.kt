package dev.linkos.core

import kotlin.math.*

data class PaperPoint(val x: Double, val y: Double) {
    operator fun plus(p: PaperPoint) = PaperPoint(x + p.x, y + p.y)
    operator fun minus(p: PaperPoint) = PaperPoint(x - p.x, y - p.y)
    operator fun times(s: Double) = PaperPoint(x * s, y * s)
}

/** Clockwise corners TL/TR/BR/BL, then top/right/bottom/left curve midpoints. */
class DocumentGeometry(points: List<PaperPoint>) {
    val points: List<PaperPoint> = points.toList()
    override fun equals(other: Any?) = other is DocumentGeometry && points == other.points
    override fun hashCode() = points.hashCode()
    fun straight(): DocumentGeometry = corners(points.take(4))
    fun moved(index: Int, point: PaperPoint, curved: Boolean): DocumentGeometry {
        require(index in 0..7)
        val next = points.toMutableList()
        next[index] = point
        if (index < 4) {
            val old = corners(points.take(4)); val base = corners(next.take(4))
            for (edge in 0..3) next[4 + edge] = base.points[4 + edge] + (points[4 + edge] - old.points[4 + edge])
        }
        return DocumentGeometry(next).let { if (curved) it else it.straight() }
    }
    fun packed() = points.flatMap { listOf(it.x.toFloat(), it.y.toFloat()) }.toFloatArray()
    companion object {
        fun corners(corners: List<PaperPoint>): DocumentGeometry {
            require(corners.size == 4)
            val projection = PaperProjection(corners)
            return DocumentGeometry(corners.toList() + listOf(projection.point(.5, 0.0), projection.point(1.0, .5), projection.point(.5, 1.0), projection.point(0.0, .5)))
        }
        fun full() = corners(listOf(PaperPoint(0.0, 0.0), PaperPoint(1.0, 0.0), PaperPoint(1.0, 1.0), PaperPoint(0.0, 1.0)))
        fun unpack(values: FloatArray): DocumentGeometry {
            require(values.size == 16)
            return DocumentGeometry((0..7).map { PaperPoint(values[it * 2].toDouble(), values[it * 2 + 1].toDouble()) })
        }
    }
}

/** Inverse map: perspective first, then bounded curved-edge residuals. No Android or I/O. */
private class PaperProjection(private val p: List<PaperPoint>) {
    val g: Double; val h: Double
    val a: Double; val b: Double; val d: Double; val e: Double
    init {
        require(p.size == 4 && p.all { it.x.isFinite() && it.y.isFinite() && it.x in 0.0..1.0 && it.y in 0.0..1.0 }) { "边界超出照片" }
        for (i in 0..3) {
            val s = p[(i + 1) % 4] - p[i]; val t = p[(i + 2) % 4] - p[(i + 1) % 4]
            require(s.x * t.y - s.y * t.x > .0001) { "四角顺序或范围无效" }
        }
        val x1 = p[1].x - p[2].x; val x2 = p[3].x - p[2].x
        val y1 = p[1].y - p[2].y; val y2 = p[3].y - p[2].y
        val x3 = p[0].x - p[1].x + p[2].x - p[3].x
        val y3 = p[0].y - p[1].y + p[2].y - p[3].y
        if (abs(x3) + abs(y3) < 1e-10) { g = 0.0; h = 0.0 }
        else {
            val det = x1 * y2 - x2 * y1; require(abs(det) > 1e-10)
            g = (x3 * y2 - x2 * y3) / det; h = (x1 * y3 - x3 * y1) / det
        }
        a = p[1].x - p[0].x + g * p[1].x; b = p[3].x - p[0].x + h * p[3].x
        d = p[1].y - p[0].y + g * p[1].y; e = p[3].y - p[0].y + h * p[3].y
    }
    fun point(u: Double, v: Double): PaperPoint {
        val denominator = g * u + h * v + 1
        require(denominator > 1e-8) { "透视边界无效" }
        return PaperPoint((a * u + b * v + p[0].x) / denominator, (d * u + e * v + p[0].y) / denominator)
    }
}

class DocumentWarp(private val geometry: DocumentGeometry) {
    private val p = geometry.points
    private val projection: PaperProjection
    private val offsets: List<PaperPoint>
    init {
        require(p.size == 8 && p.all { it.x.isFinite() && it.y.isFinite() && it.x in 0.0..1.0 && it.y in 0.0..1.0 }) { "边界超出照片" }
        projection = PaperProjection(p.take(4))
        val base = geometry.straight()
        offsets = (0..3).map { p[4 + it] - base.points[4 + it] }
        validate()
    }
    fun point(u: Double, v: Double): PaperPoint {
        return projection.point(u, v) + (offsets[0] * (1 - v) + offsets[2] * v) * (4 * u * (1 - u)) +
            (offsets[3] * (1 - u) + offsets[1] * u) * (4 * v * (1 - v))
    }
    private fun validate() {
        // Both triangles of each dense cell must keep orientation. Reject folds/holes before allocation.
        fun cross(a: PaperPoint, b: PaperPoint, c: PaperPoint): Double {
            val x = b - a; val y = c - a; return x.x * y.y - x.y * y.x
        }
        val n = 48
        val grid = Array(n + 1) { y -> Array(n + 1) { x -> point(x.toDouble() / n, y.toDouble() / n).also {
            require(it.x in -1e-7..1.0000001 && it.y in -1e-7..1.0000001) { "曲边超出照片，请缩小范围" }
        } } }
        for (y in 0 until n) for (x in 0 until n) {
            require(cross(grid[y][x], grid[y][x + 1], grid[y + 1][x + 1]) > 1e-9 &&
                cross(grid[y][x], grid[y + 1][x + 1], grid[y + 1][x]) > 1e-9) { "边界发生折叠，请重新调整" }
        }
    }
    data class Image(val pixels: IntArray, val width: Int, val height: Int)
    fun render(pixels: IntArray, width: Int, height: Int, checkpoint: () -> Unit = {}): Image {
        require(width > 1 && height > 1 && width.toLong() * height <= DocumentEnhancer.MAX_PIXELS && pixels.size == width * height)
        fun length(edge: Int): Double {
            var result = 0.0
            var previous = point(if (edge == 1) 1.0 else 0.0, if (edge == 2) 1.0 else 0.0)
            for (i in 1..64) {
                val t = i / 64.0
                val next = when (edge) { 0 -> point(t, 0.0); 1 -> point(1.0, t); 2 -> point(t, 1.0); else -> point(0.0, t) }
                result += hypot((next.x - previous.x) * (width - 1), (next.y - previous.y) * (height - 1)); previous = next
            }
            return result
        }
        val w = ((length(0) + length(2)) * .5 + 1).roundToInt().coerceAtLeast(2)
        val h = ((length(1) + length(3)) * .5 + 1).roundToInt().coerceAtLeast(2)
        val scale = min(1.0, min(3000.0 / max(w, h), sqrt(DocumentEnhancer.MAX_PIXELS.toDouble() / (w.toLong() * h))))
        val ow = (w * scale).toInt().coerceAtLeast(2); val oh = (h * scale).toInt().coerceAtLeast(2)
        checkpoint(); val output = IntArray(ow * oh)
        for (y in 0 until oh) {
            checkpoint()
            val v = y.toDouble() / (oh - 1); val vv = 4 * v * (1 - v)
            val hx = offsets[0].x * (1 - v) + offsets[2].x * v
            val hy = offsets[0].y * (1 - v) + offsets[2].y * v
            for (x in 0 until ow) {
                val u = x.toDouble() / (ow - 1); val uu = 4 * u * (1 - u)
                val denominator = projection.g * u + projection.h * v + 1
                val qx = (projection.a * u + projection.b * v + p[0].x) / denominator + hx * uu + (offsets[3].x * (1 - u) + offsets[1].x * u) * vv
                val qy = (projection.d * u + projection.e * v + p[0].y) / denominator + hy * uu + (offsets[3].y * (1 - u) + offsets[1].y * u) * vv
                val sx = (qx * (width - 1)).coerceIn(0.0, width - 1.0); val sy = (qy * (height - 1)).coerceIn(0.0, height - 1.0)
                val ix = sx.toInt(); val iy = sy.toInt(); val nx = min(ix + 1, width - 1); val ny = min(iy + 1, height - 1)
                val fx = sx - ix; val fy = sy - iy
                var color = 0xff000000.toInt()
                for (shift in 16 downTo 0 step 8) {
                    fun c(xx: Int, yy: Int) = (pixels[yy * width + xx] ushr shift) and 255
                    val value = (c(ix, iy) * (1 - fx) * (1 - fy) + c(nx, iy) * fx * (1 - fy) + c(ix, ny) * (1 - fx) * fy + c(nx, ny) * fx * fy).roundToInt().coerceIn(0, 255)
                    color = color or (value shl shift)
                }
                output[y * ow + x] = color
            }
        }
        return Image(output, ow, oh)
    }
}
