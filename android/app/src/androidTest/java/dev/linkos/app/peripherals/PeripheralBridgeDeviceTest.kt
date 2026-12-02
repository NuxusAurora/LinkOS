package dev.linkos.app.peripherals

import android.content.Intent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import dev.linkos.core.PairingProtocol
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Actual emulator Camera2 -> pinned TLS -> transfer hash/commit. Requires isolated Rust host. */
@RunWith(AndroidJUnit4::class)
class PeripheralBridgeDeviceTest {
    @Test fun desktopSystemPhotoReachesVerifiedFile():Unit=runBlocking {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val runtime=(context.applicationContext as LinkApplication).runtime
        val backgroundWasEnabled=runtime.backgroundEnabled.value
        val permissionPrefs=context.getSharedPreferences("linkos-permission-setup",0)
        val permissionWasOffered=permissionPrefs.getBoolean("offered",false)
        suspend fun awaitStep(label:String,block:suspend ()->Unit){
            try {withTimeout(10000){block()}}
            catch(e:TimeoutCancellationException){throw AssertionError("$label: peripheral=${runtime.peripherals.state.value}; capture=${CaptureService.preview.value}; file=${runtime.files.state.value.phase}; connected=${runtime.controller.state.value.connectedId!=null}",e)}
        }
        val input=java.io.File(context.filesDir,"peripheral-qr.json")
        check(input.exists()) {"Start android_peripheral_host and copy its QR to peripheral-qr.json"}
        val qr=input.readText();input.delete();val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        withTimeout(5000){runtime.controller.state.first {it.loaded}}
        check(android.os.Environment.isExternalStorageManager()) {"This isolated fixture requires shared-storage app-op; permission-denial tests run separately"}
        val directory=java.io.File(android.os.Environment.getExternalStorageDirectory(),"LinkOS_Isolation_Test")
        check(!directory.exists() && directory.mkdir())
        repeat(50){java.io.File(directory,"file_${it}_"+"x".repeat(160)+".txt").writeText("isolation")}
        var createdPhotoName:String?=null
        try {
            assertTrue(runtime.controller.state.value.devices.isEmpty())
            context.getSharedPreferences("linkos-permission-setup",0).edit().putBoolean("offered",true).commit()
            withContext(Dispatchers.Main){runtime.stopBackground()}
            context.startActivity(Intent(context,dev.linkos.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("chat",true))
            instrumentation.uiAutomation.waitForIdle(500,3000)
            withContext(Dispatchers.Main){runtime.controller.pair(qr)}
            withTimeout(20000){runtime.controller.state.first {it.connectedId==target.serverId}}
            var request=withTimeout(10000){runtime.peripherals.state.first {it.requests.any {r->r.op=="photo"}}}.requests.single {it.op=="photo"}
            instrumentation.waitForIdleSync();delay(700)
            assertEquals("MainActivity -> tools must preserve the session with chat background disabled",target.serverId,runtime.controller.state.value.connectedId)
            val ui=instrumentation.uiAutomation
            fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList()else listOf(n)+(0 until n.childCount).flatMap {tree(n.getChild(it))}
            fun click(label:String,after:()->Boolean={false}){
                val deadline=System.currentTimeMillis()+15000
                do {if(after())return;ui.waitForIdle(100,1000);if(android.os.Build.VERSION.SDK_INT>=34)ui.clearCache();var n=tree(ui.rootInActiveWindow).firstOrNull {label.equals(it.text?.toString(),true) || label.equals(it.contentDescription?.toString(),true)};if(n!=null){while(n?.parent!=null && !n.isClickable)n=n.parent;if(n!!.isEnabled && n.performAction(AccessibilityNodeInfo.ACTION_CLICK))return};Thread.sleep(100)}while(System.currentTimeMillis()<deadline)
                error("Unavailable action: $label; visible="+tree(ui.rootInActiveWindow).mapNotNull {it.text?.toString()}.take(30))
            }
            withTimeout(15000){runtime.screenVideo.state.first {it.phase=="consent"}}
            click("Share screen",after={runtime.screenVideo.state.value.phase in setOf("starting","ready","streaming")})
            withTimeout(15000){runtime.screenVideo.state.first {it.phase=="streaming"}}
            withTimeout(15000){while(ui.rootInActiveWindow?.packageName?.toString()?.contains("camera")!=true)delay(100)}
            delay(500);ui.executeShellCommand("input keyevent 27").close();click("Done",after={!runtime.screenVideo.state.value.active})
            withTimeout(30000){runtime.files.state.first {it.direction=="send" && it.phase=="completed"}}
            createdPhotoName=runtime.files.state.value.name.also {check(it.endsWith("_${request.id.take(6)}.jpg"))}
            awaitStep("camera stopped"){CaptureService.preview.first {!it.camera && !it.microphone}}
            awaitStep("photo request cleared"){runtime.peripherals.state.first {it.requests.none {r->r.id==request.id}}}
            awaitStep("forged capability rejected"){runtime.peripherals.state.first {it.detail.contains("条目已失效")}}
            context.contentResolver.query(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,arrayOf(android.provider.MediaStore.Images.Media._ID),android.provider.MediaStore.Images.Media.DISPLAY_NAME+"=?",arrayOf(createdPhotoName),null)!!.use {assertFalse("Captured photo must not be written to the gallery",it.moveToFirst())}
            assertFalse("Temporary captured JPEG must be cleaned after delivery",java.io.File(context.cacheDir,createdPhotoName!!).exists())
            assertFalse("System camera private JPEG must be cleaned after delivery",java.io.File(java.io.File(context.cacheDir,"system-photo"),createdPhotoName!!).exists())
            context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            delay(5000);ui.waitForIdle(100,1000)
            if(android.os.Build.VERSION.SDK_INT>=34)ui.clearCache()
            assertFalse("Completed transfer hint must disappear",tree(ui.rootInActiveWindow).any {it.text?.toString()=="传输完成"})
            context.startActivity(Intent(context,PeripheralActivity::class.java).putExtra("section","folders").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ui.waitForIdle(500,3000);delay(1000)
            ui.setRotation(android.app.UiAutomation.ROTATION_FREEZE_90)
            ui.waitForIdle(500,3000);delay(1000)
            assertEquals("Activity recreation must retain the session",target.serverId,runtime.controller.state.value.connectedId)
            ui.setRotation(android.app.UiAutomation.ROTATION_FREEZE_0)
            ui.waitForIdle(500,3000)
            click("选择共享文件夹")
            ui.waitForIdle(500,3000);delay(1000)
            assertEquals("System folder picker must retain the session",target.serverId,runtime.controller.state.value.connectedId)
            ui.executeShellCommand("input keyevent 4").close()
            ui.waitForIdle(500,3000);delay(1000)
            assertEquals("Cancelling the picker must retain the session",target.serverId,runtime.controller.state.value.connectedId)
            click("返回")
            delay(1000)
            assertEquals("Returning from peripherals must retain the session",target.serverId,runtime.controller.state.value.connectedId)
            context.startActivity(Intent(context,PeripheralActivity::class.java).putExtra("section","folders").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ui.waitForIdle(500,3000);delay(1000)
            assertEquals(target.serverId,runtime.controller.state.value.connectedId)
            // Leaving every LinkOS screen without the background service must close the session.
            ui.executeShellCommand("input keyevent 3").close()
            awaitStep("all pages left"){runtime.controller.state.first {it.connectedId==null}}
            assertFalse(CaptureService.preview.value.camera);assertFalse(CaptureService.preview.value.microphone)
            withContext(Dispatchers.Main){runtime.controller.remove(target.serverId)}
            awaitStep("trust removed"){runtime.controller.state.first {it.devices.isEmpty() && it.connectedId==null}}
        } catch(e:Throwable) {
            val capture=CaptureService.preview.value
            val nodes=mutableListOf<String>()
            fun inspect(n:AccessibilityNodeInfo?) {if(n!=null){val bounds=android.graphics.Rect();n.getBoundsInScreen(bounds);nodes.add("${n.packageName} text=${n.text} desc=${n.contentDescription} $bounds");for(i in 0 until n.childCount)inspect(n.getChild(i))}}
            inspect(instrumentation.uiAutomation.rootInActiveWindow)
            java.io.File(context.getExternalFilesDir(null),"camera-failure.txt").writeText("$e\n$capture\npresented=${capture.output?.presentedFrames} visible=${capture.output?.hasView()}\n"+nodes.joinToString("\n"))
            instrumentation.uiAutomation.takeScreenshot()?.let {bitmap->java.io.File(context.getExternalFilesDir(null),"camera-failure.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()}
            throw e
        } finally {
            instrumentation.uiAutomation.setRotation(android.app.UiAutomation.ROTATION_UNFREEZE)
            context.stopService(Intent(context,CaptureService::class.java))
            withContext(Dispatchers.Main){if(runtime.controller.state.value.devices.any {it.deviceId==target.serverId})runtime.controller.remove(target.serverId)}
            createdPhotoName?.let {name->context.contentResolver.delete(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,android.provider.MediaStore.Images.Media.DISPLAY_NAME+"=?",arrayOf(name))}
            withContext(Dispatchers.Main){runtime.setBackgroundEnabled(backgroundWasEnabled)}
            permissionPrefs.edit().putBoolean("offered",permissionWasOffered).commit()
            directory.deleteRecursively()
        }
    }
}
