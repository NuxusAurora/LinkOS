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
import java.io.File

/** Real system camera + explicit MediaProjection consent + authenticated EXE. */
@RunWith(AndroidJUnit4::class)
class PhotoLivePreviewDeviceTest {
    private val i=InstrumentationRegistry.getInstrumentation()
    private val context=i.targetContext
    private val runtime get()=(context.applicationContext as LinkApplication).runtime
    private fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList()else listOf(n)+(0 until n.childCount).flatMap {tree(n.getChild(it))}
    private fun shareConsentVisible():Boolean {
        if(android.os.Build.VERSION.SDK_INT>=34)i.uiAutomation.clearCache()
        return tree(i.uiAutomation.rootInActiveWindow).any {node->
        node.packageName?.toString()=="com.android.systemui" && listOf("Share screen","Start now","Start","立即开始","共享屏幕").any {it.equals(node.text?.toString(),true)}
        }
    }
    private fun click(vararg labels:String,after:()->Boolean={false}) {
        val end=System.currentTimeMillis()+15000
        while(System.currentTimeMillis()<end) {
            if(android.os.Build.VERSION.SDK_INT>=34)i.uiAutomation.clearCache()
            // A false accessibility return is insufficient; accept a completed
            // transition only when its controller/UI postcondition is observed.
            if(after())return
            var n=tree(i.uiAutomation.rootInActiveWindow).firstOrNull {node->labels.any {it.equals(node.text?.toString(),true) || it.equals(node.contentDescription?.toString(),true)}}
            if(n!=null){while(n?.parent!=null && !n.isClickable)n=n.parent;if(n!!.isEnabled && n.performAction(AccessibilityNodeInfo.ACTION_CLICK))return}
            Thread.sleep(150)
        }
        error("Missing ${labels.toList()}: "+tree(i.uiAutomation.rootInActiveWindow).mapNotNull {it.text?.toString()})
    }
    private suspend fun phase(name:String) {
        val signal=File(context.filesDir,"photo-preview-continue")
        File(context.filesDir,"photo-preview-report.json").writeText("{\"phase\":\"$name\"}")
        withTimeout(60000){while(!signal.exists() || signal.readText().trim()!=name)delay(100)};signal.delete()
    }
    private suspend fun request():String {
        val id=withTimeout(30000){runtime.peripherals.state.first {it.requests.any {r->r.op=="photo"}}}.requests.single {it.op=="photo"}.id
        // Both origins automatically open the system-camera flow. The only
        // additional action is the OS screen-sharing confirmation.
        withTimeout(30000){while(!runtime.peripherals.active(id) || runtime.screenVideo.state.value.phase!="consent" || !shareConsentVisible())delay(100)}
        return id
    }
    private suspend fun confirm() {
        click("Share screen","Start now","Start","立即开始","开始共享","共享屏幕",after={runtime.screenVideo.state.value.phase in setOf("starting","ready","streaming")})
        withTimeout(30000){runtime.screenVideo.state.first {it.phase=="streaming"}}
        withTimeout(15000){while(true){
            if(android.os.Build.VERSION.SDK_INT>=34)i.uiAutomation.clearCache()
            if(tree(i.uiAutomation.rootInActiveWindow).any {it.packageName?.toString()?.contains("camera")==true})break
            delay(100)
        }}
        assertFalse("System camera, not LinkOS Camera2",CaptureService.preview.value.camera)
    }
    private suspend fun cleared(id:String) {
        withTimeout(10000){runtime.peripherals.state.first {it.requests.none {r->r.id==id}}}
        withTimeout(10000){runtime.screenVideo.state.first {!it.active}}
        val manager=context.getSystemService(android.app.ActivityManager::class.java)
        withTimeout(10000){while(manager.getRunningServices(50).any {it.service.className.endsWith(".ScreenVideoCaptureService")})delay(100)}
        withTimeout(10000){while(File(context.cacheDir,"system-photo").listFiles().orEmpty().isNotEmpty())delay(50)}
        assertTrue(File(context.cacheDir,"system-photo").listFiles().orEmpty().isEmpty())
    }
    @Test fun consentCameraFramesReceivedPhotoAndAllEndPaths():Unit=runBlocking {
        val qr=File(context.filesDir,"photo-preview-qr.png")
        val bitmap=android.graphics.BitmapFactory.decodeFile(qr.path);checkNotNull(bitmap)
        val pixels=IntArray(bitmap.width*bitmap.height);bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
        val source=com.google.zxing.RGBLuminanceSource(bitmap.width,bitmap.height,pixels);bitmap.recycle();qr.delete()
        val payload=com.google.zxing.MultiFormatReader().decode(com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(source))).text
        val target=PairingProtocol.parseQr(payload,System.currentTimeMillis()/1000)
        withTimeout(5000){runtime.controller.state.first {it.loaded}}
        check(runtime.controller.state.value.devices.isEmpty()) {"Use an empty dedicated AVD test profile"}
        val prefs=context.getSharedPreferences("linkos-permission-setup",0);val offered=prefs.getBoolean("offered",false)
        val background=runtime.backgroundEnabled.value
        try {
            prefs.edit().putBoolean("offered",true).commit()
            withContext(Dispatchers.Main){runtime.stopBackground()}
            context.startActivity(Intent(context,PeripheralActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            i.waitForIdleSync()
            withContext(Dispatchers.Main){runtime.controller.pair(payload)}
            withTimeout(30000){runtime.controller.state.first {it.connectedId==target.serverId}}
            val denied=request();click("Cancel","取消",after={!runtime.peripherals.active(denied) && runtime.screenVideo.state.value.phase=="stopped"});cleared(denied);phase("denied")
            val photo=request();confirm();phase("camera")
            i.uiAutomation.setRotation(android.app.UiAutomation.ROTATION_FREEZE_90);delay(1200);phase("landscape")
            i.uiAutomation.setRotation(android.app.UiAutomation.ROTATION_FREEZE_0);delay(1200)
            i.uiAutomation.executeShellCommand("input keyevent 27").close();click("Done","完成","确定",after={runtime.files.state.value.direction=="send" && runtime.files.state.value.name.endsWith("_${photo.take(6)}.jpg")})
            withTimeout(30000){runtime.files.state.first {it.direction=="send" && it.phase=="completed"}}
            cleared(photo);phase("received")
            val cancel=request();confirm();phase("cancel_camera")
            i.uiAutomation.executeShellCommand("input keyevent 4").close();cleared(cancel);phase("cancelled")
            val stopped=request();confirm();phase("pc_stop")
            cleared(stopped)
            // Stopping sharing cannot close another application's camera UI. Bring
            // LinkOS back before the ordinary no-foreground connection grace ends.
            context.startActivity(Intent(context,PeripheralActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
            withTimeout(30000){runtime.controller.state.first {it.connectedId==target.serverId}}
            phase("stopped")
            val disconnected=request();confirm();phase("disconnect")
            cleared(disconnected);phase("passed")
        }finally {
            i.uiAutomation.setRotation(android.app.UiAutomation.ROTATION_UNFREEZE)
            runtime.screenVideo.stop()
            withContext(Dispatchers.Main){if(runtime.controller.state.value.devices.any {it.deviceId==target.serverId})runtime.controller.remove(target.serverId);runtime.setBackgroundEnabled(background)}
            withTimeout(10000){runtime.controller.state.first {it.devices.none {d->d.deviceId==target.serverId}}}
            prefs.edit().putBoolean("offered",offered).commit()
        }
    }
}
