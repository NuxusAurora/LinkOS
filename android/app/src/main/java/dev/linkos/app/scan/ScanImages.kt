package dev.linkos.app.scan

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import dev.linkos.core.DocumentEnhancer
import dev.linkos.core.DocumentGeometry
import dev.linkos.core.DocumentWarp
import dev.linkos.core.PaperOutline
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import kotlin.math.min
import kotlin.math.sqrt

internal object ScanImages {
    const val MAX_BYTES = 32L * 1024 * 1024
    data class Preview(val original: Bitmap, val enhanced: Bitmap, val geometry: DocumentGeometry, val detected: Boolean) {
        fun recycle() { original.recycle(); enhanced.recycle() }
    }

    /** Called off the main thread. Files stay inside the caller's private session directory. */
    suspend fun process(source: File, output: File, geometry: DocumentGeometry? = null, enhance: Boolean = true): Preview {
        val context = currentCoroutineContext()
        val image = decode(source)
        var original: Bitmap? = null
        var enhanced: Bitmap? = null
        var flattened: Bitmap? = null
        val part = File(output.parentFile, "scan.part")
        try {
            context.ensureActive()
            original = thumbnail(image)
            val width = image.width; val height = image.height
            val pixels = IntArray(width * height)
            image.getPixels(pixels, 0, width, 0, 0, width, height)
            image.recycle() // Source pixels and original thumbnail now own all required data.
            val estimate = geometry?.let { PaperOutline.Estimate(it, true) }
                ?: PaperOutline.estimate(pixels, width, height) { context.ensureActive() }
            val warped = DocumentWarp(estimate.geometry).render(pixels, width, height) { context.ensureActive() }
            if (enhance) DocumentEnhancer.enhance(warped.pixels, warped.width, warped.height) { context.ensureActive() }
            val flat = Bitmap.createBitmap(warped.pixels, warped.width, warped.height, Bitmap.Config.ARGB_8888)
            flattened = flat
            enhanced = thumbnail(flat)
            val result = Preview(original, enhanced, estimate.geometry, estimate.found)
            part.outputStream().use { check(flat.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            context.ensureActive()
            check(part.length() in 1..MAX_BYTES) { "扫描图片过大，请重拍" }
            check(part.renameTo(output)) { "无法保存扫描图片" }
            return result
        } catch (e: Throwable) {
            original?.recycle(); enhanced?.recycle()
            throw e
        } finally {
            if (!image.isRecycled) image.recycle()
            flattened?.recycle(); part.delete()
        }
    }

    internal fun decode(source: File): Bitmap {
        require(source.isFile && source.length() in 4..128L * 1024 * 1024) { "未收到有效照片，请重拍" }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.path, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outMimeType == "image/jpeg") { "相机未返回 JPEG 照片" }
        val scale = min(1.0, min(3000.0 / maxOf(bounds.outWidth, bounds.outHeight),
            sqrt(DocumentEnhancer.MAX_PIXELS.toDouble() / (bounds.outWidth.toLong() * bounds.outHeight))))
        var sample = 1
        while (sample < 1 shl 29 && sample * 2 <= 1 / scale) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample; inMutable = true; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        var image = requireNotNull(BitmapFactory.decodeFile(source.path, options)) { "无法读取照片，请重拍" }
        try {
            val targetWidth = (bounds.outWidth * scale).toInt().coerceAtLeast(1)
            val targetHeight = (bounds.outHeight * scale).toInt().coerceAtLeast(1)
            if (image.width > targetWidth || image.height > targetHeight) {
                val smaller = Bitmap.createScaledBitmap(image, targetWidth, targetHeight, true)
                if (smaller !== image) { image.recycle(); image = smaller }
            }
            val orientation = ExifInterface(source).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            val matrix = Matrix().apply {
                when (orientation) {
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
                    ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                    ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(-90f); postScale(-1f, 1f) }
                    ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
                }
            }
            if (!matrix.isIdentity) {
                val oriented = Bitmap.createBitmap(image, 0, 0, image.width, image.height, matrix, true)
                if (oriented !== image) { image.recycle(); image = oriented }
            }
            if (!image.isMutable) {
                val mutable = requireNotNull(image.copy(Bitmap.Config.ARGB_8888, true))
                image.recycle(); image = mutable
            }
            return image
        } catch (e: Throwable) { image.recycle(); throw e }
    }

    private fun thumbnail(image: Bitmap): Bitmap {
        val ratio = min(1.0, 1400.0 / maxOf(image.width, image.height))
        val small = Bitmap.createScaledBitmap(image, (image.width * ratio).toInt().coerceAtLeast(1), (image.height * ratio).toInt().coerceAtLeast(1), true)
        return if (small === image) requireNotNull(image.copy(Bitmap.Config.ARGB_8888, false)) else small
    }
}
