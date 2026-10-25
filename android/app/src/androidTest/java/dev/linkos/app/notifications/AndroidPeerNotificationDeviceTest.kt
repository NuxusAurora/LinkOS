package dev.linkos.app.notifications

import android.app.*
import android.content.*
import android.os.Bundle
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.pairing.*
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.net.*
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Independent Keystore/Room peers over production TLS, real NLS/fixture UID and both PendingIntent hops. */
@RunWith(AndroidJUnit4::class)
class AndroidPeerNotificationDeviceTest {
    private class BoundSockets(private val host:String):javax.net.SocketFactory() {
        override fun createSocket()=Socket().apply {bind(InetSocketAddress(host,0))}
        override fun createSocket(host:String,port:Int)=createSocket().apply {connect(InetSocketAddress(host,port))}
        override fun createSocket(host:InetAddress,port:Int)=createSocket(host.hostAddress!!,port)
        override fun createSocket(host:String,port:Int,local:InetAddress,localPort:Int)=Socket(host,port,local,localPort)
        override fun createSocket(host:InetAddress,port:Int,local:InetAddress,localPort:Int)=Socket(host,port,local,localPort)
    }
    @Test fun realNotificationCrossesTlsAndNativeReplyReturnsToOriginalApplication()=runBlocking {
        val ins=InstrumentationRegistry.getInstrumentation()
        val app=ins.targetContext.applicationContext as LinkApplication;val runtime=app.runtime
        val fixture="dev.linkos.notificationfixture"
        val prefs=app.getSharedPreferences("linkos-notifications",0);val original=prefs.all.toMap()
        val wasPaused=runtime.controller.state.value.automaticPaused
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val aliases=(0..1).map {"peer-notification-${UUID.randomUUID()}"};val keys=aliases.map {PhoneKey(it)}
        val dbs=(0..1).map {Room.inMemoryDatabaseBuilder(app,TrustDatabase::class.java).openHelperFactory(PreserveTrustOnCorruption()).build()}
        val receiverInbox=runtime.remoteNotifications
        val viewerLocal=NotificationController(object:NotificationPort {override fun reset(){};override fun sync(){};override fun act(command:NotificationControl):String=error("Viewer has no source listener")})
        val routes=listOf(PeerNotificationSession(runtime.notifications,RemoteNotifications()),PeerNotificationSession(viewerLocal,receiverInbox))
        val failures=java.util.Collections.synchronizedList(mutableListOf<String>())
        val owners=(0..1).map {index->PairingController(RoomComputerStore(dbs[index].computers()),keys[index],PairingClient(app,onFailure={e,_->failures.add("client: ${e.javaClass.simpleName}: ${e.message}")},socketFactory=BoundSockets("127.0.0.${index+1}")),scope,
            extension=SessionRouter(listOf(NotificationProtocol::handles to routes[index])),deviceName={if(index==0)"来源手机" else "查看平板"},onIncomingFailure={failures.add("auth: ${it.javaClass.simpleName}: ${it.message}")})}
        val listeners=(0..1).map {index->AndroidPeerListener(app,owners[index],keys[index],scope,routes={listOf("127.0.0.${index+1}")},discoveryEnabled=false,onFailure={failures.add("listener: ${it.javaClass.simpleName}: ${it.message}")})}
        val received=LinkedBlockingQueue<String>()
        val receiver=object:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent){received.offer(intent.getStringExtra("value").orEmpty())}}
        app.registerReceiver(receiver,IntentFilter("dev.linkos.test.NOTIFICATION_RESULT"),Context.RECEIVER_EXPORTED)
        fun fixtureCommand(command:String,title:String="Peer notice",text:String="Peer fixture body")=app.sendBroadcast(Intent().setComponent(ComponentName(fixture,"$fixture.FixtureCommand")).putExtra("command",command).putExtra("title",title).putExtra("text",text))
        suspend fun await(test:()->Boolean){withTimeout(20_000){while(!test())delay(40)}}
        val manager=app.getSystemService(NotificationManager::class.java)
        fun mirrored()=manager.activeNotifications.filter {it.tag?.startsWith(RemoteNotificationAlerts.TAG+":")==true}
        suspend fun native(id:String)=withTimeout(10_000){while(true){mirrored().firstOrNull {it.tag?.endsWith(":$id")==true}?.let {return@withTimeout it.notification};delay(40)};error("unreachable")}
        suspend fun invoke(action:Notification.Action,text:String?=null) {
            val intent=Intent()
            if(text!=null)RemoteInput.addResultsToIntent(action.remoteInputs,intent,Bundle().apply {putCharSequence(RemoteNotificationAlerts.REPLY,text)})
            withContext(Dispatchers.Main){action.actionIntent.send(app,0,intent)}
        }
        var phase="setup"
        try {
            withContext(Dispatchers.Main){runtime.controller.disconnect();viewerLocal.configure(true,false,requireExperience=true);runtime.notificationAccess.configure(true,setOf(fixture,app.packageName))}
            await {runtime.notificationAccess.available()}
            assertTrue(manager.areNotificationsEnabled())
            assertFalse(app.packageManager.getReceiverInfo(ComponentName(app,RemoteNotificationActionReceiver::class.java),0).exported)
            fixtureCommand("cancel");delay(200)
            owners.forEach {withTimeout(5000){it.state.first {s->s.loaded}}}
            withContext(Dispatchers.Main){owners.forEach {it.setAutomaticActive(true)};listeners.forEach {it.active(true)}}
            owners.forEach {withTimeout(20_000){it.state.first {s->s.localEndpoint.isNotEmpty()}}}
            withContext(Dispatchers.Main){owners[0].showPairing()}
            val qr=withTimeout(10_000){owners[0].state.first {it.pairingQr.isNotEmpty()}}.pairingQr
            phase="TLS pair/mode"
            withContext(Dispatchers.Main){owners[1].pair(qr)}
            await {owners.all {it.state.value.connectedId!=null} && receiverInbox.state.value.ready && runtime.notifications.ready()}
            assertFalse(viewerLocal.state.value.available)
            phase="NLS publish/system mirror"
            fixtureCommand("post")
            await {receiverInbox.state.value.items.any {it.notice.title=="Peer notice"}}
            val first=receiverInbox.state.value.items.single().notice
            val alert=native(first.id!!)
            val reply=alert.actions.single {it.remoteInputs?.isNotEmpty()==true}
            phase="native invalid reply/local feedback"
            invoke(reply,"汉".repeat(342))
            await {receiverInbox.state.value.items.single().result=="invalid"}
            assertFalse(receiverInbox.state.value.items.single().used)
            assertNull(withContext(Dispatchers.IO){received.poll(350,TimeUnit.MILLISECONDS)})
            await {mirrored().any {it.notification.extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.contains("1024")==true}}
            phase="native reply/TLS/original RemoteInput"
            invoke(reply,"跨设备明确回复")
            assertEquals("跨设备明确回复",withContext(Dispatchers.IO){received.poll(5,TimeUnit.SECONDS)})
            await {receiverInbox.state.value.items.single().result=="submitted"}
            invoke(reply,"重复回复")
            assertNull(withContext(Dispatchers.IO){received.poll(350,TimeUnit.MILLISECONDS)})
            phase="revision/old callback/original button"
            fixtureCommand("post","Peer update")
            await {receiverInbox.state.value.items.singleOrNull()?.notice?.revision!=first.revision && receiverInbox.state.value.items.singleOrNull()?.notice?.title=="Peer update"}
            invoke(reply,"旧版草稿")
            assertNull(withContext(Dispatchers.IO){received.poll(350,TimeUnit.MILLISECONDS)})
            val updated=receiverInbox.state.value.items.single().notice
            await {mirrored().any {it.tag?.endsWith(":${updated.id}")==true && it.notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.contains("Peer update")==true}}
            val updatedAlert=native(updated.id!!)
            invoke(updatedAlert.actions.single {it.remoteInputs.isNullOrEmpty()})
            assertEquals("button",withContext(Dispatchers.IO){received.poll(5,TimeUnit.SECONDS)})
            phase="remove/OTP/self-loop"
            fixtureCommand("cancel");await {receiverInbox.state.value.items.isEmpty() && mirrored().isEmpty()}
            fixtureCommand("post","Filtered","验证码 123456");delay(600)
            assertTrue(receiverInbox.state.value.items.isEmpty())
            fixtureCommand("post","Consent notice");await {receiverInbox.state.value.items.size==1}
            delay(400);assertEquals("Own mirrored notifications must not loop into NLS",1,receiverInbox.state.value.items.size)
            phase="per-app exclusion"
            withContext(Dispatchers.Main){runtime.notificationAccess.configure(true,emptySet())}
            await {receiverInbox.state.value.items.isEmpty() && mirrored().isEmpty()}
            phase="disconnect/stale native callback"
            withContext(Dispatchers.Main){owners.forEach {it.disconnect()}}
            await {receiverInbox.state.value.deviceId==null}
            invoke(reply,"断开后的旧回调");assertNull(withContext(Dispatchers.IO){received.poll(350,TimeUnit.MILLISECONDS)})
        } catch(error:Throwable){throw AssertionError("Notification peer phase=$phase; errors=${failures.joinToString().take(1500)}",error)}
        finally {
            fixtureCommand("cancel");app.unregisterReceiver(receiver)
            withContext(Dispatchers.Main){listeners.forEach {it.active(false)};owners.forEach {it.setAutomaticActive(false)}}
            scope.cancel();delay(300);dbs.forEach {it.close()}
            val ks=KeyStore.getInstance("AndroidKeyStore").apply {load(null)};aliases.forEach {if(ks.containsAlias(it))ks.deleteEntry(it)}
            withContext(Dispatchers.Main){
                val editor=prefs.edit().clear();original.forEach {(key,value)->when(value){is Boolean->editor.putBoolean(key,value);is Set<*>->editor.putStringSet(key,value.filterIsInstance<String>().toSet())}}
                check(editor.commit());runtime.notificationAccess.refresh();if(!wasPaused)runtime.controller.allowAutomatic()
            }
        }
    }
}
