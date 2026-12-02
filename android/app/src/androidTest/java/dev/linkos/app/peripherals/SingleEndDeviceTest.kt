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

/** Real API36 app, pinned TLS and existing system photo / AudioRecord services. */
@RunWith(AndroidJUnit4::class)
class SingleEndDeviceTest {
    @Test fun phonePhotoMicrophoneAndEitherEndClipboard():Unit=runBlocking {
        val i=InstrumentationRegistry.getInstrumentation();val context=i.targetContext
        val runtime=(context.applicationContext as LinkApplication).runtime
        val input=java.io.File(context.filesDir,"single-end-qr.json");val qr=input.readText();input.delete()
        val peer=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000).serverId
        withTimeout(5000){runtime.controller.state.first {it.loaded}}
        check(runtime.controller.state.value.devices.isEmpty()) {"Isolated unpaired AVD required"}
        val background=runtime.backgroundEnabled.value;val clipboard=runtime.clipboard.state.value.enabled
        fun nodes(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList()else listOf(n)+(0 until n.childCount).flatMap {nodes(n.getChild(it))}
        fun click(label:String,after:()->Boolean={false}) {
            val deadline=System.currentTimeMillis()+15000
            do {
                if(after())return
                i.uiAutomation.waitForIdle(100,1000);if(android.os.Build.VERSION.SDK_INT>=34)i.uiAutomation.clearCache()
                var n=nodes(i.uiAutomation.rootInActiveWindow).firstOrNull {label.equals(it.text?.toString(),true) || label.equals(it.contentDescription?.toString(),true)}
                if(n!=null){while(!n!!.isClickable && n.parent!=null)n=n.parent;if(n!!.isEnabled && n.performAction(AccessibilityNodeInfo.ACTION_CLICK))return}
                Thread.sleep(100)
            }while(System.currentTimeMillis()<deadline)
            error("Unavailable action: $label; "+nodes(i.uiAutomation.rootInActiveWindow).mapNotNull {it.text?.toString()})
        }
        suspend fun systemPhoto() {
            withTimeout(15000){runtime.screenVideo.state.first {it.phase=="consent"}}
            click("Share screen",after={runtime.screenVideo.state.value.phase in setOf("starting","ready","streaming")})
            withTimeout(15000){runtime.screenVideo.state.first {it.phase=="streaming"}}
            withTimeout(15000){while(i.uiAutomation.rootInActiveWindow?.packageName?.toString()?.contains("camera")!=true)delay(100)}
            delay(500);i.uiAutomation.executeShellCommand("input keyevent 27").close();click("Done",after={!runtime.screenVideo.state.value.active})
        }
        try {
            withContext(Dispatchers.Main){runtime.stopBackground();runtime.setClipboard(false)}
            context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            withContext(Dispatchers.Main){runtime.controller.pair(qr)}
            withTimeout(20000){runtime.peripherals.state.first {it.connectedId==peer}}
            withContext(Dispatchers.Main){runtime.peripherals.startLocal("photo")}
            val photo=withTimeout(10000){runtime.peripherals.state.first {it.requests.any {r->r.op=="photo"}}}.requests.single {it.op=="photo"}
            systemPhoto()
            withTimeout(30000){runtime.files.state.first {it.phase=="completed" && it.direction=="send"}}
            withTimeout(10000){runtime.peripherals.state.first {it.requests.none {r->r.id==photo.id}}}
            assertTrue(java.io.File(context.cacheDir,"system-photo").listFiles().orEmpty().isEmpty())
            context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
            click("设备")
            click("开启麦克风")
            withTimeout(10000){runtime.peripherals.state.first {it.audioChoices.isNotEmpty() || it.requests.any {r->r.op=="microphone" && runtime.peripherals.active(r.id)}}}
            runtime.peripherals.state.value.audioChoices.takeIf {it.isNotEmpty()}?.let {choices->
                val receiver=choices.firstOrNull {it.name.startsWith("CABLE Input")}?:choices.first()
                click(receiver.name)
            }
            val mic=withTimeout(10000){runtime.peripherals.state.first {it.requests.any {r->r.op=="microphone"}}}.requests.single {it.op=="microphone"}
            withTimeout(15000){CaptureService.preview.first {it.microphone}}
            withTimeout(15000){runtime.peripherals.state.first {it.requests.none {r->r.id==mic.id}}}
            withTimeout(10000){CaptureService.preview.first {!it.microphone}}
            // The next microphone is a desktop action; no phone confirmation is clicked.
            val pcMic=withTimeout(15000){runtime.peripherals.state.first {it.requests.any {r->r.op=="microphone" && r.id!=mic.id}}}.requests.single {it.op=="microphone"}
            withTimeout(15000){CaptureService.preview.first {it.microphone}}
            withTimeout(15000){runtime.peripherals.state.first {it.requests.none {r->r.id==pcMic.id}}}
            withTimeout(10000){CaptureService.preview.first {!it.microphone}}
            withContext(Dispatchers.Main){runtime.setClipboard(true)}
            withTimeout(10000){runtime.clipboard.state.first {it.enabled && it.peerEnabled}};delay(500)
            withContext(Dispatchers.Main){runtime.setClipboard(false)}
            withTimeout(10000){runtime.clipboard.state.first {!it.enabled && !it.peerEnabled}}
            withTimeout(15000){runtime.clipboard.state.first {it.enabled && it.peerEnabled}}
            assertTrue(context.getSharedPreferences("linkos-chat",0).getBoolean("clipboard-enabled",false))
            delay(500);withContext(Dispatchers.Main){runtime.setClipboard(false)}
            withTimeout(10000){runtime.clipboard.state.first {!it.enabled && !it.peerEnabled}}
            assertFalse(context.getSharedPreferences("linkos-chat",0).getBoolean("clipboard-enabled",true))
            // Both origins retain the system camera and explicit OS sharing consent.
            val direct=withTimeout(15000){runtime.peripherals.state.first {it.requests.any {r->r.op=="photo" && r.id!=photo.id}}}.requests.single {it.op=="photo"}
            assertFalse(direct.local)
            systemPhoto()
            withTimeout(30000){runtime.files.state.first {it.phase=="completed" && it.direction=="send" && it.name.endsWith("_${direct.id.take(6)}.jpg")}}
            withTimeout(10000){runtime.peripherals.state.first {it.requests.none {r->r.id==direct.id}}}
            withTimeout(10000){CaptureService.preview.first {!it.camera && !it.microphone}}
            context.startActivity(Intent(context,PeripheralActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            i.uiAutomation.waitForIdle(300,3000)
            i.uiAutomation.takeScreenshot()?.let {bitmap->java.io.File(context.getExternalFilesDir(null),"single-end-tools.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()}
        } finally {
            runtime.screenVideo.stop()
            context.stopService(Intent(context,CaptureService::class.java))
            withContext(Dispatchers.Main){runtime.controller.remove(peer);runtime.setClipboard(clipboard);runtime.setBackgroundEnabled(background)}
            withTimeout(10000){runtime.controller.state.first {it.devices.none {d->d.deviceId==peer}}}
        }
    }
}
