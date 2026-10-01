package dev.linkos.app.peripherals

import android.content.Intent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.core.PairingProtocol
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Actual emulator Camera2 -> pinned TLS -> transfer hash/commit. Requires isolated Rust host. */
@RunWith(AndroidJUnit4::class)
class PeripheralBridgeDeviceTest {
    @Test fun desktopRequestWaitsForConsentThenCameraPhotoReachesVerifiedFile():Unit=runBlocking {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val runtime=(context.applicationContext as LinkApplication).runtime
        val input=java.io.File(context.filesDir,"peripheral-qr.json")
        check(input.exists()) {"Start android_peripheral_host and copy its QR to peripheral-qr.json"}
        val qr=input.readText();input.delete();val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        withTimeout(5000){runtime.controller.state.first {it.loaded}}
        var createdPhotoName:String?=null
        try {
            assertTrue(runtime.controller.state.value.devices.isEmpty())
            withContext(Dispatchers.Main){runtime.controller.pair(qr)}
            withTimeout(20000){runtime.controller.state.first {it.connectedId==target.serverId}}
            val request=withTimeout(10000){runtime.peripherals.state.first {it.requests.any {r->r.op=="photo"}}}.requests.single {it.op=="photo"}
            assertFalse("Remote request must not auto-capture",CaptureService.preview.value.camera)
            assertNull(CaptureService.preview.value.bitmap)
            context.startActivity(Intent(context,PeripheralActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            val ui=instrumentation.uiAutomation
            fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList()else listOf(n)+(0 until n.childCount).flatMap {tree(n.getChild(it))}
            fun click(label:String){
                val deadline=System.currentTimeMillis()+15000
                do {ui.waitForIdle(100,1000);var n=tree(ui.rootInActiveWindow).firstOrNull {it.text?.toString()==label};if(n!=null){while(n?.parent!=null && !n.isClickable)n=n.parent;check(n!!.performAction(AccessibilityNodeInfo.ACTION_CLICK));return};Thread.sleep(100)}while(System.currentTimeMillis()<deadline)
                error("Missing action: $label")
            }
            click("打开拍照界面")
            withTimeout(20000){CaptureService.preview.first {it.camera && it.bitmap!=null}}
            assertTrue(runtime.peripherals.active(request.id))
            ui.waitForIdle(500,3000);Thread.sleep(500)
            ui.takeScreenshot()?.let {bitmap->java.io.File(context.getExternalFilesDir(null),"phone-peripherals-camera-emulator.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()}
            click("拍照并发送电脑")
            withTimeout(30000){runtime.files.state.first {it.direction=="send" && it.phase=="completed"}}
            createdPhotoName=runtime.files.state.value.name.also {check(it.endsWith("_${request.id.take(6)}.jpg"))}
            context.contentResolver.query(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,arrayOf(android.provider.MediaStore.Images.Media._ID),android.provider.MediaStore.Images.Media.DISPLAY_NAME+"=?",arrayOf(createdPhotoName),null)!!.use {assertFalse("Captured photo must not be written to the gallery",it.moveToFirst())}
            context.startActivity(Intent(context,dev.linkos.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Thread.sleep(5000)
            ui.waitForIdle(100,1000)
            assertFalse("Completed transfer hint must disappear",tree(ui.rootInActiveWindow).any {it.text?.toString()=="传输完成"})
            assertFalse("Temporary captured JPEG must be cleaned after delivery",java.io.File(context.cacheDir,createdPhotoName!!).exists())
            withTimeout(10000){CaptureService.preview.first {!it.camera && !it.microphone}}
            withTimeout(10000){runtime.peripherals.state.first {it.requests.none {r->r.id==request.id}}}
            withTimeout(10000){runtime.peripherals.state.first {it.detail.contains("条目已失效")}}
            withContext(Dispatchers.Main){runtime.controller.remove(target.serverId)}
            withTimeout(10000){runtime.controller.state.first {it.devices.isEmpty() && it.connectedId==null}}
        } finally {
            context.stopService(Intent(context,CaptureService::class.java))
            withContext(Dispatchers.Main){if(runtime.controller.state.value.devices.any {it.deviceId==target.serverId})runtime.controller.remove(target.serverId)}
            createdPhotoName?.let {name->context.contentResolver.delete(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,android.provider.MediaStore.Images.Media.DISPLAY_NAME+"=?",arrayOf(name))}
        }
    }
}
