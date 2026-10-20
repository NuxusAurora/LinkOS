package dev.linkos.app.mirror
import android.app.UiAutomation
import android.content.Intent
import android.os.*
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import dev.linkos.app.LinkApplication
import dev.linkos.app.screen.ScreenActivity
import dev.linkos.core.PairingProtocol
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class MirrorBridgeDeviceTest {
    private val i=InstrumentationRegistry.getInstrumentation();private val c=i.targetContext
    private val r get()=(c.applicationContext as LinkApplication).runtime
    private val ui get()=i.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
    private fun shell(s:String)=ui.executeShellCommand(s).use {ParcelFileDescriptor.AutoCloseInputStream(it).use {r->r.readBytes().toString(Charsets.UTF_8).trim()}}
    private fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList()else listOf(n)+(0 until n.childCount).flatMap {tree(n.getChild(it))}
    private fun nodes()=tree(ui.rootInActiveWindow)
    private fun click(vararg labels:String){val until=System.currentTimeMillis()+15000;while(System.currentTimeMillis()<until){var n=nodes().firstOrNull {it.text?.toString()?.lowercase() in labels.map(String::lowercase)};while(n?.parent!=null&&!n.isClickable)n=n.parent;if(n?.isEnabled==true&&n.performAction(AccessibilityNodeInfo.ACTION_CLICK))return;Thread.sleep(100)};error("Missing UI ${labels.toList()} visible ${nodes().mapNotNull {it.text}.take(25)}")}
    private fun phase(name:String){val file=java.io.File(c.filesDir,"mirror-report.json");val signal=java.io.File(c.filesDir,"mirror-continue");val until=System.currentTimeMillis()+maxOf(180000L,((InstrumentationRegistry.getArguments().getString("long_seconds")?.toLongOrNull()?:20)+120)*1000);while(System.currentTimeMillis()<until){val data=JSONObject().put("phase",name).put("id",r.mirror.state.value.id).put("editor",r.mirrorInput.capabilities().editor).put("video",r.screenVideo.state.value.phase).put("detail",r.screenVideo.state.value.detail).put("filePhase",r.files.state.value.phase).put("fileDetail",r.files.state.value.detail).put("mirrorFiles",r.mirrorFiles.detail.value);nodes().firstOrNull {it.className=="android.widget.EditText"}?.let {val rect=android.graphics.Rect();it.getBoundsInScreen(rect);data.put("editX",rect.centerX()).put("editY",rect.centerY()).put("text",it.text)};file.writeText(data.toString());if(signal.exists()&&signal.readText().trim()==name){signal.delete();return};Thread.sleep(200)};error("Host did not continue $name")}
    private suspend fun start(){c.startActivity(Intent(c,ScreenActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));click("开始投屏");Thread.sleep(300);if(nodes().any {it.text?.toString() in setOf("Share one app","A single app")}){click("Share one app","A single app");click("Share entire screen","Entire screen")};click("Share screen","Start now","Start","立即开始");withTimeout(20000){r.screenVideo.state.first {it.phase=="streaming"}}}
    @Test fun nativeViewerInputAudioAndFiles():Unit=runBlocking {
        check(Build.HARDWARE in setOf("ranchu","goldfish"))
        val keys=listOf(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,Settings.Secure.ACCESSIBILITY_ENABLED,Settings.Secure.ENABLED_INPUT_METHODS,Settings.Secure.DEFAULT_INPUT_METHOD)
        val old=keys.associateWith {shell("settings get secure $it").takeUnless {it=="null"}}
        var peer="";var ownReceipt:android.net.Uri?=null;val prefix="mirror-${InstrumentationRegistry.getArguments().getString("ticket")}-"
        try {
            ui.adoptShellPermissionIdentity("android.permission.WRITE_SECURE_SETTINGS");Settings.Secure.putString(c.contentResolver,keys[0],listOfNotNull(old[keys[0]]?.takeIf {it.isNotEmpty()},"dev.linkos.app/dev.linkos.app.mirror.MirrorAccessibilityService").joinToString(":"));Settings.Secure.putString(c.contentResolver,keys[1],"1");ui.dropShellPermissionIdentity();shell("ime enable dev.linkos.app/.mirror.MirrorImeService");shell("ime set dev.linkos.app/.mirror.MirrorImeService")
            val file=java.io.File(c.filesDir,"mirror-qr.png");val bitmap=android.graphics.BitmapFactory.decodeFile(file.path);file.delete();val pixels=IntArray(bitmap.width*bitmap.height);bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height);val qr=MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width,bitmap.height,pixels)))).text;bitmap.recycle();peer=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000).serverId
            withTimeout(10000){r.controller.state.first {it.loaded}};assertTrue(r.controller.state.value.devices.isEmpty());withContext(Dispatchers.Main){r.controller.pair(qr)};withTimeout(20000){r.controller.state.first {it.connectedId==peer}};assertTrue(r.mirror.state.value.supported)
            start();i.context.startActivity(Intent(i.context,MirrorSourceActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));withTimeout(15000){while(!r.mirrorInput.capabilities().content)delay(100)};phase("source")
            withTimeout(10000){while(nodes().none {it.text?.toString()=="中文🧑‍💻abc"})delay(100)};phase("input")
            withTimeout(10000){while(nodes().none {it.contentDescription?.toString()?.startsWith("mirror-content:")==true})delay(100)};assertTrue(nodes().any {it.contentDescription?.toString()?.endsWith(":true")==true});phase("content")
            val received=r.files.state.value;assertEquals("receive",received.direction);assertEquals("completed",received.phase);val saved=r.fileAccess.completed(received.location)!!;ownReceipt=saved.uri;c.startActivity(Intent(c,MirrorShareActivity::class.java).setAction(Intent.ACTION_SEND).setType(saved.mime).putExtra(Intent.EXTRA_STREAM,saved.uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION));delay(600);assertFalse("Share target must wait for explicit send",r.mirrorFiles.busy());click("发送");withTimeout(20000){while(r.mirrorFiles.detail.value!="发送完成"){check(r.mirrorFiles.detail.value!="发送失败");delay(100)}};assertEquals("发送完成",r.mirrorFiles.detail.value);phase("shared")
            assertTrue(ui.setRotation(UiAutomation.ROTATION_FREEZE_90));delay(2000);phase("landscape");assertTrue(ui.setRotation(UiAutomation.ROTATION_FREEZE_0));delay(1500);phase("restored")
            withTimeout(15000){r.screenVideo.state.first {!it.active}};assertFalse(r.mirror.current(r.mirror.state.value.id));phase("stopped")
            start();phase("lock_stream");shell("input keyevent 223");withTimeout(15000){r.screenVideo.state.first {!it.active}};phase("locked");shell("input keyevent 224");shell("wm dismiss-keyguard")
            java.io.File(c.filesDir,"mirror-report.json").writeText("{\"phase\":\"passed\"}")
        }finally {
            ui.setRotation(UiAutomation.ROTATION_UNFREEZE);shell("input keyevent 224");shell("wm dismiss-keyguard")
            withContext(Dispatchers.Main){r.screenVideo.stop();r.controller.disconnect();if(peer.isNotEmpty())r.controller.remove(peer)}
            if(ownReceipt==null){val s=r.files.state.value;if(s.direction=="receive"&&s.phase=="completed"&&s.name.startsWith(prefix))ownReceipt=r.fileAccess.completed(s.location)?.uri};ownReceipt?.let {c.contentResolver.delete(it,null,null)}
            old[keys[3]]?.takeIf {it.isNotBlank()}?.let {shell("ime set $it")};ui.adoptShellPermissionIdentity("android.permission.WRITE_SECURE_SETTINGS");keys.forEach {Settings.Secure.putString(c.contentResolver,it,old[it])};ui.dropShellPermissionIdentity()
        }
    }
}
