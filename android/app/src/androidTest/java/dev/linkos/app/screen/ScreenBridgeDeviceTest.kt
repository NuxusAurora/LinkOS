package dev.linkos.app.screen

import android.app.ActivityManager
import android.app.UiAutomation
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

/** Real system consent / MediaProjection / pinned TLS. No identity or permission bypass. */
@RunWith(AndroidJUnit4::class)
class ScreenBridgeDeviceTest {
    private val i=InstrumentationRegistry.getInstrumentation()
    private val context=i.targetContext
    private val runtime get()=(context.applicationContext as LinkApplication).runtime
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
        java.io.File(context.filesDir,"screen-report.json").writeText("""{"phase":"$name"}""")
        val signal=java.io.File(context.filesDir,"screen-continue")
        val deadline=System.currentTimeMillis()+90000
        while(System.currentTimeMillis()<deadline){if(signal.exists() && signal.readText().trim()==name){signal.delete();return};Thread.sleep(200)}
        error("Host did not continue phase $name")
    }
    private suspend fun start() {
        click("开始投屏")
        // API36 AOSP defaults to app sharing. Select the full-screen system option.
        Thread.sleep(400)
        if(find("A single app","Share one app","Single app")!=null){click("A single app","Share one app","Single app");click("Entire screen","Share entire screen")}
        click("Start now","Start","Share screen","立即开始","开始")
        withTimeout(15000){runtime.screen.state.first {it.phase=="streaming"}}
    }
    @Suppress("DEPRECATION")
    private suspend fun stopped() {
        withTimeout(10000){while(context.getSystemService(ActivityManager::class.java).getRunningServices(100).any {it.service.className==ScreenCaptureService::class.java.name})delay(100)}
    }
    @Test fun systemConsentRealFramesRotationStopsAndDisconnect():Unit=runBlocking {
        val qrFile=java.io.File(context.filesDir,"screen-qr.json");val qr=qrFile.readText();qrFile.delete();val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        withTimeout(10000){runtime.controller.state.first {it.loaded}}
        try {
            assertTrue("Dedicated emulator profile must have no production trust",runtime.controller.state.value.devices.isEmpty())
            assertFalse("Capture must work without the optional chat background service",runtime.background.value)
            withContext(Dispatchers.Main){runtime.controller.pair(qr)}
            withTimeout(20000){runtime.controller.state.first {it.connectedId==target.serverId}}
            assertFalse(runtime.screen.state.value.active)
            context.startActivity(Intent(context,ScreenActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            click("开始投屏");click("Cancel","取消")
            withTimeout(5000){runtime.screen.state.first {!it.active}}
            assertFalse(runtime.screen.state.value.active);stopped();phase("denied")
            start();phase("portrait")
            assertTrue(i.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_90));Thread.sleep(1000);phase("landscape")
            withTimeout(15000){runtime.screen.state.first {it.phase=="stopped"}};stopped();phase("pc_stopped")
            assertTrue(i.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0));Thread.sleep(1000)
            start();phase("restarted")
            click("停止投屏");withTimeout(10000){runtime.screen.state.first {!it.active}};stopped();phase("phone_stopped")
            start();phase("disconnect_stream")
            withContext(Dispatchers.Main){runtime.controller.disconnect()}
            withTimeout(10000){runtime.screen.state.first {it.peer==null}};stopped()
            java.io.File(context.filesDir,"screen-report.json").writeText("""{"phase":"passed"}""")
        }finally {
            i.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
            withContext(Dispatchers.Main){runtime.screen.stop();runtime.controller.disconnect();runtime.controller.remove(target.serverId)}
            java.io.File(context.filesDir,"screen-continue").delete()
        }
    }
}
