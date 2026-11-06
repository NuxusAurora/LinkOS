package dev.linkos.app.notifications

import android.app.UiAutomation
import android.content.*
import android.os.*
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
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Real trusted TLS, NLS, system projection consent and another UID's Activity.
 * No business messages, fake online devices or production desktop state. */
@RunWith(AndroidJUnit4::class)
class NotificationOpenBridgeDeviceTest {
    private val ins=InstrumentationRegistry.getInstrumentation()
    private val app=ins.targetContext.applicationContext as LinkApplication
    private val r get()=app.runtime
    private val ui get()=ins.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
    private fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList() else listOf(n)+(0 until n.childCount).flatMap {tree(n.getChild(it))}
    private fun click(vararg labels:String){
        val end=System.currentTimeMillis()+15000
        while(System.currentTimeMillis()<end){
            var node=tree(ui.rootInActiveWindow).firstOrNull {it.text?.toString()?.lowercase() in labels.map(String::lowercase)}
            while(node?.parent!=null && !node.isClickable)node=node.parent
            if(node?.isEnabled==true && node.performAction(AccessibilityNodeInfo.ACTION_CLICK))return
            Thread.sleep(100)
        };error("Expected control: ${labels.toList()}")
    }
    private fun screenshot(name:String){ui.takeScreenshot()?.let {bitmap->
        java.io.File(app.filesDir,name).outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
    }}
    @Test fun cancelledConsentNeverOpensAndAcceptedConsentContinuesOriginalNotification():Unit=runBlocking {
        check(Build.HARDWARE in setOf("ranchu","goldfish"))
        val prefs=app.getSharedPreferences("linkos-notifications",0);val saved=prefs.all.toMap()
        val updateEnabled=r.appUpdates.state.value.enabled
        val fixture="dev.linkos.notificationfixture";val received=LinkedBlockingQueue<String>()
        val receiver=object:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){received.offer(i.getStringExtra("value").orEmpty())}}
        app.registerReceiver(receiver,IntentFilter("dev.linkos.test.NOTIFICATION_RESULT"),Context.RECEIVER_EXPORTED)
        val file=java.io.File(app.filesDir,"notification-open-qr.json");val qr=file.readText();file.delete()
        val peer=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000).serverId
        fun command(title:String){app.startActivity(Intent(app,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));Thread.sleep(400)
            app.sendBroadcast(Intent().setComponent(ComponentName(fixture,"$fixture.FixtureCommand")).putExtra("command","post").putExtra("mode","open").putExtra("title",title))}
        try {
            withContext(Dispatchers.Main){r.appUpdates.setEnabled(false);r.notificationAccess.configure(true,setOf(fixture))}
            withTimeout(10000){while(!r.notificationAccess.available())delay(100)}
            withTimeout(10000){r.controller.state.first {it.loaded}}
            withContext(Dispatchers.Main){r.controller.pair(qr)}
            withTimeout(20000){r.controller.state.first {it.connectedId==peer}}
            withTimeout(10000){r.notifications.state.first {it.peerEnabled};r.mirror.state.first {it.supported}}
            command("Open cancelled")
            withTimeout(15000){while(tree(ui.rootInActiveWindow).none {it.text?.toString()=="投屏并打开通知"})delay(100)}
            screenshot("notification-open-consent.png")
            click("投屏并打开通知");click("Cancel","取消")
            withTimeout(10000){r.screenVideo.state.first {!it.active}}
            assertNull("Cancelled consent opened the original notification",withContext(Dispatchers.IO){received.poll(500,TimeUnit.MILLISECONDS)})
            command("Open stale")
            // Wait for the requested consent surface, then invalidate the
            // original revision before the user starts sharing.
            withTimeout(15000){while(tree(ui.rootInActiveWindow).none {it.text?.toString()=="投屏并打开通知"})delay(100)}
            app.sendBroadcast(Intent().setComponent(ComponentName(fixture,"$fixture.FixtureCommand")).putExtra("command","post").putExtra("mode","open").putExtra("title","Changed before consent"))
            delay(600);click("投屏并打开通知");delay(400)
            assertFalse("Stale notification started projection",r.screenVideo.state.value.active)
            assertNull(withContext(Dispatchers.IO){received.poll(300,TimeUnit.MILLISECONDS)})
            command("Open accepted");click("投屏并打开通知")
            // Control mode requests the full default display, still using the
            // real system dialog; no projection token is injected by the test.
            click("Share screen","Start now","Start","立即开始","开始共享")
            withTimeout(20000){r.screenVideo.state.first {it.phase=="streaming"}}
            assertEquals("opened",withContext(Dispatchers.IO){received.poll(10,TimeUnit.SECONDS)})
            withTimeout(5000){while(tree(ui.rootInActiveWindow).none {it.text?.toString()=="Notification conversation fixture"})delay(50)}
            delay(200)
            screenshot("notification-open-original.png")
            val id=r.screenVideo.state.value.id
            assertNull("Original content intent was executed twice",withContext(Dispatchers.IO){received.poll(300,TimeUnit.MILLISECONDS)})
            command("Open existing")
            assertEquals("opened",withContext(Dispatchers.IO){received.poll(12,TimeUnit.SECONDS)})
            withTimeout(5000){while(tree(ui.rootInActiveWindow).none {it.text?.toString()=="Notification conversation fixture"})delay(50)}
            assertEquals("An existing authorized projection was replaced",id,r.screenVideo.state.value.id)
            assertEquals("streaming",r.screenVideo.state.value.phase)
        } finally {
            app.sendBroadcast(Intent().setComponent(ComponentName(fixture,"$fixture.FixtureCommand")).putExtra("command","cancel"))
            app.unregisterReceiver(receiver)
            withContext(Dispatchers.Main){r.screenVideo.stop();r.controller.disconnect();r.controller.remove(peer)
                val edit=prefs.edit().clear();saved.forEach {(key,value)->when(value){is Boolean->edit.putBoolean(key,value);is Set<*>->edit.putStringSet(key,value.filterIsInstance<String>().toSet())}};check(edit.commit());r.notificationAccess.refresh()}
            try {withTimeout(5000){r.controller.state.first {s->s.devices.none {it.deviceId==peer}}}}
            finally {withContext(Dispatchers.Main){r.appUpdates.setEnabled(updateEnabled)}}
            app.startActivity(Intent(app,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
