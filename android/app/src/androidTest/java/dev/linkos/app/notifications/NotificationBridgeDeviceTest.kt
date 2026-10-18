package dev.linkos.app.notifications

import android.app.*
import android.content.*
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
import java.security.KeyStore
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class NotificationBridgeDeviceTest {
    @Test fun realPinnedTlsListenerReplyButtonAndDismiss()=runBlocking {
        val ins=InstrumentationRegistry.getInstrumentation();val app=ins.targetContext.applicationContext as LinkApplication;val runtime=app.runtime
        val context=app;val fixture="dev.linkos.notificationfixture";val access=runtime.notificationAccess;val prefs=app.getSharedPreferences("linkos-notifications",0);val saved=prefs.all.toMap()
        val file=java.io.File(app.filesDir,"notification-bridge.json");val qr=file.readText();val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000);file.delete()
        val db=Room.databaseBuilder(app,TrustDatabase::class.java,"notification-test.db").openHelperFactory(PreserveTrustOnCorruption()).build()
        val alias="linkos.notification.instrumentation.${System.nanoTime()}";val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
        val controller=PairingController(RoomComputerStore(db.computers()),PhoneKey(alias),PairingClient(app),scope,extension=runtime.notifications,initialPolicy=TransportPolicy(true,false))
        val received=LinkedBlockingQueue<String>()
        val receiver=object:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){received.offer(i.getStringExtra("value").orEmpty())}}
        context.registerReceiver(receiver,IntentFilter("dev.linkos.test.NOTIFICATION_RESULT"),Context.RECEIVER_EXPORTED)
        fun fixtureCommand(command:String,title:String=""){context.sendBroadcast(Intent().setComponent(ComponentName(fixture,"$fixture.FixtureCommand")).putExtra("command",command).putExtra("title",title))}
        fun post(title:String)=fixtureCommand("post",title)
        try {
            withContext(Dispatchers.Main){access.configure(true,setOf(fixture))}
            withTimeout(10000){while(!access.available())delay(100)}
            withTimeout(5000){controller.state.first {it.loaded}}
            withContext(Dispatchers.Main){controller.pair(qr)}
            withTimeout(20000){controller.state.first {it.connectedId==target.serverId}}
            withTimeout(8000){runtime.notifications.state.first {it.peerEnabled}}
            post("TLS reply");assertEquals("TLS reply received",withContext(Dispatchers.IO){received.poll(12,TimeUnit.SECONDS)})
            post("TLS button");assertEquals("button",withContext(Dispatchers.IO){received.poll(12,TimeUnit.SECONDS)})
            post("TLS dismiss");assertEquals("dismissed",withContext(Dispatchers.IO){received.poll(12,TimeUnit.SECONDS)})
        }finally{
            fixtureCommand("cancel");context.unregisterReceiver(receiver)
            withContext(Dispatchers.Main){controller.disconnect();val edit=prefs.edit().clear();saved.forEach {(key,value)->when(value){is Boolean->edit.putBoolean(key,value);is Set<*>->edit.putStringSet(key,value.filterIsInstance<String>().toSet())}};check(edit.commit());access.refresh()}
            scope.cancel();db.close();app.deleteDatabase("notification-test.db");KeyStore.getInstance("AndroidKeyStore").apply {load(null);deleteEntry(alias)}
        }
    }
}
