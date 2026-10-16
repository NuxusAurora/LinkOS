package dev.linkos.app.screen

import android.app.ActivityManager
import android.app.UiAutomation
import android.content.Intent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.core.PairingProtocol
import dev.linkos.core.ScreenVideoConnection
import dev.linkos.core.ScreenMediaProtocol
import org.json.JSONObject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Real system consent / MediaProjection / pinned TLS. No identity or permission bypass. */
@RunWith(AndroidJUnit4::class)
class ScreenVideoBridgeDeviceTest {
    private val i=InstrumentationRegistry.getInstrumentation()
    private val context=i.targetContext
    private val runtime get()=(context.applicationContext as LinkApplication).runtime
    private val acceptance get()=InstrumentationRegistry.getArguments().getString("acceptance")=="true"
    @Volatile private var suppressed=0
    private fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList()else listOf(n)+(0 until n.childCount).flatMap {tree(n.getChild(it))}
    private fun find(vararg labels:String)=tree(i.uiAutomation.rootInActiveWindow).firstOrNull {node->labels.any {label->node.text?.toString()?.equals(label,true)==true || node.contentDescription?.toString()?.equals(label,true)==true}}
    private fun click(vararg labels:String) {
        val deadline=System.currentTimeMillis()+15000
        while(System.currentTimeMillis()<deadline){
            try {i.uiAutomation.waitForIdle(100,1000)}catch(_:java.util.concurrent.TimeoutException){}
            var node=find(*labels)
            if(node!=null){while(node?.parent!=null && !node.isClickable)node=node.parent;if(node?.isEnabled==true && node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK))return}
            Thread.sleep(150)
        }
        error("Missing UI: ${labels.toList()}; visible: "+tree(i.uiAutomation.rootInActiveWindow).mapNotNull {it.text?.toString()}.take(40))
    }
    private fun phase(name:String) {
        val report=java.io.File(context.filesDir,"screen-video-report.json")
        val signal=java.io.File(context.filesDir,"screen-video-continue")
        val duration=if(name=="motion") (InstrumentationRegistry.getArguments().getString("seconds")?.toLongOrNull()?:20)+120 else 180
        val deadline=System.currentTimeMillis()+duration*1000
        while(System.currentTimeMillis()<deadline){
            val data=JSONObject().put("phase",name).put("suppressed",suppressed)
                .put("connected",runtime.controller.state.value.connectedId!=null)
                .put("videoPhase",runtime.screenVideo.state.value.phase)
                .put("videoDetail",runtime.screenVideo.state.value.detail)
                .put("connectionDetail",runtime.controller.state.value.message)
                .put("chatBackground",runtime.background.value)
            val id=runtime.screenVideo.state.value.id
            if(runtime.screenVideo.current(id)){val q=runtime.screenVideo.quality(id);data.put("bitrate",q.bitrate).put("fps",q.fps)}
            report.writeText(data.toString())
            if(signal.exists() && signal.readText().trim()==name){signal.delete();return};Thread.sleep(200)
        }
        error("Host did not continue phase $name")
    }
    // Test-APK injection at our own adapter boundary. The original signed WSS remains alive
    // (including real Ping/Pong); production classes/authorization are never replaced.
    private fun silenceUnits():Pair<()->Unit,()->Unit> {
        val c=runtime.screenVideo
        val lockField=c.javaClass.getDeclaredField("lock").apply{isAccessible=true}
        val mediaField=c.javaClass.getDeclaredField("media").apply{isAccessible=true}
        val lock=lockField.get(c)
        val original=synchronized(lock){mediaField.get(c) as ScreenVideoConnection}
        val resume=java.util.concurrent.atomic.AtomicBoolean(false)
        val quiet=object:ScreenVideoConnection by original {
            override fun sendBinary(bytes:ByteArray){suppressed++}
            override fun send(text:String) {
                // Resume only at the ordered new config, before its first IDR. Resuming
                // old dependent units would deliberately violate the sequence contract.
                if(resume.get() && ScreenMediaProtocol.parse(text).type=="video_config")synchronized(lock){if(mediaField.get(c)===this)mediaField.set(c,original)}
                original.send(text)
            }
        }
        synchronized(lock){mediaField.set(c,quiet)}
        return Pair({resume.set(true)}, {synchronized(lock){if(mediaField.get(c)===quiet)mediaField.set(c,original)}})
    }
    private fun screenActivity()=context.startActivity(Intent(context,ScreenActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
    private suspend fun start() {
        click("开始投屏")
        // API36 AOSP defaults to app sharing. Select the full-screen system option.
        Thread.sleep(400)
        if(find("A single app","Share one app","Single app")!=null){click("A single app","Share one app","Single app");click("Entire screen","Share entire screen")}
        click("Start now","Start","Share screen","立即开始","开始")
        withTimeout(15000){runtime.screenVideo.state.first {it.phase=="streaming"}}
    }
    @Suppress("DEPRECATION")
    private suspend fun stopped() {
        withTimeout(10000){while(context.getSystemService(ActivityManager::class.java).getRunningServices(100).any {it.service.className==ScreenVideoCaptureService::class.java.name})delay(100)}
    }
    @Test fun systemConsentContinuousFramesStopsAndDisconnect():Unit=runBlocking {
        val qrFile=java.io.File(context.filesDir,"screen-video-qr.json");val qr=qrFile.readText();qrFile.delete();val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        withTimeout(10000){runtime.controller.state.first {it.loaded}}
        try {
            assertTrue("Dedicated emulator profile must have no production trust",runtime.controller.state.value.devices.isEmpty())
            assertFalse("Capture must work without the optional chat background service",runtime.background.value)
            withContext(Dispatchers.Main){runtime.controller.pair(qr)}
            withTimeout(20000){runtime.controller.state.first {it.connectedId==target.serverId}}
            assertFalse(runtime.screenVideo.state.value.active)
            context.startActivity(Intent(context,ScreenActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            click("开始投屏");click("Cancel","取消")
            withTimeout(5000){runtime.screenVideo.state.first {!it.active}}
            assertFalse(runtime.screenVideo.state.value.active);stopped();phase("denied")
            start();phase("portrait")
            if(InstrumentationRegistry.getArguments().getString("background")=="true") {
                i.uiAutomation.executeShellCommand("input keyevent 3").close()
                Thread.sleep(1000);phase("background_home")
                assertNotNull("Control must survive Home",runtime.controller.state.value.connectedId)
                assertTrue("Capture must survive Home",runtime.screenVideo.state.value.active)
                assertFalse(runtime.background.value)
                context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                Thread.sleep(1000);phase("background_settings")
                assertNotNull("Control must survive another app",runtime.controller.state.value.connectedId)
                assertTrue("Capture must survive another app",runtime.screenVideo.state.value.active)
                screenActivity();Thread.sleep(1000)
            }
            i.context.startActivity(Intent(i.context,ScreenVideoMotionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            withTimeout(5000){while(find("LinkOS real motion test")==null)delay(100)}
            Thread.sleep(500);phase("motion")
            if(InstrumentationRegistry.getArguments().getString("recovery")=="true") {
                assertTrue(i.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_90));Thread.sleep(1500);phase("landscape")
                assertTrue(i.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0));Thread.sleep(1500);phase("portrait_restored")
                phase("recovery");phase("congestion")
                if(acceptance){phase("quality_down");phase("quality_up")}
                i.context.startActivity(Intent(i.context,ScreenVideoMotionActivity::class.java).putExtra("still",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                Thread.sleep(1000);phase("static")
                if(acceptance) {
                    val quiet=silenceUnits()
                    try{Thread.sleep(1000);phase("zero_au");quiet.first();phase("zero_resumed")}finally{quiet.second()}
                    i.context.startActivity(Intent(i.context,ScreenVideoMotionActivity::class.java).putExtra("secure",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    Thread.sleep(1000);phase("protected")
                    i.context.startActivity(Intent(i.context,ScreenVideoMotionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    Thread.sleep(1000);phase("unprotected")
                }
            }
            context.startActivity(Intent(context,ScreenActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
            // With chat background off, ending capture may close control while this Activity resumes.
            // Both terminal states must have released capture; a reset idle state is not still streaming.
            withTimeout(15000){runtime.screenVideo.state.first {!it.active}};stopped();phase("pc_stopped")
            assertTrue(i.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0));Thread.sleep(1000)
            start();phase("restarted")
            click("停止投屏");withTimeout(10000){runtime.screenVideo.state.first {!it.active}};stopped();phase("phone_stopped")
            if(acceptance) {
                start();phase("window_close")
                withTimeout(15000){runtime.screenVideo.state.first {!it.active}};stopped();screenActivity();phase("window_closed")
                start();phase("notification_stream")
                val notifications=context.getSystemService(android.app.NotificationManager::class.java).activeNotifications
                java.io.File(context.filesDir,"screen-video-notification.json").writeText(org.json.JSONArray(notifications.map{n->JSONObject().put("id",n.id).put("actions",org.json.JSONArray(n.notification.actions?.map{it.title.toString()}?:emptyList<String>()))}).toString())
                val notification=notifications.single{it.id==7401}.notification
                notification.actions.single{it.title.toString()=="停止投屏"}.actionIntent.send()
                withTimeout(10000){runtime.screenVideo.state.first {!it.active}};stopped();phase("notification_stopped")
                start();phase("lock_stream")
                i.uiAutomation.executeShellCommand("input keyevent 223").close()
                val keyguard=context.getSystemService(android.app.KeyguardManager::class.java)
                withTimeout(5000){while(!keyguard.isKeyguardLocked)delay(100)}
                java.io.File(context.filesDir,"screen-video-lock.json").writeText(JSONObject().put("keyguardLocked",keyguard.isKeyguardLocked).toString())
                withTimeout(15000){runtime.screenVideo.state.first {!it.active}};stopped();phase("locked_stopped")
                i.uiAutomation.executeShellCommand("input keyevent 224").close()
                i.uiAutomation.executeShellCommand("wm dismiss-keyguard").close()
                Thread.sleep(1000);screenActivity();phase("unlocked")
            }
            start();phase("disconnect_stream")
            withContext(Dispatchers.Main){runtime.controller.disconnect()}
            withTimeout(10000){runtime.screenVideo.state.first {it.peer==null}};stopped()
            java.io.File(context.filesDir,"screen-video-report.json").writeText("""{"phase":"passed"}""")
        }finally {
            i.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
            withContext(Dispatchers.Main){runtime.screenVideo.stop();runtime.controller.disconnect();runtime.controller.remove(target.serverId)}
            withTimeout(5000){runtime.controller.state.first {it.devices.none {device->device.deviceId==target.serverId}}}
            java.io.File(context.filesDir,"screen-video-continue").delete()
        }
    }
}
