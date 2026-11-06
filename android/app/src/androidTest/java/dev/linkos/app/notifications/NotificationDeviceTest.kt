package dev.linkos.app.notifications

import android.app.*
import android.content.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.core.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Real Android listener, NotificationManager, PendingIntent and RemoteInput;
 * the injected transport only isolates this adapter test from pairing. */
@RunWith(AndroidJUnit4::class)
class NotificationDeviceTest {
    private val ins=InstrumentationRegistry.getInstrumentation()
    private val app=ins.targetContext.applicationContext as LinkApplication
    private val runtime get()=app.runtime
    private val context get()=app
    private val fixture="dev.linkos.notificationfixture"
    private class Socket:SecureConnection {
        val sent=LinkedBlockingQueue<NotificationControl>();override val serverPublicKey=byteArrayOf()
        override suspend fun receive()=error("unused")
        override fun send(text:String){sent.offer(NotificationProtocol.parse(text))}
        override fun close(){}
        fun next(type:String):NotificationControl{val end=System.currentTimeMillis()+8000;while(System.currentTimeMillis()<end){val c=sent.poll(200,TimeUnit.MILLISECONDS);if(c?.type==type)return c};error("No $type")}
    }
    private fun main(block:()->Unit)=ins.runOnMainSync(block)
    @Test fun realListenerReplyButtonUpdateDismissAndConsent(){
        val access=runtime.notificationAccess;val prefs=app.getSharedPreferences("linkos-notifications",0);val original=prefs.all.toMap();val socket=Socket();val received=LinkedBlockingQueue<String>()
        val receiver=object:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){received.offer(i.getStringExtra("value").orEmpty())}}
        context.registerReceiver(receiver,IntentFilter("dev.linkos.test.NOTIFICATION_RESULT"),Context.RECEIVER_EXPORTED)
        fun fixtureCommand(command:String,title:String="",text:String="Fixture body",mode:String=""){context.sendBroadcast(Intent().setComponent(ComponentName(fixture,"$fixture.FixtureCommand")).putExtra("command",command).putExtra("title",title).putExtra("text",text).putExtra("mode",mode))}
        fun post(title:String="Adapter notice",otp:Boolean=false)=fixtureCommand("post",title,if(otp)"验证码 123456" else "Adapter body")
        fun act(row:NotificationControl,action:String,text:String=""):NotificationControl {
            main {runBlocking {runtime.notifications.frame(SessionFrame.Text(NotificationProtocol.encode(NotificationControl(type="notification_action",request=NotificationProtocol.id(),id=row.id,revision=row.revision,action=action,text=text))))}}
            return socket.next("notification_result")
        }
        try {
            main {access.configure(true,setOf(fixture))}
            val deadline=System.currentTimeMillis()+10000
            while(!access.available() && System.currentTimeMillis()<deadline)Thread.sleep(100)
            main {assertTrue("Notification listener did not rebind",access.available());runtime.notifications.connected(PairingTarget("adapter","a".repeat(64),"wss://127.0.0.1:53317/linkos"),socket);runBlocking {runtime.notifications.frame(SessionFrame.Text(NotificationProtocol.encode(NotificationControl(type="notification_mode",enabled="on"))))}}
            post();val first=socket.next("notification_upsert");assertEquals("Adapter notice",first.title);assertEquals("reply",first.k0)
            assertEquals("submitted",act(first,first.a0!!,"Adapter reply").status);assertEquals("Adapter reply",received.poll(3,TimeUnit.SECONDS))
            assertEquals("expired",act(first,first.a0!!,"Duplicate").status);assertNull(received.poll(250,TimeUnit.MILLISECONDS))
            post("Updated notice");val second=socket.next("notification_upsert");assertNotEquals(first.revision,second.revision)
            assertEquals("expired",act(first,first.a1!!).status);assertEquals("submitted",act(second,second.a1!!).status);assertEquals("button",received.poll(3,TimeUnit.SECONDS))
            fixtureCommand("cancel");post("Dismiss notice");socket.next("notification_remove");val third=socket.next("notification_upsert");assertNotEquals(second.id,third.id);assertEquals("dismissed",act(third,"dismiss").status);socket.next("notification_remove");assertEquals("dismissed",received.poll(3,TimeUnit.SECONDS))
            post("OTP filtered",true);Thread.sleep(500);assertTrue(socket.sent.none {it.type=="notification_upsert"})
            fixtureCommand("post","Code filtered","Your code is 123456");Thread.sleep(500);assertTrue(socket.sent.none {it.type=="notification_upsert"})
            fixtureCommand("post","Wearable reply",mode="wearable");val wearable=socket.next("notification_upsert");assertEquals("reply",wearable.k0)
            assertEquals("submitted",act(wearable,wearable.a0!!,"Wearable reply").status);assertEquals("Wearable reply",received.poll(3,TimeUnit.SECONDS))
            post("Consent notice");val fourth=socket.next("notification_upsert");main {access.configure(true,emptySet())};socket.next("notification_clear");assertEquals("expired",act(fourth,fourth.a0!!,"No consent").status)
            main {access.configure(false,emptySet())};assertEquals("disabled",act(fourth,fourth.a0!!,"Disabled").status)
        } finally {fixtureCommand("cancel");context.unregisterReceiver(receiver);main {runtime.notifications.disconnected(socket);val edit=prefs.edit().clear();original.forEach {(key,value)->when(value){is Boolean->edit.putBoolean(key,value);is Set<*>->edit.putStringSet(key,value.filterIsInstance<String>().toSet())}};check(edit.commit());access.refresh()}}
    }
}
