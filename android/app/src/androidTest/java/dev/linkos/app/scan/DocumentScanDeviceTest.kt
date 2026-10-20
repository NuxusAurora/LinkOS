package dev.linkos.app.scan

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.ExifInterface
import android.view.accessibility.AccessibilityNodeInfo
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.core.DocumentEnhancer
import dev.linkos.core.SelectedFile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
class DocumentScanDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val ui get() = instrumentation.uiAutomation

    @Test fun jpegOrientationBoundsAndLosslessGrayOutputKeepOriginalUnchanged() = runBlocking {
        val root = File(context.cacheDir, "scan-image-test").apply { mkdirs() }
        val source = File(root, "source.jpg"); val output = File(root, "scan.png")
        try {
            chart(source, 4000, 2400)
            ExifInterface(source).apply { setAttribute(ExifInterface.TAG_ORIENTATION, "6"); saveAttributes() }
            val before = digest(source.readBytes())
            val decoded = ScanImages.decode(source)
            assertTrue(decoded.width < decoded.height)
            assertTrue(decoded.height <= 3000)
            assertTrue(decoded.width.toLong() * decoded.height <= DocumentEnhancer.MAX_PIXELS)
            decoded.recycle()
            val preview = ScanImages.process(source, output)
            try {
                assertEquals(dev.linkos.core.DocumentGeometry.full(), preview.geometry)
                assertFalse(preview.detected)
                assertTrue(preview.enhanced.width < preview.enhanced.height)
                assertEquals(before, digest(source.readBytes()))
                val header = ByteArray(8)
                java.io.DataInputStream(output.inputStream()).use { it.readFully(header) }
                assertArrayEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10), header)
                val image = BitmapFactory.decodeFile(output.path)
                try {
                    assertEquals(image.getPixel(50, 50) and 255, image.getPixel(50, 50) shr 16 and 255)
                    assertTrue((image.getPixel(50, 50) and 255) > 230)
                } finally { image.recycle() }
            } finally { preview.recycle() }
            assertFalse(File(root, "scan.part").exists())
        } finally { source.delete(); output.delete(); root.delete() }
    }

    @Test fun malformedPicturesAndSessionTraversalAreRejected() {
        for (name in listOf("../other", "/data/photo", "scan-../", "scan-invalid")) assertFalse(ScanViewModel.validSession(name))
        val file = File(context.cacheDir, "scan-invalid-test.jpg")
        try {
            file.writeBytes(byteArrayOf())
            assertThrows(IllegalArgumentException::class.java) { ScanImages.decode(file) }
            file.writeText("not a jpeg")
            assertThrows(IllegalArgumentException::class.java) { ScanImages.decode(file) }
        } finally { file.delete() }
    }

    @Test fun nativePreviewOriginalRecreationAndQueuedSourceOutlivePageCleanup() {
        var activity = launch()
        var model: ScanViewModel? = null
        instrumentation.runOnMainSync { model = ViewModelProvider(activity)[ScanViewModel::class.java]; model!!.prepareCamera() }
        val vm = model!!
        chart(vm.source)
        instrumentation.runOnMainSync { vm.cameraResult(true) }
        await { vm.state.value.enhanced != null }
        assertEquals(dev.linkos.core.DocumentGeometry.full(), vm.state.value.geometry)
        assertNotNull(find("扫描增强结果"))
        if ((context.applicationContext as dev.linkos.app.LinkApplication).runtime.files.state.value.connectedId == null)
            assertFalse(clickable("发送到电脑")!!.isEnabled)
        screenshot("scan-enhanced")
        click("原图"); assertNotNull(find("扫描原图")); screenshot("scan-original")
        val monitor = instrumentation.addMonitor(DocumentScanActivity::class.java.name, null, false)
        instrumentation.runOnMainSync { activity.recreate() }
        activity = monitor.waitForActivityWithTimeout(10000) as DocumentScanActivity
        instrumentation.removeMonitor(monitor)
        instrumentation.runOnMainSync { assertSame(vm, ViewModelProvider(activity)[ScanViewModel::class.java]) }
        assertNotNull(find("扫描原图"))
        click("扫描效果")
        val expected = digest(File(vm.directory, "scan.png").readBytes())
        var selected: SelectedFile? = null
        instrumentation.runOnMainSync { vm.send({ selected = it }, { activity.finish() }) }
        await { selected != null && !vm.directory.exists() }
        assertEquals(expected, digest(selected!!.open().use { it.readBytes() }))
        assertEquals(expected, digest(selected!!.open().use { it.readBytes() }))
    }

    @Test fun realSystemCameraCancelRetakeAndResultProduceReviewWithoutAutoSend() {
        ui.executeShellCommand("pm grant ${context.packageName} android.permission.CAMERA").close()
        val activity = launch()
        var model: ScanViewModel? = null
        instrumentation.runOnMainSync { model = ViewModelProvider(activity)[ScanViewModel::class.java] }
        val vm = model!!
        try {
            click("拍照扫描")
            await { vm.state.value.cameraPending }
            Thread.sleep(1200)
            ui.executeShellCommand("input keyevent 4").close()
            assertNotNull(find("已取消拍照"))
            assertFalse(vm.source.exists())
            click("拍照扫描")
            Thread.sleep(1800)
            ui.executeShellCommand("input keyevent 27").close()
            click("Done")
            await { vm.state.value.enhanced != null }
            assertNotNull(find("扫描增强结果"))
            assertTrue(vm.source.length() > 1000)
            assertFalse(vm.state.value.cameraPending)
            screenshot("scan-camera-result")
            click("重新拍照")
            Thread.sleep(1200)
            ui.executeShellCommand("input keyevent 4").close()
            assertNotNull(find("已取消拍照"))
            assertFalse(File(vm.directory, "scan.png").exists())
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
            await { !vm.directory.exists() }
        }
    }

    @Test fun boundaryDragCancelApplyAndRejectedFoldKeepAppliedPng() {
        val activity = launch()
        lateinit var vm: ScanViewModel
        instrumentation.runOnMainSync { vm = ViewModelProvider(activity)[ScanViewModel::class.java]; vm.prepareCamera() }
        try {
        chart(vm.source)
        val sourceHash = digest(vm.source.readBytes())
        instrumentation.runOnMainSync { vm.cameraResult(true) }
        await { vm.state.value.enhanced != null && !vm.state.value.busy }
        val output = File(vm.directory, "scan.png")
        val originalOutput = digest(output.readBytes())
        click("展平")
        val before = vm.state.value.draft!!.points[4]
        val bounds = android.graphics.Rect(); find("上边曲线")!!.getBoundsInScreen(bounds)
        ui.executeShellCommand("input swipe ${bounds.centerX()} ${bounds.centerY()} ${bounds.centerX()} ${bounds.centerY() + 80} 400").close()
        await { vm.state.value.draft!!.points[4].y - before.y > .02 }
        await {
            val after = android.graphics.Rect(); find("上边曲线")!!.getBoundsInScreen(after)
            after.centerY() - bounds.centerY() > 24
        }
        screenshot("scan-boundaries")
        var sent = false
        instrumentation.runOnMainSync { vm.send({ sent = true }, {}) }
        assertFalse(sent)
        click("取消")
        assertEquals(originalOutput, digest(output.readBytes()))
        click("裁边")
        instrumentation.runOnMainSync { vm.move(0,.04,.04); vm.move(1,.96,.04); vm.move(2,.96,.96); vm.move(3,.04,.96) }
        click("应用")
        await { !vm.state.value.busy && vm.state.value.draft == null }
        val applied = digest(output.readBytes())
        assertNotEquals(originalOutput, applied)
        click("展平")
        instrumentation.runOnMainSync { vm.move(4,.5,.90); vm.move(6,.5,.1); vm.applyDraft() }
        assertTrue(vm.state.value.error.isNotEmpty()); assertFalse(vm.state.value.busy)
        assertEquals(applied, digest(output.readBytes()))
        assertEquals(sourceHash, digest(vm.source.readBytes()))
        click("取消")
        val previouslyDetected = vm.state.value.detected
        instrumentation.runOnMainSync { vm.toggleEnhance() }
        await { !vm.state.value.busy }
        assertFalse(vm.state.value.enhance)
        assertEquals(previouslyDetected, vm.state.value.detected)
        val coloredOutput = digest(output.readBytes())
        val sourceBytes = vm.source.readBytes()
        vm.source.writeText("corrupt photo fixture")
        instrumentation.runOnMainSync { vm.toggleEnhance() }
        await { !vm.state.value.busy }
        assertTrue(vm.state.value.error.isNotEmpty()); assertFalse(vm.state.value.enhance)
        assertEquals(coloredOutput, digest(output.readBytes()))
        vm.source.writeBytes(sourceBytes)
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
            await { !vm.directory.exists() }
        }
    }

    private fun launch(): DocumentScanActivity {
        val monitor = instrumentation.addMonitor(DocumentScanActivity::class.java.name, null, false)
        context.startActivity(Intent(context, DocumentScanActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val activity = monitor.waitForActivityWithTimeout(10000) as DocumentScanActivity
        instrumentation.removeMonitor(monitor)
        assertNotNull(find("拍照扫描"))
        return activity
    }

    private fun chart(file: File, width: Int = 900, height: Int = 1200) {
        val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(image)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (x in 0 until width) { paint.color = Color.rgb(130 + x * 110 / width, 125 + x * 110 / width, 110 + x * 110 / width); canvas.drawLine(x.toFloat(), 0f, x.toFloat(), height.toFloat(), paint) }
            canvas.save(); canvas.scale(width / 900f, height / 1200f)
            paint.color = Color.DKGRAY; paint.strokeWidth = 1.5f
            for (x in 70..830 step 190) canvas.drawLine(x.toFloat(), 200f, x.toFloat(), 1080f, paint)
            for (y in 200..1080 step 80) canvas.drawLine(70f, y.toFloat(), 830f, y.toFloat(), paint)
            paint.textSize = 36f; paint.color = Color.rgb(45, 45, 45)
            canvas.drawText("October 2026", 80f, 135f, paint)
            paint.textSize = 26f
            for (row in 0..9) { canvas.drawText("00${row + 1}", 90f, 250f + row * 80, paint); canvas.drawText("1,234.56", 290f, 250f + row * 80, paint); canvas.drawText("98.70", 490f, 250f + row * 80, paint) }
            canvas.restore()
            file.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.JPEG, 96, it)) }
        } finally { image.recycle() }
    }

    private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun tree(node: AccessibilityNodeInfo?): List<AccessibilityNodeInfo> = if (node == null) emptyList() else listOf(node) + (0 until node.childCount).flatMap { tree(node.getChild(it)) }
    private fun nodes(): List<AccessibilityNodeInfo> { ui.clearCache(); return tree(ui.rootInActiveWindow) }
    private fun find(label: String): AccessibilityNodeInfo? {
        var found: AccessibilityNodeInfo? = null
        await { found = nodes().firstOrNull { it.text?.toString() == label || it.contentDescription?.toString() == label }; found != null }
        return found
    }
    private fun clickable(label: String): AccessibilityNodeInfo? {
        var node = find(label)
        while (node != null && !node.isClickable) node = node.parent
        return node
    }
    private fun click(label: String) { assertTrue("Cannot click $label", clickable(label)!!.performAction(AccessibilityNodeInfo.ACTION_CLICK)); ui.waitForIdle(100, 1500) }
    private fun await(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 20000
        while (!condition()) { check(System.currentTimeMillis() < end) { "Scan condition timed out" }; Thread.sleep(100) }
    }
    private fun screenshot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("scanScreenshots") != "true") return
        ui.waitForIdle(200, 2000)
        ui.takeScreenshot()?.let { bitmap ->
            File(context.getExternalFilesDir(null), "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }
}
